package com.example.simplekeyboard

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast

class SimpleKeyboardService : InputMethodService(), View.OnClickListener {

    private var isArabic = true
    private var isShift = false
    private var isCtrl = false
    private var isFloating = false 

    private val colorBg = Color.parseColor("#181818")
    private val colorKey = Color.parseColor("#262626")
    private val colorText = Color.parseColor("#E6B85C")
    private val colorActive = Color.parseColor("#E6B85C")
    private val colorShortcut = Color.parseColor("#34c759") // لون أخضر للاختصارات

    private data class K(val display: String, val qwerty: String = "")

    // الحروف الإنجليزية التي تدعم اختصارات Ctrl
    private val ctrlShortcutKeys = setOf("a", "c", "v", "x", "z", "y", "f", "s")
    
    // الحروف العربية التي تدعم الاختصارات
    private val arabicShortcutKeys = setOf("ن", "ل", "ق", "ح", "ت", "ر", "ه", "ع", "ش")

    private var popupWindow: PopupWindow? = null

    // مصفوفة الحروف العربية (تمت إضافة صف الأسهم في الأعلى)
    private val arabicRows: List<List<K>> = listOf(
        listOf(K("◀"), K("ARROW_SPACE"), K("▶")), // صف الأسهم
        listOf(K("1"), K("2"), K("3"), K("4"), K("5"), K("6"), K("7"), K("8"), K("9"), K("0")),
        listOf(K("ض","q"), K("ص","w"), K("ث","e"), K("ق","r"), K("ف","t"), K("غ","y"), K("ع","u"), K("ه","i"), K("خ","o"), K("ح","p"), K("ج","[")),
        listOf(K("ش","a"), K("س","s"), K("ي","d"), K("ب","f"), K("ل","g"), K("ا","h"), K("ت","j"), K("ن","k"), K("م","l"), K("ك",";"), K("ط","'")),
        listOf(K("ذ","z"), K("ء","x"), K("ؤ","c"), K("ر","v"), K("ى","b"), K("ة","n"), K("و","m"), K("ز",","), K("ظ","."), K("د","/"), K("⌫")),
        listOf(K("SHIFT"), K("CTRL"), K("،"), K("SPACE"), K("."), K("ENTER"))
    )

    // مصفوفة الحروف الإنجليزية
    private val englishRows: List<List<K>> = listOf(
        listOf(K("◀"), K("ARROW_SPACE"), K("▶")), // صف الأسهم
        listOf(K("1"), K("2"), K("3"), K("4"), K("5"), K("6"), K("7"), K("8"), K("9"), K("0")),
        listOf(K("q","q"), K("w","w"), K("e","e"), K("r","r"), K("t","t"), K("y","y"), K("u","u"), K("i","i"), K("o","o"), K("p","p")),
        listOf(K("a","a"), K("s","s"), K("d","d"), K("f","f"), K("g","g"), K("h","h"), K("j","j"), K("k","k"), K("l","l")),
        listOf(K("SHIFT"), K("z","z"), K("x","x"), K("c","c"), K("v","v"), K("b","b"), K("n","n"), K("m","m"), K("⌫")),
        listOf(K("CTRL"), K("AR/EN"), K(","), K("SPACE"), K("."), K("ENTER"))
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorBg)
            setPadding(6, 6, 6, 6)
        }

        if (isFloating) {
            val topBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(Color.parseColor("#333333"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 80)
                gravity = Gravity.CENTER_VERTICAL
            }

            val dragHandle = TextView(this).apply {
                text = "  ≡ اسحب من هنا  "
                setTextColor(colorText)
                textSize = 14f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }

            dragHandle.setOnTouchListener { _, event ->
                if (window != null) {
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            val params = window!!.window!!.attributes
                            initialX = params.x; initialY = params.y
                            initialTouchX = event.rawX; initialTouchY = event.rawY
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

            val floatBtn = TextView(this).apply {
                text = " ⬇ تثبيت "
                setTextColor(colorText)
                textSize = 14f
                setPadding(20, 0, 20, 0)
                gravity = Gravity.CENTER
                setOnClickListener { toggleFloatingMode() }
            }

            topBar.addView(dragHandle)
            topBar.addView(floatBtn)
            root.addView(topBar)
        }

        // إزالة شرط الانتقال للإنجليزية عند تفعيل الاختصار
        val rows = if (isArabic) arabicRows else englishRows

        for ((index, row) in rows.withIndex()) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                val weight = when(index) {
                    0 -> 0.6f // صف الأسهم
                    1 -> 0.8f // صف الأرقام
                    else -> 1f
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, weight)
            }
            for (key in row) rowView.addView(createButton(key))
            root.addView(rowView)
        }

        if (!isFloating) {
            val floatToggle = TextView(this).apply {
                text = "↗️ تحويل إلى نافذة عائمة"
                setTextColor(colorText)
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, 10, 0, 10)
                setOnClickListener { toggleFloatingMode() }
            }
            root.addView(floatToggle)
        }

        return root
    }

    private fun createButton(key: K): Button {
        val isGreenShortcut = (isCtrl && isArabic && key.display in arabicShortcutKeys) ||
                              (isCtrl && !isArabic && key.qwerty in ctrlShortcutKeys)

        val bgDrawable = GradientDrawable().apply {
            setColor(if (isKeyActive(key)) colorActive else if (isGreenShortcut) colorShortcut else colorKey)
            cornerRadius = 15f
        }

        return Button(this).apply {
            text = labelFor(key)
            textSize = 20f
            minWidth = 0
            minimumWidth = 0
            isAllCaps = false
            setPadding(0, 0, 0, 0)
            background = bgDrawable
            setTextColor(if (isKeyActive(key)) colorBg else if (isGreenShortcut) Color.WHITE else colorText)
            typeface = Typeface.DEFAULT
            tag = key
            setOnClickListener(this@SimpleKeyboardService)
            
            // إضافة مستمع اللمس لإظهار النافذة المكبرة
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        if (key.display != "ARROW_SPACE" && key.display != "SPACE" && key.display.isNotEmpty()) {
                            showPopup(v, text.toString())
                        }
                        false
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        dismissPopup()
                        false
                    }
                    else -> false
                }
            }

            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weightFor(key)).apply {
                setMargins(4, 4, 4, 4)
            }
        }
    }

    private fun showPopup(view: View, text: String) {
        if (popupWindow == null) {
            val tv = TextView(this).apply {
                setTextColor(colorBg) // لون داكن للنص
                textSize = 36f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(30, 30, 30, 30)
                val bg = GradientDrawable()
                bg.setColor(colorText) // خلفية ذهبية
                bg.cornerRadius = 25f
                background = bg
            }
            popupWindow = PopupWindow(tv, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, false).apply {
                isOutsideTouchable = false
                isFocusable = false
            }
        }
        val tv = popupWindow?.contentView as TextView
        tv.text = text

        val location = IntArray(2)
        view.getLocationInWindow(location)
        
        // حساب الموقع ليظهر فوق الزر
        val x = location[0]
        val y = location[1] - view.height - 10
        
        try {
            popupWindow?.showAtLocation(view, Gravity.NO_GRAVITY, x, y)
        } catch (e: Exception) {}
    }

    private fun dismissPopup() {
        popupWindow?.dismiss()
    }

    private fun isKeyActive(key: K): Boolean {
        val d = key.display
        return (d == "CTRL" && isCtrl) || (d == "SHIFT" && isShift)
    }

    private fun labelFor(key: K): String = when (key.display) {
        "SHIFT" -> "⇧"
        "CTRL" -> if (isArabic) {
            if (isCtrl) "اختصار ✓" else "اختصار"
        } else {
            if (isCtrl) "Ctrl ✓" else "Ctrl"
        }
        "AR/EN" -> if (isArabic) "EN" else "ع"
        "SPACE" -> ""
        "BACK", "⌫" -> "⌫"
        "ENTER" -> "↵"
        "ARROW_SPACE" -> ""
        else -> if (!isArabic && isShift && key.display.length == 1) key.display.uppercase() else key.display
    }

    private fun weightFor(key: K): Float = when (key.display) {
        "SPACE" -> 4f
        "ARROW_SPACE" -> 8f
        "SHIFT", "CTRL", "AR/EN", "ENTER", "⌫" -> 1.5f
        "◀", "▶" -> 1.5f
        else -> 1f
    }

    override fun onClick(v: View) {
        v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        val key = v.tag as K
        
        // معالجة أسهم التنقل
        if (key.display == "◀") {
            val ic = currentInputConnection
            if (isCtrl) {
                val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, 0, meta))
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_LEFT, 0, meta))
            } else {
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT))
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_LEFT))
            }
            return
        }
        if (key.display == "▶") {
            val ic = currentInputConnection
            if (isCtrl) {
                val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 0, meta))
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT, 0, meta))
            } else {
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
                ic?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT))
            }
            return
        }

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
                isArabic = !isArabic; isShift = false; isCtrl = false; refresh()
            }
            "SPACE" -> { commit(" "); resetCtrl() }
            "BACK", "⌫" -> {
                if (isCtrl) { sendCtrlKey(KeyEvent.KEYCODE_DEL); resetCtrl() }
                else currentInputConnection?.deleteSurroundingText(1, 0)
            }
            "ENTER" -> {
                if (isCtrl) { sendCtrlKey(KeyEvent.KEYCODE_ENTER); resetCtrl() }
                else handleEnter()
            }
            else -> {
                if (isCtrl) {
                    if (isArabic) {
                        handleArabicShortcut(key.display)
                    } else {
                        handleCtrlLetter(key.qwerty)
                    }
                    resetCtrl()
                } else {
                    val text = if (!isArabic && isShift && key.display.length == 1) key.display.uppercase() else key.display
                    commit(text)
                    if (isShift && !isArabic) { isShift = false; refresh() }
                }
            }
        }
    }

    private fun handleArabicShortcut(char: String) {
        when (char) {
            "ن" -> sendCtrlKey(KeyEvent.KEYCODE_C) // نسخ
            "ل" -> sendCtrlKey(KeyEvent.KEYCODE_V) // لصق
            "ق" -> sendCtrlKey(KeyEvent.KEYCODE_X) // قص
            "ح" -> sendCtrlKey(KeyEvent.KEYCODE_S) // حفظ
            "ت" -> sendCtrlKey(KeyEvent.KEYCODE_A) // تحديد الكل
            "ر" -> sendCtrlKey(KeyEvent.KEYCODE_Z) // تراجع
            "ه" -> sendCtrlKey(KeyEvent.KEYCODE_Y) // تراجع عن التراجع
            "ع" -> duplicateLine() // نسخ السطر
            "ش" -> Toast.makeText(this, "تم حفظ الاختصار الجديد بنجاح", Toast.LENGTH_SHORT).show()
        }
    }

    private fun duplicateLine() {
        val ic = currentInputConnection ?: return
        val text = ic.getTextBeforeCursor(1000, 0)?.toString() ?: ""
        val lines = text.split("\n")
        val currentLine = lines.lastOrNull() ?: ""
        ic.commitText("\n$currentLine", 1)
    }

    private fun handleCtrlLetter(qwerty: String) {
        val keyCode = when (qwerty.lowercase()) {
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

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    private fun toggleFloatingMode() {
        isFloating = !isFloating
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val params = window?.window?.attributes ?: return
        if (isFloating) {
            params.gravity = Gravity.TOP or Gravity.START
            params.width = (resources.displayMetrics.widthPixels * 0.90).toInt()
            params.height = (resources.displayMetrics.heightPixels * 0.50).toInt()
            params.x = 50; params.y = 400
        } else {
            params.gravity = Gravity.BOTTOM
            params.width = ViewGroup.LayoutParams.MATCH_PARENT
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT
        }
        window?.window?.attributes = params
        refresh()
    }
}