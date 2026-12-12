package com.example.autotyperime

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.ExtractedTextRequest
import android.widget.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

class AutoTyperIME : InputMethodService() {

    private enum class LayoutMode { RU, EN, SYMBOLS }

    private val handler = Handler(Looper.getMainLooper())
    private var isTyping = false
    private var humanTyposEnabled = true
    private var targetText = "Привет, это тест максимально беспалевного ввода текста!"
    private var currentIndex = 0
    private var baseDelayMs = 95L

    private var currentMode = LayoutMode.RU
    private var isShifted = false

    private val keyButtons = mutableMapOf<Char, Button>()
    private lateinit var keyboardContainer: LinearLayout
    private lateinit var startStopBtn: Button
    private lateinit var typosBtn: Button
    private lateinit var speedLabel: TextView
    private lateinit var previewText: TextView

    private val adjacentKeys = mapOf(
        'й' to listOf('ц', 'ф'), 'ц' to listOf('й', 'у', 'ы'), 'у' to listOf('ц', 'к', 'в'),
        'к' to listOf('у', 'е', 'а'), 'е' to listOf('к', 'н', 'п'), 'н' to listOf('е', 'г', 'р'),
        'г' to listOf('н', 'ш', 'о'), 'ш' to listOf('г', 'щ', 'л'), 'щ' to listOf('ш', 'з', 'д'),
        'з' to listOf('щ', 'х', 'ж'), 'х' to listOf('з', 'ъ', 'э'),
        'ф' to listOf('ы', 'й'), 'ы' to listOf('ф', 'в', 'я'), 'в' to listOf('ы', 'а', 'ч'),
        'а' to listOf('в', 'п', 'с'), 'п' to listOf('а', 'р', 'м'), 'р' to listOf('п', 'о', 'и'),
        'о' to listOf('р', 'л', 'т'), 'л' to listOf('о', 'д', 'ь'), 'д' to listOf('л', 'ж', 'б'),
        'ж' to listOf('д', 'э', 'ю'), 'э' to listOf('ж', 'х'),
        'я' to listOf('ч', 'ы'), 'ч' to listOf('я', 'с', 'в'), 'с' to listOf('ч', 'м', 'а'),
        'м' to listOf('с', 'и', 'п'), 'и' to listOf('м', 'т', 'р'), 'т' to listOf('и', 'ь', 'о'),
        'ь' to listOf('т', 'б', 'л'), 'б' to listOf('ь', 'ю', 'д'), 'ю' to listOf('б', 'ж'),

        'q' to listOf('w', 'a'), 'w' to listOf('q', 'e', 's'), 'e' to listOf('w', 'r', 'd'),
        'r' to listOf('e', 't', 'f'), 't' to listOf('r', 'y', 'g'), 'y' to listOf('t', 'u', 'h'),
        'u' to listOf('y', 'i', 'j'), 'i' to listOf('u', 'o', 'k'), 'o' to listOf('i', 'p', 'l'),
        'p' to listOf('o', 'l'), 'a' to listOf('s', 'q', 'z'), 's' to listOf('a', 'd', 'x'),
        'd' to listOf('s', 'f', 'c'), 'f' to listOf('d', 'g', 'v'), 'g' to listOf('f', 'h', 'b'),
        'h' to listOf('g', 'j', 'n'), 'j' to listOf('h', 'k', 'm'), 'k' to listOf('j', 'l'),
        'l' to listOf('k', 'o', 'p'), 'z' to listOf('x', 'a'), 'x' to listOf('z', 'c', 's'),
        'c' to listOf('x', 'v', 'd'), 'v' to listOf('c', 'b', 'f'), 'b' to listOf('v', 'n', 'g'),
        'n' to listOf('b', 'm', 'h'), 'm' to listOf('n', 'j')
    )

    override fun onCreateInputView(): View {
        val prefs = getSharedPreferences("autotyper_prefs", Context.MODE_PRIVATE)
        targetText = prefs.getString("target_text", targetText) ?: targetText
        humanTyposEnabled = prefs.getBoolean("typos_enabled", true)
        val initWpm = prefs.getInt("wpm", 110)
        baseDelayMs = (60000L / (initWpm * 5)).coerceAtLeast(15L)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#141417"))
            setPadding(6, 6, 6, 12)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#222228"))
            setPadding(8, 6, 8, 6)
        }

        startStopBtn = Button(this).apply {
            text = "START"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#16A34A"))
            setTextColor(Color.WHITE)
            setPadding(14, 4, 14, 4)
            setOnClickListener { toggleTyping() }
        }

        val clipBtn = Button(this).apply {
            text = "Буфер"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#383842"))
            setTextColor(Color.WHITE)
            setPadding(12, 4, 12, 4)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = 8 }
            setOnClickListener { pasteFromClipboard() }
        }

        typosBtn = Button(this).apply {
            text = if (humanTyposEnabled) "Опечатки: ВКЛ" else "Опечатки: ВЫКЛ"
            textSize = 11f
            setBackgroundColor(Color.parseColor("#383842"))
            setTextColor(Color.WHITE)
            setPadding(12, 4, 12, 4)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = 8 }
            setOnClickListener {
                humanTyposEnabled = !humanTyposEnabled
                typosBtn.text = if (humanTyposEnabled) "Опечатки: ВКЛ" else "Опечатки: ВЫКЛ"
            }
        }

        speedLabel = TextView(this).apply {
            text = " $initWpm WPM "
            setTextColor(Color.LTGRAY)
            textSize = 11f
        }

        val speedSeek = SeekBar(this).apply {
            max = 250
            progress = (initWpm - 30).coerceIn(0, 250)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val wpm = progress + 30
                    speedLabel.text = " $wpm WPM "
                    baseDelayMs = (60000L / (wpm * 5)).coerceAtLeast(15L)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        topBar.addView(startStopBtn)
        topBar.addView(clipBtn)
        topBar.addView(typosBtn)
        topBar.addView(speedLabel)
        topBar.addView(speedSeek)
        root.addView(topBar)

        previewText = TextView(this).apply {
            text = "Текст: ${targetText.replace("\n", " ").take(60)}"
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 11f
            setPadding(10, 3, 10, 5)
        }
        root.addView(previewText)

        keyboardContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(keyboardContainer)

        rebuildKeyboard()
        return root
    }

    private fun pasteFromClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()
        if (!clip.isNullOrEmpty()) {
            targetText = clip
            currentIndex = 0
            previewText.text = "Буфер (${targetText.length}): ${targetText.replace("\n", " ").take(55)}"
        }
    }

    private fun rebuildKeyboard() {
        keyboardContainer.removeAllViews()
        keyButtons.clear()

        val rows: List<String> = when (currentMode) {
            LayoutMode.RU -> listOf("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю")
            LayoutMode.EN -> listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
            LayoutMode.SYMBOLS -> listOf("1234567890", "@#\$%&-+()/", "*\"':;!?.,_")
        }

        for (row in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (rawChar in row) {
                val displayChar = if (isShifted && rawChar.isLetter()) rawChar.uppercaseChar() else rawChar
                val btn = Button(this).apply {
                    text = displayChar.toString()
                    textSize = 15f
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.parseColor("#2B2B33"))
                    layoutParams = LinearLayout.LayoutParams(0, 112, 1f).apply {
                        setMargins(3, 4, 3, 4)
                    }
                    setPadding(0, 0, 0, 0)
                    setOnClickListener { commitCharManual(displayChar) }
                }
                keyButtons[rawChar.lowercaseChar()] = btn
                rowLayout.addView(btn)
            }
            keyboardContainer.addView(rowLayout)
        }

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val shiftBtn = Button(this).apply {
            text = if (isShifted) "⇧ ON" else "⇧"
            setTextColor(Color.WHITE)
            setBackgroundColor(if (isShifted) Color.parseColor("#4F46E5") else Color.parseColor("#3A3A44"))
            layoutParams = LinearLayout.LayoutParams(0, 112, 1.3f).apply { setMargins(3, 4, 3, 4) }
            setOnClickListener {
                isShifted = !isShifted
                rebuildKeyboard()
            }
        }

        val modeBtn = Button(this).apply {
            text = if (currentMode == LayoutMode.SYMBOLS) "АБВ" else "?123"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#3A3A44"))
            layoutParams = LinearLayout.LayoutParams(0, 112, 1.3f).apply { setMargins(3, 4, 3, 4) }
            setOnClickListener {
                currentMode = if (currentMode == LayoutMode.SYMBOLS) LayoutMode.RU else LayoutMode.SYMBOLS
                rebuildKeyboard()
            }
        }

        val langBtn = Button(this).apply {
            text = if (currentMode == LayoutMode.EN) "RU" else "EN"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#3A3A44"))
            layoutParams = LinearLayout.LayoutParams(0, 112, 1.2f).apply { setMargins(3, 4, 3, 4) }
            setOnClickListener {
                currentMode = if (currentMode == LayoutMode.EN) LayoutMode.RU else LayoutMode.EN
                rebuildKeyboard()
            }
        }

        val spaceBtn = Button(this).apply {
            text = when (currentMode) {
                LayoutMode.RU -> "РУССКИЙ"
                LayoutMode.EN -> "ENGLISH"
                LayoutMode.SYMBOLS -> "ПРОБЕЛ"
            }
            textSize = 11f
            setTextColor(Color.parseColor("#D1D5DB"))
            setBackgroundColor(Color.parseColor("#2B2B33"))
            layoutParams = LinearLayout.LayoutParams(0, 112, 3.5f).apply { setMargins(3, 4, 3, 4) }

            var lastX = 0f
            var moved = false
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.x
                        moved = false
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.x - lastX
                        if (abs(dx) > 22f) {
                            moved = true
                            moveCursor(if (dx > 0) 1 else -1)
                            lastX = event.x
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            currentInputConnection?.commitText(" ", 1)
                            v.performClick()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        keyButtons[' '] = spaceBtn

        val backspaceBtn = Button(this).apply {
            text = "⌫"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#3A3A44"))
            layoutParams = LinearLayout.LayoutParams(0, 112, 1.4f).apply { setMargins(3, 4, 3, 4) }
            setOnClickListener { sendBackspace() }
        }
        keyButtons['\b'] = backspaceBtn

        val enterBtn = Button(this).apply {
            text = "↵"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#2563EB"))
            layoutParams = LinearLayout.LayoutParams(0, 112, 1.4f).apply { setMargins(3, 4, 3, 4) }
            setOnClickListener {
                currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            }
        }

        bottomRow.addView(shiftBtn)
        bottomRow.addView(modeBtn)
        bottomRow.addView(langBtn)
        bottomRow.addView(spaceBtn)
        bottomRow.addView(backspaceBtn)
        bottomRow.addView(enterBtn)
        keyboardContainer.addView(bottomRow)
    }

    private fun moveCursor(delta: Int) {
        val ic = currentInputConnection ?: return
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0) ?: return
        val newPos = (extracted.selectionStart + delta).coerceIn(0, extracted.text.length)
        ic.setSelection(newPos, newPos)
    }

    private fun commitCharManual(ch: Char) {
        currentInputConnection?.commitText(ch.toString(), 1)
        if (isShifted && ch.isLetter()) {
            isShifted = false
            rebuildKeyboard()
        }
    }

    private fun toggleTyping() {
        if (isTyping) {
            stopTyping()
        } else {
            if (currentIndex >= targetText.length) currentIndex = 0
            isTyping = true
            startStopBtn.text = "STOP"
            startStopBtn.setBackgroundColor(Color.parseColor("#DC2626"))
            scheduleNextChar()
        }
    }

    private fun stopTyping() {
        isTyping = false
        handler.removeCallbacksAndMessages(null)
        startStopBtn.text = "START"
        startStopBtn.setBackgroundColor(Color.parseColor("#16A34A"))
    }

    private fun scheduleNextChar() {
        if (!isTyping || currentIndex >= targetText.length) {
            stopTyping()
            return
        }

        val targetChar = targetText[currentIndex]
        val lowerChar = targetChar.lowercaseChar()

        if (lowerChar in "qwertyuiopasdfghjklzxcvbnm" && currentMode != LayoutMode.EN) {
            currentMode = LayoutMode.EN
            rebuildKeyboard()
        } else if (lowerChar in "йцукенгшщзхъфывапролджэячсмитьбю" && currentMode != LayoutMode.RU) {
            currentMode = LayoutMode.RU
            rebuildKeyboard()
        }

        val neighbors = adjacentKeys[lowerChar]
        if (humanTyposEnabled && neighbors != null && Random.nextInt(100) < 4) {
            val typoChar = neighbors.random()
            typeWithVisualPress(typoChar)

            handler.postDelayed({
                if (!isTyping) return@postDelayed
                animateKeyPress('\b')
                sendBackspace()

                handler.postDelayed({
                    if (!isTyping) return@postDelayed
                    typeWithVisualPress(targetChar)
                    currentIndex++
                    handler.postDelayed({ scheduleNextChar() }, calculateHumanDelay(targetChar))
                }, Random.nextLong(85, 165))
            }, Random.nextLong(170, 340))
            return
        }

        typeWithVisualPress(targetChar)
        currentIndex++
        handler.postDelayed({ scheduleNextChar() }, calculateHumanDelay(targetChar))
    }

    private fun typeWithVisualPress(ch: Char) {
        animateKeyPress(ch.lowercaseChar())
        currentInputConnection?.commitText(ch.toString(), 1)
    }

    private fun animateKeyPress(ch: Char) {
        val btn = keyButtons[ch] ?: return
        val baseColor = if (ch == '\b') "#3A3A44" else "#2B2B33"
        btn.setBackgroundColor(Color.parseColor("#6B7280"))
        btn.scaleX = 0.92f
        btn.scaleY = 0.92f

        handler.postDelayed({
            btn.setBackgroundColor(Color.parseColor(baseColor))
            btn.scaleX = 1.0f
            btn.scaleY = 1.0f
        }, Random.nextLong(60, 95))
    }

    private fun sendBackspace() {
        currentInputConnection?.deleteSurroundingText(1, 0)
    }

    private fun calculateHumanDelay(ch: Char): Long {
        val jitter = Random.nextDouble(0.5, 1.5)
        var delay = (baseDelayMs * jitter).toLong()

        if (ch == ' ') delay += Random.nextLong(35, 120)
        if (ch in listOf('.', ',', '!', '?', '\n')) delay += Random.nextLong(160, 400)
        if (Random.nextInt(100) < 3) delay += Random.nextLong(280, 620)

        return max(15L, delay)
    }
}
