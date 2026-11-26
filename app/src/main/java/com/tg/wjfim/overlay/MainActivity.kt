package com.tg.wjfim.overlay

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("overlay_settings", MODE_PRIVATE) }
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(13, 13, 16)
        window.navigationBarColor = Color.rgb(13, 13, 16)
        buildUi()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
            setBackgroundColor(Color.rgb(13, 13, 16))
        }
        scroll.addView(page)
        setContentView(scroll)

        val title = TextView(this).apply {
            text = "TG:@WjfIm"
            textSize = 26f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(4))
        }
        page.addView(title)
        val subtitle = TextView(this).apply {
            text = "VISUAL OVERLAY • Standoff 2"
            textSize = 12f
            setTextColor(Color.LTGRAY)
        }
        page.addView(subtitle)

        status = TextView(this).apply {
            text = "Статус: вимкнено"
            textSize = 14f
            setTextColor(Color.rgb(180, 180, 190))
            setPadding(0, dp(14), 0, dp(10))
        }
        page.addView(status)

        section(page, "ПРИЦІЛ")
        addSwitch(page, "Коло", "ring", true)
        addSwitch(page, "Точка в центрі", "dot", false)
        addSwitch(page, "Контур", "outline", true)
        addSwitch(page, "Світіння", "glow", false)
        addSwitch(page, "Лінії прицілу", "lines", false)

        addSeek(page, "Розмір", "size", 4, 60, 22)
        addSeek(page, "Товщина", "thick", 1, 10, 2)
        addSeek(page, "Прозорість", "opacity", 10, 100, 90)
        addSeek(page, "Колір (відтінок)", "hue", 0, 360, 0)

        val shapeLabel = label("Форма")
        page.addView(shapeLabel)
        val shape = Spinner(this)
        val shapes = listOf("Коло", "Квадрат", "Рамка")
        shape.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, shapes)
        shape.setSelection(shapes.indexOf(prefs.getString("shape", "Коло")).coerceAtLeast(0))
        shape.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.edit().putString("shape", shapes[position]).apply()
            }
        }
        page.addView(shape)

        section(page, "ПОГОДА ПОВЕРХ ГРИ")
        val weather = Spinner(this)
        val weatherOptions = listOf("Вимкнено", "Дощ", "Сніг", "Сонце")
        weather.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, weatherOptions)
        weather.setSelection(weatherOptions.indexOf(prefs.getString("weather", "Вимкнено")).coerceAtLeast(0))
        weather.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.edit().putString("weather", weatherOptions[position]).apply()
            }
        }
        page.addView(weather)
        addSeek(page, "Інтенсивність погоди", "intensity", 0, 100, 50)

        section(page, "КОНФІГИ")
        val configRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val config = Spinner(this)
        val configOptions = listOf("Config 1", "Config 2", "Config 3")
        config.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, configOptions)
        configRow.addView(config, LinearLayout.LayoutParams(0, dp(48), 1f))
        val save = Button(this).apply {
            text = "Зберегти"
            setOnClickListener {
                prefs.edit().putString("saved_${config.selectedItemPosition}", snapshot()).apply()
                toast("Конфіг збережено")
            }
        }
        configRow.addView(save)
        val load = Button(this).apply {
            text = "Завантажити"
            setOnClickListener {
                val raw = prefs.getString("saved_${config.selectedItemPosition}", null)
                if (raw == null) toast("Цей конфіг порожній")
                else {
                    restore(raw)
                    toast("Конфіг завантажено. Перезапусти шар кнопкою нижче.")
                    buildUi()
                }
            }
        }
        configRow.addView(load)
        page.addView(configRow)

        section(page, "КЕРУВАННЯ")
        val start = Button(this).apply {
            text = "УВІМКНУТИ OVERLAY"
            setOnClickListener { enableOverlay() }
        }
        page.addView(start, match())
        val stop = Button(this).apply {
            text = "ВИМКНУТИ OVERLAY"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                status.text = "Статус: вимкнено"
            }
        }
        page.addView(stop, match())

        val note = TextView(this).apply {
            text = "Погода й приціл — лише візуальні ефекти поверх екрана. Вони не змінюють гру, не дають переваг у стрільбі та не обходять античит. Сумісність із повноекранним режимом залежить від Android і гри."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(16), 0, 0)
        }
        page.addView(note)
    }

    private fun section(parent: LinearLayout, name: String) {
        parent.addView(TextView(this).apply {
            text = name
            textSize = 13f
            setTextColor(Color.rgb(255, 75, 75))
            setPadding(0, dp(18), 0, dp(6))
        })
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(Color.WHITE)
        setPadding(0, dp(8), 0, dp(4))
    }

    private fun addSwitch(parent: LinearLayout, title: String, key: String, default: Boolean) {
        val sw = Switch(this).apply {
            text = title
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean(key, default)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
        }
        parent.addView(sw)
    }

    private fun addSeek(parent: LinearLayout, title: String, key: String, min: Int, max: Int, default: Int) {
        val lbl = label("$title: ${prefs.getInt(key, default)}")
        parent.addView(lbl)
        val seek = SeekBar(this).apply {
            this.max = max - min
            progress = (prefs.getInt(key, default) - min).coerceIn(0, max - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + min
                    prefs.edit().putInt(key, value).apply()
                    lbl.text = "$title: $value"
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }
        parent.addView(seek)
    }

    private fun match() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
    ).apply { topMargin = dp(6) }

    private fun snapshot(): String {
        val keys = listOf("ring","dot","outline","glow","lines","size","thick","opacity","hue","shape","weather","intensity")
        return keys.joinToString("|") { k -> "$k=${prefs.all[k]?.toString() ?: ""}" }
    }

    private fun restore(raw: String) {
        val edit = prefs.edit()
        raw.split("|").forEach {
            val p = it.split("=", limit = 2)
            if (p.size == 2) {
                when (p[1]) {
                    "true" -> edit.putBoolean(p[0], true)
                    "false" -> edit.putBoolean(p[0], false)
                    else -> p[1].toIntOrNull()?.let { n -> edit.putInt(p[0], n) }
                        ?: edit.putString(p[0], p[1])
                }
            }
        }
        edit.apply()
    }

    private fun enableOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
            status.text = "Надай дозвіл «Поверх інших програм», потім натисни УВІМКНУТИ ще раз."
            return
        }
        val intent = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        status.text = "Статус: overlay увімкнено"
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
