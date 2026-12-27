package app.tetherfree

import java.net.URI

internal object ReleasePolicy {
    const val repo = "ohseyong/dundun"
    const val maxBytes = 64L * 1024 * 1024
    private val stable = Regex("""(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})""")

    fun newer(version: String, installed: String): Boolean {
        require(stable.matches(version))
        val local = installed.substringBefore('-')
        require(stable.matches(local))
        val next = version.split('.').map(String::toInt)
        val previous = local.split('.').map(String::toInt)
        for (i in next.indices) if (next[i] != previous[i]) return next[i] > previous[i]
        return '-' in installed
    }

    fun asset(version: String, size: Long, digest: String, url: String) {
        require(stable.matches(version) && size in 1..maxBytes)
        require(Regex("sha256:[a-f0-9]{64}").matches(digest))
        require(url == "https://github.com/$repo/releases/download/v$version/dundun-$version.apk")
    }

    fun trusted(url: URI): Boolean = url.scheme == "https" && url.userInfo == null &&
        url.port in setOf(-1, 443) && url.host in setOf("github.com", "release-assets.githubusercontent.com",
            "objects.githubusercontent.com", "github-releases.githubusercontent.com")
}
