package app.tetherfree

import org.junit.Assert.*
import org.junit.Test
import java.net.URI

class ReleasePolicyTest {
    @Test fun compareNumericVersionsAndGraduateCandidates() {
        for (installed in listOf("1.5.2", "1.6.0-rc3", "1.6.0-rc4")) {
            assertTrue(ReleasePolicy.newer("1.6.0", installed))
        }
        assertTrue(ReleasePolicy.newer("1.10.0", "1.9.9"))
        assertFalse(ReleasePolicy.newer("1.5.2", "1.6.0-rc3"))
        assertFalse(ReleasePolicy.newer("1.6.0", "1.6.0"))
        for (version in listOf("1.6.1-beta", "1", "1.7", "1.6.0.1", "v2.1.0", "3.0.1/")) {
            assertThrows(IllegalArgumentException::class.java) { ReleasePolicy.newer(version, "1.5.2") }
        }
    }

    @Test fun strictAssetNameSizeAndDigest() {
        val file = "https://github.com/ohseyong/dundun/releases/download/v1.5.2/dundun-1.5.2.apk"
        val hash = "sha256:" + "1".repeat(64)
        ReleasePolicy.asset("1.5.2", 5901152, hash, file)
        for (size in listOf(-1L, 0, ReleasePolicy.maxBytes + 1))
            assertThrows(IllegalArgumentException::class.java) { ReleasePolicy.asset("1.5.2", size, hash, file) }
        assertThrows(IllegalArgumentException::class.java) { ReleasePolicy.asset("1.5.2", 1, "abc", file) }
        assertThrows(IllegalArgumentException::class.java) { ReleasePolicy.asset("1.5.3", 1, hash, file) }
        assertThrows(IllegalArgumentException::class.java) { ReleasePolicy.asset("1.5.2", 1, hash, file.replace("ohseyong", "other")) }
    }

    @Test fun httpsGitHubAssetRedirectsOnly() {
        assertTrue(ReleasePolicy.trusted(URI("https://release-assets.githubusercontent.com/assets/abc")))
        for (url in listOf("http://github.com/", "https://github.com.example.com/", "https://a@github.com/",
            "https://github.com:8443/", "https://example.com/"))
            assertFalse(ReleasePolicy.trusted(URI(url)))
    }
}
