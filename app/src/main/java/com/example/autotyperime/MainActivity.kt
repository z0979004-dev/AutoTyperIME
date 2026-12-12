package com.example.autotyperime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private fun roundedBg(colorHex: String, radiusDp: Float = 12f): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = radiusDp * density
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("autotyper_prefs", Context.MODE_PRIVATE)
        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F0F12"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(24))
        }

        val title = TextView(this).apply {
            text = "AutoTyper Desktop-Style (TG)"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(14))
        }

        val textInput = EditText(this).apply {
            hint = "Вставь текст для печати в Telegram..."
            setText(prefs.getString("target_text", "привет как дела что делаешь сегодня вечером пойдем гулять или в катку"))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#71717A"))
            background = roundedBg("#1C1C22", 14f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            minLines = 5
            gravity = Gravity.TOP or Gravity.START
        }

        val pasteBtn = Button(this).apply {
            text = "Вставить из буфера обмена"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundedBg("#27272F", 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()
                if (!clip.isNullOrEmpty()) {
                    textInput.setText(clip)
                    Toast.makeText(context, "Вставлено (${clip.length} симв.)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Буфер пуст", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val savedWpm = prefs.getInt("wpm", 170)
        val wpmLabel = TextView(this).apply {
            text = "Честная скорость: $savedWpm WPM"
            textSize = 15f
            setTextColor(Color.parseColor("#E4E4E7"))
            setPadding(0, dp(18), 0, dp(8))
        }

        val wpmSeek = SeekBar(this).apply {
            max = 370
            progress = (savedWpm - 30).coerceIn(0, 370)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    wpmLabel.text = "Честная скорость: ${progress + 30} WPM"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val wordsTitle = TextView(this).apply {
            text = "Слов в одном сообщении (0 = весь текст без разбивки):"
            textSize = 14f
            setTextColor(Color.parseColor("#E4E4E7"))
            setPadding(0, dp(16), 0, dp(8))
        }

        val rangeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val minWordsInput = EditText(this).apply {
            hint = "От (напр. 3)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("min_words", 3).toString())
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#71717A"))
            background = roundedBg("#1C1C22", 12f)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val dashText = TextView(this).apply {
            text = "  —  "
            setTextColor(Color.GRAY)
            textSize = 18f
        }

        val maxWordsInput = EditText(this).apply {
            hint = "До (напр. 6)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("max_words", 6).toString())
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#71717A"))
            background = roundedBg("#1C1C22", 12f)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        rangeRow.addView(minWordsInput)
        rangeRow.addView(dashText)
        rangeRow.addView(maxWordsInput)

        val autoSendSwitch = Switch(this).apply {
            text = "Авто-отправка по Enter в Telegram"
            isChecked = prefs.getBoolean("auto_send", true)
            setTextColor(Color.WHITE)
            setPadding(0, dp(16), 0, dp(8))
        }

        val typosSwitch = Switch(this).apply {
            text = "Опечатки без исправления (не стирать)"
            isChecked = prefs.getBoolean("typos_enabled", true)
            setTextColor(Color.WHITE)
            setPadding(0, dp(8), 0, dp(20))
        }

        val saveBtn = Button(this).apply {
            text = "Сохранить настройки"
            isAllCaps = false
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBg("#16A34A", 14f)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            )
            setOnClickListener {
                val minW = (minWordsInput.text.toString().toIntOrNull() ?: 0).coerceAtLeast(0)
                val rawMax = (maxWordsInput.text.toString().toIntOrNull() ?: minW).coerceAtLeast(0)
                val fixedMax = if (minW == 0 && rawMax == 0) 0 else maxOf(minW, rawMax)

                prefs.edit()
                    .putString("target_text", textInput.text.toString())
                    .putInt("wpm", wpmSeek.progress + 30)
                    .putInt("min_words", minW)
                    .putInt("max_words", fixedMax)
                    .putBoolean("auto_send", autoSendSwitch.isChecked)
                    .putBoolean("typos_enabled", typosSwitch.isChecked)
                    .apply()
                Toast.makeText(
                    context,
                    "Сохранено: ${wpmSeek.progress + 30} WPM, слов $minW–$fixedMax",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val enableImeBtn = Button(this).apply {
            text = "Открыть выбор клавиатуры Android"
            isAllCaps = false
            textSize = 15f
            background = roundedBg("#2563EB", 14f)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }

        root.addView(title)
        root.addView(textInput)
        root.addView(pasteBtn)
        root.addView(wpmLabel)
        root.addView(wpmSeek)
        root.addView(wordsTitle)
        root.addView(rangeRow)
        root.addView(autoSendSwitch)
        root.addView(typosSwitch)
        root.addView(saveBtn)
        root.addView(enableImeBtn)

        scroll.addView(root)
        setContentView(scroll)
    }
}
