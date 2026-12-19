package ai.jarvis.data.local

import android.content.Context
import java.util.UUID

/**
 * Creates a random per-install identifier. It is not derived from hardware IDs
 * and is stored only in this app's private preferences.
 */
class DeviceIdentityStore(context: Context) {
    private val preferences = context.getSharedPreferences(
        "jarvis_device_identity",
        Context.MODE_PRIVATE
    )

    fun getOrCreateId(): String {
        val existing = preferences.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing

        val generated = UUID.randomUUID().toString()
        check(preferences.edit().putString(KEY_DEVICE_ID, generated).commit()) {
            "Could not save this app installation's device ID."
        }
        return generated
    }

    private companion object {
        const val KEY_DEVICE_ID = "device_id"
    }
}
