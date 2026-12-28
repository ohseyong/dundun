package app.tetherfree

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.telephony.SubscriptionManager
import androidx.annotation.StringRes
import io.github.muntashirakon.adb.android.AdbMdns
import java.util.concurrent.Executors

/**
 * 페어링 코드를 알림으로 받고, 무선 디버깅에 붙어서 APN 작업을 실행한다.
 * 사용자는 설정의 페어링 창을 띄워 둔 채로 알림에 코드를 넣기만 하면 된다.
 */
class AdbService : Service() {
    private val worker = Executors.newSingleThreadExecutor()
    private val timer = Handler(android.os.Looper.getMainLooper())
    private val expire = Runnable { if (!busy) finish(Work.Cancelled) }
    // A user-initiated, visible, cancellable wait. Never resume this after process death.
    private var deadline = 0L
    private val awaitDebug = object : Runnable {
        override fun run() {
            if (WorkState.flow.value != Work.WaitingDebug) return
            when {
                SystemClock.elapsedRealtime() >= deadline || !Store(this@AdbService).paired -> finish(Work.Cancelled)
                Sys.wirelessDebuggingOn(this@AdbService) == true ->
                    this@AdbService.run(R.string.busy_applying) { connectAndRun(Operation.Auto) }
                else -> timer.postDelayed(this, 400)
            }
        }
    }
    private var pairingOperation: Operation? = null
    private var mdns: AdbMdns? = null
    @Volatile private var pairHost: String? = null
    @Volatile private var pairPort: Int = -1
    @Volatile private var busy = false

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        getSystemService(NotificationManager::class.java).cancel(RESULT_ID)
        when (intent?.action) {
            ACTION_PAIR, ACTION_PAIR_AUTO -> if (!busy) {
                pairingOperation = if (intent.action == ACTION_PAIR_AUTO) Operation.Auto else Operation.Inspect
                waitForCode(null)
            }
            ACTION_WAIT_DEBUG -> if (!busy && pairingOperation == null) {
                deadline = SystemClock.elapsedRealtime() + 120_000
                WorkState.set(Work.WaitingDebug)
                show(base().setContentTitle(getString(R.string.wait_debug))
                    .setContentText(getString(R.string.wait_debug_detail))
                    .setOngoing(true)
                    .addAction(Notification.Action.Builder(null, getString(R.string.notif_cancel), cancel()).build())
                    .build())
                timer.removeCallbacks(awaitDebug)
                timer.post(awaitDebug)
            }
            ACTION_AUTO -> run(R.string.busy_applying) { connectAndRun(Operation.Auto) }
            ACTION_CODE -> {
                val code = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(KEY_CODE)?.toString().orEmpty().filter(Char::isDigit)
                when {
                    busy -> show(working(R.string.busy_working))
                    pairingOperation == null -> { show(working(R.string.busy_cleaning)); finish(Work.Cancelled) }
                    code.length != 6 -> waitForCode(R.string.err_code_digits)
                    else -> run(R.string.busy_connecting) { pairThenRun(code, checkNotNull(pairingOperation)) }
                }
            }
            ACTION_INSPECT -> run(R.string.inspect_busy) { connectAndRun(Operation.Inspect) }
            ACTION_APPLY -> {
                val preview = WorkState.flow.value as? Work.Inspected
                val selected = preview?.sims?.singleOrNull { it.sub == intent.getIntExtra("sub", -1) && it.canWrite }
                run(R.string.busy_applying) {
                    if (preview == null || selected == null) finish(Work.Failed(getString(R.string.broker_conflict)))
                    else connectAndRun(Operation.Apply(selected, preview.sims))
                }
            }
            ACTION_RESTORE -> run(R.string.busy_restoring) { connectAndRun(Operation.Restore) }
            ACTION_CANCEL -> if (!busy) finish(Work.Cancelled)
            else -> {
                // startForegroundService 로 왔으면 한 번은 startForeground 를 불러야 한다.
                show(working(R.string.busy_cleaning))
                finish(null)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopMdns()
        timer.removeCallbacks(expire)
        timer.removeCallbacks(awaitDebug)
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun waitForCode(@StringRes error: Int?) {
        timer.removeCallbacks(expire)
        timer.postDelayed(expire, 120_000)
        WorkState.set(Work.WaitingCode(ready = pairPort > 0, error = error))
        show(codeNotification(error))
        startMdns()
    }

    private fun run(@StringRes text: Int, block: () -> Unit) {
        if (busy) return
        timer.removeCallbacks(expire)
        busy = true
        WorkState.set(Work.Busy(text))
        show(working(text))
        worker.execute {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }

    private fun pairThenRun(code: String, operation: Operation) {
        val endpoint = awaitPairingPort(20_000)
        if (endpoint == null) {
            waitForCode(R.string.err_pair_dialog_not_found)
            return
        }
        val paired = try {
            AdbManager.get(this).pair(endpoint.first, endpoint.second, code)
        } catch (t: Throwable) {
            Log.w(TAG, "Pairing failed")
            waitForCode(when (t) {
                is java.net.ConnectException, is java.net.NoRouteToHostException -> R.string.err_pair_unreachable
                is javax.net.ssl.SSLException, is LinkageError -> R.string.err_pair_tls
                else -> R.string.err_pair_failed
            })
            return
        }
        if (!paired) {
            waitForCode(R.string.err_code_wrong)
            return
        }
        val store = Store(this)
        store.paired = true
        stopMdns()
        pairingOperation = null
        connectAndRun(operation)
    }

    private fun connectAndRun(op: Operation) {
        val store = Store(this)
        var adb: AdbManager? = null
        val failureTitle = if (op == Operation.Inspect) R.string.check_failed else R.string.result_failed
        val finished = try {
            WorkState.set(Work.Busy(R.string.busy_connecting))
            val client = AdbManager.get(this).also { adb = it }
            AdbConnection(this).connect(client, store)

            executeApnOperation(client, op)
        } catch (error: AdbConnectionError) {
            Work.Failed(error.message.orEmpty(), failureTitle)
        } catch (error: Exception) {
            Log.e(TAG, "APN operation failed")
            Work.Failed(getString(if (op == Operation.Inspect) R.string.broker_read_failed else R.string.err_apply_failed), failureTitle)
        } finally {
            adb?.let(::closeDebugging)
        }
        finish(finished)
    }

    private fun executeApnOperation(client: AdbManager, op: Operation): Work {
        val text = when (op) {
            Operation.Inspect -> R.string.inspect_busy
            Operation.Auto, is Operation.Apply -> R.string.busy_applying_apn
            Operation.Restore -> R.string.busy_restoring
        }
        WorkState.set(Work.Busy(text))
        show(working(text))
        val request = BrokerRequest(op)
        request.execute(client, packageName)
        val failure = request.error.takeUnless { request.complete }
        if (failure == R.string.inspect_no_data_sim && request.preview?.any { it.data } != true)
            return Work.Failed(getString(R.string.choose_sim), R.string.no_data_sim, openSims = true)
        if (failure != null && (op != Operation.Auto || request.preview?.count { it.data } != 1))
            throw AdbConnectionError(getString(failure))
        if (op != Operation.Inspect && op != Operation.Auto) return Work.Done(op == Operation.Restore)
        if (op == Operation.Auto) {
            WorkState.set(Work.Busy(R.string.inspect_busy))
            show(working(R.string.inspect_busy))
        }
        val sims = checkNotNull(request.preview)
        val active = sims.singleOrNull { it.data }
        val network = active?.apn?.let { selected ->
            runCatching {
                // Filter on the device. Discard log history, client addresses and raw dumps.
                fun profiles() = client.exec("dumpsys activity service com.android.phone | grep -E '^[[:space:]]*Preferred data profile( from db)?=' | head -c 8192", 7000)
                val apn = selected.details["apn"].orEmpty()
                var profile = profiles()
                if (failure == null && op == Operation.Auto && request.outcome != R.string.auto_existing &&
                    NetworkEvidence.read(apn, selected.row.id, profile, "", "").profile != Profile.PRESENT) {
                    // Telephony rebuilds the current profile asynchronously after the DB callback.
                    Thread.sleep(1000)
                    profile = profiles()
                }
                val tether = client.exec("dumpsys tethering | grep -E '^[[:space:]]*Current upstream interface' | head -c 512", 4000)
                val networks = client.exec("dumpsys connectivity | grep -E '^[[:space:]]*NetworkAgentInfo.*CONNECTED' | head -c 65536", 4000)
                if (SubscriptionManager.getActiveDataSubscriptionId() == active.sub)
                    NetworkEvidence.read(apn, selected.row.id, profile, tether, networks)
                else null
            }.getOrNull()
        }
        if (op == Operation.Auto && SubscriptionManager.getActiveDataSubscriptionId() != active?.sub)
            throw AdbConnectionError(getString(R.string.auto_unverified))
        return Work.Inspected(sims, network, System.currentTimeMillis(), request.outcome, failure)
    }

    private fun closeDebugging(adb: AdbManager) {
        try {
            if (adb.isConnected && Sys.wirelessDebuggingOn(this) != false) {
                runCatching { adb.exec("settings put global adb_wifi_enabled 0", 5_000) }
                val deadline = SystemClock.elapsedRealtime() + 1_500
                while (Sys.wirelessDebuggingOn(this) != false && SystemClock.elapsedRealtime() < deadline) {
                    Thread.sleep(100)
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Could not verify wireless debugging shutdown", error)
        } finally {
            runCatching { adb.disconnect() }
        }
    }

    private fun finish(result: Work?) {
        pairingOperation = null
        timer.removeCallbacks(awaitDebug)
        timer.removeCallbacks(expire)
        stopMdns()
        WorkState.set(result ?: Work.Idle)
        val nm = getSystemService(NotificationManager::class.java)
        // 진행 알림은 지우고, 결과는 다른 번호로 새로 띄운다. 같은 번호를 빠르게 고치면 마지막 갱신이 버려질 수 있다.
        stopForeground(STOP_FOREGROUND_REMOVE)
        nm.cancel(NOTIFY_ID)
        if (result != null) nm.notify(RESULT_ID, resultNotification(this, base(), result))
        stopSelf()
    }

    private fun startMdns() {
        if (mdns != null) return
        mdns = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { host, port ->
            if (host != null && port > 0) {
                val changed = pairPort != port
                pairHost = host.hostAddress
                pairPort = port
                if (changed && !busy) {
                    WorkState.set(Work.WaitingCode(ready = true))
                    show(codeNotification(null))
                }
            } else {
                pairPort = -1
            }
        }.also { it.start() }
    }

    private fun stopMdns() {
        mdns?.stop()
        mdns = null
    }

    private fun awaitPairingPort(timeoutMs: Long): Pair<String, Int>? {
        startMdnsOnMain()
        val until = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < until) {
            val host = pairHost
            val port = pairPort
            if (host != null && port > 0) return host to port
            Thread.sleep(250)
        }
        return null
    }

    private fun startMdnsOnMain() {
        if (mdns == null) Handler(mainLooper).post { startMdns() }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.channel_setup), NotificationManager.IMPORTANCE_HIGH).apply {
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                }
            )
        }
    }

    private fun show(notification: Notification) {
        startForeground(NOTIFY_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
    }

    private fun base(): Notification.Builder = Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notify)
        .setContentIntent(openApp())
        .setOnlyAlertOnce(false)

    private fun codeNotification(@StringRes error: Int?): Notification {
        val input = RemoteInput.Builder(KEY_CODE).setLabel(getString(R.string.notif_code_label)).build()
        val reply = PendingIntent.getForegroundService(
            this, 1, Intent(this, AdbService::class.java).setAction(ACTION_CODE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val action = Notification.Action.Builder(null, getString(R.string.notif_code_action), reply).addRemoteInput(input).build()
        val text = getString(error ?: if (pairPort > 0) R.string.notif_code_ready else R.string.notif_code_open_dialog)
        return base()
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentTitle(getString(if (error != null) R.string.notif_retry_title else R.string.notif_code_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setOngoing(true)
            .addAction(action)
            .addAction(Notification.Action.Builder(null, getString(R.string.notif_cancel), cancel()).build())
            .build()
    }

    private fun working(@StringRes text: Int): Notification = base()
        .setContentTitle(getString(text))
        .setOnlyAlertOnce(true)
        .setProgress(0, 0, true)
        .setOngoing(true)
        .build()

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun cancel(): PendingIntent = PendingIntent.getService(
        this, 2, Intent(this, AdbService::class.java).setAction(ACTION_CANCEL),
        PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private const val TAG = "AdbService"
        private const val CHANNEL = "setup"
        private const val NOTIFY_ID = 7
        private const val RESULT_ID = 8
        private const val KEY_CODE = "code"
        const val ACTION_WAIT_DEBUG = "app.tetherfree.WAIT_DEBUG"
        const val ACTION_AUTO = "app.tetherfree.AUTO"
        const val ACTION_PAIR_AUTO = "app.tetherfree.PAIR_AUTO"
        const val ACTION_PAIR = "app.tetherfree.PAIR"
        const val ACTION_CODE = "app.tetherfree.CODE"
        const val ACTION_INSPECT = "app.tetherfree.INSPECT"
        const val ACTION_APPLY = "app.tetherfree.APPLY"
        const val ACTION_RESTORE = "app.tetherfree.RESTORE"
        const val ACTION_CANCEL = "app.tetherfree.CANCEL"

        fun start(context: Context, action: String, sub: Int = -1) {
            context.startForegroundService(Intent(context, AdbService::class.java).setAction(action).putExtra("sub", sub))
        }

    }
}
