package ai.jarvis.device

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Exposes only explicit, user-initiated shortcuts to Android-owned settings screens.
 * JARVIS does not silently toggle protected system settings or bypass OS permission prompts.
 */
class DeviceActionController(context: Context) {
    private val appContext = context.applicationContext

    fun openWifiSettings(): Boolean = launch(Intent(Settings.ACTION_WIFI_SETTINGS))

    fun openBluetoothSettings(): Boolean = launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

    fun openDisplaySettings(): Boolean = launch(Intent(Settings.ACTION_DISPLAY_SETTINGS))

    fun openAppSettings(): Boolean = launch(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", appContext.packageName, null),
        )
    )

    private fun launch(intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            appContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
