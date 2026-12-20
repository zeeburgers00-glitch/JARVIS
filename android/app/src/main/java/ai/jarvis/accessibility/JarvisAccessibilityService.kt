package ai.jarvis.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * User-enabled accessibility bridge for explicit voice commands only.
 * BISECT SKELETON: overrides + companion only; actions re-added once
 * the compile fault in the full version is isolated.
 */
class JarvisAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    companion object {
        @Volatile
        private var instance: JarvisAccessibilityService? = null

        fun current(): JarvisAccessibilityService? = instance
    }
}
