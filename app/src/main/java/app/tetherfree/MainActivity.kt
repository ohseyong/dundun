package app.tetherfree

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val requests = ViewModelProvider(this)[SetupRequests::class.java]
        setContent { AppTheme { Home(resumeTick.intValue, requests) } }
    }

    override fun onResume() {
        super.onResume()
        Updater.foreground = true
        resumeTick.intValue++
    }

    override fun onPause() {
        Updater.foreground = false
        super.onPause()
    }
}

// Survive folding and rotation, but never replay a request after process death.
internal class SetupRequests : ViewModel() {
    data class Pending(val action: String, val sub: Int, val deadline: Long, val previous: Work)
    var debug: Pending? = null
    var pairing: String? = null
}

private enum class Screen(val title: Int) {
    Home(R.string.app_name), Settings(R.string.app_settings)
}

@Composable
private fun Home(tick: Int, requests: SetupRequests) {
    val context = LocalContext.current
    val store = remember { Store(context) }
    val work by WorkState.flow.collectAsState()
    val updates by Updater.flow.collectAsState()
    val installing = updates == Updater.State.Installing
    val busy = work is Work.Busy || work is Work.WaitingCode || work == Work.WaitingDebug
    val notify = context.getSystemService(android.app.NotificationManager::class.java)
    val canNotify = notify.areNotificationsEnabled() &&
        notify.getNotificationChannel("setup")?.importance != android.app.NotificationManager.IMPORTANCE_NONE
    val paired = store.paired
    val dev = Sys.devOptionsOn(context)
    val wifi = Sys.wifiConnected(context)
    val wireless = Sys.wirelessDebuggingOn(context)
    val current = work as? Work.Inspected
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var history by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Int?>(null) }
    var confirm by remember(work) { mutableStateOf<SimPreview?>(null) }
    var restore by remember(work) { mutableStateOf(false) }
    var forget by remember { mutableStateOf(false) }
    val showBack = screen != Screen.Home || current != null || work is Work.Failed
    fun back() {
        if (screen != Screen.Home) screen = Screen.Home else WorkState.set(Work.Idle)
    }
    BackHandler(showBack, ::back)

    fun dispatch(action: String, sub: Int) {
        if (busy || installing) return
        screen = Screen.Home
        notice = null
        AdbService.start(context, action, sub)
    }

    LaunchedEffect(tick) {
        val pending = requests.debug ?: return@LaunchedEffect
        requests.debug = null
        if (paired && wireless == true && !busy && !installing && work === pending.previous &&
            SystemClock.elapsedRealtime() <= pending.deadline) dispatch(pending.action, pending.sub)
        else notice = R.string.resume_stopped
    }

    fun request(action: String, sub: Int = -1) {
        notice = null
        if (action == AdbService.ACTION_AUTO && wireless == false && canNotify) {
            if (Sys.openWirelessDebugging(context)) dispatch(AdbService.ACTION_WAIT_DEBUG, sub)
            else notice = R.string.notice_turn_on_debugging
        } else if (wireless == false) {
            requests.debug = SetupRequests.Pending(action, sub, SystemClock.elapsedRealtime() + 120_000, work)
            if (!Sys.openWirelessDebugging(context)) {
                requests.debug = null
                notice = R.string.notice_turn_on_debugging
            }
        } else dispatch(action, sub)
    }

    fun launchPairing(action: String) {
        AdbService.start(context, action)
        Sys.openWirelessDebugging(context)
    }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = requests.pairing
        requests.pairing = null
        if (granted && action != null && !busy && !installing) launchPairing(action)
        else if (!granted) notice = R.string.notice_notifications
    }
    fun pair(auto: Boolean) {
        notice = null
        val action = if (auto) AdbService.ACTION_PAIR_AUTO else AdbService.ACTION_PAIR
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            if (canNotify) launchPairing(action) else notice = R.string.notice_notifications
        }
        else {
            requests.pairing = action
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    UpdateEffects(store, tick, busy)
    val scroll = key(screen) { rememberScrollState() }
    LaunchedEffect(work, screen) {
        if (screen == Screen.Home) scroll.scrollTo(0)
        if (busy) history = false
    }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        val wide = screen == Screen.Home && maxWidth >= 700.dp && LocalDensity.current.fontScale <= 1.35f
        Column(Modifier.widthIn(max = if (wide) 960.dp else 540.dp).fillMaxSize()
            .padding(horizontal = if (wide) 24.dp else 16.dp)) {
            TopBar(stringResource(screen.title),
                onBack = if (showBack) ::back else null,
                onSettings = if (screen == Screen.Home) ({ screen = Screen.Settings }) else null)
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (screen) {
                    Screen.Settings -> {
                        UpdateSection(store, busy)
                        if (paired) Panel {
                            Heading(stringResource(R.string.pair_manage))
                            Hint(stringResource(R.string.forget_tip))
                            if (!busy && !installing) Secondary(stringResource(R.string.forget_action)) { forget = true }
                        }
                        AboutSection()
                        RelatedLink()
                    }
                    Screen.Home -> {
                        val actions: @Composable () -> Unit = {
                            when {
                                installing -> Panel { Status(stringResource(R.string.update_installing), true) }
                                Build.VERSION.SDK_INT < 34 -> Panel { ErrorText(stringResource(R.string.no_shell)) }
                                work is Work.Busy -> Panel {
                                    Status(stringResource((work as Work.Busy).text), true)
                                    Hint(stringResource(R.string.wait_here))
                                }
                                work == Work.WaitingDebug -> Panel {
                                    Status(stringResource(R.string.wait_debug), true)
                                    Hint(stringResource(R.string.wait_debug_detail))
                                    Primary(stringResource(R.string.step2_button)) { Sys.openWirelessDebugging(context) }
                                    Secondary(stringResource(R.string.cancel_wait)) { AdbService.start(context, AdbService.ACTION_CANCEL) }
                                }
                                work is Work.WaitingCode -> PairingWait(work as Work.WaitingCode)
                                !paired || (current == null && work !is Work.Failed && (!dev || !wifi)) -> {
                                    if (work is Work.Failed) ErrorText((work as Work.Failed).message)
                                    SetupGuide(dev, wifi, wireless, ::pair)
                                }
                                work is Work.Failed -> Panel {
                                    val failure = work as Work.Failed
                                    Heading(stringResource(failure.title))
                                    Text(failure.message)
                                    if (failure.openSims) {
                                        Primary(stringResource(R.string.sim_settings)) { Sys.openSims(context) }
                                        Secondary(stringResource(R.string.retry_check)) { request(AdbService.ACTION_INSPECT) }
                                    } else {
                                        if (wireless == false) Hint(stringResource(R.string.debug_return))
                                        Primary(stringResource(R.string.inspect_button)) { request(AdbService.ACTION_INSPECT) }
                                    }
                                }
                                current != null -> {
                                    PreviewCard(current, store.result, store.legacyResult.isEmpty() && !store.managed,
                                        select = { confirm = it },
                                        retry = { request(AdbService.ACTION_AUTO) },
                                        inspect = { request(AdbService.ACTION_INSPECT) })
                                }
                                else -> Panel {
                                    if (work is Work.Done) Status(stringResource(if ((work as Work.Done).restored)
                                        R.string.notif_restored_text else R.string.applied_notice), false)
                                    else Status(stringResource(R.string.result_paired), false)
                                    Heading(stringResource(R.string.setup_heading))
                                    Hint(stringResource(R.string.scope_notice))
                                    if (wireless == false) Text(stringResource(if (canNotify) R.string.debug_auto else R.string.debug_return))
                                    else Hint(stringResource(R.string.debug_ready))
                                    Primary(stringResource(R.string.auto_button)) { request(AdbService.ACTION_AUTO) }
                                    Secondary(stringResource(R.string.inspect_button)) { request(AdbService.ACTION_INSPECT) }
                                }
                            }
                            notice?.let { ErrorText(stringResource(it)) }
                            if (notice == R.string.notice_notifications)
                                Secondary(stringResource(R.string.open_notification_settings)) { Sys.openNotificationSettings(context) }
                            if (wireless != false && (work is Work.Done || work is Work.Failed || current != null)) {
                                ErrorText(stringResource(R.string.debug_shutdown_check))
                                Secondary(stringResource(R.string.step2_button)) { Sys.openWirelessDebugging(context) }
                            }
                        }
                        val links: @Composable () -> Unit = {
                            if (!busy && !installing) {
                                if (updates is Updater.State.Available || updates is Updater.State.NeedPermission ||
                                    updates is Updater.State.Downloading) {
                                    Card { MenuItem(updateText(updates), Icons.Rounded.Refresh) { screen = Screen.Settings } }
                                }
                                if (paired || store.canRestore || store.simResults.isNotEmpty()) {
                                    Section(stringResource(R.string.shortcuts))
                                    Card {
                                        if (current == null || current.problem != null || !current.hotspotStatus().openHotspot) {
                                            MenuItem(stringResource(R.string.done_hotspot)) { Sys.openHotspot(context) }
                                            Divider()
                                        }
                                        MenuItem(stringResource(R.string.apn_settings), Icons.Rounded.Settings) { Sys.openApns(context) }
                                        if (paired && store.canRestore) {
                                            Divider()
                                            MenuItem(stringResource(R.string.restore_button), Icons.Rounded.Refresh) { restore = true }
                                        }
                                        if (store.simResults.isNotEmpty()) {
                                            Divider()
                                            MenuItem(stringResource(if (history) R.string.history_close else R.string.history_open),
                                                Icons.AutoMirrored.Rounded.List, expanded = history) { history = !history }
                                        }
                                    }
                                    if (history && store.simResults.isNotEmpty()) {
                                        if (store.legacyResult.isNotEmpty() && !store.managed) Hint(stringResource(R.string.broker_restore_legacy_first))
                                        ApnResultCard(store.simResults, store.appliedAt)
                                    }
                                } else if (!dev || !wifi || wide) Panel {
                                    Heading(stringResource(R.string.how_title))
                                    if (!dev || !wifi) Hint(stringResource(R.string.scope_notice))
                                    Hint(stringResource(R.string.how_note))
                                }
                                Hint(stringResource(R.string.disclaimer))
                            }
                        }
                        if (wide && !busy && !installing) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { actions() }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { links() }
                            }
                        } else {
                            actions()
                            links()
                        }
                    }
                }
            }
        }
    }

    if (restore || confirm != null || forget) {
        val target = confirm
        val title = stringResource(when {
            forget -> R.string.dialog_forget
            restore -> R.string.dialog_restore
            else -> R.string.dialog_apply
        })
        fun dismiss() { restore = false; confirm = null; forget = false }
        AlertDialog(onDismissRequest = { dismiss() }, title = { Text(title) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when {
                    forget -> stringResource(R.string.forget_tip)
                    target == null -> stringResource(R.string.restore_scope)
                    else -> stringResource(R.string.confirm_sim, target.slot, target.apn?.details?.get("apn").orEmpty(), target.apn?.row?.type.orEmpty())
                })
                if (!forget && wireless == false) Hint(stringResource(R.string.debug_return))
            } },
            confirmButton = { TextButton(enabled = !busy && !installing, onClick = {
                screen = Screen.Home
                when {
                    forget -> {
                        AdbManager.forget(context)
                        store.paired = false
                        WorkState.set(Work.Cancelled)
                        Sys.openWirelessDebugging(context)
                    }
                    target == null -> request(AdbService.ACTION_RESTORE)
                    else -> request(AdbService.ACTION_APPLY, target.sub)
                }
                dismiss()
            }) { Text(stringResource(when {
                forget -> R.string.forget_confirm
                restore -> R.string.restore_confirm
                else -> R.string.step4_button
            })) } },
            dismissButton = { TextButton(onClick = { dismiss() }) { Text(stringResource(R.string.notif_cancel)) } })
    }
}

@Composable
private fun SetupGuide(dev: Boolean, wifi: Boolean, wireless: Boolean?, pair: (Boolean) -> Unit) {
    val context = LocalContext.current
    when {
        !dev -> Guide(1, stringResource(R.string.step1_title)) {
            Instruction(1, stringResource(R.string.build_info))
            Instruction(2, stringResource(R.string.build_taps))
            Instruction(3, stringResource(R.string.return_app))
            Primary(stringResource(R.string.step1_button)) { Sys.openSoftwareInfo(context) }
        }
        !wifi -> Guide(2, stringResource(R.string.wifi_title)) {
            Hint(stringResource(R.string.step2_body_wifi))
            Primary(stringResource(R.string.step2_button_wifi)) { Sys.openWifi(context) }
        }
        else -> Guide(3, stringResource(R.string.pair_title)) {
            Instruction(1, stringResource(if (wireless == true) R.string.wireless_open else R.string.wireless_enable))
            Instruction(2, stringResource(R.string.pair_dialog))
            Instruction(3, stringResource(R.string.pair_notification))
            Hint(stringResource(R.string.scope_notice))
            Primary(stringResource(R.string.pair_auto)) { pair(true) }
            Secondary(stringResource(R.string.pair_inspect)) { pair(false) }
        }
    }
}

@Composable
private fun PairingWait(work: Work.WaitingCode) {
    val context = LocalContext.current
    Panel {
        Status(stringResource(if (work.ready) R.string.step3_waiting_ready else R.string.step3_waiting_dialog), true)
        Hint(stringResource(R.string.pair_notification))
        work.error?.let { ErrorText(stringResource(it)) }
        Primary(stringResource(R.string.step3_reopen)) { Sys.openWirelessDebugging(context) }
        Secondary(stringResource(R.string.cancel_wait)) { AdbService.start(context, AdbService.ACTION_CANCEL) }
    }
}
