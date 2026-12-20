package ai.jarvis.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import java.util.Locale
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle
import android.graphics.Path
import android.gesture.GestureDescription
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * User-enabled accessibility bridge for explicit voice commands only.
 *
 * The service does nothing on its own: it exposes bounded actions
 * (tap by label, set text, scroll, swipe, back/home, read visible
 * labels) that [ai.jarvis.commands.PhoneCommands] calls after a voice
 * command. The user can disable it instantly in system Settings, and
 * sensitive buttons (pay/send/delete...) are refused by the caller.
 * No screen content is transmitted anywhere by this service.
 */
class JarvisAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun pressHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    private fun matches(node: AccessibilityNodeInfo, needleLowercase: String): Boolean {
        val text = node.text?.toString()?.lowercase(Locale.ROOT) ?: ""
        val desc = node.contentDescription?.toString()?.lowercase(Locale.ROOT) ?: ""
        return text.contains(needleLowercase) || desc.contains(needleLowercase)
    }

    private fun findFirst(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        val stack = mutableListOf<AccessibilityNodeInfo>()
        stack.add(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < 400) {
            val node = stack.removeAt(stack.lastIndex)
            visited++
            if (predicate(node)) {
                return node
            }
            for (index in node.childCount - 1 downTo 0) {
                node.getChild(index)?.let { child -> stack.add(child) }
            }
        }
        return null
    }

    companion object {
        @Volatile
        private var instance: JarvisAccessibilityService? = null

        fun current(): JarvisAccessibilityService? = instance

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val component = "${context.packageName}/${JarvisAccessibilityService::class.java.name}"
            return enabled.split(':').any { entry ->
                entry.equals(component, ignoreCase = true)
            }
        }

        fun settingsIntent(): Intent =
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
