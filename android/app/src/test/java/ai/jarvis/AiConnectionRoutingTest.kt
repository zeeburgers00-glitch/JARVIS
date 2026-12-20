package ai.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiConnectionRoutingTest {
    @Test
    fun directProviderRequiresBothSavedKeyAndExplicitConsent() {
        assertTrue(shouldUseDirectProvider(hasSavedProviderKey = true, cloudConsentEnabled = true))
        assertFalse(shouldUseDirectProvider(hasSavedProviderKey = true, cloudConsentEnabled = false))
        assertFalse(shouldUseDirectProvider(hasSavedProviderKey = false, cloudConsentEnabled = true))
    }

    @Test
    fun localhostInvalidPlaceholderIsNotATrueBackend() {
        assertFalse(isConfiguredBackendUrl("https://localhost.invalid/api/v1/"))
        assertFalse(isConfiguredBackendUrl(""))
    }

    @Test
    fun realHttpsBackendIsAcceptedAsConfigured() {
        assertTrue(isConfiguredBackendUrl("https://api.example.com/api/v1/"))
    }
}
