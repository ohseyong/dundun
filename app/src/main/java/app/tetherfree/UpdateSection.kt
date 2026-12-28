package app.tetherfree

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun UpdateEffects(store: Store, tick: Int, busy: Boolean) {
    val context = LocalContext.current
    var checked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tick, busy) {
        if (busy) return@LaunchedEffect
        val state = Updater.flow.value
        if (state is Updater.State.NeedPermission && context.packageManager.canRequestPackageInstalls()) {
            Updater.installRelease(context, state.release, state.automatic)
        } else if (!checked && (store.autoUpdate || store.checkUpdates) && state == Updater.State.Idle) {
            Updater.check(context, store.autoUpdate)
            checked = true
        }
    }
}

@Composable
internal fun updateText(state: Updater.State): String = when (state) {
    Updater.State.Idle -> stringResource(R.string.update_source)
    Updater.State.Checking -> stringResource(R.string.update_checking)
    Updater.State.Latest -> stringResource(R.string.update_current)
    is Updater.State.Available -> stringResource(R.string.update_available, state.release.version)
    is Updater.State.Downloading -> stringResource(R.string.update_downloading, "${state.percent}%")
    is Updater.State.NeedPermission -> stringResource(R.string.update_allow_source)
    Updater.State.Installing -> stringResource(R.string.update_installing)
    Updater.State.Failed -> stringResource(R.string.update_failed)
}

@Composable
internal fun UpdateSection(store: Store, busy: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by Updater.flow.collectAsState()
    var automatic by remember { mutableStateOf(store.autoUpdate) }
    var checkOnly by remember { mutableStateOf(store.checkUpdates) }
    var settingsError by remember { mutableStateOf(false) }
    val canAct = !busy && state != Updater.State.Installing && state != Updater.State.Checking &&
        state !is Updater.State.Downloading
    Panel {
        Heading(stringResource(R.string.update_version, Updater.currentVersion(context)))
        if (state == Updater.State.Failed) ErrorText(updateText(state))
        else Hint(updateText(state))
        if (!canAct && !busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (canAct) when (val s = state) {
            is Updater.State.Available -> Primary(stringResource(R.string.update_button)) {
                scope.launch { Updater.installRelease(context, s.release) }
            }
            is Updater.State.NeedPermission -> Primary(stringResource(R.string.update_allow_button)) {
                settingsError = runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                }.isFailure
            }
            else -> Secondary(stringResource(R.string.check_now)) {
                scope.launch { Updater.check(context, automatic) }
            }
        }
        if (settingsError) ErrorText(stringResource(R.string.update_allow_source))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.update_auto), Modifier.weight(1f))
            Switch(checked = automatic, enabled = canAct, onCheckedChange = {
                automatic = it
                store.autoUpdate = it
                Updater.schedule(context, it)
                if (it) scope.launch { Updater.check(context, true) }
                else Updater.stopAutomatic()
            })
        }
        Hint(stringResource(R.string.update_auto_info))
        if (!automatic) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.check_launch), Modifier.weight(1f))
            Switch(checked = checkOnly, onCheckedChange = { checkOnly = it; store.checkUpdates = it })
        }
    }
}

@Composable
internal fun AboutSection() {
    val context = LocalContext.current
    var notices by remember { mutableStateOf(false) }
    if (notices) {
        val text = remember { context.assets.open("NOTICE.txt").bufferedReader().use { it.readText() }.lines() }
        AlertDialog(onDismissRequest = { notices = false },
            title = { Text(stringResource(R.string.licenses)) },
            text = { androidx.compose.foundation.lazy.LazyColumn {
                items(text.size) { Text(text[it], style = MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = { TextButton(onClick = { notices = false }) { Text(stringResource(android.R.string.ok)) } })
    }
    Card {
        MenuItem(stringResource(R.string.open_releases), Icons.Rounded.Refresh) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.RELEASES))) }
        }
        Divider()
        MenuItem(stringResource(R.string.licenses), Icons.Rounded.Info) { notices = true }
    }
}
