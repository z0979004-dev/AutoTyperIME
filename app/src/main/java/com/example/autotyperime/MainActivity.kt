package com.example.autotyperime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("autotyper_prefs", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
            setBackgroundColor(Color.parseColor("#121215"))
        }

        val title = TextView(this).apply {
            text = "Настройки клавиатуры и автотайпера"
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 20)
        }

        val textInput = EditText(this).apply {
            hint = "Вставь или напиши текст для печати..."
            setText(prefs.getString("target_text", "Привет, это тест максимально беспалевного ввода текста!"))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.parseColor("#23232A"))
            setPadding(24, 24, 24, 24)
            minLines = 5
            gravity = Gravity.TOP or Gravity.START
        }

        val pasteBtn = Button(this).apply {
            text = "Вставить из буфера обмена"
            setBackgroundColor(Color.parseColor("#32323C"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()
                if (!clip.isNullOrEmpty()) {
                    textInput.setText(clip)
                    Toast.makeText(context, "Текст вставлен", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Буфер обмена пуст", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val savedWpm = prefs.getInt("wpm", 110)
        val wpmLabel = TextView(this).apply {
            text = "Базовая скорость: $savedWpm WPM"
            setTextColor(Color.LTGRAY)
            setPadding(0, 24, 0, 8)
        }

        val wpmSeek = SeekBar(this).apply {
            max = 250
            progress = (savedWpm - 30).coerceIn(0, 250)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    wpmLabel.text = "Базовая скорость: ${progress + 30} WPM"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val typosSwitch = Switch(this).apply {
            text = "Реалистичные опечатки с исправлением"
            isChecked = prefs.getBoolean("typos_enabled", true)
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 24)
        }

        val saveBtn = Button(this).apply {
            text = "Сохранить настройки"
            setBackgroundColor(Color.parseColor("#16A34A"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                prefs.edit()
                    .putString("target_text", textInput.text.toString())
                    .putInt("wpm", wpmSeek.progress + 30)
                    .putBoolean("typos_enabled", typosSwitch.isChecked)
                    .apply()
                Toast.makeText(context, "Сохранено", Toast.LENGTH_SHORT).show()
            }
        }

        val enableImeBtn = Button(this).apply {
            text = "Включить клавиатуру в настройках Android"
            setBackgroundColor(Color.parseColor("#2563EB"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }

        root.addView(title)
        root.addView(textInput)
        root.addView(pasteBtn)
        root.addView(wpmLabel)
        root.addView(wpmSeek)
        root.addView(typosSwitch)
        root.addView(saveBtn)
        root.addView(enableImeBtn)

        setContentView(root)
    }
}
