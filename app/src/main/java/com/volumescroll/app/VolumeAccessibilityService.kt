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
    companion object {
        private var live: VolumeAccessibilityService? = null
        private val history = java.util.ArrayDeque<String>()

        @Synchronized private fun note(message: String) {
            val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date())
            if (history.size >= 24) history.removeLast()
            history.addFirst("$stamp  $message")
        }
        @Synchronized fun journal() = history.joinToString("\n")
        fun connected() = live?.let { runCatching { it.serviceInfo != null }.getOrDefault(false) } == true
        fun recover() {
            if (connected()) live?.reset("Ручное восстановление")
        }
        fun status(): String {
            val w = live?.worker ?: return "Монитор выключен"
            return if (w.stale()) "Монитор не отвечает" else w.status
        }
    }

    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var activePackageName: String? = null
    @Volatile private var worker: AudioWorker? = null
    private var retired: AudioWorker? = null
    private fun wanted() = prefs.getBoolean("headphones_enabled", false) && !prefs.getBoolean("enabled", false)
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (live === this && (key == "enabled" || key == "headphones_enabled") && wanted() != (worker != null))
            reset("Смена режима")
    }

    private fun reset(reason: String) {
        val old = worker
        // Do not accumulate orphan threads if a system audio call hangs indefinitely.
        if (wanted() && old != null && retired?.thread?.isAlive == true && old.stale()) {
            note("Ожидание аудиосистемы")
            return
        }
        worker = null
        old?.close()
        if (old != null && retired?.thread?.isAlive != true) retired = old
        note(reason)
        if (wanted() && live === this) {
            val next = AudioWorker()
            worker = next
            next.handler.post(next)
        }
    }

    private val watchdog = object : Runnable {
        override fun run() {
            if (live !== this@VolumeAccessibilityService) return
            if (wanted() && worker?.stale() != false) reset("Перезапуск монитора")
            mainHandler.postDelayed(this, 5000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Reassert dynamic flags on each system rebind.
        serviceInfo?.let { config ->
            config.flags = config.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            serviceInfo = config
        }
        live = this
        refreshActivePackageFromWindow()
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        reset("Служба подключена")
        mainHandler.removeCallbacks(watchdog)
        mainHandler.postDelayed(watchdog, 5000)
    }

    private fun disconnect() {
        if (live === this) {
            live = null
            note("Служба отключена")
        }
        mainHandler.removeCallbacksAndMessages(null)
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        val old = worker
        worker = null
        old?.close()
        busy = false
        pending = null
        token++
        SwipeTrailOverlay.hide()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private inner class AudioWorker : Runnable {
        val thread = HandlerThread("VolumeScrollAudioMonitor").apply { start() }
        val handler = Handler(thread.looper)
        private val audio by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        @Volatile private var lastOk = android.os.SystemClock.uptimeMillis()
        @Volatile var status = "Запуск монитора"
        private var registered = false
        private var nextScan = 0L
        private var outputs = emptySet<Int>()
        private var baseline: Int? = null
        private var restoreUntil = 0L
        private var lastSample = 0L
        private var failure = false

        fun stale() = !thread.isAlive || android.os.SystemClock.uptimeMillis() - lastOk > 15000
        private fun current() = worker === this && wanted()

        private val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = scanSoon()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = scanSoon()
        }

        private fun scanSoon() {
            if (!current()) return
            nextScan = 0
            handler.removeCallbacks(this)
            handler.post(this)
        }

        fun close() {
            handler.removeCallbacksAndMessages(null)
            handler.post {
                if (registered) runCatching { audio.unregisterAudioDeviceCallback(callback) }
            }
            thread.quitSafely()
        }

        private fun scan(now: Long) {
            nextScan = now + 10000
            if (!registered) {
                registered = runCatching { audio.registerAudioDeviceCallback(callback, handler) }.isSuccess
                if (!registered) note("Нет подписки BT, повтор через 10 с")
            }
            val ids = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
            }.map { it.id }.toSet()
            if (ids != outputs) {
                outputs = ids
                baseline = null
                restoreUntil = 0
                note(if (ids.isEmpty()) "BT отключён" else "Обновлены выходы BT")
            }
        }

        override fun run() {
            if (!current()) return
            var delay = 1000L
            try {
                val now = android.os.SystemClock.uptimeMillis()
                val elapsed = android.os.SystemClock.elapsedRealtime()
                if (elapsed - lastSample > 2500) {
                    nextScan = 0
                    baseline = null
                    restoreUntil = 0
                }
                if (now >= nextScan) scan(now)
                if (outputs.isNotEmpty()) {
                    sample(now)
                    delay = 50
                }
                lastSample = elapsed
                lastOk = now
                failure = false
                status = (if (outputs.isEmpty()) "Ожидание Bluetooth" else "Bluetooth подключён") +
                    if (registered) "" else " · резервный опрос"
            } catch (e: Exception) {
                if (!failure) note("Сбой аудио, повтор через 1 с")
                failure = true
                status = "Ошибка аудио, повторяем"
                nextScan = 0
                baseline = null
                restoreUntil = 0
            } finally {
                if (current()) handler.postDelayed(this, delay)
            }
        }

        private fun sample(now: Long) {
            val stream = AudioManager.STREAM_MUSIC
            val level = audio.getStreamVolume(stream)
            if (!current()) return
            val previous = baseline
            if (restoreUntil != 0L) {
                if (level == previous) restoreUntil = 0
                else if (now >= restoreUntil) {
                    note("Громкость не восстановлена")
                    baseline = level
                    restoreUntil = 0
                }
                return
            }
            if (previous == null || previous == level || !shouldConvertInCurrentApp()) {
                baseline = level
                return
            }
            val up = level > previous
            val target = activePackageName
            val input = "STREAM_MUSIC " + if (up) "↑" else "↓"
            note(input)
            prefs.edit().putString("last_input", input).apply()
            try {
                audio.setStreamVolume(stream, previous, 0)
                restoreUntil = now + 180
            } catch (e: Exception) {
                baseline = level
                note("Ошибка возврата громкости")
            }
            mainHandler.post {
                if (current() && target == activePackageName && shouldConvertInCurrentApp()) {
                    showSwipeTrail(if (prefs.getBoolean("reverse_direction", false)) !up else up)
                    performScroll(up, "Наушники")
                } else note("Смена приложения или режима")
            }
        }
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
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0)
            note("KeyEvent " + (if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) "↑" else "↓") +
                if (event.device?.isVirtual == true) " · виртуальная" else " · источник не установлен")
        refreshActivePackageFromWindow()
        val phoneMode = prefs.getBoolean("enabled", false)
        val headphoneMode = prefs.getBoolean("headphones_enabled", false) && !phoneMode

        // Consume volume keys in headphone mode to prevent Android's system volume panel.
        if (headphoneMode) {
            if (!shouldConvertInCurrentApp()) return false
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
                prefs.edit().putString(
                    "last_input",
                    "KeyEvent: громкость " + if (up) "вверх" else "вниз"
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

    private var busy = false
    private var pending: (() -> Unit)? = null
    private var token = 0L
    private fun finish(id: Long, result: String) {
        if (id != token || !busy) return
        note(result)
        busy = false
        val next = pending
        pending = null
        next?.invoke()
    }

    private fun performScroll(up: Boolean, source: String) {
        if (busy) {
            val target = activePackageName
            pending = {
                if (target == activePackageName && shouldConvertInCurrentApp() &&
                    (if (source == "Телефон") prefs.getBoolean("enabled", false) else wanted()))
                    performScroll(up, source)
            }
            return
        }
        busy = true
        val id = ++token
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
                    if (id != token || !busy) return
                        prefs.edit().putString("last_gesture", "$source: свайп выполнен").apply()
                    finish(id, "Свайп выполнен")
                    }
                    override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (id != token || !busy) return
                        prefs.edit().putString("last_gesture", "$source: Android отменил свайп").apply()
                    finish(id, "Свайп отменён")
                    }
                },
                mainHandler
            )
            if (!accepted) {
                prefs.edit().putString("last_gesture", "$source: Android отклонил свайп").apply()
                finish(id, "Свайп отклонён")
            } else {
                mainHandler.postDelayed({ finish(id, "Нет ответа на жест") }, durationMs + 900L)
                prefs.edit().putString("last_gesture", "$source: команда отправлена").apply()
            }
        } catch (e: Exception) {
            finish(id, "Ошибка свайпа")
            Log.e("VolumeScroll", "Gesture dispatch failed", e)
            prefs.edit().putString(
                "last_gesture",
                "$source: ошибка " + e.javaClass.simpleName
            ).apply()
        }
    }
}




