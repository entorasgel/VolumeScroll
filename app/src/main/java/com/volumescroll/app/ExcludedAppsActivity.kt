package com.volumescroll.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

class ExcludedAppsActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }
    private lateinit var listContainer: LinearLayout
    private lateinit var countLabel: TextView
    private lateinit var searchField: EditText
    private lateinit var modeGroup: RadioGroup
    private var apps: List<LaunchableApp> = emptyList()
    private val selected = mutableSetOf<String>()
    private var mode = "exclude"

    private var bg = Color.rgb(16, 19, 24)
    private var surface = Color.rgb(27, 32, 40)
    private var surfaceAlt = Color.rgb(36, 43, 53)
    private var primary = Color.WHITE
    private var muted = Color.rgb(154, 165, 180)
    private var accent = Color.rgb(117, 224, 193)
    private var border = Color.rgb(48, 57, 70)

    private data class LaunchableApp(
        val packageName: String,
        val label: String,
        val icon: android.graphics.drawable.Drawable
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme()
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = if (isLightTheme()) {
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        } else 0

        // Migrate the v1.7.0 selection without losing existing choices.
        val legacy = prefs.getStringSet("excluded_apps", emptySet()) ?: emptySet()
        val stored = prefs.getStringSet("app_rule_packages", null)
        selected.addAll(stored ?: legacy)
        if (stored == null) {
            prefs.edit().putStringSet("app_rule_packages", HashSet(selected))
                .putString("app_scope_mode", "exclude").apply()
        }
        mode = prefs.getString("app_scope_mode", "exclude") ?: "exclude"
        if (mode !in setOf("exclude", "whitelist", "all")) mode = "exclude"

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            setBackgroundColor(bg)
        }
        page.addView(label("Правила приложений", 24f, primary, true))
        page.addView(space(6))
        page.addView(label(
            "Настрой, в каких приложениях VolumeScroll должен превращать изменение громкости в прокрутку.",
            13f, muted
        ))
        page.addView(space(16))

        val modeCard = card()
        modeCard.addView(label("РЕЖИМ РАБОТЫ", 11f, muted, true))
        modeCard.addView(space(8))
        modeGroup = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        addMode("exclude", "Исключения", "Работает везде, кроме выбранных приложений")
        addMode("whitelist", "Белый список", "Работает только в выбранных приложениях")
        addMode("all", "Все приложения", "Игнорирует список и работает везде")
        modeCard.addView(modeGroup)
        page.addView(modeCard)
        page.addView(space(12))

        val selectionCard = card()
        selectionCard.addView(label("ВЫБОР ПРИЛОЖЕНИЙ", 11f, muted, true))
        selectionCard.addView(space(8))
        countLabel = label("", 12f, accent, true)
        selectionCard.addView(countLabel)
        selectionCard.addView(space(10))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(actionText("Выбрать все") {
            selected.clear()
            selected.addAll(apps.map { it.packageName })
            saveSelection()
            renderApps(searchField.text?.toString().orEmpty())
        }, LinearLayout.LayoutParams(0, dp(42), 1f))
        actions.addView(View(this), LinearLayout.LayoutParams(dp(8), 1))
        actions.addView(actionText("Снять выбор") {
            selected.clear()
            saveSelection()
            renderApps(searchField.text?.toString().orEmpty())
        }, LinearLayout.LayoutParams(0, dp(42), 1f))
        selectionCard.addView(actions)
        selectionCard.addView(space(10))

        searchField = EditText(this).apply {
            hint = "Поиск по названию"
            textSize = 14f
            setSingleLine(true)
            setTextColor(primary)
            setHintTextColor(muted)
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(surfaceAlt, 12, border)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        selectionCard.addView(searchField)
        selectionCard.addView(space(8))

        val scroll = ScrollView(this).apply { isFillViewport = false; clipToPadding = false }
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listContainer)
        selectionCard.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(selectionCard, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(space(9))
        page.addView(label("Список отсортирован по алфавиту. Выбор сохраняется автоматически.", 11f, muted))

        setContentView(page)
        loadApps()
        renderApps("")
        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderApps(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            val selectedMode = when (checkedId) {
                1001 -> "exclude"
                1002 -> "whitelist"
                1003 -> "all"
                else -> return@setOnCheckedChangeListener
            }
            if (mode != selectedMode) {
                mode = selectedMode
                prefs.edit().putString("app_scope_mode", mode).apply()
                updateCount()
            }
        }
    }

    private fun addMode(value: String, title: String, description: String) {
        val id = when (value) { "exclude" -> 1001; "whitelist" -> 1002; else -> 1003 }
        val radio = RadioButton(this).apply {
            this.id = id
            text = title
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(primary)
            buttonTintList = android.content.res.ColorStateList.valueOf(accent)
            isChecked = mode == value
            setPadding(0, dp(5), 0, dp(2))
        }
        // RadioButton must be a direct child of RadioGroup for single-choice
        // behavior and checked-change callbacks to work reliably.
        modeGroup.addView(radio)
        modeGroup.addView(label(description, 11f, muted).apply {
            setPadding(dp(32), 0, 0, dp(7))
        })
    }

    @Suppress("DEPRECATION")
    private fun loadApps() {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { resolveInfo ->
                val info = resolveInfo.activityInfo ?: return@mapNotNull null
                val appPackage = info.packageName ?: return@mapNotNull null
                if (appPackage == packageName) return@mapNotNull null
                LaunchableApp(
                    appPackage,
                    resolveInfo.loadLabel(packageManager)?.toString() ?: appPackage,
                    resolveInfo.loadIcon(packageManager)
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        val validPackages = apps.map { it.packageName }.toSet()
        selected.retainAll(validPackages)
        saveSelection()
    }

    private fun renderApps(query: String) {
        listContainer.removeAllViews()
        val filtered = apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
        updateCount()
        if (filtered.isEmpty()) {
            listContainer.addView(label("Ничего не найдено", 13f, muted).apply {
                setPadding(dp(4), dp(18), dp(4), dp(18))
            })
            return
        }
        filtered.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(9), dp(7), dp(8), dp(7))
                background = rounded(surfaceAlt, 12, border)
                isClickable = true
                isFocusable = true
            }
            val iconView = ImageView(this).apply {
                setImageDrawable(app.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            }
            val nameView = label(app.label, 14f, primary).apply {
                maxLines = 2
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) }
            }
            val checkbox = CheckBox(this).apply {
                isChecked = selected.contains(app.packageName)
                buttonTintList = android.content.res.ColorStateList.valueOf(accent)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(app.packageName) else selected.remove(app.packageName)
                    saveSelection()
                    updateCount()
                }
            }
            row.addView(iconView)
            row.addView(nameView)
            row.addView(checkbox)
            row.setOnClickListener { checkbox.isChecked = !checkbox.isChecked }
            listContainer.addView(row)
            listContainer.addView(space(5))
        }
    }

    private fun saveSelection() {
        prefs.edit().putStringSet("app_rule_packages", HashSet(selected)).apply()
    }

    private fun updateCount() {
        if (!::countLabel.isInitialized) return
        val count = selected.count { pkg -> apps.any { it.packageName == pkg } }
        countLabel.text = "Выбрано: " + count + " из " + apps.size + " приложений"
    }

    private fun actionText(textValue: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = textValue
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(accent)
            background = rounded(surfaceAlt, 11, border)
            setPadding(dp(7), dp(8), dp(7), dp(8))
            setOnClickListener { action() }
        }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        background = rounded(surface, 17, border)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun rounded(color: Int, radius: Int, outline: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (outline != null) setStroke(dp(1), outline)
    }

    private fun applySavedTheme() {
        if (isLightTheme()) {
            bg = Color.rgb(244, 246, 248)
            surface = Color.WHITE
            surfaceAlt = Color.rgb(238, 241, 244)
            primary = Color.rgb(23, 33, 43)
            muted = Color.rgb(102, 115, 130)
            accent = Color.rgb(8, 127, 104)
            border = Color.rgb(220, 226, 232)
        }
    }

    private fun isLightTheme(): Boolean {
        val saved = prefs.getString("theme_mode", "system") ?: "system"
        return when (saved) {
            "light" -> true
            "dark" -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_NO
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
