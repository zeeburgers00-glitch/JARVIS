package ai.jarvis.data.local

import ai.jarvis.BuildConfig
import android.content.Context
import android.net.Uri

/**
 * Stores the backend base URL in private app preferences.
 * Cleartext is accepted only for explicit loopback endpoints, plus (in
 * debug builds only) literal private-LAN addresses for a backend PC on
 * the same trusted Wi-Fi.
 */
class ApiEndpointStore(context: Context) {
    private val preferences = context.getSharedPreferences(
        "jarvis_backend_settings",
        Context.MODE_PRIVATE
    )

    fun readEndpoint(defaultValue: String): String =
        preferences.getString(KEY_ENDPOINT, null) ?: defaultValue

    fun saveEndpoint(value: String) {
        val normalized = value.trim().let { if (it.endsWith("/")) it else "$it/" }
        require(isAllowedEndpoint(normalized)) {
            "Use an HTTPS URL, or HTTP only for localhost, 127.0.0.1 " +
                "(debug builds also allow a private LAN IP like 192.168.1.10)."
        }
        check(preferences.edit().putString(KEY_ENDPOINT, normalized).commit()) {
            "Could not save backend URL."
        }
    }

    fun clearEndpoint() {
        check(preferences.edit().remove(KEY_ENDPOINT).commit()) {
            "Could not clear backend URL."
        }
    }

    private fun isAllowedEndpoint(value: String): Boolean {
        val uri = Uri.parse(value)
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        if (host.isNullOrBlank() || uri.userInfo != null || uri.query != null || uri.fragment != null) {
            return false
        }
        if (!uri.path.orEmpty().endsWith("/")) return false
        if (scheme == "https") return true
        if (scheme != "http") return false
        if (host in LOOPBACK_HOSTS) return true
        // Debug (personal sideload) builds may use a backend on a trusted
        // private LAN address over HTTP. Release builds stay HTTPS-only;
        // the debug network-security config is what permits the cleartext.
        return BuildConfig.DEBUG && isPrivateLanHost(host)
    }

    private companion object {
        const val KEY_ENDPOINT = "backend_base_url"
        val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1")
    }
}
