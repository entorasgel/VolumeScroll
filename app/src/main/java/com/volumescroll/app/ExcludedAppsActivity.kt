package com.volumescroll.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import android.widget.ScrollView
import android.widget.TextView

class ExcludedAppsActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }
    private lateinit var listContainer: LinearLayout
    private lateinit var countLabel: TextView
    private lateinit var searchField: EditText
    private var apps: List<LaunchableApp> = emptyList()
    private val selected = mutableSetOf<String>()
    private val backgroundColor = Color.rgb(16, 19, 24)
    private val cardColor = Color.rgb(27, 32, 40)
    private val mutedColor = Color.rgb(154, 165, 180)
    private val accentColor = Color.rgb(117, 224, 193)

    private data class LaunchableApp(
        val packageName: String,
        val label: String,
        val icon: android.graphics.drawable.Drawable
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        selected.addAll(prefs.getStringSet("excluded_apps", emptySet()) ?: emptySet())

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(20))
            setBackgroundColor(backgroundColor)
        }
        page.addView(TextView(this).apply {
            text = "Исключения приложений"
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        page.addView(space(8))
        page.addView(TextView(this).apply {
            text = "В выбранных приложениях VolumeScroll не выполняет свайпы. Кнопки телефона и сенсорная панель наушников продолжают регулировать громкость обычным способом."
            textSize = 13f
            setTextColor(mutedColor)
        })
        page.addView(space(14))
        countLabel = TextView(this).apply {
            textSize = 12f
            setTextColor(accentColor)
        }
        page.addView(countLabel)
        page.addView(space(10))
        searchField = EditText(this).apply {
            hint = "Поиск приложения"
            textSize = 14f
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(mutedColor)
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(cardColor, 12)
        }
        page.addView(searchField)
        page.addView(space(12))
        val scroll = ScrollView(this).apply { isFillViewport = false }
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listContainer)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(space(12))
        page.addView(TextView(this).apply {
            text = "Изменения сохраняются автоматически."
            textSize = 11f
            setTextColor(mutedColor)
        })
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
    }

    @Suppress("DEPRECATION")
    private fun loadApps() {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                val appPackage = activityInfo.packageName ?: return@mapNotNull null
                if (appPackage == packageName) return@mapNotNull null
                LaunchableApp(
                    appPackage,
                    resolveInfo.loadLabel(packageManager)?.toString() ?: appPackage,
                    resolveInfo.loadIcon(packageManager)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun renderApps(query: String) {
        listContainer.removeAllViews()
        val filtered = apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
        updateCount()
        if (filtered.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = "Ничего не найдено"
                setTextColor(mutedColor)
                setPadding(0, dp(18), 0, dp(18))
            })
            return
        }
        filtered.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(9), dp(8), dp(9))
                background = rounded(cardColor, 12)
            }
            val iconView = ImageView(this).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            }
            val nameView = TextView(this).apply {
                text = app.label
                textSize = 14f
                setTextColor(Color.WHITE)
                maxLines = 2
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginStart = dp(11)
                }
            }
            val checkbox = CheckBox(this).apply {
                isChecked = selected.contains(app.packageName)
                buttonTintList = android.content.res.ColorStateList.valueOf(accentColor)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(app.packageName) else selected.remove(app.packageName)
                    prefs.edit().putStringSet("excluded_apps", HashSet(selected)).apply()
                    updateCount()
                }
            }
            row.addView(iconView)
            row.addView(nameView)
            row.addView(checkbox)
            row.setOnClickListener { checkbox.isChecked = !checkbox.isChecked }
            listContainer.addView(row)
            listContainer.addView(space(6))
        }
    }

    private fun updateCount() {
        countLabel.text = "Выбрано: " + selected.size + " · Приложений: " + apps.size
    }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
