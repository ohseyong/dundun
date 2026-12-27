package app.tetherfree

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

@Composable
internal fun PreviewCard(check: Work.Inspected, saved: Map<String, String>, allow: Boolean, select: (SimPreview) -> Unit) {
    var selected by remember(check) { mutableStateOf(check.sims.singleOrNull { it.data }) }
    Spacer(Modifier.height(12.dp))
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            check.outcome?.let { Text(stringResource(it), fontWeight = FontWeight.Bold) }
            Text(stringResource(R.string.inspect_title) + " · " + DateFormat.getTimeInstance().format(Date(check.time)),
                fontWeight = FontWeight.Bold)
            if (check.sims.none { it.data }) ErrorText(stringResource(R.string.inspect_no_data_sim))
            for (sim in check.sims) {
                val label = stringResource(R.string.detail_sim_slot, sim.slot) + " " + sim.carrier +
                    if (sim.data) " · " + stringResource(R.string.data_sim) else ""
                OutlinedButton(onClick = { selected = sim }) {
                    RadioButton(selected == sim, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Text(label)
                }
            }
            selected?.let { sim ->
                val apn = sim.apn
                if (apn == null) {
                    ErrorText(stringResource(if (sim.unreadable) R.string.broker_read_failed else R.string.broker_no_internet_apn))
                    return@let
                }
                val type = apn.row.type
                val address = apn.details["apn"].orEmpty()
                Text(address, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.db_type, type?.ifEmpty { "*" } ?: "*"))
                Text(stringResource(if (apn.preferred) R.string.detail_preferred_yes else R.string.detail_preferred_no))
                if (sim.separate) Text(stringResource(R.string.separate_hint))
                val key = sim.sub.toString()
                if (saved["$key.status"] == "ok") {
                    Text(stringResource(if (saved["$key.apn"] == address && saved["$key.type"] == type.orEmpty())
                        R.string.inspect_same else R.string.inspect_changed))
                }
                if (sim.data) {
                    HorizontalDivider()
                    Text(stringResource(when (check.network?.profile) {
                        Profile.PRESENT -> R.string.profile_yes
                        Profile.ABSENT -> R.string.profile_no
                        else -> R.string.profile_unknown
                    }), fontWeight = FontWeight.Medium)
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
                }
                Text(stringResource(R.string.usage_unknown), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when {
                    sim.shared -> ErrorText(stringResource(R.string.shared_block))
                    sim.blocked -> ErrorText(stringResource(R.string.broker_other_sim_unreadable))
                    !wellFormed(type) -> ErrorText(stringResource(R.string.broker_conflict))
                    supportsDun(type) -> Text(stringResource(R.string.no_change))
                    allow && sim.canWrite -> Primary(stringResource(R.string.review_change)) { select(sim) }
                }
            }
        }
    }
}
