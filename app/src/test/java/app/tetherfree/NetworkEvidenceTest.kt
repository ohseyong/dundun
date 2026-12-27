package app.tetherfree

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkEvidenceTest {
    private val phone = "Preferred data profile=[DataProfile=[ApnSetting] Operator, 42, 45005, internet.test, , null, , null, null, 0, supl | default | rcs, IPV4V6, IP]"
    private val tether = "Current upstream interface(s): [rmnet0]"
    private val network = "NetworkAgentInfo{ni{MOBILE[LTE] CONNECTED extra: hotspot.test} lp{{InterfaceName: rmnet0 LinkAddresses: []}}}"
    private fun read(p: String = phone, t: String = tether, n: String = network) =
        NetworkEvidence.read("internet.test", 42L, p, t, n)

    @Test fun databaseIsNotRoute() {
        assertEquals(NetworkEvidence(Profile.ABSENT, Route.DIFFERENT), read())
        assertEquals(NetworkEvidence(Profile.PRESENT, Route.SAME),
            read(phone.replace("rcs", "rcs | dun"), n = network.replace("hotspot", "internet")))
    }

    @Test fun mappedProfileFallbackStillRequiresMatchingRowAndAddress() {
        val mapped = phone.replace("profile=", "profile from db=")
        assertEquals(Profile.ABSENT, read(mapped).profile)
        assertEquals(Profile.UNKNOWN, read(mapped.replace("internet.test", "other.test")).profile)
        val preferred = phone.replace("rcs", "rcs | dun")
        assertEquals(Profile.PRESENT, read("$preferred\n$mapped").profile)
    }

    @Test fun unknownWhenHistoryOrAmbiguous() {
        assertEquals(NetworkEvidence(Profile.UNKNOWN, Route.UNKNOWN),
            read("log entry $phone", n = "$network\n$network"))
        assertEquals(Route.UNKNOWN, read(n = network.replace("rmnet0", "rmnet1")).route)
        assertEquals(Route.INACTIVE, read(t = "Current upstream interface(s): null").route)
        assertEquals(Profile.UNKNOWN, read(phone.replace("42", "21")).profile)
    }
}
