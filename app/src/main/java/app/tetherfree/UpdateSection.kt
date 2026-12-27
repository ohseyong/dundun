package app.tetherfree

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun UpdateSection(store: Store, busy: Boolean) {
    val context = LocalContext.current
    var auto by remember { mutableStateOf(store.autoUpdate) }
    var checked by remember { mutableStateOf(false) }
    var latest by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(auto, busy) {
        if (auto && !busy && !checked) {
            latest = Updater.latest()
            checked = true
        }
    }
    var notices by remember { mutableStateOf(false) }
    if (notices) {
        val text = remember { context.assets.open("NOTICE.txt").bufferedReader().use { it.readText() } }
        AlertDialog(
            onDismissRequest = { notices = false },
            title = { Text(stringResource(R.string.licenses)) },
            text = { androidx.compose.foundation.lazy.LazyColumn {
                val lines = text.lines()
                items(lines.size) { Text(lines[it], style = MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = { TextButton(onClick = { notices = false }) { Text("OK") } }
        )
    }
    Card {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.update_version, Updater.currentVersion(context)))
            TextButton(onClick = { notices = true }) { Text(stringResource(R.string.licenses)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.check_launch), Modifier.weight(1f))
                Switch(auto, onCheckedChange = { auto = it; store.autoUpdate = it })
            }
            if (auto && checked) Text(latest?.let { stringResource(R.string.release_version, it) }
                ?: stringResource(R.string.update_failed))
            if (!busy) Secondary(stringResource(R.string.open_releases)) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.RELEASES))) }
            }
        }
    }
}
