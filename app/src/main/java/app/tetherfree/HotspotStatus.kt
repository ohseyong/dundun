package app.tetherfree

import androidx.annotation.StringRes

/** One snapshot for both the screen and notification. Carrier accounting is not observable. */
internal enum class HotspotStatus(@StringRes val title: Int, @StringRes val body: Int) {
    CONNECTED(R.string.bypass_connected, R.string.bypass_connected_body),
    READY(R.string.bypass_ready, R.string.bypass_ready_body),
    ROUTE_UNKNOWN(R.string.bypass_ready, R.string.bypass_route_unknown),
    OTHER(R.string.bypass_other, R.string.bypass_other_body),
    WIFI(R.string.bypass_wifi, R.string.bypass_wifi_body),
    NOT_APPLIED(R.string.bypass_pending, R.string.bypass_pending_body),
    SAVED(R.string.bypass_saved, R.string.bypass_saved_body),
    OFF(R.string.bypass_off, R.string.bypass_off_body),
    UNKNOWN(R.string.bypass_unknown, R.string.bypass_unknown_body);

    val openHotspot get() = configured || this == OTHER || this == WIFI
    val configured get() = this == CONNECTED || this == READY || this == ROUTE_UNKNOWN

    companion object {
        fun from(network: NetworkEvidence?, saved: Boolean?): HotspotStatus = when {
            network?.route == Route.WIFI -> WIFI
            network?.route == Route.DIFFERENT -> OTHER
            network?.profile == Profile.PRESENT -> when (network.route) {
                Route.SAME -> CONNECTED
                Route.INACTIVE -> READY
                else -> ROUTE_UNKNOWN
            }
            network?.profile == Profile.ABSENT -> if (saved == true) NOT_APPLIED else OFF
            saved == true -> SAVED
            else -> UNKNOWN
        }
    }
}

internal fun Work.Inspected.hotspotStatus(): HotspotStatus {
    val apn = sims.singleOrNull { it.data }?.apn
    // Match the explicit type only. A blank or wildcard APN is not evidence of a saved change.
    val saved = apn?.let { types(it.row.type).any { type -> type.equals("dun", true) } }
    return HotspotStatus.from(network, saved)
}
