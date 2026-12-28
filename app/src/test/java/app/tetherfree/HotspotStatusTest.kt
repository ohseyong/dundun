package app.tetherfree

import org.junit.Assert.assertEquals
import org.junit.Test

class HotspotStatusTest {
    @Test fun onlyConfirmedProfileAndMatchingLiveRouteShowConnected() {
        for (profile in Profile.entries) for (route in Route.entries) {
            val status = HotspotStatus.from(NetworkEvidence(profile, route), saved = true)
            assertEquals(profile == Profile.PRESENT && route == Route.SAME, status == HotspotStatus.CONNECTED)
            assertEquals(profile == Profile.PRESENT && route !in setOf(Route.WIFI, Route.DIFFERENT), status.configured)
        }
    }

    @Test fun aSavedSettingDoesNotProveActivation() {
        assertEquals(HotspotStatus.SAVED, HotspotStatus.from(null, true))
        assertEquals(HotspotStatus.UNKNOWN, HotspotStatus.from(null, null))
        val absent = NetworkEvidence(Profile.ABSENT, Route.INACTIVE)
        assertEquals(HotspotStatus.NOT_APPLIED, HotspotStatus.from(absent, true))
        assertEquals(HotspotStatus.OFF, HotspotStatus.from(absent, false))
    }

    @Test fun appliedProfileHasDistinctNextSteps() {
        fun status(route: Route) = HotspotStatus.from(NetworkEvidence(Profile.PRESENT, route), true)
        assertEquals(HotspotStatus.READY, status(Route.INACTIVE))
        assertEquals(HotspotStatus.ROUTE_UNKNOWN, status(Route.UNKNOWN))
        assertEquals(HotspotStatus.OTHER, status(Route.DIFFERENT))
        assertEquals(HotspotStatus.WIFI, status(Route.WIFI))
    }
}
