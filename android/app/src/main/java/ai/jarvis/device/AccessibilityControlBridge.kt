package ai.jarvis.device

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

class AccessibilityControlBridge(context: Context) {
    private val appContext = context.applicationContext

    fun isEnabled(): Boolean {
        val expected = ComponentName(appContext, JarvisAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
    }

    fun openAccessibilitySettings(): Boolean = try {
        appContext.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: SecurityException) {
        false
    }

    fun sendNavigationCommand(command: String): Boolean {
        if (!isEnabled()) return false
        if (command !in setOf(
                JarvisAccessibilityService.COMMAND_BACK,
                JarvisAccessibilityService.COMMAND_HOME,
                JarvisAccessibilityService.COMMAND_RECENTS,
                JarvisAccessibilityService.COMMAND_NOTIFICATIONS,
                JarvisAccessibilityService.COMMAND_QUICK_SETTINGS
            )
        ) return false
        appContext.sendBroadcast(
            Intent(JarvisAccessibilityService.ACTION_COMMAND)
                .setPackage(appContext.packageName)
                .putExtra(JarvisAccessibilityService.EXTRA_COMMAND, command)
        )
        return true
    }
}
