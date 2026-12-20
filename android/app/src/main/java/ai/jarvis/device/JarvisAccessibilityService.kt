package ai.jarvis.device

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat

/**
 * Opt-in bridge for a small, explicit set of Android navigation actions.
 * The owner must enable this service in Android Accessibility settings.
 * It does not inspect screen contents, collect text, or run unattended macros.
 */
class JarvisAccessibilityService : AccessibilityService() {
    private var receiverRegistered = false

    private val commandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = when (intent?.getStringExtra(EXTRA_COMMAND)) {
                COMMAND_BACK -> GLOBAL_ACTION_BACK
                COMMAND_HOME -> GLOBAL_ACTION_HOME
                COMMAND_RECENTS -> GLOBAL_ACTION_RECENTS
                COMMAND_NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
                COMMAND_QUICK_SETTINGS -> GLOBAL_ACTION_QUICK_SETTINGS
                else -> return
            }
            performGlobalAction(action)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                commandReceiver,
                IntentFilter(ACTION_COMMAND),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        if (receiverRegistered) {
            unregisterReceiver(commandReceiver)
            receiverRegistered = false
        }
        return super.onUnbind(intent)
    }

    companion object {
        const val ACTION_COMMAND = "ai.jarvis.action.ACCESSIBILITY_COMMAND"
        const val EXTRA_COMMAND = "command"
        const val COMMAND_BACK = "back"
        const val COMMAND_HOME = "home"
        const val COMMAND_RECENTS = "recents"
        const val COMMAND_NOTIFICATIONS = "notifications"
        const val COMMAND_QUICK_SETTINGS = "quick_settings"
    }
}
