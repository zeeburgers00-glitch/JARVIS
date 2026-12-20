package ai.jarvis.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class PreferredMobileApkAssetNameTest {
    @Test
    fun prefersCurrentOrionFilenameWhenBothAssetsExist() {
        assertEquals(
            "ORION-AI.apk",
            preferredMobileApkAssetName(listOf("JARVIS-mobile.apk", "ORION-AI.apk"))
        )
    }

    @Test
    fun supportsLegacyFilenameForOlderReleaseAssets() {
        assertEquals(
            "JARVIS-mobile.apk",
            preferredMobileApkAssetName(listOf("JARVIS-mobile.apk"))
        )
    }

    @Test
    fun returnsNullWhenNoSupportedApkIsPublished() {
        assertEquals(
            null,
            preferredMobileApkAssetName(listOf("source.zip", "README.md"))
        )
    }
}
