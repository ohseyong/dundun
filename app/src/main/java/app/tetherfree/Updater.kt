package app.tetherfree

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal object Updater {
    const val RELEASES = "https://github.com/${ReleasePolicy.repo}/releases/latest"
    private const val CHANNEL = "update"
    private const val NOTIFY_ID = 21

    data class Release(val version: String, val apkUrl: String, val size: Long, val digest: String)

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object Latest : State
        data class Available(val release: Release) : State
        data class Downloading(val release: Release, val percent: Int) : State
        data class NeedPermission(val release: Release, val automatic: Boolean) : State
        data object Installing : State
        data object Failed : State
    }

    private val state = MutableStateFlow<State>(State.Idle)
    val flow: StateFlow<State> = state
    private val lock = Mutex()

    /** 화면이 떠 있는지. 설치 확인 창을 바로 띄울지, 알림으로 보낼지 정한다. */
    @Volatile var foreground = false

    fun currentVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

    private fun active() = WorkState.flow.value.let { it is Work.Busy || it is Work.WaitingCode || it == Work.WaitingDebug }

    suspend fun check(context: Context, automatic: Boolean = false) = lock.withLock {
        if (state.value == State.Installing || active()) return@withLock
        val app = context.applicationContext
        state.value = State.Checking
        try {
            withContext(Dispatchers.IO) {
                val release = latest(currentVersion(app))
                if (release == null) state.value = State.Latest
                else {
                    state.value = State.Available(release)
                    if (automatic && Store(app).autoUpdate) start(app, release, true)
                }
            }
        } catch (e: CancellationException) {
            if (state.value != State.Installing) state.value = State.Idle
            throw e
        } catch (_: Exception) {
            state.value = State.Failed
        }
    }

    private fun latest(installed: String): Release? {
        val conn = URL("https://api.github.com/repos/${ReleasePolicy.repo}/releases/latest")
            .openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 12000
            conn.readTimeout = 12000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "DunDun-Updater")
            check(conn.responseCode == 200)
            val data = conn.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    check(output.size() + n <= 1_048_576)
                    output.write(buffer, 0, n)
                }
                output.toString("UTF-8")
            }
            val json = JSONObject(data)
            check(!json.getBoolean("draft") && !json.getBoolean("prerelease"))
            val tag = json.getString("tag_name")
            check(tag.startsWith("v"))
            val version = tag.drop(1)
            if (!ReleasePolicy.newer(version, installed)) return null
            val assets = json.getJSONArray("assets")
            val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
                .single { it.getString("name") == "dundun-$version.apk" }
            val result = Release(version, asset.getString("browser_download_url"), asset.getLong("size"),
                asset.getString("digest"))
            ReleasePolicy.asset(version, result.size, result.digest, result.apkUrl)
            return result
        } finally {
            conn.disconnect()
        }
    }

    suspend fun installRelease(context: Context, release: Release, automatic: Boolean = false) = lock.withLock {
        if (state.value == State.Installing || active()) return@withLock
        try {
            withContext(Dispatchers.IO) { start(context.applicationContext, release, automatic) }
        } catch (e: CancellationException) {
            if (state.value != State.Installing) state.value = State.Available(release)
            throw e
        } catch (_: Exception) {
            state.value = State.Failed
        }
    }

    private suspend fun start(app: Context, release: Release, automatic: Boolean) {
        if (automatic && !Store(app).autoUpdate) return
        if (!app.packageManager.canRequestPackageInstalls()) {
            state.value = State.NeedPermission(release, automatic)
            return
        }
        val file = File(app.cacheDir, "dundun-update.apk")
        try {
            download(release, file)
            verify(app, file, release)
            coroutineContext.ensureActive()
            if (active() || (automatic && !Store(app).autoUpdate)) {
                state.value = State.Available(release)
                return
            }
            state.value = State.Installing
            install(app, file, automatic)
        } finally {
            file.delete()
        }
    }

    private suspend fun download(release: Release, file: File) {
        state.value = State.Downloading(release, 0)
        var url = java.net.URI(release.apkUrl)
        repeat(4) {
            require(ReleasePolicy.trusted(url))
            val conn = url.toURL().openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 12000
                conn.readTimeout = 30000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", "DunDun-Updater")
                if (conn.responseCode in setOf(301, 302, 303, 307, 308)) {
                    url = url.resolve(checkNotNull(conn.getHeaderField("Location")))
                    return@repeat
                }
                check(conn.responseCode == 200)
                val digest = MessageDigest.getInstance("SHA-256")
                conn.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            done += n
                            check(done <= release.size)
                            digest.update(buf, 0, n)
                            out.write(buf, 0, n)
                            state.value = State.Downloading(release, (done * 100 / release.size).toInt())
                        }
                        check(done == release.size)
                    }
                }
                check("sha256:" + digest.digest().joinToString("") { "%02x".format(it) } == release.digest)
                return
            } finally {
                conn.disconnect()
            }
        }
        error("Too many redirects")
    }

    /** 같은 앱, 같은 서명, 더 높은 버전인지 본다. */
    private fun verify(context: Context, file: File, release: Release) {
        val pm = context.packageManager
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val archive: PackageInfo = pm.getPackageArchiveInfo(file.path, flags) ?: error("not an APK")
        val installed = pm.getPackageInfo(context.packageName, flags)
        check(archive.versionName == release.version)
        check(archive.packageName == context.packageName) { "other package" }
        check(archive.longVersionCode > installed.longVersionCode) { "not newer" }
        val mine = installed.signingInfo?.apkContentsSigners?.map { it.toByteArray().toList() }?.toSet().orEmpty()
        val theirs = archive.signingInfo?.apkContentsSigners?.map { it.toByteArray().toList() }?.toSet().orEmpty()
        check(mine.isNotEmpty() && mine == theirs) { "signature mismatch" }
    }

    private fun install(context: Context, file: File, automatic: Boolean) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setRequireUserAction(if (automatic) PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                else PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val callback = PendingIntent.getBroadcast(
                    context, id, Intent(context, InstallReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(callback.intentSender)
            }
        } catch (failure: Exception) {
            runCatching { installer.abandonSession(id) }
            throw failure
        }
    }

    fun stopAutomatic() {
        val pending = state.value as? State.NeedPermission ?: return
        if (pending.automatic) state.value = State.Available(pending.release)
    }

    fun markFailed() { state.value = State.Failed }

    // ---- 자동 업데이트 ----

    fun schedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork("update")
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork("update", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** 확인 창이 필요한데 화면이 없을 때 알림으로 띄운다. */
    fun notifyConfirm(context: Context, confirm: Intent, version: String?) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_update), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val pending = PendingIntent.getActivity(context, 3, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = if (version != null) context.getString(R.string.update_notif_title, version)
        else context.getString(R.string.update_button)
        if (!nm.areNotificationsEnabled()) { markFailed(); return }
        nm.notify(NOTIFY_ID, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.update_notif_body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build())
    }
}

/** 설치 세션 결과. 확인이 필요하면 확인 창을 띄운다. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val version: String? = null
                if (Updater.foreground) {
                    runCatching { context.startActivity(confirm) }
                        .onFailure { Updater.notifyConfirm(context, confirm, version) }
                } else {
                    Updater.notifyConfirm(context, confirm, version)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                Updater.markFailed()
            }
        }
    }
}

/** 하루에 한 번 새 버전을 확인하고, 있으면 받아서 설치한다. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!Store(applicationContext).autoUpdate) return Result.success()
        Updater.check(applicationContext, automatic = true)
        return if (Updater.flow.value == Updater.State.Failed && runAttemptCount < 2) Result.retry()
            else Result.success()
    }
}
