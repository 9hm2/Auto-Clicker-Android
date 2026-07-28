package hu.horvath.autoclicker.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import hu.horvath.autoclicker.engine.ClickPoint

/**
 * A gesztusokat végrehajtó szolgáltatás. AccessibilityService-hez nem lehet
 * bind-olni, ezért statikus instance-on keresztül érjük el — a rendszer
 * garantálja, hogy egyszerre legfeljebb egy példány él.
 */
class ClickAccessibilityService : AccessibilityService() {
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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    /** Egyujjas tap a képernyő (x, y) pontján, [holdMs] ideig nyomva tartva. */
    fun click(x: Float, y: Float, holdMs: Long): Boolean {
        val path = Path().apply { moveTo(x.coerceAtLeast(0f), y.coerceAtLeast(0f)) }
        val duration = holdMs.coerceIn(ClickPoint.MIN_HOLD_MS, ClickPoint.MAX_HOLD_MS)
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        var instance: ClickAccessibilityService? = null
            private set

        val isConnected: Boolean
            get() = instance != null
    }
}
