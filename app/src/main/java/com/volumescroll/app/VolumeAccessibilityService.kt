package com.volumescroll.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.database.ContentObserver
import android.graphics.Path
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class VolumeAccessibilityService : AccessibilityService() {

    private lateinit var audioManager: AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var lastMusicVolume = 0
    private var restoringVolume = false

    private val volumeObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            handler.removeCallbacks(checkVolumeChange)
            handler.postDelayed(checkVolumeChange, 70)
        }
    }

    private val checkVolumeChange = Runnable {
        if (restoringVolume) return@Runnable
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val previous = lastMusicVolume
        if (current == previous) return@Runnable
        lastMusicVolume = current

        val prefs = getSharedPreferences("volume_scroll", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("headphones_enabled", false) || !isBluetoothAudioConnected()) {
            return@Runnable
        }

        // Bluetooth absolute-volume changes update the system music stream.
        // Convert the direction into a gesture, then restore the previous level.
        performScroll(current > previous)
        restoringVolume = true
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
            lastMusicVolume = previous
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Could not restore media volume", e)
        } finally {
            handler.postDelayed({ restoringVolume = false }, 180)
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            lastMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            lastMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        lastMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
        contentResolver.registerContentObserver(
            Settings.System.getUriFor("volume_music"),
            false,
            volumeObserver
        )
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler)
    }

    override fun onDestroy() {
        try {
            contentResolver.unregisterContentObserver(volumeObserver)
            audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        } catch (e: Exception) {
            Log.w("VolumeScroll", "Could not unregister observers", e)
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }

        val prefs = getSharedPreferences("volume_scroll", Context.MODE_PRIVATE)
        // Keep the original v1.2 behavior for hardware volume keys.
        // Bluetooth headphone stem volume changes are handled separately by
        // the media-volume observer above; classifying key devices as external
        // here can misidentify Xiaomi's own volume buttons.
        val enabled = prefs.getBoolean("enabled", false)
        if (!enabled) return false

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            performScroll(event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
        }
        return true
    }

    private fun isBluetoothAudioConnected(): Boolean {
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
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
