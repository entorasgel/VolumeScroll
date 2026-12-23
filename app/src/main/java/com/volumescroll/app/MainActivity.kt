package com.volumescroll.app

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var toggle: Switch
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("volume_scroll", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(32, 48, 32, 32)
        }
        val title = TextView(this).apply {
            text = "Volume Scroll"
            textSize = 28f
            setTextColor(0xFF172033.toInt())
        }
        status = TextView(this).apply {
            textSize = 16f
            setPadding(0, 24, 0, 24)
        }
        toggle = Switch(this).apply {
            text = "Включить прокрутку кнопками громкости"
            textSize = 16f
        }
        toggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("enabled", checked).apply()
            updateStatus()
        }

        val settingsButton = TextView(this).apply {
            text = "Открыть настройки специальных возможностей"
            textSize = 16f
            setTextColor(0xFF315EFB.toInt())
            setPadding(0, 36, 0, 20)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        val help = TextView(this).apply {
            text = "Сначала включи службу «Volume Scroll» в специальных возможностях. Затем вернись сюда и включи переключатель. Кнопка громкости + прокручивает вверх, − — вниз."
            textSize = 15f
            setTextColor(0xFF596579.toInt())
        }
        root.addView(title)
        root.addView(status)
        root.addView(toggle)
        root.addView(settingsButton)
        root.addView(help)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(this, VolumeAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()

        return enabled.split(':').any { entry ->
            val component = ComponentName.unflattenFromString(entry)
            component?.packageName == expected.packageName &&
                component.className == expected.className
        }
    }

    private fun updateStatus() {
        val serviceEnabled = isAccessibilityServiceEnabled()
        val active = prefs.getBoolean("enabled", false)
        status.text = if (serviceEnabled) {
            "Служба специальных возможностей подключена"
        } else {
            "Сначала включи службу специальных возможностей ниже"
        }

        toggle.setOnCheckedChangeListener(null)
        toggle.isEnabled = serviceEnabled
        toggle.isChecked = serviceEnabled && active
        toggle.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("enabled", checked).apply()
            updateStatus()
        }
        if (!serviceEnabled && active) {
            prefs.edit().putBoolean("enabled", false).apply()
        }
    }
}
