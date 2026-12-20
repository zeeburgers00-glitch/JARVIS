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

    /** Tap the first visible node whose text/description contains [query]. */
    fun tapByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val needle = query.lowercase(Locale.ROOT)
        val target = findFirst(root) { node -> node.isVisibleToUser && matches(node, needle) }
            ?: return false
        var node: AccessibilityNodeInfo? = target
        while (node != null) {
            if (node.isClickable) {
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            node = node.parent
        }
        return false
    }

    /**
     * Replace the text of the first visible editable field. Editables
     * are identified by ACTION_SET_TEXT in the node's action list
     * (AccessibilityNodeInfo has no editable getter).
     */
    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = findFirst(root) { node ->
            node.isVisibleToUser &&
                node.actionList.any { action -> action.id == AccessibilityNodeInfo.ACTION_SET_TEXT }
        } ?: return false
        val args = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text
            )
        }
        return editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** Scroll the first scrollable visible container. */
    fun scroll(down: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = findFirst(root) { node -> node.isScrollable } ?: return false
        val action = if (down) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return scrollable.performAction(action)
    }

    /** Vertical swipe through the center of the screen. */
    fun swipe(down: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels / 2f
        val fromY = metrics.heightPixels * if (down) 0.75f else 0.25f
        val toY = metrics.heightPixels * if (down) 0.25f else 0.75f
        val path = Path().apply {
            moveTo(x, fromY)
            lineTo(x, toY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 250L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun pressHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    /** Visible labels on the current window, joined for speaking back. */
    fun readScreen(maxItems: Int = 40): String {
        val root = rootInActiveWindow ?: return ""
        val labels = mutableListOf<String>()
        val stack = mutableListOf<AccessibilityNodeInfo>()
        stack.add(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < 400 && labels.size < maxItems) {
            val node = stack.removeAt(stack.lastIndex)
            visited++
            val label = (
                node.text?.toString()?.trim()
                    ?: node.contentDescription?.toString()?.trim()
                    ?: ""
                ).takeIf { it.isNotBlank() }
            if (label != null && label !in labels) {
                labels.add(label)
            }
            for (index in node.childCount - 1 downTo 0) {
                node.getChild(index)?.let { child -> stack.add(child) }
            }
        }
        return labels.joinToString(" | ")
    }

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
