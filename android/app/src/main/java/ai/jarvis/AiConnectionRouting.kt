package ai.jarvis

internal fun shouldUseDirectProvider(hasSavedProviderKey: Boolean, cloudConsentEnabled: Boolean): Boolean =
    hasSavedProviderKey && cloudConsentEnabled

internal fun isConfiguredBackendUrl(baseUrl: String): Boolean =
    baseUrl.isNotBlank() && !baseUrl.contains("localhost.invalid", ignoreCase = true)
