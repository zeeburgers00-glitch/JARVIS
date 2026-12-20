package ai.jarvis.data.remote

import ai.jarvis.BuildConfig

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

internal fun isNewerMobileVersion(installedVersionCode: Int, latestVersionCode: Int): Boolean =
    latestVersionCode > installedVersionCode

private data class MobileUpdateMetadata(
    val versionName: String,
    val versionCode: Int,
    val apkAssetName: String
)

data class UpdateInfo(
    val updateAvailable: Boolean,
    val assetId: Long,
    val versionLabel: String,
    val downloadUrl: String?,
    val message: String
)

/**
 * Checks the rolling "mobile" GitHub Release for a newer APK asset.
 * Current releases include a version manifest; the installed Android
 * versionCode is compared with its versionCode so first-run checks work.
 * Older releases without a manifest use the saved asset-ID compatibility path.
 * Call [check] from Dispatchers.IO.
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
            val metadataAsset = (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name") == "ORION-AI-update.json" }
            val metadata = metadataAsset?.optString("browser_download_url")
                ?.takeIf { it.startsWith("https://") }
                ?.let { metadataUrl ->
                    runCatching {
                        val metadataRequest = Request.Builder()
                            .url(metadataUrl)
                            .header("User-Agent", "ORION-AI-Android")
                            .get()
                            .build()
                        client.newCall(metadataRequest).execute().use { metadataResponse ->
                            if (!metadataResponse.isSuccessful) {
                                throw IOException("Update metadata returned HTTP ${metadataResponse.code}")
                            }
                            val body = metadataResponse.body?.string().orEmpty()
                            val json = JSONObject(body)
                            val versionName = json.optString("version_name").trim()
                            val versionCode = json.optInt("version_code", 0)
                            val apkAssetName = json.optString("apk_asset", "ORION-AI.apk")
                            if (versionName.isBlank() || versionCode <= 0 ||
                                apkAssetName !in setOf("ORION-AI.apk", "JARVIS-mobile.apk")
                            ) {
                                throw IOException("Update metadata is invalid")
                            }
                            MobileUpdateMetadata(versionName, versionCode, apkAssetName)
                        }
                    }.getOrNull()
                }
            val preferredAssetName = metadata?.apkAssetName
                ?: preferredMobileApkAssetName(availableNames)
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
            val versionLabel = metadata?.versionName
                ?: extractVersion(assetName)
                ?: "mobile build ($assetDate)"
            val seenId = preferences.getLong(KEY_LAST_ASSET_ID, 0L)
            val updateAvailable = if (metadata != null) {
                // Compare the installed package version with release metadata.
                // This detects upgrades even on a first check or after app data reset.
                isNewerMobileVersion(BuildConfig.VERSION_CODE, metadata.versionCode)
            } else {
                // Compatibility path for releases created before version metadata existed.
                seenId != 0L && seenId != assetId
            }
            if (!updateAvailable) {
                preferences.edit().putLong(KEY_LAST_ASSET_ID, assetId).apply()
            }
            return UpdateInfo(
                updateAvailable = updateAvailable,
                assetId = assetId,
                versionLabel = versionLabel,
                downloadUrl = downloadUrl,
                message = if (updateAvailable) {
                    "ORION AI update $versionLabel is available. Download and install the latest version."
                } else {
                    "ORION AI is up to date ($versionLabel)"
                }
            )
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
