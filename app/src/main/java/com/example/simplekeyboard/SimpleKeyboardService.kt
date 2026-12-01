package com.example.simplekeyboard

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SimpleKeyboardService : InputMethodService(), View.OnClickListener {

    private var isArabic = true
    private var isShift = false
    private var isCtrl = false
    private var isFloating = false // هل الكيبورد عائم؟

    private data class K(val display: String, val qwerty: String = "")

    private val ctrlShortcutKeys = setOf("a", "c", "v", "x", "z", "y", "f", "s")

    // مصفوفة الحروف العربية كاملة (تمت إضافة الكاف)
    private val arabicRows: List<List<K>> = listOf(
        listOf(K("ض","q"), K("ص","w"), K("ث","e"), K("ق","r"), K("ف","t"), K("غ","y"), K("ع","u"), K("ه","i"), K("خ","o"), K("ح","p")),
        listOf(K("ش","a"), K("س","s"), K("ي","d"), K("ب","f"), K("ل","g"), K("ا","h"), K("ت","j"), K("ن","k"), K("م","l"), K("ك",";")),
        listOf(K("SHIFT"), K("ذ","z"), K("ء","x"), K("ؤ","c"), K("ر","v"), K("لا","b"), K("ى","n"), K("ة","m"), K("و",","), K("ز","."), K("ظ","/"), K("BACK")),
        listOf(K("CTRL"), K("AR/EN"), K("،"), K("SPACE"), K("ENTER"))
    )

    private val englishRows: List<List<K>> = listOf(
        listOf(K("q"), K("w"), K("e"), K("r"), K("t"), K("y"), K("u"), K("i"), K("o"), K("p")),
        listOf(K("a"), K("s"), K("d"), K("f"), K("g"), K("h"), K("j"), K("k"), K("l")),
        listOf(K("SHIFT"), K("z"), K("x"), K("c"), K("v"), K("b"), K("n"), K("m"), K("BACK")),
        listOf(K("CTRL"), K("AR/EN"), K(","), K("SPACE"), K("ENTER"))
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1a1a1a"))
            setPadding(4, 4, 4, 4)
        }

        // 1. شريط الأدوات العلوي (للسحب والتحكم)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#333333"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 80)
            gravity = Gravity.CENTER_VERTICAL
        }

        val dragHandle = TextView(this).apply {
            text = "  ≡ اسحب من هنا  "
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }

        // برمجة سحب الكيبورد
        dragHandle.setOnTouchListener { _, event ->
            if (isFloating && window != null) {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        val params = window!!.window!!.attributes
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val params = window!!.window!!.attributes
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        window!!.window!!.attributes = params
                        true
                    }
                    else -> false
                }
            } else false
        }

        // زر التبديل بين وضع العائم ووضع الشاشة الكاملة
        val floatBtn = TextView(this).apply {
            text = if (isFloating) " ⬇ تثبيت " else " ↗️ عائم "
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(20, 0, 20, 0)
            gravity = Gravity.CENTER
            setOnClickListener { toggleFloatingMode() }
        }

        topBar.addView(dragHandle)
        topBar.addView(floatBtn)
        
        // إخفاء الشريط العلوي إذا لم نكن في وضع العائم (لأنه يستهلك مساحة)
        if (isFloating) {
            root.addView(topBar)
        }

        // 2. رسم الأزرار
        val rows = if (isCtrl) englishRows else if (isArabic) arabicRows else englishRows

        for (row in rows) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            for (key in row) rowView.addView(createButton(key))
            root.addView(rowView)
        }
        return root
    }

    private fun createButton(key: K): Button {
        return Button(this).apply {
            text = labelFor(key)
            textSize = 16f
            minWidth = 0
            minimumWidth = 0
            isAllCaps = false
            setPadding(0, 0, 0, 0)
            setBackgroundColor(bgFor(key))
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            tag = key
            setOnClickListener(this@SimpleKeyboardService)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weightFor(key))
        }
    }

    private fun labelFor(key: K): String = when (key.display) {
        "SHIFT" -> if (isShift) "⇧ ON" else "⇧"
        "CTRL" -> if (isCtrl) "Ctrl ✓" else "Ctrl"
        "AR/EN" -> if (isArabic) "EN" else "ع"
        "SPACE" -> "مسافة"
        "BACK" -> "⌫"
        "ENTER" -> "↵"
        else -> if (!isArabic && isShift && key.display.length == 1) key.display.uppercase() else key.display
    }

    private fun bgFor(key: K): Int {
        val d = key.display
        return when {
            d == "CTRL" && isCtrl -> Color.parseColor("#FF9500")
            isCtrl && key.qwerty in ctrlShortcutKeys -> Color.parseColor("#34c759")
            d == "SHIFT" && isShift -> Color.parseColor("#FF9500")
            d == "ENTER" -> Color.parseColor("#0a84ff")
            d == "AR/EN" -> Color.parseColor("#2c2c2e")
            d in setOf("SHIFT","BACK","SPACE","CTRL") -> Color.parseColor("#3a3a3a")
            else -> Color.parseColor("#4a4a4a")
        }
    }

    private fun weightFor(key: K): Float = when (key.display) {
        "SPACE" -> 4f
        "SHIFT", "BACK", "ENTER", "CTRL" -> 1.5f
        else -> 1f
    }

    override fun onClick(v: View) {
        // إضافة اهتزاز خفيف عند الضغط
        v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)

        val key = v.tag as K
        when (key.display) {
            "SHIFT" -> {
                if (isCtrl) isCtrl = false else isShift = !isShift
                refresh()
            }
            "CTRL" -> {
                isCtrl = !isCtrl
                if (isCtrl) isShift = false
                refresh()
            }
            "AR/EN" -> {
                isArabic = !isArabic
                isShift = false; isCtrl = false
                refresh()
            }
            "SPACE" -> { commit(" "); resetCtrl() }
            "BACK" -> {
                if (isCtrl) { sendCtrlKey(KeyEvent.KEYCODE_DEL); resetCtrl() }
                else currentInputConnection?.deleteSurroundingText(1, 0)
            }
            "ENTER" -> {
                if (isCtrl) { sendCtrlKey(KeyEvent.KEYCODE_ENTER); resetCtrl() }
                else handleEnter()
            }
            else -> {
                if (isCtrl) {
                    handleCtrlLetter(key.qwerty)
                    resetCtrl()
                } else {
                    val text = if (!isArabic && isShift && key.display.length == 1) key.display.uppercase() else key.display
                    commit(text)
                    if (isShift && !isArabic) { isShift = false; refresh() }
                }
            }
        }
    }

    private fun handleCtrlLetter(qwerty: String) {
        val keyCode = when (qwerty) {
            "a" -> KeyEvent.KEYCODE_A
            "c" -> KeyEvent.KEYCODE_C
            "v" -> KeyEvent.KEYCODE_V
            "x" -> KeyEvent.KEYCODE_X
            "z" -> KeyEvent.KEYCODE_Z
            "y" -> KeyEvent.KEYCODE_Y
            "s" -> KeyEvent.KEYCODE_S
            "f" -> KeyEvent.KEYCODE_F
            else -> return
        }
        sendCtrlKey(keyCode)
    }

    private fun sendCtrlKey(keyCode: Int) {
        val ic = currentInputConnection ?: return
        val now = System.currentTimeMillis()
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: 0
        if (action != 0 && action != EditorInfo.IME_ACTION_NONE) ic.performEditorAction(action)
        else ic.commitText("\n", 1)
    }

    private fun commit(text: String) = currentInputConnection?.commitText(text, 1) ?: Unit
    private fun resetCtrl() { if (isCtrl) { isCtrl = false; refresh() } }
    private fun refresh() { setInputView(onCreateInputView()) }

    // --- إعدادات التحكم في النافذة (العائم / المثبت) ---
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    private fun toggleFloatingMode() {
        isFloating = !isFloating
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val params = window?.window?.attributes ?: return
        
        if (isFloating) {
            // تحويل الكيبورد إلى نافذة عائمة
            params.gravity = Gravity.TOP or Gravity.START
            params.width = (resources.displayMetrics.widthPixels * 0.85).toInt()
            params.height = (resources.displayMetrics.heightPixels * 0.45).toInt()
            params.x = 100
            params.y = 300
        } else {
            // إعادته لأسفل الشاشة
            params.gravity = Gravity.BOTTOM
            params.width = ViewGroup.LayoutParams.MATCH_PARENT
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT
        }
        
        window?.window?.attributes = params
        refresh() // إعادة رسم الكيبورد
    }
}