package ai.jarvis.device

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

/**
 * Exposes only explicit, user-initiated shortcuts to Android-owned settings screens.
 * JARVIS does not silently toggle protected system settings or bypass OS permission prompts.
 */
class DeviceActionController(context: Context) {
    private val appContext = context.applicationContext

    fun canOpenWifiSettings(): Boolean = canResolve(Intent(Settings.ACTION_WIFI_SETTINGS))

    fun canOpenBluetoothSettings(): Boolean = canResolve(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

    fun canOpenDisplaySettings(): Boolean = canResolve(Intent(Settings.ACTION_DISPLAY_SETTINGS))

    fun canOpenAppSettings(): Boolean = canResolve(appSettingsIntent())

    fun canOpenSoundSettings(): Boolean = canResolve(Intent(Settings.ACTION_SOUND_SETTINGS))

    fun canOpenNotificationSettings(): Boolean = canResolve(notificationSettingsIntent())

    fun openWifiSettings(): Boolean = launch(Intent(Settings.ACTION_WIFI_SETTINGS))

    fun openBluetoothSettings(): Boolean = launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

    fun openDisplaySettings(): Boolean = launch(Intent(Settings.ACTION_DISPLAY_SETTINGS))

    fun openAppSettings(): Boolean = launch(appSettingsIntent())

    fun openSoundSettings(): Boolean = launch(Intent(Settings.ACTION_SOUND_SETTINGS))

    fun openNotificationSettings(): Boolean = launch(notificationSettingsIntent())

    private fun notificationSettingsIntent() = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
    }

    private fun appSettingsIntent() = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", appContext.packageName, null),
    )

    @Suppress("DEPRECATION")
    private fun canResolve(intent: Intent): Boolean =
        appContext.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null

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
