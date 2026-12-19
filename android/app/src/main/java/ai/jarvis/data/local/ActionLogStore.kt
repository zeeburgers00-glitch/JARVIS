package ai.jarvis.data.local

import android.content.Context
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tiny local action log (Phase 1): every voice command, reply and important
 * event is stamped and kept on-device (max [MAX_ENTRIES]) so the user can
 * review what JARVIS did. Nothing here ever leaves the phone.
 */
class ActionLogStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "jarvis_action_log",
        Context.MODE_PRIVATE
    )

    fun load(): List<String> {
        val raw = preferences.getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { index -> array.optString(index) }
                .filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Stamps, saves and returns the stored entry text. */
    fun append(message: String): String {
        val stamp = SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date())
        val stamped = "$stamp — $message"
        val entries = load().toMutableList()
        entries.add(stamped)
        while (entries.size > MAX_ENTRIES) entries.removeAt(0)
        val array = JSONArray()
        entries.forEach { array.put(it) }
        preferences.edit().putString(KEY_ENTRIES, array.toString()).apply()
        return stamped
    }

    fun clear() {
        preferences.edit().remove(KEY_ENTRIES).apply()
    }

    private companion object {
        const val KEY_ENTRIES = "entries"
        const val MAX_ENTRIES = 150
    }
}
