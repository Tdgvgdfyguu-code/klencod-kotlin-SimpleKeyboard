package com.example.simplekeyboard

import android.graphics.Color
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout

class SimpleKeyboardService : InputMethodService(), View.OnClickListener {

    private var isArabic = true
    private var isShift = false
    private var isCtrl = false

    /** حزمة بيانات لكل مفتاح: النص المعروض + حرف QWERTY المقابل */
    private data class K(val display: String, val qwerty: String = "")

    /** الحروف التي تدعم اختصارات Ctrl */
    private val ctrlShortcutKeys = setOf("a", "c", "v", "x", "z", "y", "f", "s")

    private val arabicRows: List<List<K>> = listOf(
        listOf(
            K("ض","q"), K("ص","w"), K("ث","e"), K("ق","r"), K("ف","t"),
            K("غ","y"), K("ع","u"), K("ه","i"), K("خ","o"), K("ح","p")
        ),
        listOf(
            K("ش","a"), K("س","s"), K("ي","d"), K("ب","f"), K("ل","g"),
            K("ا","h"), K("ت","j"), K("ن","k"), K("م","l")
        ),
        listOf(
            K("SHIFT"), K("ذ","z"), K("ء","x"), K("ؤ","c"), K("ر","v"),
            K("لا","b"), K("ى","n"), K("ة","m"), K("و",","), K("ز","."),
            K("ظ","/"), K("د","]"), K("BACK")
        ),
        listOf(K("CTRL"), K("AR/EN"), K("،"), K("SPACE"), K("ENTER"))
    )

    private val englishRows: List<List<K>> = listOf(
        listOf(
            K("q","q"), K("w","w"), K("e","e"), K("r","r"), K("t","t"),
            K("y","y"), K("u","u"), K("i","i"), K("o","o"), K("p","p")
        ),
        listOf(
            K("a","a"), K("s","s"), K("d","d"), K("f","f"), K("g","g"),
            K("h","h"), K("j","j"), K("k","k"), K("l","l")
        ),
        listOf(
            K("SHIFT"), K("z","z"), K("x","x"), K("c","c"), K("v","v"),
            K("b","b"), K("n","n"), K("m","m"), K("BACK")
        ),
        listOf(K("CTRL"), K("AR/EN"), K(","), K("SPACE"), K("ENTER"))
    )

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1a1a1a"))
            setPadding(4, 6, 4, 6)
        }

        // عند تفعيل Ctrl نعرض الإنجليزية دائمًا حتى يرى المستخدم A C V X Z ...
        val rows = if (isCtrl) englishRows else if (isArabic) arabicRows else englishRows

        for (row in rows) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
            for (key in row) rowView.addView(createButton(key))
            root.addView(rowView)
        }
        return root
    }

    private fun createButton(key: K): Button {
        return Button(this).apply {
            text = labelFor(key)
            textSize = 15f
            minWidth = 0
            minimumWidth = 0
            isAllCaps = false
            setPadding(0, 0, 0, 0)
            setBackgroundColor(bgFor(key))
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            tag = key
            setOnClickListener(this@SimpleKeyboardService)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, weightFor(key)
            )
        }
    }

    private fun labelFor(key: K): String = when (key.display) {
        "SHIFT"  -> if (isShift) "⇧ ON" else "⇧"
        "CTRL"   -> if (isCtrl) "Ctrl ✓" else "Ctrl"
        "AR/EN"  -> if (isArabic) "EN" else "ع"
        "SPACE"  -> "مسافة"
        "BACK"   -> "⌫"
        "ENTER"  -> "↵"
        else -> if (!isArabic && isShift && key.display.length == 1)
            key.display.uppercase() else key.display
    }

    private fun bgFor(key: K): Int {
        val d = key.display
        return when {
            d == "CTRL" && isCtrl -> Color.parseColor("#FF9500")          // برتقالي
            isCtrl && key.qwerty in ctrlShortcutKeys -> Color.parseColor("#34c759") // أخضر = اختصار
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
        val key = v.tag as K
        when (key.display) {
            "SHIFT" -> {
                if (isCtrl) { isCtrl = false }        // إلغاء Ctrl أولًا
                else { isShift = !isShift }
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
            "BACK"  -> {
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
                    val text = if (!isArabic && isShift && key.display.length == 1)
                        key.display.uppercase() else key.display
                    commit(text)
                    if (isShift && !isArabic) { isShift = false; refresh() }
                }
            }
        }
    }

    private fun handleCtrlLetter(qwerty: String) {
        val keyCode = when (qwerty) {
            "a" -> KeyEvent.KEYCODE_A  // Select All
            "c" -> KeyEvent.KEYCODE_C  // Copy
            "v" -> KeyEvent.KEYCODE_V  // Paste
            "x" -> KeyEvent.KEYCODE_X  // Cut
            "z" -> KeyEvent.KEYCODE_Z  // Undo
            "y" -> KeyEvent.KEYCODE_Y  // Redo
            "s" -> KeyEvent.KEYCODE_S  // Save
            "f" -> KeyEvent.KEYCODE_F  // Find
            else -> return
        }
        sendCtrlKey(keyCode)
    }

    private fun sendCtrlKey(keyCode: Int) {
        val ic = currentInputConnection ?: return
        val now = System.currentTimeMillis()
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP,   keyCode, 0, meta))
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions
            ?.and(EditorInfo.IME_MASK_ACTION) ?: 0
        if (action != 0 && action != EditorInfo.IME_ACTION_NONE) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun commit(text: String) = currentInputConnection?.commitText(text, 1) ?: Unit

    private fun resetCtrl() { if (isCtrl) { isCtrl = false; refresh() } }

    private fun refresh() { setInputView(onCreateInputView()) }
}