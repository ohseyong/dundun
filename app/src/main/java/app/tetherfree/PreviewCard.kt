package app.tetherfree

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

@Composable
private fun SimPreview.label() = if (carrier.isBlank()) stringResource(R.string.sim_fallback, slot)
    else stringResource(R.string.sim_current, carrier, slot)

private fun routeText(route: Route?) = when (route) {
    Route.SAME -> R.string.route_same
    Route.DIFFERENT -> R.string.route_other
    Route.WIFI -> R.string.route_wifi
    Route.INACTIVE -> R.string.route_off
    else -> R.string.route_unknown
}

@Composable
internal fun PreviewCard(
    check: Work.Inspected, saved: Map<String, String>, allow: Boolean,
    select: (SimPreview) -> Unit, retry: () -> Unit, inspect: () -> Unit,
) {
    val context = LocalContext.current
    val active = check.sims.singleOrNull { it.data }
    val issue = check.problem
    val simIssue = issue in setOf(R.string.separate_owner, R.string.owner_switched,
        R.string.owner_missing, R.string.owner_shared, R.string.shared_block, R.string.broker_other_sim_unreadable)
    var details by rememberSaveable(check.time) { mutableStateOf(false) }

    Panel {
        active?.let {
            val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(check.time))
            Hint(stringResource(R.string.status_checked, it.label(), time))
        }
        when {
            issue != null -> {
                if (issue == R.string.owner_record || issue == R.string.source_unavailable) {
                    Heading(stringResource(R.string.sim_unchanged))
                    Text(stringResource(issue))
                    Primary(stringResource(R.string.retry_auto), retry)
                } else if (simIssue) {
                    Heading(stringResource(R.string.sim_unchanged))
                    Text(stringResource(issue))
                    Primary(stringResource(R.string.sim_settings)) { Sys.openSims(context) }
                    Secondary(stringResource(R.string.retry_auto), retry)
                } else {
                    Heading(stringResource(R.string.result_failed))
                    Text(stringResource(issue))
                    Primary(stringResource(R.string.retry_check), inspect)
                }
            }
            active == null -> {
                Heading(stringResource(R.string.check_failed))
                ErrorText(stringResource(R.string.inspect_no_data_sim))
                Primary(stringResource(R.string.sim_settings)) { Sys.openSims(context) }
            }
            else -> {
                val status = check.hotspotStatus()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (status.configured) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                        contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                    Heading(stringResource(status.title))
                }
                Text(stringResource(status.body))
                if (status.configured) Hint(stringResource(R.string.usage_check))
                when {
                    status.openHotspot -> {
                        Primary(stringResource(R.string.done_hotspot)) { Sys.openHotspot(context) }
                        Secondary(stringResource(R.string.check_bypass_again), inspect)
                    }
                    status == HotspotStatus.OFF && !active.blocked && !active.shared -> {
                        Primary(stringResource(R.string.auto_button), retry)
                        Secondary(stringResource(R.string.check_bypass_again), inspect)
                    }
                    else -> Primary(stringResource(R.string.check_bypass_again), inspect)
                }
            }
        }
    }
    Card {
        MenuItem(stringResource(if (details) R.string.hide_details else R.string.show_details),
            Icons.Rounded.Info, expanded = details) { details = !details }
        if (details) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Hint(stringResource(R.string.inspect_title) + " · " + DateFormat.getTimeInstance().format(Date(check.time)))
                if (check.sims.size > 1) Hint(stringResource(R.string.sim_details_hint))
                // The data SIM is always first. Other SIMs are records, not a data-SIM selector.
                check.sims.sortedByDescending { it.data }.forEachIndexed { index, sim ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Status(if (sim.data) stringResource(R.string.active_sim, sim.label()) else sim.label(), false)
                    SimDetails(sim, check, saved, allow, select)
                }
            }
        }
    }
}

@Composable
private fun SimDetails(sim: SimPreview, check: Work.Inspected, saved: Map<String, String>, allow: Boolean,
                       select: (SimPreview) -> Unit) {
    val apn = sim.apn
    if (apn == null) {
        val reason = if (sim.unreadable) R.string.broker_read_failed else R.string.broker_no_internet_apn
        if (check.problem != reason) ErrorText(stringResource(reason))
        return
    }
    val type = apn.row.type
    val address = apn.details["apn"].orEmpty()
    Text(address, fontWeight = FontWeight.SemiBold)
    Text(stringResource(R.string.db_type, type?.ifEmpty { "*" } ?: "*"))
    Text(stringResource(if (apn.preferred) R.string.detail_preferred_yes else R.string.detail_preferred_no))
    if (sim.data) {
        Text(stringResource(when (check.network?.profile) {
            Profile.PRESENT -> R.string.profile_yes
            Profile.ABSENT -> R.string.profile_no
            else -> R.string.profile_unknown
        }))
        if (supportsDun(type) && check.network?.profile == Profile.ABSENT) ErrorText(stringResource(R.string.profile_mismatch))
        Text(stringResource(routeText(check.network?.route)))
        check.outcome?.let { Hint(stringResource(it)) }
    }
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
        Secondary(stringResource(R.string.review_change, sim.label())) { select(sim) }
}
