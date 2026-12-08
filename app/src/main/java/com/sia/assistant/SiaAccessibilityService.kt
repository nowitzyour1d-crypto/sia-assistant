package com.sia.assistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Sia's accessibility service. It only acts when the user triggers an action
 * from the Automation screen (or a future in-app feature) — it never runs
 * gestures on its own.
 */
class SiaAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: SiaAccessibilityService? = null
            private set

        fun isEnabled(): Boolean = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Events are not needed for the current feature set; window content is
        // read on demand via rootInActiveWindow.
    }

    override fun onInterrupt() {
        // Nothing to interrupt: gestures are short and user-triggered.
    }

    override fun onDestroy() {
        if (instance == this) instance = null
        super.onDestroy()
    }

    /** Returns all visible text (text + content descriptions) of the active window. */
    fun readScreenText(): String {
        val root = rootInActiveWindow ?: return ""
        val sb = StringBuilder()
        collectText(root, sb)
        return sb.toString().trim()
    }

    private fun collectText(node: AccessibilityNodeInfo?, sb: StringBuilder) {
        if (node == null) return
        node.text?.let { if (it.isNotBlank()) sb.append(it).append('\n') }
        node.contentDescription?.let { if (it.isNotBlank()) sb.append(it).append('\n') }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            collectText(child, sb)
            @Suppress("DEPRECATION")
            child?.recycle()
        }
    }

    /** Tap at absolute pixel coordinates. */
    fun tap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 100))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    /** Tap the centre of the screen. */
    fun tapCenter(): Boolean {
        val dm = resources.displayMetrics
        return tap(dm.widthPixels / 2f, dm.heightPixels / 2f)
    }

    /** Swipe up (scroll down) through the middle of the screen. */
    fun swipeUp(): Boolean {
        val dm = resources.displayMetrics
        val x = dm.widthPixels / 2f
        val startY = dm.heightPixels * 0.75f
        val endY = dm.heightPixels * 0.25f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 300))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun goRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)
}
