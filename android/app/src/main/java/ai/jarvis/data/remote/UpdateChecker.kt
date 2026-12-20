package ai.jarvis.data.remote

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal fun preferredMobileApkAssetName(availableNames: List<String>): String? = when {
    "ORION-AI.apk" in availableNames -> "ORION-AI.apk"
    "JARVIS-mobile.apk" in availableNames -> "JARVIS-mobile.apk"
    else -> null
}

data class UpdateInfo(
    val updateAvailable: Boolean,
    val assetId: Long,
    val versionLabel: String,
    val downloadUrl: String?,
    val message: String
)

/**
 * Checks the rolling "mobile" GitHub Release for a newer APK asset.
 * The first check only records the current asset id (baseline); a later
 * check that finds a different asset id means a new APK was published.
 * Call [check] from Dispatchers.IO; call [markSeen] when the user opens
 * the download link.
 */
class UpdateChecker(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "jarvis_update_state",
        Context.MODE_PRIVATE
    )

    fun check(): UpdateInfo {
        val request = Request.Builder()
            .url("https://api.github.com/repos/zeeburgers00-glitch/JARVIS/releases/tags/mobile")
            .header("User-Agent", "JARVIS-Android")
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("GitHub returned error ${response.code}")
            }
            val release = JSONObject(text)
            val assets = release.getJSONArray("assets")
            val availableNames = (0 until assets.length()).map { index ->
                assets.getJSONObject(index).optString("name")
            }
            val preferredAssetName = preferredMobileApkAssetName(availableNames)
            var assetId = 0L
            var assetName = ""
            var assetUpdatedAt = ""
            var downloadUrl: String? = null
            if (preferredAssetName != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name") == preferredAssetName) {
                        assetId = asset.optLong("id", 0L)
                        assetName = asset.optString("name")
                        assetUpdatedAt = asset.optString("updated_at")
                        downloadUrl = asset.optString("browser_download_url").ifBlank { null }
                        break
                    }
                }
            }
            if (downloadUrl == null) {
                return UpdateInfo(
                    updateAvailable = false,
                    assetId = 0L,
                    versionLabel = "",
                    downloadUrl = null,
                    message = "No ORION AI APK asset was found in the mobile release"
                )
            }
            val publishedAt = release.optString("published_at").take(10)
            val assetDate = assetUpdatedAt.take(10).ifBlank { publishedAt }
            val versionLabel = extractVersion(assetName) ?: "mobile build ($assetDate)"
            val seenId = preferences.getLong(KEY_LAST_ASSET_ID, 0L)
            return when {
                seenId == 0L -> {
                    preferences.edit().putLong(KEY_LAST_ASSET_ID, assetId).apply()
                    UpdateInfo(
                        updateAvailable = false,
                        assetId = assetId,
                        versionLabel = versionLabel,
                        downloadUrl = downloadUrl,
                        message = "ORION AI is up to date ($versionLabel). New APK releases will appear here."
                    )
                }
                seenId == assetId -> UpdateInfo(
                    updateAvailable = false,
                    assetId = assetId,
                    versionLabel = versionLabel,
                    downloadUrl = downloadUrl,
                    message = "ORION AI is up to date ($versionLabel)"
                )
                else -> UpdateInfo(
                    updateAvailable = true,
                    assetId = assetId,
                    versionLabel = versionLabel,
                    downloadUrl = downloadUrl,
                    message = "A new ORION AI APK is ready: $versionLabel. Tap the download button below."
                )
            }
        }
    }

    fun markSeen(assetId: Long) {
        if (assetId != 0L) {
            preferences.edit().putLong(KEY_LAST_ASSET_ID, assetId).apply()
        }
    }

    private fun extractVersion(assetName: String): String? {
        val match = Regex("""JARVIS-(\d+\.\d+\.\d+)\.apk""").find(assetName)
        return match?.groupValues?.getOrNull(1)
    }

    private companion object {
        const val KEY_LAST_ASSET_ID = "last_asset_id"
        val client: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
