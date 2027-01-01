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
import android.widget.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }
    private var tab = 0
    private var bg = 0
    private var surface = 0
    private var alt = 0
    private var ink = 0
    private var muted = 0
    private var accent = 0
    private var border = 0
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab") ?: 0
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("tab", tab)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) render()
    }

    private fun palette() {
        val dark = when (prefs.getString("theme_mode", "dark")) {
            "dark" -> true
            "light" -> false
            else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        if (dark) {
            bg = 0xFF050505.toInt(); surface = 0xFF131414.toInt(); alt = 0xFF242626.toInt()
            ink = 0xFFF4F6F5.toInt(); muted = 0xFFADB5B4.toInt(); accent = 0xFF58E1C5.toInt(); border = 0xFF303434.toInt()
        } else {
            bg = 0xFFF2F5F4.toInt(); surface = 0xFFFFFFFF.toInt(); alt = 0xFFE5ECE9.toInt()
            ink = 0xFF142522.toInt(); muted = 0xFF536660.toInt(); accent = 0xFF007D68.toInt(); border = 0xFFD4DFDB.toInt()
        }
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = if (dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            (if (android.os.Build.VERSION.SDK_INT >= 26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
    }

    private fun render() {
        palette()
        root = column().apply {
            setBackgroundColor(bg)
            setOnApplyWindowInsetsListener { view, insets ->
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                }
                insets
            }
        }
        val page = column().apply { setPadding(d(16), d(14), d(16), d(20)) }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(page) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        when (tab) {
            0 -> home(page)
            1 -> statistics(page)
            else -> about(page)
        }
        val nav = row().apply {
            setBackgroundColor(surface)
            setPadding(d(8), d(8), d(8), d(8))
        }
        listOf("home" to "Главная", "stats" to "Статистика", "info" to "О приложении").forEachIndexed { index, item ->
            val itemView = column().apply {
                gravity = Gravity.CENTER
                setPadding(d(2), d(5), d(2), d(5))
                addView(Glyph(this@MainActivity, item.first, if (tab == index) accent else muted), LinearLayout.LayoutParams(d(26), d(26)))
                gap(this, 4)
                addView(label(item.second, 13f, if (tab == index) accent else muted, tab == index).apply { gravity = Gravity.CENTER })
                setOnClickListener { tab = index; render() }
            }
            nav.addView(itemView, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(nav)
        setContentView(root)
    }

    private fun icon(kind: String, color: Int = ink, size: Int = 24) =
        Glyph(this, kind, color).apply { layoutParams = LinearLayout.LayoutParams(d(size), d(size)) }

    private fun home(page: LinearLayout) {
        val header = row()
        header.addView(icon("brand", accent, 42))
        gap(header, 12, true)
        header.addView(column().apply {
            addView(label("VOLUMESCROLL", 23f, ink, true))
            addView(label("v${BuildConfig.VERSION_NAME}", 15f, muted))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(icon("settings", ink, 28).apply {
            contentDescription = "Настройки"
            setOnClickListener { tab = 2; render() }
        })
        page.addView(header); gap(page, 18)
        val service = serviceEnabled() && VolumeAccessibilityService.connected()
        val phone = prefs.getBoolean("enabled", false)
        val headphones = prefs.getBoolean("headphones_enabled", false)
        val active = service && (phone || headphones)
        val status = card()
        val statusRow = row()
        statusRow.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = shape(if (active) accent else alt, if (active) accent else border)
            addView(icon(if (active) "check" else "info", if (active) bg else muted, 24))
        }, LinearLayout.LayoutParams(d(42), d(42)))
        gap(statusRow, 14, true)
        statusRow.addView(column().apply {
            addView(label(if (active) "Служба активна" else if (service) "Служба подключена" else "Настройка службы", 17f, ink, true))
            addView(label(if (active) "Режим прокрутки включён" else if (service) "Выбери режим управления" else "Открой специальные возможности", 14f, muted))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        gap(statusRow, 8, true)
        statusRow.addView(PillSwitch(this, active, accent, alt).apply {
            contentDescription = "Включить прокрутку"
            setOnClickListener {
                if (!service) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                else {
                    prefs.edit().putBoolean("enabled", !active && !headphones)
                        .putBoolean("headphones_enabled", !active && headphones).apply()
                    render()
                }
            }
        }, LinearLayout.LayoutParams(d(50), d(30)))
        status.addView(statusRow)
        if (!service) status.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        page.addView(status); gap(page, 18)
        val modeHeading = row()
        modeHeading.addView(icon("sliders", ink, 25)); gap(modeHeading, 12, true)
        modeHeading.addView(label("Режим управления", 19f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        modeHeading.addView(icon("info", muted, 22).apply {
            contentDescription = "О режимах"
            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity).setTitle("Режим управления")
                    .setMessage("Выбери кнопки телефона или совместимые наушники. Одновременно работает один режим.")
                    .setPositiveButton("Понятно", null).show()
            }
        })
        page.addView(modeHeading); gap(page, 10)
        val modes = row()
        modes.addView(modeCard("phone", "Кнопки телефона", "Прокрутка с кнопок телефона", phone) { selectMode(false) }, LinearLayout.LayoutParams(0, -2, 1f))
        gap(modes, 9, true)
        modes.addView(modeCard("headphones", "Наушники", "Прокрутка с наушников", headphones) { selectMode(true) }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(modes); gap(page, 16)
        val settings = card()
        val heading = row()
        heading.addView(icon("sliders", accent, 22)); gap(heading, 10, true)
        heading.addView(label("Настройки свайпа", 18f, ink, true))
        settings.addView(heading); gap(settings, 12)
        slider(settings, "Длительность свайпа", "swipe_duration_ms", 260, 100, 600, " мс")
        gap(settings, 10)
        slider(settings, "Длина свайпа", "swipe_length_percent", 44, 20, 70, "%")
        gap(settings, 8)
        settingToggle(settings, "reverse", "Направление: обратное", "Направление: обычное", "reverse_direction", false)
        settingToggle(settings, "sliders", "Анимация следа свайпа", "Анимация следа свайпа", "swipe_animation_enabled", true)
        gap(settings, 10)
        settings.addView(button("⟳   Сбросить настройки") {
            prefs.edit().putInt("swipe_duration_ms", 260).putInt("swipe_length_percent", 44)
                .putBoolean("reverse_direction", false).putBoolean("swipe_animation_enabled", true).apply()
            render()
        })
        page.addView(settings); gap(page, 16)
        val rules = card()
        val rulesRow = row()
        rulesRow.addView(icon("grid", accent, 30)); gap(rulesRow, 12, true)
        rulesRow.addView(column().apply {
            addView(label("Правила приложений", 17f, ink, true))
            addView(label("Управляй работой VolumeScroll в выбранных приложениях", 14f, muted))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        rulesRow.addView(icon("chevron", ink, 19))
        rules.addView(rulesRow)
        rules.setOnClickListener { startActivity(Intent(this, ExcludedAppsActivity::class.java)) }
        page.addView(rules)
    }
    private fun settingToggle(parent: LinearLayout, symbol: String, on: String, off: String, key: String, default: Boolean) {
        val row = row().apply { setPadding(0, d(7), 0, d(7)) }
        val checked = prefs.getBoolean(key, default)
        row.addView(icon(symbol, muted, 22)); gap(row, 10, true)
        val caption = label(if (checked) on else off, 15f, ink)
        row.addView(caption, LinearLayout.LayoutParams(0, -2, 1f))
        val pill = PillSwitch(this, checked, accent, alt)
        row.addView(pill, LinearLayout.LayoutParams(d(42), d(24)))
        row.setOnClickListener {
            val next = !pill.checked
            pill.checked = next
            caption.text = if (next) on else off
            prefs.edit().putBoolean(key, next).apply()
        }
        parent.addView(row)
    }
    private fun selectMode(headphones: Boolean) {
        if (!serviceEnabled()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        prefs.edit().putBoolean("enabled", !headphones).putBoolean("headphones_enabled", headphones).apply()
        render()
    }

    private fun modeCard(symbol: String, title: String, description: String, selected: Boolean, action: () -> Unit) =
        card().apply {
            background = shape(surface, if (selected) accent else border, if (selected) 2 else 1)
            minimumHeight = d(140)
            val top = row()
            top.addView(icon(symbol, if (selected) accent else ink, 25))
            top.addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 1, 1f))
            top.addView(icon(if (selected) "selected" else "circle", if (selected) accent else muted, 22))
            addView(top)
            gap(this, 10)
            addView(label(title, 16f, ink, true))
            gap(this, 3)
            addView(label(description, 13f, muted))
            setOnClickListener { action() }
        }
    private fun slider(parent: LinearLayout, title: String, key: String, default: Int, min: Int, max: Int, unit: String) {
        val value = prefs.getInt(key, default).coerceIn(min, max)
        val row = row()
        row.addView(icon(if (key == "swipe_duration_ms") "clock" else "length", muted, 22))
        gap(row, 10, true)
        row.addView(label(title, 15f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        val caption = label("$value$unit", 14f, ink, true).apply {
            background = shape(alt, border)
            setPadding(d(10), d(5), d(10), d(5))
        }
        row.addView(caption)
        parent.addView(row)
        parent.addView(SeekBar(this).apply {
            maxProgressTintList()
            this.max = max - min
            progress = value - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    caption.text = "${min + progress}$unit"
                    if (fromUser) prefs.edit().putInt(key, min + progress).apply()
                }
                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
    }
    private fun SeekBar.maxProgressTintList() {
        progressTintList = ColorStateList.valueOf(accent)
        thumbTintList = ColorStateList.valueOf(accent)
    }

    private fun statistics(page: LinearLayout) {
        page.addView(label("Статистика", 26f, ink, true)); gap(page, 16)
        val details = card()
        details.addView(label("Диагностика", 18f, ink, true)); gap(details, 10)
        details.addView(label("Специальные возможности: " + if (serviceEnabled()) "включены" else "выключены", 14f, muted))
        details.addView(label("Служба: " + if (VolumeAccessibilityService.connected()) "подключена" else "нет связи", 14f, muted))
        details.addView(label("Режим: " + when {
            prefs.getBoolean("enabled", false) -> "кнопки телефона"
            prefs.getBoolean("headphones_enabled", false) -> "наушники"
            else -> "выключен"
        }, 14f, muted))
        gap(details, 12)
        details.addView(label("Последнее действие: " + prefs.getString("last_input", "Ещё не было"), 14f, ink))
        details.addView(label("Результат жеста: " + prefs.getString("last_gesture", "Ещё не было"), 14f, ink))
        if (serviceEnabled() && VolumeAccessibilityService.connected()) {
            details.addView(label(VolumeAccessibilityService.status(), 14f, ink))
            gap(details, 10)
            details.addView(button("Восстановить работу") {
                VolumeAccessibilityService.recover()
                details.postDelayed({ if (!isFinishing && !isDestroyed) render() }, 350)
            })
        } else {
            details.addView(label(if (serviceEnabled()) "Android пока не подключил службу. Проверь её в настройках." else "Включи службу Volume Scroll Test в специальных возможностях.", 14f, ink))
            details.addView(button("Специальные возможности") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        }
        gap(details, 12)
        details.addView(button("Обновить состояние") { render() })
        gap(details, 12)
        details.addView(label("Журнал сеанса", 17f, ink, true))
        details.addView(label("KeyEvent — кнопка. STREAM_MUSIC — уже изменённая громкость. Источник изменения Android не сообщает.", 13f, muted))
        gap(details, 8)
        details.addView(label(VolumeAccessibilityService.journal().ifEmpty { "Нет событий" }, 14f, ink))
        page.addView(details)
    }

    private fun about(page: LinearLayout) {
        page.addView(label("О приложении", 26f, ink, true)); gap(page, 16)
        val info = card()
        info.addView(label("VolumeScroll", 20f, ink, true))
        info.addView(label("Версия ${BuildConfig.VERSION_NAME}", 14f, muted))
        info.addView(label("Прокрутка с помощью кнопок громкости и совместимых наушников.", 14f, muted))
        page.addView(info); gap(page, 16)
        val theme = card()
        theme.addView(label("Тема приложения", 18f, ink, true)); gap(theme, 10)
        listOf("Системная" to "system", "Светлая" to "light", "Тёмная" to "dark").forEach { (name, value) ->
            theme.addView(button(name + if (prefs.getString("theme_mode", "dark") == value) " ✓" else "") {
                prefs.edit().putString("theme_mode", value).apply(); render()
            })
            gap(theme, 6)
        }
        page.addView(theme); gap(page, 12)
        page.addView(button("Настроить специальные возможности") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
    }

    private fun serviceEnabled(): Boolean {
        val expected = ComponentName(this, VolumeAccessibilityService::class.java)
        return Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            .split(':').any { ComponentName.unflattenFromString(it) == expected }
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun card() = column().apply {
        background = shape(surface, border)
        setPadding(d(14), d(14), d(14), d(14))
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun button(caption: String, action: () -> Unit) = label(caption, 14f, accent, true).apply {
        gravity = Gravity.CENTER; background = shape(alt, border)
        setPadding(d(10), d(11), d(10), d(11)); setOnClickListener { action() }
    }
    private fun shape(color: Int, line: Int, width: Int = 1) = GradientDrawable().apply {
        setColor(color); cornerRadius = d(17).toFloat(); setStroke(d(width), line)
    }
    private fun gap(parent: LinearLayout, size: Int, horizontal: Boolean = false) {
        parent.addView(View(this), LinearLayout.LayoutParams(if (horizontal) d(size) else 1, if (horizontal) 1 else d(size)))
    }
    private fun d(n: Int) = (n * resources.displayMetrics.density).toInt()
}








