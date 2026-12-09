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
    fun openRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    /**
     * Finds a node on the current screen whose text or content description
     * contains [target] (case-insensitive) and clicks it — or its nearest
     * clickable parent. Returns true if a click was performed.
     */
    fun tapByText(target: String): Boolean {
        val needle = target.trim().lowercase()
        if (needle.isEmpty()) return false
        val root = rootInActiveWindow ?: return false
        val match = findByText(root, needle) ?: return false
        var node: AccessibilityNodeInfo? = match
        while (node != null) {
            if (node.isClickable) {
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            node = node.parent
        }
        return false
    }

    private fun findByText(
        node: AccessibilityNodeInfo?,
        needle: String
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString()?.lowercase()
        val desc = node.contentDescription?.toString()?.lowercase()
        if ((text != null && text.contains(needle)) ||
            (desc != null && desc.contains(needle))
        ) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findByText(node.getChild(i), needle)
            if (found != null) return found
        }
        return null
    }
}
