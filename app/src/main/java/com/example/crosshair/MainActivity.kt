package com.example.crosshair

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences

    private val colorNames = listOf("Зелений", "Червоний", "Білий", "Жовтий", "Блакитний", "Рожевий")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(OverlayService.PREFS, MODE_PRIVATE)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        addSlider(root, "Розмір", 2, 60, "size", 12)
        addSlider(root, "Товщина", 1, 10, "thickness", 2)
        addSlider(root, "Відступ від центру", 0, 40, "gap", 5)

        root.addView(TextView(this).apply { text = "Колір" })
        root.addView(Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                colorNames
            )
            setSelection(prefs.getInt("color", 0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    prefs.edit().putInt("color", pos).apply()
                    notifyService()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        })

        root.addView(checkBox("Точка в центрі", "dot", true))
        root.addView(checkBox("Обводка (для світлого фону)", "outline", true))

        root.addView(Button(this).apply {
            text = "▶ Запустити прицел"
            setOnClickListener { startCrosshair() }
        })
        root.addView(Button(this).apply {
            text = "■ Зупинити"
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        })

        root.addView(TextView(this).apply {
            text = "\nПісля запуску прицел поверх усіх додатків і ігор. " +
                "Керування - в сповіщенні: «Перемістити», «Сховати», «Вимкнути». " +
                "Сповіщення відкривається шторкою зверху, навіть під час гри."
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun addSlider(root: LinearLayout, title: String, lo: Int, hi: Int, key: String, def: Int) {
        root.addView(TextView(this).apply { text = title })
        root.addView(SeekBar(this).apply {
            max = hi - lo
            progress = prefs.getInt(key, def) - lo
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) {
                        prefs.edit().putInt(key, p + lo).apply()
                        notifyService()
                    }
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        })
    }

    private fun checkBox(text: String, key: String, def: Boolean): CheckBox =
        CheckBox(this).apply {
            this.text = text
            isChecked = prefs.getBoolean(key, def)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
                notifyService()
            }
        }

    /** Если прицел уже работает, сразу применяем новые настройки. */
    private fun notifyService() {
        if (OverlayService.running) {
            startService(
                Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_UPDATE)
            )
        }
    }

    private fun startCrosshair() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Дай дозвіл «Показ поверх інших додатків», потім натисни «Запустити» ще раз",
                Toast.LENGTH_LONG
            ).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        startForegroundService(Intent(this, OverlayService::class.java))
    }
}
