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
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class VolumeAccessibilityService : AccessibilityService() {
    private lateinit var audio: AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }
    private var baseline = 0
    private var btConnected = false
    private var restoring = false

    private val monitor = object : Runnable {
        override fun run() {
            if (!::audio.isInitialized) return
            try {
                val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                val phone = prefs.getBoolean("enabled", false)
                val buds = prefs.getBoolean("headphones_enabled", false)
                if (!buds || phone) {
                    baseline = current
                    btConnected = false
                    setHeadphoneState(if (phone) "Активен режим кнопок телефона" else "Режим наушников выключен")
                } else {
                    val device = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    }
                    if (device == null) {
                        baseline = current
                        btConnected = false
                        setHeadphoneState("Bluetooth-наушники не обнаружены")
                    } else if (!btConnected) {
                        baseline = current
                        btConnected = true
                        setHeadphoneState("Наушники подключены: " + device.productName)
                    } else if (!restoring && current != baseline) {
                        val previous = baseline
                        val up = current > previous
                        prefs.edit().putString("last_input", "Наушники: громкость " + if (up) "вверх" else "вниз").apply()
                        performScroll(up, "Наушники")
                        restoring = true
                        baseline = previous
                        try {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
                        } catch (e: Exception) {
                            setHeadphoneState("Не удалось вернуть громкость: " + e.javaClass.simpleName)
                        }
                        handler.postDelayed({
                            restoring = false
                            if (::audio.isInitialized) baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                        }, 90L)
                    } else if (!restoring) baseline = current
                }
            } catch (e: Exception) {
                Log.e("VolumeScroll", "Bluetooth monitor error", e)
                setHeadphoneState("Ошибка: " + e.javaClass.simpleName)
            }
            handler.postDelayed(this, 40L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs.edit().putBoolean("service_connected", true).apply()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
        try {
            audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            handler.removeCallbacks(monitor)
            handler.post(monitor)
        } catch (e: Exception) {
            prefs.edit().putString("headphone_state", "Ошибка запуска: " + e.javaClass.simpleName).apply()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitor)
        prefs.edit().putBoolean("service_connected", false).apply()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    // Phone key path retained from v1.2; only active in phone mode.
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP && event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (!prefs.getBoolean("enabled", false) || prefs.getBoolean("headphones_enabled", false)) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            prefs.edit().putString("last_input", "Кнопка телефона: " + if (up) "громкость +" else "громкость −").apply()
            performScroll(up, "Телефон")
        }
        return true
    }

    private fun setHeadphoneState(value: String) {
        if (prefs.getString("headphone_state", null) != value) {
            prefs.edit().putString("headphone_state", value).apply()
        }
    }

    private fun performScroll(up: Boolean, source: String) {
        try {
            val m = resources.displayMetrics
            val x = m.widthPixels * 0.5f
            val start = if (up) m.heightPixels * 0.72f else m.heightPixels * 0.28f
            val end = if (up) m.heightPixels * 0.28f else m.heightPixels * 0.72f
            val path = Path().apply { moveTo(x, start); lineTo(x, end) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 260)).build()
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
            Log.e("VolumeScroll", "Gesture dispatch failed", e)
            prefs.edit().putString("last_gesture", "$source: ошибка " + e.javaClass.simpleName).apply()
        }
    }
}