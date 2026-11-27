package com.example.darknesskeyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

data class AutoSlot(
    val index: Int,
    val text: String,
    val enabled: Boolean
)

class AutoSlotsStore(context: Context) {
    private val prefs = context.getSharedPreferences("dark_keyboard_70_slots", Context.MODE_PRIVATE)

    fun getAllSlots(): List<AutoSlot> {
        return (1..70).map { i ->
            AutoSlot(
                index = i,
                text = prefs.getString("slot_text_$i", "") ?: "",
                enabled = prefs.getBoolean("slot_enabled_$i", false)
            )
        }
    }

    fun saveSlot(index: Int, text: String, enabled: Boolean) {
        prefs.edit()
            .putString("slot_text_$index", text)
            .putBoolean("slot_enabled_$index", enabled)
            .apply()
    }

    fun getEnabledTexts(): List<String> {
        return getAllSlots()
            .filter { it.enabled && it.text.isNotBlank() }
            .map { it.text }
    }
}

class MainActivity : Activity() {

    private lateinit var store: AutoSlotsStore

    private fun cardBg(colorHex: String, strokeHex: String = "#27272A"): GradientDrawable {
        return GradientDrawable().apply {
            cornerRadius = 20f
            setColor(Color.parseColor(colorHex))
            setStroke(2, Color.parseColor(strokeHex))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AutoSlotsStore(this)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#060608"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 36, 24, 70)
        }
        scroll.addView(container)
        setContentView(scroll)

        val title = TextView(this).apply {
            text = "كيبورد الظلام التام — 70 خانة"
            textSize = 21f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 10)
        }

        val subtitle = TextView(this).apply {
            text = "احفظ نصوصك وفعّل الخانات، ثم فعّل الكيبورد من إعدادات الجوال"
            textSize = 13f
            setTextColor(Color.parseColor("#A1A1AA"))
            setPadding(0, 0, 0, 24)
        }

        container.addView(title)
        container.addView(subtitle)

        store.getAllSlots().forEach { slot ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = cardBg("#111116")
                setPadding(22, 22, 22, 22)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 0, 18)
                }
            }

            val label = TextView(this).apply {
                text = "خانة ${slot.index} • ${if (slot.enabled) "مفعلة" else "معطلة"}"
                textSize = 14f
                setTextColor(if (slot.enabled) Color.parseColor("#4ADE80") else Color.parseColor("#A1A1AA"))
                setPadding(0, 0, 0, 10)
            }

            val input = EditText(this).apply {
                setText(slot.text)
                hint = "اكتب النص الجاهز هنا..."
                setHintTextColor(Color.parseColor("#71717A"))
                setTextColor(Color.WHITE)
                textSize = 15f
                background = cardBg("#191922", "#3F3F46")
                setPadding(18, 16, 18, 16)
            }

            val buttonsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 14, 0, 0)
            }

            val btnEnable = Button(this).apply {
                text = "تفعيل"
                setTextColor(Color.WHITE)
                background = cardBg("#15803D", "#22C55E")
                layoutParams = LinearLayout.LayoutParams(0, 104, 1f).apply {
                    setMargins(0, 0, 10, 0)
                }
                setOnClickListener {
                    store.saveSlot(slot.index, input.text.toString(), true)
                    label.text = "خانة ${slot.index} • مفعلة"
                    label.setTextColor(Color.parseColor("#4ADE80"))
                    Toast.makeText(this@MainActivity, "تم تفعيل خانة ${slot.index}", Toast.LENGTH_SHORT).show()
                }
            }

            val btnDisable = Button(this).apply {
                text = "إلغاء التفعيل"
                setTextColor(Color.WHITE)
                background = cardBg("#27272A", "#52525B")
                layoutParams = LinearLayout.LayoutParams(0, 104, 1f).apply {
                    setMargins(10, 0, 0, 0)
                }
                setOnClickListener {
                    store.saveSlot(slot.index, input.text.toString(), false)
                    label.text = "خانة ${slot.index} • معطلة"
                    label.setTextColor(Color.parseColor("#A1A1AA"))
                    Toast.makeText(this@MainActivity, "تم إلغاء تفعيل خانة ${slot.index}", Toast.LENGTH_SHORT).show()
                }
            }

            buttonsRow.addView(btnEnable)
            buttonsRow.addView(btnDisable)

            card.addView(label)
            card.addView(input)
            card.addView(buttonsRow)
            container.addView(card)
        }
    }
}

class DarkKeyboardService : InputMethodService() {

    private lateinit var store: AutoSlotsStore
    private lateinit var keyPreview: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var isAutoRunning = false
    private var showSymbols = false

    override fun onCreate() {
        super.onCreate()
        store = AutoSlotsStore(this)
    }

    private fun keyBg(normalHex: String, strokeHex: String = "#38383E", radius: Float = 16f): GradientDrawable {
        return GradientDrawable().apply {
            cornerRadius = radius
            setColor(Color.parseColor(normalHex))
            setStroke(2, Color.parseColor(strokeHex))
        }
    }

    private fun circleBg(normalHex: String): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(normalHex))
        }
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0B0D"))
            setPadding(8, 8, 8, 12)
        }

        // شريط علوي مدمج وسريع لمعاينة الحرف والتحكم بالأوتو
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(2, 0, 2, 8)
        }

        keyPreview = TextView(this).apply {
            text = "العربية"
            textSize = 14f
            setTextColor(Color.WHITE)
            background = keyBg("#1C1C20", "#3F3F46", 14f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, 74, 1.15f).apply {
                setMargins(3, 0, 3, 0)
            }
        }

        val btnAuto = Button(this).apply {
            text = "أوتو"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = keyBg("#26262B", "#52525B", 14f)
            layoutParams = LinearLayout.LayoutParams(0, 74, 0.85f).apply {
                setMargins(3, 0, 3, 0)
            }
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                val intent = Intent(this@DarkKeyboardService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
        }

        val btnRun = Button(this).apply {
            text = "تشغيل"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = keyBg("#15803D", "#22C55E", 14f)
            layoutParams = LinearLayout.LayoutParams(0, 74, 0.95f).apply {
                setMargins(3, 0, 3, 0)
            }
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                runEnabledSlots()
            }
        }

        val btnStop = Button(this).apply {
            text = "إيقاف"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = keyBg("#991B1B", "#EF4444", 14f)
            layoutParams = LinearLayout.LayoutParams(0, 74, 0.85f).apply {
                setMargins(3, 0, 3, 0)
            }
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                isAutoRunning = false
                handler.removeCallbacksAndMessages(null)
                keyPreview.text = "توقف"
                keyPreview.background = keyBg("#1C1C20", "#3F3F46", 14f)
            }
        }

        topBar.addView(keyPreview)
        topBar.addView(btnAuto)
        topBar.addView(btnRun)
        topBar.addView(btnStop)
        root.addView(topBar)

        // الصف الأول مطابق للصورة مع رقم صغير في الزاوية العلوية
        val row1Chars = listOf("ج", "ح", "خ", "ه", "ع", "غ", "ف", "ق", "ث", "ص", "ض")
        val row1Nums = listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠", "")

        val row1Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 3, 0, 4)
            }
        }

        row1Chars.forEachIndexed { idx, ch ->
            val subNum = row1Nums.getOrElse(idx) { "" }
            val cell = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, 128, 1f).apply {
                    setMargins(2, 0, 2, 0)
                }
                background = keyBg("#2A2A2E", "#45454C", 16f)
            }

            val mainChar = TextView(this).apply {
                text = if (showSymbols && subNum.isNotEmpty()) subNum else ch
                textSize = 21f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            cell.addView(mainChar)

            if (subNum.isNotEmpty() && !showSymbols) {
                val hintNum = TextView(this).apply {
                    text = subNum
                    textSize = 10f
                    setTextColor(Color.parseColor("#D4D4D8"))
                    setPadding(0, 6, 10, 0)
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.END
                    )
                }
                cell.addView(hintNum)
            }

            cell.setOnTouchListener { v, event ->
                val outText = if (showSymbols && subNum.isNotEmpty()) subNum else ch
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = keyBg("#3B82F6", "#93C5FD", 16f)
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        showKeyPress(outText)
                        currentInputConnection?.commitText(outText, 1)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = keyBg("#2A2A2E", "#45454C", 16f)
                    }
                }
                true
            }

            row1Layout.addView(cell)
        }
        root.addView(row1Layout)

        // الصف الثاني مطابق للصورة
        val row2Chars = listOf("ط", "ك", "م", "ن", "ت", "ا", "ل", "ب", "ي", "س", "ش")
        root.addView(buildCharRow(row2Chars, 128))

        // الصف الثالث مع زر الحذف في أقصى اليمين مثل الصورة
        val row3Chars = listOf("د", "ظ", "ز", "و", "ة", "ى", "ر", "ؤ", "ء", "ذ")
        val row3Layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 3, 0, 5)
            }
        }

        val delKey = Button(this).apply {
            text = "⌫"
            textSize = 18f
            setTextColor(Color.WHITE)
            background = keyBg("#2A2A2E", "#45454C", 16f)
            layoutParams = LinearLayout.LayoutParams(0, 124, 1.25f).apply {
                setMargins(2, 0, 5, 0)
            }
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = keyBg("#991B1B", "#EF4444", 16f)
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        showKeyPress("⌫")
                        currentInputConnection?.deleteSurroundingText(1, 0)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = keyBg("#2A2A2E", "#45454C", 16f)
                    }
                }
                true
            }
        }
        row3Layout.addView(delKey)

        row3Chars.forEach { ch ->
            row3Layout.addView(buildKeyButton(ch, 124, 1f))
        }
        root.addView(row3Layout)

        // الصف الرابع السفلي: ؟٣٢١ ، إيموجي ، مسافة (العربية) ، نقطة ، زر إدخال أزرق
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 4, 0, 2)
            }
        }

        val symBtn = Button(this).apply {
            text = "؟٣٢١"
            textSize = 14f
            setTextColor(Color.WHITE)
            background = keyBg("#252529", "#3F3F46", 16f)
            layoutParams = LinearLayout.LayoutParams(0, 116, 1.35f).apply {
                setMargins(3, 0, 4, 0)
            }
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                showSymbols = !showSymbols
                keyPreview.text = if (showSymbols) "أرقام" else "العربية"
            }
        }

        val emojiBtn = Button(this).apply {
            text = "☺"
            textSize = 18f
            setTextColor(Color.parseColor("#E4E4E7"))
            background = Color.TRANSPARENT.let {
                GradientDrawable().apply { setColor(it) }
            }
            layoutParams = LinearLayout.LayoutParams(0, 116, 0.8f).apply {
                setMargins(2, 0, 2, 0)
            }
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                showKeyPress("☺")
                currentInputConnection?.commitText("😊", 1)
            }
        }

        val spaceBtn = Button(this).apply {
            text = "العربية"
            textSize = 15f
            setTextColor(Color.parseColor("#E4E4E7"))
            background = keyBg("#252529", "#3F3F46", 16f)
            layoutParams = LinearLayout.LayoutParams(0, 116, 3.8f).apply {
                setMargins(4, 0, 4, 0)
            }
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = keyBg("#3F3F46", "#71717A", 16f)
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        showKeyPress("␣")
                        currentInputConnection?.commitText(" ", 1)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = keyBg("#252529", "#3F3F46", 16f)
                    }
                }
                true
            }
        }

        val dotBtn = Button(this).apply {
            text = "."
            textSize = 22f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply { setColor(Color.TRANSPARENT) }
            layoutParams = LinearLayout.LayoutParams(0, 116, 0.75f).apply {
                setMargins(2, 0, 4, 0)
            }
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        showKeyPress(".")
                        currentInputConnection?.commitText(".", 1)
                    }
                }
                true
            }
        }

        val enterCircle = Button(this).apply {
            text = "→"
            textSize = 20f
            setTextColor(Color.WHITE)
            background = circleBg("#7AA2E3")
            layoutParams = LinearLayout.LayoutParams(116, 116).apply {
                setMargins(4, 0, 2, 0)
            }
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = circleBg("#3B82F6")
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        showKeyPress("↵")
                        currentInputConnection?.commitText("\n", 1)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = circleBg("#7AA2E3")
                    }
                }
                true
            }
        }

        bottomRow.addView(symBtn)
        bottomRow.addView(emojiBtn)
        bottomRow.addView(spaceBtn)
        bottomRow.addView(dotBtn)
        bottomRow.addView(enterCircle)
        root.addView(bottomRow)

        return root
    }

    private fun buildCharRow(chars: List<String>, heightPx: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 3, 0, 4)
            }
            chars.forEach { ch ->
                addView(buildKeyButton(ch, heightPx, 1f))
            }
        }
    }

    private fun buildKeyButton(ch: String, heightPx: Int, weight: Float): Button {
        return Button(this).apply {
            text = ch
            textSize = 21f
            setTextColor(Color.WHITE)
            background = keyBg("#2A2A2E", "#45454C", 16f)
            layoutParams = LinearLayout.LayoutParams(0, heightPx, weight).apply {
                setMargins(2, 0, 2, 0)
            }
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = keyBg("#3B82F6", "#93C5FD", 16f)
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        showKeyPress(ch)
                        currentInputConnection?.commitText(ch, 1)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = keyBg("#2A2A2E", "#45454C", 16f)
                    }
                }
                true
            }
        }
    }

    private fun showKeyPress(label: String) {
        keyPreview.text = label
        keyPreview.background = keyBg("#2563EB", "#60A5FA", 14f)
        handler.postDelayed({
            if (!isAutoRunning) {
                keyPreview.background = keyBg("#1C1C20", "#3F3F46", 14f)
            }
        }, 90)
    }

    private fun runEnabledSlots() {
        val ic: InputConnection = currentInputConnection ?: return
        val enabledList = store.getEnabledTexts()
        if (enabledList.isEmpty()) {
            keyPreview.text = "فارغ"
            return
        }

        isAutoRunning = true
        var delayMs = 0L

        enabledList.forEach { phrase ->
            phrase.forEach { ch ->
                val strChar = ch.toString()
                handler.postDelayed({
                    if (!isAutoRunning) return@postDelayed
                    keyPreview.text = strChar
                    keyPreview.background = keyBg("#2563EB", "#60A5FA", 14f)
                    currentInputConnection?.commitText(strChar, 1) ?: ic.commitText(strChar, 1)
                }, delayMs)
                delayMs += 12L
            }
            handler.postDelayed({
                if (!isAutoRunning) return@postDelayed
                currentInputConnection?.commitText(" ", 1) ?: ic.commitText(" ", 1)
            }, delayMs)
            delayMs += 16L
        }

        handler.postDelayed({
            isAutoRunning = false
            keyPreview.text = "تم"
            keyPreview.background = keyBg("#1C1C20", "#3F3F46", 14f)
        }, delayMs + 20L)
    }
}
