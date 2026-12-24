package com.volumescroll.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Path
import android.media.AudioDeviceCallback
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

    // Monitor state is confined to VolumeScrollAudioMonitor.
    private var baseline = 0
    private var btConnected = false
    private var restoring = false
    private var pendingRestoreRunnable: Runnable? = null
    private var audioCallbackRegistered = false
    @Volatile private var monitorActive = false
    @Volatile private var activePackageName: String? = null

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "enabled" || key == "headphones_enabled" || key == "app_scope_mode" || key == "app_rule_packages" || key == "excluded_apps") {
            monitorHandler?.post { syncMonitoringMode() }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshBluetoothConnection()
        }
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshBluetoothConnection()
        }
    }

    private val monitor = object : Runnable {
        override fun run() {
            if (!monitorActive) return
            try {
                if (!prefs.getBoolean("headphones_enabled", false) ||
                    prefs.getBoolean("enabled", false)
                ) {
                    syncMonitoringMode()
                    return
                }

                val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                if ((!shouldConvertInCurrentApp())) {
                    // Excluded apps retain normal Android/headphone volume behavior.
                    // Never dispatch a gesture or restore the previous volume here.
                    cancelPendingRestore()
                    baseline = current
                } else if (!btConnected) {
                    // Headphone mode remains active without headphones, at a low polling rate.
                    baseline = current
                    setHeadphoneState("Bluetooth-наушники не обнаружены")
                } else if (!restoring && current != baseline) {
                    val previous = baseline
                    val up = current > previous
                    prefs.edit().putString(
                        "last_input",
                        "Наушники: громкость " + if (up) "вверх" else "вниз"
                    ).apply()
                    val actualUp = if (prefs.getBoolean("reverse_direction", false)) !up else up
                    showSwipeTrail(actualUp)
                    performScroll(up, "Наушники")

                    // Preserve the established volume-restoration behavior.
                    restoring = true
                    try {
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
                    } catch (e: Exception) {
                        setHeadphoneState("Не удалось вернуть громкость: " + e.javaClass.simpleName)
                    }
                    scheduleRestoreCompletion()
                } else if (!restoring) {
                    baseline = current
                }
            } catch (e: Exception) {
                Log.e("VolumeScroll", "Audio monitor error", e)
                setHeadphoneState("Ошибка мониторинга: " + e.javaClass.simpleName)
            } finally {
                if (monitorActive) {
                    monitorHandler?.postDelayed(this, if (btConnected) 50L else 1000L)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs.edit().putBoolean("service_connected", true).apply()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }

        try {
            audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
            stopMonitor()
            val thread = HandlerThread("VolumeScrollAudioMonitor")
            thread.start()
            monitorThread = thread
            monitorHandler = Handler(thread.looper)
            prefs.registerOnSharedPreferenceChangeListener(prefsListener)
            baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            activePackageName = try { rootInActiveWindow?.packageName?.toString() } catch (_: Exception) { null }
            btConnected = false
            restoring = false
            monitorActive = false
            monitorHandler?.post { syncMonitoringMode() }
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Could not start audio monitor", e)
            setHeadphoneState("Ошибка запуска: " + e.javaClass.simpleName)
        }
    }

    // Starts/stops the monitor immediately when the selected mode changes.
    private fun syncMonitoringMode() {
        val phoneMode = prefs.getBoolean("enabled", false)
        val headphoneMode = prefs.getBoolean("headphones_enabled", false)
        if (!headphoneMode || phoneMode) {
            monitorActive = false
            monitorHandler?.removeCallbacks(monitor)
            if (audioCallbackRegistered) {
                try {
                    audio.unregisterAudioDeviceCallback(audioDeviceCallback)
                } catch (e: Exception) {
                    Log.w("VolumeScroll", "Could not unregister audio device callback", e)
                }
                audioCallbackRegistered = false
            }
            cancelPendingRestore()
            btConnected = false
            baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            setHeadphoneState(
                if (phoneMode) "Активен режим кнопок телефона"
                else "Режим наушников выключен"
            )
            return
        }

        if (!monitorActive) {
            monitorActive = true
            baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            try {
                audio.registerAudioDeviceCallback(audioDeviceCallback, monitorHandler)
                audioCallbackRegistered = true
            } catch (e: Exception) {
                Log.e("VolumeScroll", "Could not register audio device callback", e)
                setHeadphoneState("Ошибка отслеживания устройств: " + e.javaClass.simpleName)
            }
            refreshBluetoothConnection()
            scheduleMonitor(0L)
        }
    }

    // Scan device outputs only at startup and when Android reports a device change.
    private fun refreshBluetoothConnection() {
        if (!monitorActive) return
        try {
            val device = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
            }
            val connected = device != null
            if (connected != btConnected) {
                // A device transition invalidates any delayed baseline refresh from the
                // previous connection state. The current system volume becomes the new baseline.
                cancelPendingRestore()
                btConnected = connected
                baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
            setHeadphoneState(
                if (device != null) "Наушники подключены: " + device.productName
                else "Bluetooth-наушники не обнаружены"
            )
            scheduleMonitor(if (connected) 0L else 1000L)
        } catch (e: Exception) {
            Log.e("VolumeScroll", "Could not refresh Bluetooth devices", e)
            setHeadphoneState("Ошибка проверки устройств: " + e.javaClass.simpleName)
            scheduleMonitor(1000L)
        }
    }

    // Keep exactly one delayed completion task for a volume restoration.
    private fun scheduleRestoreCompletion() {
        val worker = monitorHandler ?: run {
            restoring = false
            pendingRestoreRunnable = null
            return
        }
        pendingRestoreRunnable?.let { worker.removeCallbacks(it) }
        val completion = object : Runnable {
            override fun run() {
                try {
                    baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                } catch (e: Exception) {
                    Log.e("VolumeScroll", "Could not refresh volume baseline", e)
                    setHeadphoneState("Не удалось обновить уровень громкости")
                } finally {
                    restoring = false
                    pendingRestoreRunnable = null
                }
            }
        }
        pendingRestoreRunnable = completion
        worker.postDelayed(completion, 140L)
    }

    private fun cancelPendingRestore() {
        pendingRestoreRunnable?.let { monitorHandler?.removeCallbacks(it) }
        pendingRestoreRunnable = null
        restoring = false
    }

    private fun scheduleMonitor(delayMs: Long) {
        val worker = monitorHandler ?: return
        if (!monitorActive) return
        worker.removeCallbacks(monitor)
        worker.postDelayed(monitor, delayMs)
    }

    private fun stopMonitor() {
        monitorActive = false
        pendingRestoreRunnable = null
        restoring = false
        monitorHandler?.removeCallbacksAndMessages(null)
        if (::audio.isInitialized && audioCallbackRegistered) {
            try {
                audio.unregisterAudioDeviceCallback(audioDeviceCallback)
            } catch (e: Exception) {
                Log.w("VolumeScroll", "Could not unregister audio device callback", e)
            }
        }
        audioCallbackRegistered = false
        monitorThread?.quitSafely()
        monitorHandler = null
        monitorThread = null
    }

    override fun onDestroy() {
        SwipeTrailOverlay.hide()
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        stopMonitor()
        prefs.edit().putBoolean("service_connected", false).apply()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return

        val eventPackage = event.packageName?.toString()
        val rootPackage = try {
            rootInActiveWindow?.packageName?.toString()
        } catch (_: Exception) {
            null
        }
        // Prefer event package on activity transitions, active root on window changes.
        // Ignore System UI overlays so the underlying app remains the foreground target.
        val candidates = if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            listOf(eventPackage, rootPackage)
        } else {
            listOf(rootPackage, eventPackage)
        }
        val nextPackage = candidates.firstOrNull {
            !it.isNullOrBlank() && it != "com.android.systemui"
        } ?: return
        updateActivePackage(nextPackage)
    }

    private fun refreshActivePackageFromWindow() {
        val packageName = try {
            rootInActiveWindow?.packageName?.toString()
        } catch (_: Exception) {
            null
        } ?: return
        if (packageName != "com.android.systemui") updateActivePackage(packageName)
    }

    private fun updateActivePackage(packageName: String) {
        if (packageName == activePackageName) return
        activePackageName = packageName
        monitorHandler?.post {
            if (::audio.isInitialized) {
                cancelPendingRestore()
                baseline = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
        }
    }

    private fun shouldConvertInCurrentApp(): Boolean {
        val packageName = activePackageName
        val selected = prefs.getStringSet(
            "app_rule_packages",
            prefs.getStringSet("excluded_apps", emptySet())
        ) ?: emptySet()
        return when (prefs.getString("app_scope_mode", "exclude")) {
            "all" -> true
            "whitelist" -> packageName != null && selected.contains(packageName)
            else -> packageName == null || !selected.contains(packageName)
        }
    }

    override fun onInterrupt() = Unit

    // Phone volume keys remain unchanged and work only in phone-button mode.
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
            event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN
        ) return false
        refreshActivePackageFromWindow()
        val phoneMode = prefs.getBoolean("enabled", false)
        val headphoneMode = prefs.getBoolean("headphones_enabled", false) && !phoneMode

        // Consume volume keys in headphone mode to prevent Android's system volume panel.
        if (headphoneMode) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
                prefs.edit().putString(
                    "last_input",
                    "Наушники: кнопка громкости " + if (up) "вверх" else "вниз"
                ).apply()
                val actualUp = if (prefs.getBoolean("reverse_direction", false)) !up else up
                showSwipeTrail(actualUp)
                performScroll(up, "Наушники")
            }
            return true
        }

        if (!phoneMode || !shouldConvertInCurrentApp()) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            prefs.edit().putString(
                "last_input",
                "Кнопка телефона: " + if (up) "громкость +" else "громкость −"
            ).apply()
            val actualUp = if (prefs.getBoolean("reverse_direction", false)) !up else up
            showSwipeTrail(actualUp)
            performScroll(up, "Телефон")
        }
        return true
    }

    private fun showSwipeTrail(up: Boolean) {
        if (prefs.getBoolean("swipe_animation_enabled", true)) {
            SwipeTrailOverlay.show(this, up)
        }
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
            val durationMs = prefs.getInt("swipe_duration_ms", 260).coerceIn(100, 600).toLong()
            val lengthFraction = prefs.getInt("swipe_length_percent", 44).coerceIn(20, 70) / 100f
            val reverseDirection = prefs.getBoolean("reverse_direction", false)
            val scrollUp = if (reverseDirection) !up else up
            val centerY = metrics.heightPixels * 0.5f
            val halfDistance = metrics.heightPixels * lengthFraction * 0.5f
            val start = if (scrollUp) centerY + halfDistance else centerY - halfDistance
            val end = if (scrollUp) centerY - halfDistance else centerY + halfDistance
            val path = Path().apply {
                moveTo(x, start)
                lineTo(x, end)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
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