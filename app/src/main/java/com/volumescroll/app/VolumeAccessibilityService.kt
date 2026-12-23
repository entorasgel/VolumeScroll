package com.volumescroll.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class VolumeAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Explicitly request hardware key filtering when the service connects.
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val enabled = getSharedPreferences("volume_scroll", MODE_PRIVATE)
            .getBoolean("enabled", false)
        if (!enabled) return false

        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            performScroll(event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
        }
        return true
    }

    private fun performScroll(up: Boolean) {
        try {
            val metrics = resources.displayMetrics
            val x = metrics.widthPixels * 0.5f
            val startY = if (up) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.28f
            val endY = if (up) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f
            val path = Path().apply {
                moveTo(x, startY)
                lineTo(x, endY)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 260))
                .build()
            dispatchGesture(gesture, null, null)
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Could not dispatch scroll gesture", e)
        }
    }
}
