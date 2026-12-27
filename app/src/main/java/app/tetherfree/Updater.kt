package app.tetherfree

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object Updater {
    const val RELEASES = "https://github.com/ohseyong/dundun/releases/latest"

    fun currentVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

    // Only read release metadata. Installation is initiated and confirmed outside the app.
    suspend fun latest(): String? = withContext(Dispatchers.IO) {
        try {
            val conn = URL("https://api.github.com/repos/ohseyong/dundun/releases/latest")
                .openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", "DunDun")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body).getString("tag_name").removePrefix("v")
                    .takeIf { it.matches(Regex("[0-9]+([.][0-9]+){2}")) }
            } finally {
                conn.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
