package app.tetherfree

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { Home(resumeTick.intValue) } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }
}

@Composable
private fun Home(tick: Int) {
    val context = LocalContext.current
    val store = remember { Store(context) }
    val work by WorkState.flow.collectAsState()

    // onResume 마다 다시 읽는다.
    @Suppress("UNUSED_EXPRESSION") tick
    val devOn = Sys.devOptionsOn(context)
    val wdOn = Sys.wirelessDebuggingOn(context)
    val wifi = Sys.wifiConnected(context)
    val sims = store.simResults
    val canRestore = store.canRestore
    val legacy = store.legacyResult.isNotEmpty()
    val paired = store.paired
    val busy = work is Work.Busy || work is Work.WaitingCode

    var notice by remember { mutableStateOf<Int?>(null) }
    var pairingAction by remember { mutableStateOf(AdbService.ACTION_PAIR) }
    var autoDeadline by remember { mutableStateOf<Long?>(null) }
    // Consume the request on the first return from Settings. Never persist consent across launches.
    LaunchedEffect(tick) {
        notice = null
        val until = autoDeadline ?: return@LaunchedEffect
        autoDeadline = null
        if (!busy && paired && wdOn == true && android.os.SystemClock.elapsedRealtime() <= until)
            AdbService.start(context, AdbService.ACTION_AUTO)
    }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            AdbService.start(context, pairingAction)
            Sys.openWirelessDebugging(context)
        } else {
            notice = R.string.notice_notifications
        }
    }
    fun startPairing(auto: Boolean) {
        pairingAction = if (auto) AdbService.ACTION_PAIR_AUTO else AdbService.ACTION_PAIR
        notice = null
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            AdbService.start(context, pairingAction)
            Sys.openWirelessDebugging(context)
        } else {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun runWithDebugging(action: String, sub: Int = -1) {
        notice = null
        if (wdOn == false) {
            if (action == AdbService.ACTION_AUTO) {
                autoDeadline = android.os.SystemClock.elapsedRealtime() + 120_000
            } else notice = R.string.notice_turn_on_debugging
            if (!Sys.openWirelessDebugging(context)) {
                autoDeadline = null
                notice = R.string.notice_turn_on_debugging
            }
        } else {
            AdbService.start(context, action, sub)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
        Text(stringResource(R.string.app_name), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.scope_notice), color = MaterialTheme.colorScheme.onBackground,
            fontSize = 14.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(12.dp))
        var confirm by remember(work) { mutableStateOf<SimPreview?>(null) }
        var restore by remember(work) { mutableStateOf(false) }
        val current = work as? Work.Inspected
        if (android.os.Build.VERSION.SDK_INT < 34) {
            ErrorText(stringResource(R.string.no_shell))
        } else if (paired) {
            if (!busy) {
                Primary(stringResource(R.string.auto_button)) { runWithDebugging(AdbService.ACTION_AUTO) }
                Secondary(stringResource(R.string.inspect_button)) { runWithDebugging(AdbService.ACTION_INSPECT) }
            }
            (work as? Work.Busy)?.let { Status(stringResource(it.text), busy = true) }
            if (!busy && canRestore) {
                Spacer(Modifier.height(8.dp))
                Secondary(stringResource(R.string.restore_button)) { restore = true }
            }
            if (current != null) {
                PreviewCard(current, store.result, !legacy && !store.managed) { confirm = it }
            }
            if (confirm != null || restore) {
                val target = confirm
                val title = stringResource(if (restore) R.string.restore_button else R.string.step4_button)
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirm = null; restore = false },
                    title = { Text(title) },
                    text = { Column {
                        if (wdOn == false) Text(stringResource(R.string.notice_turn_on_debugging))
                        Text(if (target == null) stringResource(R.string.restore_scope)
                        else stringResource(R.string.confirm_sim, target.slot, target.apn?.details?.get("apn").orEmpty(),
                            target.apn?.row?.type.orEmpty())) } },
                    confirmButton = {
                        if (wdOn == false) {
                            Primary(stringResource(R.string.step2_button)) { Sys.openWirelessDebugging(context) }
                        } else {
                            Primary(title) {
                                if (target == null) runWithDebugging(AdbService.ACTION_RESTORE)
                                else runWithDebugging(AdbService.ACTION_APPLY, target.sub)
                                confirm = null
                                restore = false
                            }
                        }
                    },
                    dismissButton = { Secondary(stringResource(R.string.notif_cancel)) { confirm = null; restore = false } }
                )
            }
        }
        val failed = work as? Work.Failed
        if (failed != null || notice != null) {
            ErrorText(notice?.let { stringResource(it) } ?: failed!!.message)
        }
        if (!busy) {
            Secondary(stringResource(R.string.apn_settings)) { Sys.openApns(context) }
            if (paired) Secondary(stringResource(R.string.done_hotspot)) { Sys.openHotspot(context) }
            Spacer(Modifier.height(12.dp))
        }
        if (legacy && !store.managed) {
            Text(stringResource(R.string.broker_restore_legacy_first), color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(12.dp))
        }
        if (sims.isNotEmpty()) {
            ApnResultCard(sims, store.appliedAt)
            Spacer(Modifier.height(12.dp))
        }
        if (!paired && android.os.Build.VERSION.SDK_INT >= 34) {
            // 다시 적용할 때도 무선 디버깅은 켜져 있어야 하니, 앞 단계가 끝나야 다음 단계가 열린다.
            val s1 = if (devOn) StepState.Done else StepState.Current
            val s2 = when {
                !devOn -> StepState.Waiting
                wdOn != false -> StepState.Done
                else -> StepState.Current
            }
            val s3 = when {
                paired -> StepState.Done
                s2 == StepState.Done -> StepState.Current
                else -> StepState.Waiting
            }

            Card {
                Step(1, stringResource(R.string.step1_title), stringResource(R.string.step1_body), s1) {
                    Primary(stringResource(R.string.step1_button)) { Sys.openSoftwareInfo(context) }
                }
                Divider()
                Step(2, stringResource(R.string.step2_title),
                    stringResource(if (wifi) R.string.step2_body else R.string.step2_body_wifi),
                    s2) {
                    if (wifi) Primary(stringResource(R.string.step2_button)) { Sys.openWirelessDebugging(context) }
                    else Primary(stringResource(R.string.step2_button_wifi)) { Sys.openWifi(context) }
                }
                Divider()
                Step(3, stringResource(R.string.step3_title), stringResource(R.string.step3_body), s3) {
                    when (val w = work) {
                        is Work.WaitingCode -> {
                            Status(stringResource(if (w.ready) R.string.step3_waiting_ready else R.string.step3_waiting_dialog), busy = true)
                            w.error?.let { ErrorText(stringResource(it)) }
                            Spacer(Modifier.height(10.dp))
                            Secondary(stringResource(R.string.step3_reopen)) { Sys.openWirelessDebugging(context) }
                        }
                        is Work.Busy -> Status(stringResource(w.text), busy = true)
                        else -> {
                            Primary(stringResource(R.string.pair_auto)) { startPairing(true) }
                            Secondary(stringResource(R.string.pair_inspect)) { startPairing(false) }
                        }
                    }
                }
            }
        }

        if (notice == R.string.notice_notifications) {
            Spacer(Modifier.height(10.dp))
            Secondary(stringResource(R.string.open_notification_settings)) { Sys.openNotificationSettings(context) }
        }

        val confirmation = when {
            (work as? Work.Done)?.restored == false -> R.string.applied_notice
            (work as? Work.Done)?.restored == true -> R.string.notif_restored_text
            else -> null
        }
        if (confirmation != null) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(confirmation))
        }
        if (wdOn != false && (work is Work.Done || work is Work.Failed || work == Work.Cancelled ||
            (work is Work.Inspected && !restore && confirm == null))) {
            Spacer(Modifier.height(12.dp))
            ErrorText(stringResource(R.string.debug_shutdown_check))
            Secondary(stringResource(R.string.step2_button)) { Sys.openWirelessDebugging(context) }
        }
        if (paired && !busy) {
            Text(stringResource(R.string.forget_tip), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Secondary(stringResource(R.string.forget_action)) {
                AdbManager.forget(context)
                store.paired = false
                WorkState.set(Work.Cancelled)
                Sys.openWirelessDebugging(context)
            }
        }
        Spacer(Modifier.height(24.dp))
        UpdateSection(store, busy)
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.data_note),
            fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.disclaimer),
            fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
