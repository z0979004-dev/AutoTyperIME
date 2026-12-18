package com.example.autotyperime

import android.app.Activity
import android.os.Bundle
import com.example.autotyperime.databinding.ActivitySettingsBinding

class SettingsActivity : Activity() {
    private lateinit var b: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)

        val p = getSharedPreferences("settings", MODE_PRIVATE)
        b.wpm.setText(p.getInt("wpm", 60).toString())
        b.minWords.setText(p.getInt("min", 1).toString())
        b.maxWords.setText(p.getInt("max", 3).toString())

        b.save.setOnClickListener {
            val wpm = b.wpm.text.toString().toIntOrNull()?.coerceIn(1, 1000) ?: 60
            val min = b.minWords.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 1
            val max = b.maxWords.text.toString().toIntOrNull()?.coerceAtLeast(min) ?: min
            p.edit().putInt("wpm", wpm).putInt("min", min).putInt("max", max).apply()
            finish()
        }
    }
}
