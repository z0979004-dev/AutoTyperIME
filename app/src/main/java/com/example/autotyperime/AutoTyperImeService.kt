package com.example.autotyperime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.TextView
import java.util.Locale
import kotlin.math.roundToLong
import kotlin.random.Random

class AutoTyperImeService : InputMethodService() {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var words: List<String> = emptyList()
    private var index = 0

    private lateinit var status: TextView
    private lateinit var startStop: Button

    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(com.example.autotyperime.R.layout.ime, null)
        status = view.findViewById(com.example.autotyperime.R.id.status)
        startStop = view.findViewById(com.example.autotyperime.R.id.startStop)

        startStop.setOnClickListener {
            if (running) stopAutoTyper() else startAutoTyper()
        }

        view.findViewById<Button>(R.id.clipboard).setOnClickListener {
            loadClipboard()
        }

        val keys = mapOf(
            R.id.q to "q", R.id.w to "w", R.id.e to "e", R.id.r to "r",
            R.id.t to "t", R.id.y to "y", R.id.u to "u", R.id.i to "i",
            R.id.o to "o", R.id.p to "p", R.id.a to "a", R.id.s to "s",
            R.id.d to "d", R.id.f to "f", R.id.g to "g", R.id.h to "h",
            R.id.j to "j", R.id.k to "k", R.id.l to "l"
        )
        keys.forEach { (id, text) ->
            view.findViewById<Button>(id).setOnClickListener {
                currentInputConnection?.commitText(text, 1)
            }
        }

        view.findViewById<Button>(R.id.space).setOnClickListener {
            currentInputConnection?.commitText(" ", 1)
        }
        view.findViewById<Button>(R.id.backspace).setOnClickListener {
            currentInputConnection?.deleteSurroundingText(1, 0)
        }
        view.findViewById<Button>(R.id.enter).setOnClickListener {
            sendOrEnter()
        }
        return view
    }

    private fun loadClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        index = 0
        status.text = if (words.isEmpty()) "Буфер пуст" else "Загружено: ${words.size}"
    }

    private fun startAutoTyper() {
        if (words.isEmpty()) loadClipboard()
        if (words.isEmpty()) return
        running = true
        startStop.text = "■"
        status.text = "Работаю…"
        scheduleNext(0)
    }

    private fun scheduleNext(delay: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (!running) return@postDelayed
            if (index >= words.size) {
                stopAutoTyper()
                status.text = "Готово"
                return@postDelayed
            }

            val p = getSharedPreferences("settings", MODE_PRIVATE)
            val min = p.getInt("min", 1).coerceAtLeast(1)
            val max = p.getInt("max", min).coerceAtLeast(min)
            val count = Random.nextInt(min, max + 1).coerceAtMost(words.size - index)

            val chunk = words.subList(index, index + count).joinToString(" ")
            currentInputConnection?.commitText(chunk, 1)
            index += count

            sendOrEnter()

            val wpm = p.getInt("wpm", 60).coerceIn(1, 1000)
            val msPerWord = 60_000.0 / wpm
            val nextDelay = (msPerWord * count).roundToLong().coerceAtLeast(100)
            status.text = "${index}/${words.size} • ${wpm} WPM"
            scheduleNext(nextDelay)
        }, delay)
    }

    private fun sendOrEnter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
            ?: EditorInfo.IME_ACTION_NONE

        if (action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(android.view.KeyEvent(
                android.view.KeyEvent.ACTION_DOWN,
                android.view.KeyEvent.KEYCODE_ENTER
            ))
            ic.sendKeyEvent(android.view.KeyEvent(
                android.view.KeyEvent.ACTION_UP,
                android.view.KeyEvent.KEYCODE_ENTER
            ))
        }
    }

    private fun stopAutoTyper() {
        running = false
        handler.removeCallbacksAndMessages(null)
        startStop.text = "▶"
        if (::status.isInitialized) status.text = "Остановлен"
    }

    override fun onDestroy() {
        stopAutoTyper()
        super.onDestroy()
    }
}
