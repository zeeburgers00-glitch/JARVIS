package ai.jarvis.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileVersionComparisonTest {
    @Test
    fun newerPublishedVersionIsAlwaysDetected() {
        assertTrue(isNewerMobileVersion(installedVersionCode = 4, latestVersionCode = 6))
        assertTrue(isNewerMobileVersion(installedVersionCode = 5, latestVersionCode = 6))
    }

    @Test
    fun sameOrOlderPublishedVersionDoesNotTriggerUpdate() {
        assertFalse(isNewerMobileVersion(installedVersionCode = 6, latestVersionCode = 6))
        assertFalse(isNewerMobileVersion(installedVersionCode = 6, latestVersionCode = 5))
    }
}
