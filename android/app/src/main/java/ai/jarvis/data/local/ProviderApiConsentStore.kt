package ai.jarvis.data.local

import android.content.Context

/**
 * Remembers the user's explicit permission to send voice/chat requests to a
 * cloud provider. The default is OFF; this preference never enables cloud use
 * by itself until the user turns the switch on.
 */
class ProviderApiConsentStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun isEnabled(): Boolean = preferences.getBoolean(KEY_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        check(preferences.edit().putBoolean(KEY_ENABLED, enabled).commit()) {
            "Could not save provider API permission."
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "jarvis_provider_api_consent"
        const val KEY_ENABLED = "cloud_voice_and_chat_enabled"
    }
}
