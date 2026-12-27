package app.tetherfree

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

@Composable
internal fun PreviewCard(check: Work.Inspected, saved: Map<String, String>, allow: Boolean, select: (SimPreview) -> Unit) {
    var selected by remember(check) { mutableStateOf(check.sims.singleOrNull { it.data } ?: check.sims.firstOrNull()) }
    Panel {
        if (check.problem != null) {
            Heading(stringResource(R.string.result_failed))
            ErrorText(stringResource(check.problem))
        } else Heading(stringResource(check.outcome ?: R.string.inspect_title))
        if (check.sims.none { it.data }) ErrorText(stringResource(R.string.inspect_no_data_sim))
        for (sim in check.sims) {
            val label = stringResource(R.string.detail_sim_slot, sim.slot) + " " + sim.carrier +
                if (sim.data) " · " + stringResource(R.string.data_sim) else ""
            if (check.sims.size == 1) Status(label, false)
            else OutlinedButton(onClick = { selected = sim }, modifier = Modifier.fillMaxWidth()) {
                RadioButton(selected == sim, onClick = null)
                Spacer(Modifier.width(8.dp))
                Text(label)
            }
        }
        selected?.let { sim ->
            val apn = sim.apn
            if (apn == null) {
                val reason = if (sim.unreadable) R.string.broker_read_failed else R.string.broker_no_internet_apn
                if (check.problem != reason) ErrorText(stringResource(reason))
                return@let
            }
            val type = apn.row.type
            val address = apn.details["apn"].orEmpty()
            Text(address, fontWeight = FontWeight.SemiBold)
            if (sim.data) {
                Text(stringResource(when (check.network?.profile) {
                    Profile.PRESENT -> R.string.profile_yes
                    Profile.ABSENT -> R.string.profile_no
                    else -> R.string.profile_unknown
                }))
                if (supportsDun(type) && check.network?.profile == Profile.ABSENT) {
                    ErrorText(stringResource(R.string.profile_mismatch))
                }
                Text(stringResource(when (check.network?.route) {
                    Route.SAME -> R.string.route_same
                    Route.DIFFERENT -> R.string.route_other
                    Route.WIFI -> R.string.route_wifi
                    Route.INACTIVE -> R.string.route_off
                    else -> R.string.route_unknown
                }))
                if (check.problem == null) Hint(stringResource(R.string.next_hotspot))
            }
            var expanded by remember(sim, check) { mutableStateOf(check.outcome == null) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (expanded) R.string.hide_details else R.string.show_details))
            }
            if (expanded) {
                Hint(stringResource(R.string.inspect_title) + " · " + DateFormat.getTimeInstance().format(Date(check.time)))
                Text(stringResource(R.string.db_type, type?.ifEmpty { "*" } ?: "*"))
                Text(stringResource(if (apn.preferred) R.string.detail_preferred_yes else R.string.detail_preferred_no))
                if (sim.separate) Hint(stringResource(R.string.separate_hint))
                val key = sim.sub.toString()
                if (saved["$key.status"] == "ok") {
                    Hint(stringResource(if (saved["$key.apn"] == address && saved["$key.type"] == type.orEmpty())
                        R.string.inspect_same else R.string.inspect_changed))
                }
                val reason = when {
                    sim.shared -> R.string.shared_block
                    sim.blocked -> R.string.broker_other_sim_unreadable
                    !wellFormed(type) -> R.string.broker_conflict
                    else -> null
                }
                if (reason != null && reason != check.problem) ErrorText(stringResource(reason))
                if (allow && sim.canWrite && check.problem == null)
                    Primary(stringResource(R.string.review_change)) { select(sim) }
            }
        }
    }
}
