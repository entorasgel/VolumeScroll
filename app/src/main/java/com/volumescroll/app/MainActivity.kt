package com.volumescroll.app

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var toggle: Switch
    private lateinit var headphoneToggle: Switch
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var statusDot: View
    private lateinit var diagnosticText: TextView
    private lateinit var themeButtons: List<TextView>
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }
    private val themeMode: String get() = prefs.getString("theme_mode", "system") ?: "system"

    private var bg = 0xFF000000.toInt()
    private var surface = 0xFF0B0B0B.toInt()
    private var surfaceAlt = 0xFF151515.toInt()
    private var text = 0xFFF4F6FA.toInt()
    private var muted = 0xFFA8B3C2.toInt()
    private var accent = 0xFF8BFFDB.toInt()
    private var stroke = 0xFF292929.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme()
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(26))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bg)
            addView(page)
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandMark = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher_foreground)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
            addView(label("VOLUME", 11f, accent, true, 1.8f))
            addView(label("SCROLL", 19f, text, true))
        }
        top.addView(brandMark)
        top.addView(brandText)
        page.addView(top)
        page.addView(space(26))

        page.addView(label("Прокрутка\nбез касаний.", 31f, text, true))
        page.addView(space(9))
        page.addView(label("Выбери удобный способ управления лентой: кнопками телефона или сенсорной панелью наушников.", 15f, muted))
        page.addView(space(24))

        val controlCard = card()
        controlCard.addView(rowOf(
            label("УПРАВЛЕНИЕ", 11f, muted, true, 1.2f),
            label("ВЫБОР РЕЖИМА", 11f, muted, true)
        ))
        controlCard.addView(space(18))
        val toggleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val toggleCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        toggleCopy.addView(label("Volume Scroll", 20f, text, true))
        toggleCopy.addView(space(4))
        toggleCopy.addView(label("Включить прокрутку", 13f, muted))
        toggle = Switch(this).apply {
            text = ""
            textSize = 15f
            buttonTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            trackTintList = ColorStateList.valueOf(if (isChecked) accent else muted)
        }
        toggleRow.addView(toggleCopy)
        toggleRow.addView(toggle)
        controlCard.addView(toggleRow)
        controlCard.addView(space(16))
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(surfaceAlt, 12)
            setPadding(dp(12), dp(11), dp(12), dp(11))
        }
        statusDot = View(this).apply {
            background = rounded(0xFFFFB45C.toInt(), 50)
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8))
        }
        val statusCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        statusTitle = label("Проверяем службу…", 13f, text, true)
        statusDetail = label("Состояние специальных возможностей", 11f, muted)
        statusCopy.addView(statusTitle)
        statusCopy.addView(space(3))
        statusCopy.addView(statusDetail)
        statusRow.addView(statusDot)
        statusRow.addView(statusCopy)
        page.addView(controlCard)
        page.addView(space(12))
        val statusCard = card()
        statusCard.addView(statusRow)
        page.addView(statusCard)
        page.addView(space(14))

        val headphoneCard = card()
        headphoneCard.addView(label("УПРАВЛЕНИЕ С НАУШНИКОВ", 11f, muted, true, 1.2f))
        headphoneCard.addView(space(13))
        val headphoneRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val headphoneCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        headphoneCopy.addView(label("Bluetooth-наушники", 17f, text, true))
        headphoneCopy.addView(space(4))
        headphoneCopy.addView(label("Преобразовывать изменение громкости в свайп", 12f, muted))
        headphoneToggle = Switch(this).apply {
            text = ""
            buttonTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
        }
        headphoneRow.addView(headphoneCopy)
        headphoneRow.addView(headphoneToggle)
        headphoneCard.addView(headphoneRow)
        headphoneCard.addView(space(9))
        headphoneCard.addView(label("Для Bluetooth-наушников важно, чтобы изменение громкости передавалось на телефон. Приложение преобразует его в свайп и возвращает прежний уровень громкости.", 11f, muted))
        page.addView(headphoneCard)
        page.addView(space(14))

        val diagnosticCard = card()
        diagnosticCard.addView(label("ДИАГНОСТИКА", 11f, muted, true, 1.2f))
        diagnosticCard.addView(space(10))
        diagnosticText = label("Диагностика появится после проверки", 11f, muted)
        diagnosticCard.addView(diagnosticText)
        diagnosticCard.addView(space(12))
        val refreshButton = TextView(this).apply {
            text = "Обновить состояние"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(accent)
            background = rounded(surfaceAlt, 11)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setOnClickListener { updateStatus() }
        }
        diagnosticCard.addView(refreshButton)
        page.addView(diagnosticCard)
        page.addView(space(18))

        val setupCard = card()
        setupCard.addView(label("ПОДКЛЮЧЕНИЕ", 11f, muted, true, 1.2f))
        setupCard.addView(space(12))
        setupCard.addView(label("Три шага до начала работы", 15f, text, true))
        setupCard.addView(space(12))
        setupCard.addView(label("01  Разреши службу Volume Scroll в специальных возможностях.", 13f, text))
        setupCard.addView(space(8))
        setupCard.addView(label("02  Вернись сюда — приложение автоматически обновит статус службы.", 13f, muted))
        setupCard.addView(space(8))
        setupCard.addView(label("03  Включи один из режимов управления выше.", 13f, muted))
        setupCard.addView(space(15))
        val settingsButton = TextView(this).apply {
            text = "Шаг 1 · Открыть специальные возможности  →"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(bg)
            background = rounded(accent, 13)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        setupCard.addView(settingsButton)
        page.addView(setupCard)
        page.addView(space(22))

        val exclusionsCard = card()
        exclusionsCard.addView(label("ПРАВИЛА ПРИЛОЖЕНИЙ", 11f, muted, true, 1.2f))
        exclusionsCard.addView(space(8))
        exclusionsCard.addView(label("Настрой, в каких приложениях VolumeScroll должен выполнять прокрутку.", 12f, muted))
        exclusionsCard.addView(space(12))
        val exclusionsButton = TextView(this).apply {
            text = "Настроить правила приложений  →"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(bg)
            background = rounded(accent, 13)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            setOnClickListener { startActivity(Intent(this@MainActivity, ExcludedAppsActivity::class.java)) }
        }
        exclusionsCard.addView(exclusionsButton)
        page.addView(exclusionsCard)
        page.addView(space(14))

        val settingsCard = card()
        settingsCard.addView(label("НАСТРОЙКИ СВАЙПА", 11f, muted, true, 1.2f))
        settingsCard.addView(space(12))
        val animationSwitch = Switch(this).apply {
            text = "Анимация следа свайпа"
            textSize = 14f
            isChecked = prefs.getBoolean("swipe_animation_enabled", true)
            thumbTintList = ColorStateList.valueOf(accent)
            trackTintList = ColorStateList.valueOf(muted)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("swipe_animation_enabled", checked).apply()
            }
        }
        settingsCard.addView(animationSwitch)
        settingsCard.addView(space(4))
        settingsCard.addView(label("Показывать короткий светящийся след при каждом преобразованном нажатии громкости.", 11f, muted))
        settingsCard.addView(space(14))

        val durationValue = label("", 13f, accent, true)
        settingsCard.addView(rowOf(label("Скорость свайпа", 14f, text, true), durationValue))
        settingsCard.addView(space(5))
        settingsCard.addView(label("Меньше значение — быстрее жест", 11f, muted))
        val durationSeek = SeekBar(this).apply {
            max = 500
            progress = (prefs.getInt("swipe_duration_ms", 260) - 100).coerceIn(0, 500)
        }
        durationValue.text = "${100 + durationSeek.progress} мс"
        durationSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 100 + progress
                durationValue.text = "$value мс"
                if (fromUser) prefs.edit().putInt("swipe_duration_ms", value).apply()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        settingsCard.addView(durationSeek)
        settingsCard.addView(space(12))

        val lengthValue = label("", 13f, accent, true)
        settingsCard.addView(rowOf(label("Длина жеста", 14f, text, true), lengthValue))
        settingsCard.addView(space(5))
        settingsCard.addView(label("Доля высоты экрана, которую проходит свайп", 11f, muted))
        val lengthSeek = SeekBar(this).apply {
            max = 50
            progress = (prefs.getInt("swipe_length_percent", 44) - 20).coerceIn(0, 50)
        }
        lengthValue.text = "${20 + lengthSeek.progress}% высоты экрана"
        lengthSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 20 + progress
                lengthValue.text = "$value% высоты экрана"
                if (fromUser) prefs.edit().putInt("swipe_length_percent", value).apply()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        settingsCard.addView(lengthSeek)
        settingsCard.addView(space(10))

        val reverseSwitch = Switch(this).apply {
            text = "Обратное направление"
            textSize = 14f
            isChecked = prefs.getBoolean("reverse_direction", false)
            thumbTintList = ColorStateList.valueOf(accent)
            trackTintList = ColorStateList.valueOf(muted)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("reverse_direction", checked).apply()
            }
        }
        settingsCard.addView(reverseSwitch)
        settingsCard.addView(space(12))
        val resetButton = TextView(this).apply {
            text = "Вернуть значения по умолчанию"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(accent)
            background = rounded(surfaceAlt, 11)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener {
                prefs.edit()
                    .putInt("swipe_duration_ms", 260)
                    .putInt("swipe_length_percent", 44)
                    .putBoolean("reverse_direction", false)
                    .apply()
                durationSeek.progress = 160
                lengthSeek.progress = 24
                reverseSwitch.isChecked = false
            }
        }
        settingsCard.addView(resetButton)
        page.addView(settingsCard)
        page.addView(space(18))

        page.addView(label("КАК ЭТО РАБОТАЕТ", 11f, muted, true, 1.2f))
        page.addView(space(10))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionCard("＋", "Громкость +", "Свайп вверх"), LinearLayout.LayoutParams(0, -2, 1f))
        val spacer = View(this)
        actions.addView(spacer, LinearLayout.LayoutParams(dp(10), 1))
        actions.addView(actionCard("－", "Громкость −", "Свайп вниз"), LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(actions)
        page.addView(space(24))

        val themeCard = card()
        themeCard.addView(label("ВНЕШНИЙ ВИД", 11f, muted, true, 1.2f))
        themeCard.addView(space(12))
        themeCard.addView(label("Тема приложения", 15f, text, true))
        themeCard.addView(space(11))
        val themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(surfaceAlt, 13)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        themeButtons = listOf(
            themeButton("Системная", "system"),
            themeButton("Светлая", "light"),
            themeButton("Тёмная", "dark")
        )
        themeButtons.forEach { themeRow.addView(it, LinearLayout.LayoutParams(0, dp(40), 1f)) }
        themeCard.addView(themeRow)
        page.addView(themeCard)
        page.addView(space(20))
        page.addView(label("Volume Scroll  •  версия ${BuildConfig.VERSION_NAME}", 11f, muted).apply { gravity = Gravity.CENTER })
        setContentView(scroll)

        toggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("enabled", checked).putBoolean("headphones_enabled", false).apply()
            updateStatus()
        }
        headphoneToggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("headphones_enabled", checked).putBoolean("enabled", false).apply()
            updateStatus()
        }
        if (prefs.getBoolean("enabled", false) && prefs.getBoolean("headphones_enabled", false)) {
            prefs.edit().putBoolean("headphones_enabled", false).apply()
        }
        updateStatus()
        updateThemeButtons()
    }

    private fun applySavedTheme() {
        val dark = when (themeMode) {
            "dark" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        if (dark) {
            setTheme(R.style.AppTheme)
            bg = 0xFF000000.toInt(); surface = 0xFF0B0B0B.toInt(); surfaceAlt = 0xFF151515.toInt()
            text = 0xFFF7F9FC.toInt(); muted = 0xFFA8B3C2.toInt(); accent = 0xFF8BFFDB.toInt(); stroke = 0xFF292929.toInt()
        } else {
            setTheme(R.style.AppTheme_Light)
            bg = 0xFFF4F6F8.toInt(); surface = 0xFFFFFFFF.toInt(); surfaceAlt = 0xFFEEF1F4.toInt()
            text = 0xFF17212B.toInt(); muted = 0xFF667382.toInt(); accent = 0xFF087F68.toInt(); stroke = 0xFFDCE2E8.toInt()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::toggle.isInitialized) updateStatus()
    }

    private fun updateStatus() {
        val serviceEnabled = isAccessibilityServiceEnabled()
        val active = prefs.getBoolean("enabled", false)
        val headphonesActive = prefs.getBoolean("headphones_enabled", false)
        statusTitle.text = when {
            !serviceEnabled -> "Требуется настройка службы"
            active || headphonesActive -> "Прокрутка активна"
            else -> "Приложение готово к работе"
        }
        val headphoneState = prefs.getString("headphone_state", "") ?: ""
        val bluetoothSummary = when {
            !headphonesActive -> ""
            headphoneState.contains("подключены", ignoreCase = true) -> " · Bluetooth подключён"
            else -> " · ожидание наушников"
        }
        statusDetail.text = when {
            !serviceEnabled -> "Шаг 1: активируй службу в специальных возможностях"
            active -> "Управление кнопками телефона включено"
            headphonesActive -> "Управление с наушников включено$bluetoothSummary"
            else -> "Служба готова · выбери способ управления"
        }
        statusDot.background = rounded(
            when { !serviceEnabled -> 0xFFFFB45C.toInt(); active || headphonesActive -> accent; else -> muted }, 50
        )
        if (::diagnosticText.isInitialized) {
            val running = prefs.getBoolean("service_connected", false)
            val input = prefs.getString("last_input", "Нажатий ещё не было") ?: "Нажатий ещё не было"
            val gesture = prefs.getString("last_gesture", "Свайп ещё не отправлялся") ?: "Свайп ещё не отправлялся"
            val headphones = prefs.getString("headphone_state", "Проверка Bluetooth ещё не выполнялась") ?: "Проверка Bluetooth ещё не выполнялась"
            diagnosticText.text = "Диагностика: служба " + (if (running) "запущена" else "не запущена") +
                "\nРежим кнопок: " + (if (active) "включён" else "выключен") +
                "\nРежим наушников: " + (if (headphonesActive) "включён" else "выключен") +
                "\nПоследнее действие: $input" +
                "\nРезультат жеста: $gesture" +
                "\nНаушники: $headphones"
        }
        toggle.setOnCheckedChangeListener(null)
        toggle.isEnabled = serviceEnabled
        toggle.isChecked = serviceEnabled && active
        toggle.thumbTintList = ColorStateList.valueOf(if (active) accent else muted)
        toggle.trackTintList = ColorStateList.valueOf(if (active) accent else muted)
        toggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("enabled", checked).putBoolean("headphones_enabled", false).apply()
            updateStatus()
        }
        if (::headphoneToggle.isInitialized) {
            headphoneToggle.setOnCheckedChangeListener(null)
            headphoneToggle.isEnabled = serviceEnabled
            headphoneToggle.isChecked = serviceEnabled && headphonesActive
            headphoneToggle.thumbTintList = ColorStateList.valueOf(if (headphonesActive) accent else muted)
            headphoneToggle.trackTintList = ColorStateList.valueOf(if (headphonesActive) accent else muted)
            headphoneToggle.setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("headphones_enabled", checked).putBoolean("enabled", false).apply()
                updateStatus()
            }
        }
        if (!serviceEnabled && active) prefs.edit().putBoolean("enabled", false).apply()
        if (!serviceEnabled && headphonesActive) prefs.edit().putBoolean("headphones_enabled", false).apply()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(this, VolumeAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return enabled.split(':').any {
            val component = ComponentName.unflattenFromString(it)
            component?.packageName == expected.packageName && component.className == expected.className
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(17), dp(17), dp(17))
        background = rounded(surface, 19, stroke)
    }

    private fun actionCard(symbol: String, title: String, subtitle: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(14), dp(10), dp(14))
        background = rounded(surface, 17, stroke)
        addView(label(symbol, 25f, accent, true))
        addView(space(8))
        addView(label(title, 14f, text, true))
        addView(space(3))
        addView(label(subtitle, 12f, muted))
    }

    private fun themeButton(caption: String, mode: String): TextView = TextView(this).apply {
        text = caption
        textSize = 12f
        gravity = Gravity.CENTER
        setOnClickListener {
            if (themeMode != mode) {
                prefs.edit().putString("theme_mode", mode).apply()
                recreate()
            }
        }
    }

    private fun updateThemeButtons() {
        themeButtons.forEachIndexed { index, button ->
            val mode = listOf("system", "light", "dark")[index]
            val selected = themeMode == mode
            button.setTextColor(if (selected) bg else muted)
            button.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            button.background = if (selected) rounded(accent, 10) else rounded(surfaceAlt, 10)
        }
    }

    private fun rowOf(left: View, right: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        addView(right)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false, spacing: Float = 0f) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            letterSpacing = spacing / 100f
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun rounded(color: Int, radius: Int, border: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (border != null) setStroke(dp(1), border)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
