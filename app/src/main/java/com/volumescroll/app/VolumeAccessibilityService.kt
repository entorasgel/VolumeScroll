package com.volumescroll.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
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

    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }

    private val volumePoll = object : Runnable {
        override fun run() {
            if (!::audioManager.isInitialized) return
            try {
                val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val headphonesEnabled = prefs.getBoolean("headphones_enabled", false)
                val bluetoothConnected = headphonesEnabled && isBluetoothAudioConnected()

                if (!bluetoothConnected) {
                    lastMusicVolume = current
                    bluetoothWasConnected = false
                    prefs.edit().putString("headphone_state", if (headphonesEnabled) "Наушники не обнаружены" else "Режим выключен").apply()
                } else if (!bluetoothWasConnected) {
                    lastMusicVolume = current
                    bluetoothWasConnected = true
                    prefs.edit().putString("headphone_state", "Bluetooth подключён, слежение активно").apply()
                } else if (!restoringVolume && current != lastMusicVolume) {
                    val previous = lastMusicVolume
                    val increased = current > previous
                    lastMusicVolume = current
                    prefs.edit().putString("last_input", "Громкость Bluetooth: " + if (increased) "вверх" else "вниз").apply()
                    performScroll(increased, "Наушники")
                    restoringVolume = true
                    try {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
                        lastMusicVolume = previous
                    } catch (e: Exception) {
                        prefs.edit().putString("headphone_state", "Не удалось вернуть громкость: " + e.javaClass.simpleName).apply()
                        Log.e("VolumeScroll", "Could not restore media volume", e)
                    }
                    handler.postDelayed({ restoringVolume = false }, 250)
                }
            } catch (e: Exception) {
                Log.e("VolumeScroll", "Headphone monitor error", e)
                prefs.edit().putString("headphone_state", "Ошибка: " + e.javaClass.simpleName).apply()
            }
            handler.postDelayed(this, 120)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs.edit().putBoolean("service_connected", true).apply()

        // Keep the original v1.2 accessibility configuration unchanged.
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }

        try {
            audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            lastMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            handler.removeCallbacks(volumePoll)
            handler.post(volumePoll)
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Could not start headphone monitor", e)
            prefs.edit().putString("headphone_state", "Ошибка запуска: " + e.javaClass.simpleName).apply()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(volumePoll)
        prefs.edit().putBoolean("service_connected", false).apply()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    // Intentionally identical to the known-working v1.2 key interception path.
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val enabled = getSharedPreferences("volume_scroll", MODE_PRIVATE)
            .getBoolean("enabled", false)
        if (!enabled) return false

        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            prefs.edit().putString("last_input", "Кнопка телефона: " + if (up) "громкость +" else "громкость −").apply()
            performScroll(up, "Телефон")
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

    private fun performScroll(up: Boolean, source: String) {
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
            val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    prefs.edit().putString("last_gesture", "$source: свайп выполнен").apply()
                }
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    prefs.edit().putString("last_gesture", "$source: Android отменил свайп").apply()
                }
            }, handler)
            if (!accepted) prefs.edit().putString("last_gesture", "$source: Android отклонил свайп").apply()
            else prefs.edit().putString("last_gesture", "$source: команда отправлена").apply()
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Could not dispatch scroll gesture", e)
            prefs.edit().putString("last_gesture", "$source: ошибка " + e.javaClass.simpleName).apply()
        }
    }
}
