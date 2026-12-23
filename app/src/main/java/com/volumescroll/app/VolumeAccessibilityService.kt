package com.volumescroll.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class VolumeAccessibilityService : AccessibilityService() {
    private lateinit var audio: AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var monitorThread: HandlerThread? = null
    private var monitorHandler: Handler? = null
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }

    // These fields are accessed only by the monitor thread.
    private var baseline = 0
    private var btConnected = false
    private var restoring = false
    @Volatile private var monitorActive = false

    private val monitor = object : Runnable {
        override fun run() {
            if (!monitorActive) return
            try {
                val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                val phoneMode = prefs.getBoolean("enabled", false)
                val headphoneMode = prefs.getBoolean("headphones_enabled", false)

                if (!headphoneMode || phoneMode) {
                    baseline = current
                    btConnected = false
                    setHeadphoneState(
                        if (phoneMode) "Активен режим кнопок телефона"
                        else "Режим наушников выключен"
                    )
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
                        // Take a fresh baseline whenever Bluetooth audio becomes available.
                        baseline = current
                        btConnected = true
                        setHeadphoneState("Наушники подключены: " + device.productName)
                    } else if (!restoring && current != baseline) {
                        val previous = baseline
                        val up = current > previous
                        prefs.edit().putString(
                            "last_input",
                            "Наушники: громкость " + if (up) "вверх" else "вниз"
                        ).apply()

                        performScroll(up, "Наушники")

                        // Restore the phone's media volume after translating the earbud gesture.
                        restoring = true
                        try {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
                        } catch (e: Exception) {
                            setHeadphoneState("Не удалось вернуть громкость: " + e.javaClass.simpleName)
                        }
                        val worker = monitorHandler
                        worker?.postDelayed({
                            restoring = false
                            try {
                                baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                            } catch (e: Exception) {
                                Log.e("VolumeScroll", "Could not refresh volume baseline", e)
                            }
                        }, 140L)
                    } else if (!restoring) {
                        baseline = current
                    }
                }
            } catch (e: Exception) {
                Log.e("VolumeScroll", "Audio monitor error", e)
                setHeadphoneState("Ошибка мониторинга: " + e.javaClass.simpleName)
            } finally {
                // Keep the monitor alive even if one polling cycle fails.
                if (monitorActive) monitorHandler?.postDelayed(this, 40L)
            }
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
            stopMonitor()
            val thread = HandlerThread("VolumeScrollAudioMonitor")
            thread.start()
            monitorThread = thread
            monitorHandler = Handler(thread.looper)
            baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            btConnected = false
            restoring = false
            monitorActive = true
            setHeadphoneState("Мониторинг громкости запущен")
            monitorHandler?.post(monitor)
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Could not start audio monitor", e)
            setHeadphoneState("Ошибка запуска: " + e.javaClass.simpleName)
        }
    }

    private fun stopMonitor() {
        monitorActive = false
        monitorHandler?.removeCallbacksAndMessages(null)
        monitorThread?.quitSafely()
        monitorHandler = null
        monitorThread = null
    }

    override fun onDestroy() {
        stopMonitor()
        prefs.edit().putBoolean("service_connected", false).apply()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    // Phone volume keys remain independent and work only in phone-button mode.
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN
        ) return false

        if (!prefs.getBoolean("enabled", false) ||
            prefs.getBoolean("headphones_enabled", false)
        ) return false

        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            prefs.edit().putString(
                "last_input",
                "Кнопка телефона: " + if (up) "громкость +" else "громкость −"
            ).apply()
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
            val metrics = resources.displayMetrics
            val x = metrics.widthPixels * 0.5f
            val start = if (up) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.28f
            val end = if (up) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f
            val path = Path().apply {
                moveTo(x, start)
                lineTo(x, end)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 260))
                .build()

            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        prefs.edit().putString("last_gesture", "$source: свайп выполнен").apply()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        prefs.edit().putString("last_gesture", "$source: Android отменил свайп").apply()
                    }
                },
                mainHandler
            )
            if (!accepted) {
                prefs.edit().putString("last_gesture", "$source: Android отклонил свайп").apply()
            } else {
                prefs.edit().putString("last_gesture", "$source: команда отправлена").apply()
            }
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Gesture dispatch failed", e)
            prefs.edit().putString(
                "last_gesture",
                "$source: ошибка " + e.javaClass.simpleName
            ).apply()
        }
    }
}