package com.volumescroll.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class VolumeAccessibilityService : AccessibilityService() {

    private lateinit var audioManager: AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var lastMusicVolume = 0
    private var bluetoothWasConnected = false
    private var restoringVolume = false

    // Poll the system media volume while Bluetooth audio is connected.
    // This catches absolute-volume changes from earbud touch controls even
    // when Android does not deliver them as accessibility key events.
    private val volumePoll = object : Runnable {
        override fun run() {
            if (!::audioManager.isInitialized) return

            val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val prefs = getSharedPreferences("volume_scroll", Context.MODE_PRIVATE)
            val headphonesEnabled = prefs.getBoolean("headphones_enabled", false)
            val bluetoothConnected = headphonesEnabled && isBluetoothAudioConnected()

            if (!bluetoothConnected) {
                lastMusicVolume = current
                bluetoothWasConnected = false
            } else if (!bluetoothWasConnected) {
                // Establish a baseline on connection; don't scroll on connect.
                lastMusicVolume = current
                bluetoothWasConnected = true
            } else if (!restoringVolume && current != lastMusicVolume) {
                val previous = lastMusicVolume
                val increased = current > previous
                lastMusicVolume = current

                performScroll(increased)
                restoringVolume = true
                try {
                    // Undo the volume adjustment after translating it to a swipe.
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
                    lastMusicVolume = previous
                } catch (e: Exception) {
                    Log.e("VolumeScroll", "Could not restore media volume", e)
                }
                handler.postDelayed({ restoringVolume = false }, 220)
            }

            handler.postDelayed(this, 90)
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            lastMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            bluetoothWasConnected = false
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            lastMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            bluetoothWasConnected = false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        lastMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        // Keep the v1.2 accessibility configuration and key-event behavior.
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }

        audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler)
        handler.removeCallbacks(volumePoll)
        handler.post(volumePoll)
    }

    override fun onDestroy() {
        handler.removeCallbacks(volumePoll)
        try {
            if (::audioManager.isInitialized) {
                audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
            }
        } catch (e: Exception) {
            Log.w("VolumeScroll", "Could not unregister audio callback", e)
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    // Phone hardware keys deliberately retain the exact v1.2 preference path.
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
