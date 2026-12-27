package org.stylorpn

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import org.stylorpn.core.Calculator
import org.stylorpn.core.Format
import org.stylorpn.core.Key
import org.stylorpn.core.Session

class MainActivity : Activity() {
    /** A key: its label, what it does, how it is read aloud if the label won't do, and its width in columns. */
    private class K(val label: String, val key: Key, val spoken: String = label, val span: Float = 1f)
    private enum class Look { GREY, LIGHT, SOFT }

    private val menus = listOf(
        "STACK" to listOf(K("DUP", Key.DUP), K("OVER", Key.OVER), K("ROT", Key.ROT), K("SWAP", Key.SWAP), K("DROP", Key.DROP), K("CLEAR", Key.CLEAR)),
        "PERCENT" to listOf(K("%", Key.PCT, "percent of"), K("+%", Key.PCT_ADD, "add percent"), K("−%", Key.PCT_SUB, "take off percent"),
            K("Δ%", Key.PCT_CHANGE, "percent change"), K("%T", Key.PCT_TOTAL, "percent of total"), K(".00", Key.ROUND2, "round to two places")),
        "MEMORY" to listOf(K("→A", Key.STO_A, "store in A"), K("→B", Key.STO_B, "store in B"), K("→C", Key.STO_C, "store in C"),
            K("A", Key.RCL_A, "recall A"), K("B", Key.RCL_B, "recall B"), K("C", Key.RCL_C, "recall C")),
    )
    private val sixes = listOf(
        listOf(K("yˣ", Key.POW, "power"), K("√x", Key.SQRT, "square root"), K("1/x", Key.INV, "one over x"), K("SWAP", Key.SWAP), K("DROP", Key.DROP), K("UNDO", Key.UNDO)),
        listOf(K("ENTER", Key.ENTER, span = 2f), K("EVAL", Key.EVAL), K("+/−", Key.NEG, "change sign"), K("EEX", Key.EEX, "exponent"), K("⌫", Key.BACK, "backspace")),
    )
    private val fives = listOf(
        listOf(K("' ( )", Key.FORMULA, "formula or bracket"), n(7), n(8), n(9), K("÷", Key.DIV, "divide")),
        listOf(K("a/b", Key.AB, "fraction or decimal"), n(4), n(5), n(6), K("×", Key.MUL, "times")),
        listOf(K("%", Key.PCT, "percent of"), n(1), n(2), n(3), K("−", Key.SUB, "minus")),
        listOf(K("ON", Key.ON, "clear line"), n(0), K(".", Key.DOT, "point"), K("SPC", Key.SPC, "space"), K("+", Key.ADD, "plus")),
    )
    private fun n(d: Int) = K("$d", Key.digit(d))

    private lateinit var lcd: LcdView
    private lateinit var soft: LinearLayout
    private var session = Session()
    private var menu = 0
    private val prefs by lazy { getSharedPreferences("calculator", MODE_PRIVATE) }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        session = Session.decode(prefs.getString("session", null))
        menu = prefs.getInt("menu", 0).coerceIn(menus.indices)
        setContentView(build())
        showMenu(menu)
        lcd.session = session
    }

    override fun onPause() {
        super.onPause()
        prefs.edit().putString("session", session.encode()).putInt("menu", menu).apply()
    }

    private fun press(key: Key) {
        session = Calculator.press(session, key)
        lcd.session = session
    }

    private fun showMenu(i: Int) {
        menu = i
        soft.removeAllViews()
        for (k in menus[i].second) soft.addView(button(k, Look.SOFT), cell(1f, 2))
    }

    private fun copyLevel1(): Boolean {
        val t = Format.show(session.now.stack.lastOrNull() ?: return false).replace('−', '-').replace('×', '*')
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), t))
        // Android 13 and later show their own confirmation.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, getString(R.string.copied, t), Toast.LENGTH_SHORT).show()
        return true
    }

    // --- Keyboard ---

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.isCtrlPressed || e.isAltPressed || e.isMetaPressed) return super.dispatchKeyEvent(e)
        val key = when (e.keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Key.ENTER
            KeyEvent.KEYCODE_DEL -> Key.BACK
            KeyEvent.KEYCODE_ESCAPE -> Key.ON
            else -> when (val c = e.unicodeChar.toChar()) {
                in '0'..'9' -> Key.digit(c - '0')
                '.', ',' -> Key.DOT; '+' -> Key.ADD; '-' -> Key.SUB; '*' -> Key.MUL; '/' -> Key.DIV; '^' -> Key.POW; '%' -> Key.PCT
                ' ' -> Key.SPC; '=' -> Key.EVAL; '\'', '(', ')' -> Key.FORMULA; 'e', 'E' -> Key.EEX; 'u' -> Key.UNDO
                else -> null
            }
        } ?: return super.dispatchKeyEvent(e)
        if (e.action == KeyEvent.ACTION_DOWN) press(key)
        return true
    }

    // --- Layout ---

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun cell(weight: Float, gap: Int) = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply { setMargins(dp(gap), dp(gap), dp(gap), dp(gap)) }
    private fun row(weight: Float) = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, weight)

    private fun build(): View {
        val c = resources.configuration
        val wide = c.screenWidthDp > c.screenHeightDp
        lcd = LcdView(this).apply { setOnLongClickListener { copyLevel1() } }
        soft = LinearLayout(this).apply { setBackgroundColor(getColor(R.color.lcd)); setPadding(dp(2), dp(2), dp(2), dp(2)) }

        val screen = column().apply {
            background = GradientDrawable().apply { setColor(getColor(R.color.lcd)); cornerRadius = dp(8).toFloat(); setStroke(dp(4), DARK) }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            addView(lcd, row(1f))
            addView(soft, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)))
        }
        val keys = column()
        keys.addView(LinearLayout(this).apply {
            menus.forEachIndexed { i, (name, _) -> addView(plainButton(name, "$name menu", Look.LIGHT, 15f) { showMenu(i) }, cell(1f, 3)) }
        }, row(.86f))
        for (r in sixes) keys.addView(keyRow(r, 15f), row(.9f))
        for (r in fives) keys.addView(keyRow(r, 25f), row(1f))

        val all = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            if (wide) { addView(screen, cell(1f, 3)); addView(keys, cell(1.15f, 0)) } else {
                addView(screen, row(1f).apply { setMargins(dp(3), 0, dp(3), dp(6)) })
                addView(keys, row(1.45f))
            }
        }
        return FrameLayout(this).apply {
            setBackgroundColor(getColor(R.color.body))
            // On a tablet, keep the keys within reach instead of stretching them.
            val w = if (!wide && c.screenWidthDp > MAX_WIDTH) dp(MAX_WIDTH) else FrameLayout.LayoutParams.MATCH_PARENT
            addView(all, FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL))
            setOnApplyWindowInsetsListener { v, i ->
                if (Build.VERSION.SDK_INT >= 30) i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).let { v.setPadding(it.left, it.top, it.right, it.bottom) }
                else @Suppress("DEPRECATION") v.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
                i
            }
        }
    }

    private fun keyRow(ks: List<K>, size: Float) = LinearLayout(this).apply {
        for (k in ks) addView(button(k, Look.GREY, if (k.label.length > 2) 15f else size), cell(k.span, 3))
    }

    private fun button(k: K, look: Look, size: Float = 15f) = plainButton(k.label, k.spoken, look, size) { press(k.key) }

    private fun plainButton(label: String, spoken: String, look: Look, size: Float, onTap: () -> Unit) = Button(this).apply {
        text = label
        contentDescription = spoken
        isAllCaps = false
        typeface = if (look == Look.SOFT) resources.getFont(R.font.vt323) else Typeface.create("sans-serif-condensed", Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (look == Look.SOFT) 22f else size)
        setTextColor(when (look) { Look.GREY -> KEY_TEXT; Look.LIGHT -> DARK; Look.SOFT -> getColor(R.color.lcd) })
        setPadding(0, 0, 0, 0); minWidth = 0; minHeight = 0; minimumWidth = 0; minimumHeight = 0
        stateListAnimator = null
        maxLines = 1
        background = when (look) {
            Look.GREY -> keyShape(0xFF5D6168.toInt(), 0xFF484B51.toInt())
            Look.LIGHT -> keyShape(0xFFCFD2CB.toInt(), 0xFFAEB2AA.toInt())
            Look.SOFT -> RippleDrawable(ColorStateList.valueOf(RIPPLE), GradientDrawable().apply { setColor(getColor(R.color.lcd_ink)); cornerRadius = dp(3).toFloat() }, null)
        }
        setOnClickListener { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onTap() }
    }

    private fun keyShape(top: Int, bottom: Int): RippleDrawable {
        val r = dp(7).toFloat()
        val shadow = GradientDrawable().apply { setColor(DARK); cornerRadius = r }
        val face = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)).apply { cornerRadius = r }
        return RippleDrawable(ColorStateList.valueOf(RIPPLE), LayerDrawable(arrayOf(shadow, InsetDrawable(face, 0, 0, 0, dp(3)))), null)
    }

    private companion object {
        const val MAX_WIDTH = 560
        const val DARK = 0xFF141518.toInt()
        const val KEY_TEXT = 0xFFF7F7F1.toInt()
        const val RIPPLE = Color.GRAY
    }
}
