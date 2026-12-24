package com.volumescroll.app

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }
    private val bg = 0xFF000000.toInt()
    private val surface = 0xFF121212.toInt()
    private val surfaceAlt = 0xFF1B1B1B.toInt()
    private val textColor = 0xFFF5F5F5.toInt()
    private val muted = 0xFF9A9A9A.toInt()
    private val accent = 0xFF75E0C1.toInt()
    private val stroke = 0xFF292929.toInt()

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var statusDot: View
    private lateinit var diagnosticText: TextView
    private lateinit var toggle: Switch
    private lateinit var headphoneToggle: Switch
    private var currentTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildShell()
        showTab(0)
    }

    override fun onResume() {
        super.onResume()
        if (::toggle.isInitialized) updateStatus()
    }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(14), dp(22), dp(12))
        }
        header.addView(label("VOLUME SCROLL", 19f, textColor, true, 1.1f))
        header.addView(space(3))
        header.addView(label("версия ${BuildConfig.VERSION_NAME}", 12f, muted))
        root.addView(header)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(bg)
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(22))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(surface, 0, stroke)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        listOf("Главная", "Свайп", "О приложении").forEachIndexed { index, title ->
            val item = TextView(this).apply {
                text = title
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(10), dp(4), dp(10))
                setOnClickListener { showTab(index) }
                tag = index
            }
            nav.addView(item, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
        root.addView(nav)
        setContentView(root)
        updateNav()
    }

    private fun showTab(tab: Int) {
        currentTab = tab
        content.removeAllViews()
        when (tab) {
            0 -> renderHome()
            1 -> renderSwipeSettings()
            else -> renderAbout()
        }
        updateNav()
    }

    private fun updateNav() {
        if (!::root.isInitialized) return
        val nav = root.getChildAt(2) as? LinearLayout ?: return
        for (i in 0 until nav.childCount) {
            val item = nav.getChildAt(i) as TextView
            val selected = (item.tag as Int) == currentTab
            item.setTextColor(if (selected) accent else muted)
            item.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            item.background = if (selected) rounded(surfaceAlt, 12) else rounded(bg, 12)
        }
    }

    private fun renderHome() {
        content.addView(label("Прокрутка без касаний.", 27f, textColor, true))
        content.addView(space(7))
        content.addView(label("Управляй лентой кнопками телефона или сенсорной панелью наушников.", 14f, muted))
        content.addView(space(18))

        val status = card()
        val statusRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        statusDot = View(this).apply { background = rounded(muted, 50); layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)) }
        val statusCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        statusTitle = label("Проверяем службу…", 16f, textColor, true)
        statusDetail = label("Состояние специальных возможностей", 12f, muted)
        statusCopy.addView(statusTitle); statusCopy.addView(space(4)); statusCopy.addView(statusDetail)
        statusRow.addView(statusDot); statusRow.addView(statusCopy)
        status.addView(statusRow)
        content.addView(status)
        content.addView(space(12))

        val modes = card()
        modes.addView(sectionTitle("РЕЖИМ УПРАВЛЕНИЯ"))
        modes.addView(space(12))
        toggle = Switch(this).apply {
            text = "Кнопки телефона"
            textSize = 15f
            setTextColor(textColor)
            buttonTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
        }
        headphoneToggle = Switch(this).apply {
            text = "Сенсорная панель наушников"
            textSize = 15f
            setTextColor(textColor)
            buttonTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
        }
        modes.addView(toggle); modes.addView(space(8)); modes.addView(headphoneToggle)
        modes.addView(space(10))
        modes.addView(label("Режимы взаимоисключающие. Одновременно активен только один способ управления.", 12f, muted))
        content.addView(modes)
        content.addView(space(12))

        val setup = card()
        setup.addView(sectionTitle("ПЕРВЫЙ ЗАПУСК"))
        setup.addView(space(8))
        setup.addView(label("Для работы включи службу VolumeScroll в специальных возможностях Android.", 13f, muted))
        setup.addView(space(12))
        setup.addView(actionButton("Открыть специальные возможности") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        content.addView(setup)
        content.addView(space(12))

        val rules = card()
        rules.addView(sectionTitle("ПРАВИЛА ПРИЛОЖЕНИЙ"))
        rules.addView(space(7))
        rules.addView(label("Выбери приложения, в которых прокрутка должна быть отключена или разрешена.", 13f, muted))
        rules.addView(space(12))
        rules.addView(actionButton("Настроить правила приложений") {
            startActivity(Intent(this, ExcludedAppsActivity::class.java))
        })
        content.addView(rules)
        content.addView(space(12))

        val diagnostic = card()
        diagnostic.addView(sectionTitle("ДИАГНОСТИКА"))
        diagnostic.addView(space(8))
        diagnosticText = label("Проверка состояния…", 12f, muted)
        diagnostic.addView(diagnosticText)
        diagnostic.addView(space(10))
        diagnostic.addView(actionButton("Обновить состояние") { updateStatus() })
        content.addView(diagnostic)
        wireModeSwitches()
        updateStatus()
    }

    private fun renderSwipeSettings() {
        content.addView(label("Настройки свайпа", 26f, textColor, true))
        content.addView(space(6))
        content.addView(label("Настрой скорость и длину жеста. Изменения сохраняются автоматически.", 13f, muted))
        content.addView(space(18))
        val settings = card()
        val durationValue = label("", 14f, accent, true)
        settings.addView(rowOf(label("Длительность", 15f, textColor, true), durationValue))
        settings.addView(space(4))
        settings.addView(label("Меньше значение — быстрее жест", 12f, muted))
        val durationSeek = SeekBar(this).apply {
            max = 500
            progress = (prefs.getInt("swipe_duration_ms", 260) - 100).coerceIn(0, 500)
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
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
        settings.addView(durationSeek)
        settings.addView(space(20))
        val lengthValue = label("", 14f, accent, true)
        settings.addView(rowOf(label("Длина жеста", 15f, textColor, true), lengthValue))
        settings.addView(space(4))
        settings.addView(label("Доля высоты экрана, которую проходит свайп", 12f, muted))
        val lengthSeek = SeekBar(this).apply {
            max = 50
            progress = (prefs.getInt("swipe_length_percent", 44) - 20).coerceIn(0, 50)
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
        }
        lengthValue.text = "${20 + lengthSeek.progress}%"
        lengthSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 20 + progress
                lengthValue.text = "$value%"
                if (fromUser) prefs.edit().putInt("swipe_length_percent", value).apply()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        settings.addView(lengthSeek)
        settings.addView(space(14))
        val reverse = Switch(this).apply {
            text = "Обратное направление"
            textSize = 14f
            setTextColor(textColor)
            isChecked = prefs.getBoolean("reverse_direction", false)
            thumbTintList = ColorStateList.valueOf(accent)
            buttonTintList = ColorStateList.valueOf(accent)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("reverse_direction", checked).apply() }
        }
        settings.addView(reverse)
        settings.addView(space(14))
        settings.addView(actionButton("Вернуть значения по умолчанию") {
            prefs.edit().putInt("swipe_duration_ms", 260)
                .putInt("swipe_length_percent", 44)
                .putBoolean("reverse_direction", false).apply()
            showTab(1)
        })
        content.addView(settings)
        content.addView(space(12))
        val note = card()
        note.addView(sectionTitle("ПОДСКАЗКА"))
        note.addView(space(6))
        note.addView(label("По умолчанию: 260 мс, длина 44%, обратное направление выключено.", 12f, muted))
        content.addView(note)
    }

    private fun renderAbout() {
        content.addView(label("О приложении", 26f, textColor, true))
        content.addView(space(16))
        val info = card()
        info.addView(label("VOLUME SCROLL", 18f, accent, true, 1f))
        info.addView(space(6))
        info.addView(label("Версия ${BuildConfig.VERSION_NAME}", 14f, textColor, true))
        info.addView(space(10))
        info.addView(label("Преобразует изменение громкости в вертикальный свайп для прокрутки ленты.", 13f, muted))
        content.addView(info)
        content.addView(space(12))
        val help = card()
        help.addView(sectionTitle("КАК ЭТО РАБОТАЕТ"))
        help.addView(space(8))
        help.addView(label("Кнопки громкости телефона или изменение медиагромкости наушников запускают вертикальный свайп. В режиме наушников приложение восстанавливает прежний уровень медиагромкости.", 13f, muted))
        content.addView(help)
    }

    private fun wireModeSwitches() {
        toggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("enabled", checked).putBoolean("headphones_enabled", false).apply()
            updateStatus()
        }
        headphoneToggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("headphones_enabled", checked).putBoolean("enabled", false).apply()
            updateStatus()
        }
    }

    private fun updateStatus() {
        if (!::statusTitle.isInitialized || !::toggle.isInitialized) return
        val serviceEnabled = isAccessibilityServiceEnabled()
        val active = prefs.getBoolean("enabled", false)
        val headphonesActive = prefs.getBoolean("headphones_enabled", false)
        statusTitle.text = when {
            !serviceEnabled -> "Требуется настройка службы"
            active -> "Управление кнопками активно"
            headphonesActive -> "Управление с наушников активно"
            else -> "Приложение готово к работе"
        }
        val headphoneState = prefs.getString("headphone_state", "") ?: ""
        val bluetoothSummary = if (headphonesActive) {
            if (headphoneState.contains("подключены", true)) " · Bluetooth подключён" else " · ожидание наушников"
        } else ""
        statusDetail.text = when {
            !serviceEnabled -> "Включи VolumeScroll в специальных возможностях"
            active -> "Физические кнопки телефона преобразуются в свайп"
            headphonesActive -> "Сенсорная панель активна$bluetoothSummary"
            else -> "Служба готова · выбери способ управления"
        }
        statusDot.background = rounded(if (!serviceEnabled) 0xFFFFB45C.toInt() else if (active || headphonesActive) accent else muted, 50)
        if (::diagnosticText.isInitialized && currentTab == 0) {
            val running = prefs.getBoolean("service_connected", false)
            val input = prefs.getString("last_input", "Нажатий ещё не было") ?: "Нажатий ещё не было"
            val gesture = prefs.getString("last_gesture", "Свайп ещё не отправлялся") ?: "Свайп ещё не отправлялся"
            val headphones = prefs.getString("headphone_state", "Проверка Bluetooth ещё не выполнялась") ?: "Проверка Bluetooth ещё не выполнялась"
            diagnosticText.text = "Служба: ${if (running) "запущена" else "не запущена"}\nПоследнее действие: $input\nРезультат жеста: $gesture\nНаушники: $headphones"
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
        headphoneToggle.setOnCheckedChangeListener(null)
        headphoneToggle.isEnabled = serviceEnabled
        headphoneToggle.isChecked = serviceEnabled && headphonesActive
        headphoneToggle.thumbTintList = ColorStateList.valueOf(if (headphonesActive) accent else muted)
        headphoneToggle.trackTintList = ColorStateList.valueOf(if (headphonesActive) accent else muted)
        headphoneToggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("headphones_enabled", checked).putBoolean("enabled", false).apply()
            updateStatus()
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

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = rounded(surface, 18, stroke)
    }

    private fun sectionTitle(value: String) = label(value, 11f, muted, true, 1.2f)

    private fun actionButton(title: String, action: () -> Unit) = TextView(this).apply {
        text = title
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(bg)
        background = rounded(accent, 13)
        setPadding(dp(14), dp(13), dp(14), dp(13))
        setOnClickListener { action() }
    }

    private fun rowOf(left: View, right: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        addView(right)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false, spacing: Float = 0f) = TextView(this).apply {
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
