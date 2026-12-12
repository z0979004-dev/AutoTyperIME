package com.example.autotyperime

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

class AutoTyperIME : InputMethodService() {

    private enum class LayoutMode { RU, EN, SYMBOLS }

    private val handler = Handler(Looper.getMainLooper())
    private var isTyping = false
    private var typosEnabled = true
    private var autoSendEnabled = true
    private var targetText = "привет как дела что делаешь сегодня вечером пойдем гулять или в катку"
    private var currentIndex = 0
    private var currentWpm = 170

    private var minWords = 3
    private var maxWords = 6
    private var wordsCompletedInMsg = 0
    private var targetWordsForMsg = 4

    private var currentMode = LayoutMode.RU
    private var isShifted = false

    private val keyButtons = mutableMapOf<Char, Button>()
    private lateinit var keyboardContainer: LinearLayout
    private lateinit var startStopBtn: Button
    private lateinit var typosBtn: Button
    private lateinit var speedLabel: TextView
    private lateinit var statusText: TextView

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

    private fun keyBg(colorHex: String, radiusDp: Float = 8f): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = radiusDp * density
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun reloadPrefs() {
        val prefs = getSharedPreferences("autotyper_prefs", Context.MODE_PRIVATE)
        targetText = prefs.getString("target_text", targetText) ?: targetText
        typosEnabled = prefs.getBoolean("typos_enabled", true)
        autoSendEnabled = prefs.getBoolean("auto_send", true)
        currentWpm = prefs.getInt("wpm", 170)
        minWords = prefs.getInt("min_words", 3).coerceAtLeast(0)
        maxWords = prefs.getInt("max_words", 6).coerceAtLeast(0)
        if (minWords > 0 && maxWords < minWords) {
            maxWords = minWords
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        reloadPrefs()
        if (::speedLabel.isInitialized) {
            speedLabel.text = "$currentWpm WPM"
            typosBtn.text = if (typosEnabled) "Опеч: ВКЛ" else "Опеч: ВЫКЛ"
            updateStatusText()
        }
    }

    override fun onCreateInputView(): View {
        reloadPrefs()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111114"))
            setPadding(dp(4), dp(6), dp(4), dp(10))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = keyBg("#1C1C22", 10f)
            setPadding(dp(6), dp(5), dp(6), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(2), 0, dp(2), dp(4)) }
        }

        startStopBtn = Button(this).apply {
            text = "START"
            isAllCaps = false
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            background = keyBg("#16A34A", 8f)
            setTextColor(Color.WHITE)
            setPadding(dp(11), 0, dp(11), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34))
            setOnClickListener { toggleTyping() }
        }

        val resetBtn = Button(this).apply {
            text = "0%"
            isAllCaps = false
            textSize = 11f
            background = keyBg("#2B2B35", 8f)
            setTextColor(Color.parseColor("#E4E4E7"))
            setPadding(dp(8), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply {
                leftMargin = dp(4)
            }
            setOnClickListener {
                currentIndex = 0
                wordsCompletedInMsg = 0
                updateStatusText()
            }
        }

        val clipBtn = Button(this).apply {
            text = "Буфер"
            isAllCaps = false
            textSize = 11f
            background = keyBg("#2B2B35", 8f)
            setTextColor(Color.WHITE)
            setPadding(dp(9), 0, dp(9), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply {
                leftMargin = dp(4)
            }
            setOnClickListener { pasteFromClipboard() }
        }

        typosBtn = Button(this).apply {
            text = if (typosEnabled) "Опеч: ВКЛ" else "Опеч: ВЫКЛ"
            isAllCaps = false
            textSize = 11f
            background = keyBg("#2B2B35", 8f)
            setTextColor(Color.WHITE)
            setPadding(dp(9), 0, dp(9), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply {
                leftMargin = dp(4)
            }
            setOnClickListener {
                typosEnabled = !typosEnabled
                typosBtn.text = if (typosEnabled) "Опеч: ВКЛ" else "Опеч: ВЫКЛ"
            }
        }

        speedLabel = TextView(this).apply {
            text = "$currentWpm WPM"
            setTextColor(Color.parseColor("#E4E4E7"))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(5), 0, dp(2), 0)
        }

        val speedSeek = SeekBar(this).apply {
            max = 370
            progress = (currentWpm - 30).coerceIn(0, 370)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    currentWpm = progress + 30
                    speedLabel.text = "$currentWpm WPM"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        topBar.addView(startStopBtn)
        topBar.addView(resetBtn)
        topBar.addView(clipBtn)
        topBar.addView(typosBtn)
        topBar.addView(speedLabel)
        topBar.addView(speedSeek)
        root.addView(topBar)

        statusText = TextView(this).apply {
            setTextColor(Color.parseColor("#A1A1AA"))
            textSize = 11f
            setPadding(dp(6), dp(2), dp(6), dp(6))
        }
        updateStatusText()
        root.addView(statusText)

        keyboardContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(keyboardContainer)

        rebuildKeyboard()
        return root
    }

    private fun updateStatusText() {
        val pct = if (targetText.isNotEmpty()) ((currentIndex * 100) / targetText.length).coerceIn(0, 100) else 0
        val rangeStr = if (minWords > 0 && maxWords > 0) "$minWords-$maxWords сл." else "весь текст"
        statusText.text = "[$pct% | $rangeStr] ${targetText.replace("
", " ").take(48)}"
    }

    private fun pasteFromClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()
        if (!clip.isNullOrEmpty()) {
            targetText = clip
            currentIndex = 0
            wordsCompletedInMsg = 0
            updateStatusText()
        }
    }

    private fun rebuildKeyboard() {
        keyboardContainer.removeAllViews()
        keyButtons.clear()

        val rows: List<String> = when (currentMode) {
            LayoutMode.RU -> listOf("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю")
            LayoutMode.EN -> listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
            LayoutMode.SYMBOLS -> listOf("1234567890", "@#\$%&-+()/", "*"':;!?.,_")
        }

        val keyHeight = dp(44)
        val marginH = dp(2)
        val marginV = dp(3)

        for (row in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (rawChar in row) {
                val displayChar = if (isShifted && rawChar.isLetter()) rawChar.uppercaseChar() else rawChar
                val btn = Button(this).apply {
                    text = displayChar.toString()
                    isAllCaps = false
                    textSize = 17f
                    setTextColor(Color.WHITE)
                    background = keyBg("#26262E", 8f)
                    stateListAnimator = null
                    layoutParams = LinearLayout.LayoutParams(0, keyHeight, 1f).apply {
                        setMargins(marginH, marginV, marginH, marginV)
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

        fun makeActionBtn(label: String, weight: Float, bgHex: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 14f
                setTextColor(Color.WHITE)
                background = keyBg(bgHex, 8f)
                stateListAnimator = null
                setPadding(0, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, keyHeight, weight).apply {
                    setMargins(marginH, marginV, marginH, marginV)
                }
                setOnClickListener { onClick() }
            }
        }

        val shiftBtn = makeActionBtn(
            "⇧",
            1.3f,
            if (isShifted) "#3B82F6" else "#34343E"
        ) {
            isShifted = !isShifted
            rebuildKeyboard()
        }

        val modeBtn = makeActionBtn(
            if (currentMode == LayoutMode.SYMBOLS) "АБВ" else "?123",
            1.3f,
            "#34343E"
        ) {
            currentMode = if (currentMode == LayoutMode.SYMBOLS) LayoutMode.RU else LayoutMode.SYMBOLS
            rebuildKeyboard()
        }

        val langBtn = makeActionBtn(
            if (currentMode == LayoutMode.EN) "RU" else "EN",
            1.2f,
            "#34343E"
        ) {
            currentMode = if (currentMode == LayoutMode.EN) LayoutMode.RU else LayoutMode.EN
            rebuildKeyboard()
        }

        val spaceBtn = Button(this).apply {
            text = when (currentMode) {
                LayoutMode.RU -> "Русский"
                LayoutMode.EN -> "English"
                LayoutMode.SYMBOLS -> "Пробел"
            }
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.parseColor("#A1A1AA"))
            background = keyBg("#26262E", 8f)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(0, keyHeight, 3.6f).apply {
                setMargins(marginH, marginV, marginH, marginV)
            }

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
                        if (abs(dx) > 20f) {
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

        val backspaceBtn = makeActionBtn("⌫", 1.4f, "#34343E") {
            sendBackspace()
        }
        keyButtons[''] = backspaceBtn

        val enterBtn = makeActionBtn("➤", 1.4f, "#2563EB") {
            sendDesktopEnter()
        }

        bottomRow.addView(shiftBtn)
        bottomRow.addView(modeBtn)
        bottomRow.addView(langBtn)
        bottomRow.addView(spaceBtn)
        bottomRow.addView(backspaceBtn)
        bottomRow.addView(enterBtn)
        keyboardContainer.addView(bottomRow)
    }

    // Настоящая десктопная отправка Enter / IME_ACTION_SEND
    private fun sendDesktopEnter() {
        val ic = currentInputConnection ?: return
        ic.finishComposingText()

        val actionSent = ic.performEditorAction(EditorInfo.IME_ACTION_SEND)
        if (!actionSent) {
            ic.performEditorAction(EditorInfo.IME_ACTION_GO)
        }

        val now = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(
            now,
            now,
            KeyEvent.ACTION_DOWN,
            KeyEvent.KEYCODE_ENTER,
            0,
            0,
            -1,
            0,
            KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        )
        val upEvent = KeyEvent(
            now,
            now + 15L,
            KeyEvent.ACTION_UP,
            KeyEvent.KEYCODE_ENTER,
            0,
            0,
            -1,
            0,
            KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        )
        ic.sendKeyEvent(downEvent)
        ic.sendKeyEvent(upEvent)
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

    private fun rollNewWordTarget() {
        wordsCompletedInMsg = 0
        targetWordsForMsg = if (minWords > 0 && maxWords >= minWords) {
            Random.nextInt(minWords, maxWords + 1)
        } else {
            Int.MAX_VALUE
        }
    }

    private fun toggleTyping() {
        if (isTyping) {
            stopTyping()
        } else {
            reloadPrefs()
            if (targetText.isEmpty()) return
            if (currentIndex >= targetText.length) {
                currentIndex = 0
            }
            while (currentIndex < targetText.length && targetText[currentIndex].isWhitespace()) {
                currentIndex++
            }
            rollNewWordTarget()
            isTyping = true
            startStopBtn.text = "STOP"
            startStopBtn.background = keyBg("#DC2626", 8f)
            scheduleNextStep()
        }
    }

    private fun stopTyping() {
        isTyping = false
        handler.removeCallbacksAndMessages(null)
        startStopBtn.text = "START"
        startStopBtn.background = keyBg("#16A34A", 8f)
        updateStatusText()
    }

    private fun scheduleNextStep() {
        if (!isTyping) return

        // Дошли до конца текста
        if (currentIndex >= targetText.length) {
            if (autoSendEnabled) {
                sendDesktopEnter()
            }
            currentIndex = 0
            wordsCompletedInMsg = 0
            stopTyping()
            return
        }

        val ch = targetText[currentIndex]

        // Граница слова: пробел или перевод строки
        if (ch.isWhitespace()) {
            wordsCompletedInMsg++
            while (currentIndex < targetText.length && targetText[currentIndex].isWhitespace()) {
                currentIndex++
            }

            val hasMoreText = currentIndex < targetText.length
            val hitWordLimit = (minWords > 0 && maxWords >= minWords && wordsCompletedInMsg >= targetWordsForMsg)

            if (hitWordLimit) {
                if (autoSendEnabled) {
                    sendDesktopEnter()
                }
                rollNewWordTarget()
                updateStatusText()

                if (!hasMoreText) {
                    stopTyping()
                    return
                }

                // Короткая десктопная пауза между сообщениями
                val nextMsgDelay = max(90L, (14000L / currentWpm))
                handler.postDelayed({ scheduleNextStep() }, nextMsgDelay)
                return
            } else if (hasMoreText) {
                // Обычный пробел между словами в одном сообщении
                commitChar(' ')
                handler.postDelayed({ scheduleNextStep() }, calculateDesktopDelay(' '))
                return
            } else {
                if (autoSendEnabled) {
                    sendDesktopEnter()
                }
                stopTyping()
                return
            }
        }

        val lowerChar = ch.lowercaseChar()
        if (lowerChar in "qwertyuiopasdfghjklzxcvbnm" && currentMode != LayoutMode.EN) {
            currentMode = LayoutMode.EN
            rebuildKeyboard()
        } else if (lowerChar in "йцукенгшщзхъфывапролджэячсмитьбю" && currentMode != LayoutMode.RU) {
            currentMode = LayoutMode.RU
            rebuildKeyboard()
        }

        // Опечатка строго без исправления: ставим соседний символ и идём дальше
        val neighbors = adjacentKeys[lowerChar]
        val outChar = if (typosEnabled && neighbors != null && Random.nextInt(100) < 4) {
            val typo = neighbors.random()
            if (ch.isUpperCase()) typo.uppercaseChar() else typo
        } else {
            ch
        }

        commitChar(outChar)
        currentIndex++
        if (currentIndex % 12 == 0) {
            updateStatusText()
        }
        handler.postDelayed({ scheduleNextStep() }, calculateDesktopDelay(outChar))
    }

    private fun commitChar(ch: Char) {
        animateKeyPress(ch.lowercaseChar())
        currentInputConnection?.commitText(ch.toString(), 1)
    }

    private fun animateKeyPress(ch: Char) {
        val btn = keyButtons[ch] ?: return
        val baseColor = if (ch == '') "#34343E" else "#26262E"
        btn.background = keyBg("#52525E", 8f)
        btn.scaleX = 0.94f
        btn.scaleY = 0.94f

        handler.postDelayed({
            btn.background = keyBg(baseColor, 8f)
            btn.scaleX = 1.0f
            btn.scaleY = 1.0f
        }, 45L)
    }

    private fun sendBackspace() {
        currentInputConnection?.deleteSurroundingText(1, 0)
    }

    // Честный WPM: 1 слово = 5 символов => 60000 / (WPM * 5) = 12000 / WPM мс на символ
    private fun calculateDesktopDelay(ch: Char): Long {
        val msPerChar = 12000.0 / currentWpm
        val jitter = Random.nextDouble(0.85, 1.15)
        var delay = (msPerChar * jitter).toLong()
        if (ch in listOf('.', ',', '!', '?')) {
            delay += (msPerChar * 0.25).toLong()
        }
        return max(8L, delay)
    }
}
