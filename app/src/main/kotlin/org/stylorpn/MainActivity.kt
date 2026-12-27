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
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.stylorpn.core.Calculator
import org.stylorpn.core.Evaluator
import org.stylorpn.core.Format
import org.stylorpn.core.Gesture
import org.stylorpn.core.Ink
import org.stylorpn.core.Key
import org.stylorpn.core.Session

class MainActivity : Activity() {
    /** What a key does and how it is read aloud if the label won't do. */
    private class Shifted(val label: String, val key: Key, val spoken: String = label)
    /** A key with its label, its width in columns, and what it does after the purple [left] and green [right] shift keys. */
    private inner class K(
        val label: String, val spoken: String = label, val span: Float = 1f, val look: Look = Look.GREY,
        val left: Shifted? = null, val right: Shifted? = null, val run: () -> Unit,
    ) {
        constructor(label: String, key: Key, spoken: String = label, span: Float = 1f, left: Shifted? = null, right: Shifted? = null) :
            this(label, spoken, span, Look.GREY, left, right, { press(key) })
    }
    private enum class Look { GREY, LIGHT, SOFT, PURPLE, GREEN }

    private val menus = listOf(
        listOf(Shifted("ABS", Key.ABS, "absolute value"), Shifted("IP", Key.IP, "whole part"), Shifted("FP", Key.FP, "fraction part"),
            Shifted("MOD", Key.MOD, "remainder"), Shifted("MIN", Key.MIN, "smaller"), Shifted("MAX", Key.MAX, "larger")),
        listOf(Shifted("DUP", Key.DUP), Shifted("OVER", Key.OVER), Shifted("ROT", Key.ROT), Shifted("DUP2", Key.DUP2), Shifted("DRP2", Key.DROP2, "drop two"), Shifted("DEPTH", Key.DEPTH)),
        listOf(Shifted("%", Key.PCT, "percent of"), Shifted("+%", Key.PCT_ADD, "add percent"), Shifted("−%", Key.PCT_SUB, "take off percent"),
            Shifted("Δ%", Key.PCT_CHANGE, "percent change"), Shifted("%T", Key.PCT_TOTAL, "percent of total"), Shifted(".00", Key.ROUND2, "round to two places")),
        Evaluator.MEMORIES.mapIndexed { i, c -> Shifted("$c", Key.recall(i), "recall $c") },
    )
    private val storeMenu = Evaluator.MEMORIES.mapIndexed { i, c -> Shifted("→$c", Key.store(i), "store in $c") }
    private val stackMenu = listOf(Shifted("PICK", Key.PICK), Shifted("ROLL", Key.ROLL), Shifted("ROLLD", Key.ROLLD, "roll down"),
        Shifted("DRPN", Key.DROPN, "drop up to here"), Shifted("KEEP", Key.KEEP), Shifted("DROP", Key.DROP, "remove this level"))

    /** The rows of the HP 48G. Its trigonometry keys give way to percent and fractions, and alpha to the pen. */
    private val rows = listOf(
        listOf(menuKey("MTH", 0, "number functions"), menuKey("PRG", 1, "stack functions"), menuKey("CST", 2, "percent functions"), menuKey("VAR", VAR, "memories"),
            K("▲", Key.UP, "up"), K("NXT", "next menu") { showMenu((menu + 1) % menus.size) }),
        listOf(K("'", Key.FORMULA, "formula"), K("STO", Key.STO, "store", right = Shifted("RCL", Key.RCL, "recall")),
            K("EVAL", Key.EVAL, left = Shifted("→NUM", Key.TO_NUM, "to decimal"), right = Shifted("UNDO", Key.UNDO)),
            K("◀", Key.LEFT, "left"), K("▼", Key.DOWN, "down"), K("▶", Key.RIGHT, "right", left = Shifted("SWAP", Key.SWAP))),
        listOf(K("%", Key.PCT, "percent of", left = Shifted("+%", Key.PCT_ADD, "add percent"), right = Shifted("−%", Key.PCT_SUB, "take off percent")),
            K("Δ%", Key.PCT_CHANGE, "percent change", left = Shifted("%T", Key.PCT_TOTAL, "percent of total")),
            K("a/b", Key.AB, "fraction or decimal", left = Shifted(".00", Key.ROUND2, "round to two places")),
            K("√x", Key.SQRT, "square root", left = Shifted("x²", Key.SQUARE, "square"), right = Shifted("ˣ√y", Key.ROOT, "root")),
            K("yˣ", Key.POW, "power"), K("1/x", Key.INV, "one over x")),
        listOf(K("ENTER", Key.ENTER, span = 2f), K("+/−", Key.NEG, "change sign", left = Shifted("EDIT", Key.EDIT)), K("EEX", Key.EEX, "exponent", left = Shifted("PURG", Key.PURGE, "purge")),
            K("DEL", Key.DEL, "delete", left = Shifted("CLEAR", Key.CLEAR)), K("⌫", Key.BACK, "backspace", left = Shifted("DROP", Key.DROP))),
        listOf(K("PEN", "write with the pen", look = Look.LIGHT) { showPen(true) }, n(7), n(8), n(9), K("÷", Key.DIV, "divide", left = Shifted("( )", Key.PAREN, "brackets"))),
        listOf(K(LEFT, "purple shift", look = Look.PURPLE) { shift(LEFT) }, n(4), n(5), n(6), K("×", Key.MUL, "times")),
        listOf(K(RIGHT, "green shift", look = Look.GREEN) { shift(RIGHT) }, n(1), n(2), n(3), K("−", Key.SUB, "minus")),
        listOf(K("ON", Key.ON, "cancel"), n(0), K(".", Key.DOT, "point"), K("SPC", Key.SPC, "space", left = Shifted("π", Key.PI, "pi")), K("+", Key.ADD, "plus")),
    )
    /** Kept at hand below the writing area. */
    private val penRow = listOf(K("KEYS", "back to the keys", look = Look.LIGHT) { showPen(false) }, K("a/b", Key.AB, "fraction or decimal"), K("EVAL", Key.EVAL), K("UNDO", Key.UNDO), K("⌫", Key.BACK, "backspace"))

    private fun n(d: Int) = K("$d", Key.digit(d))
    private fun menuKey(name: String, i: Int, spoken: String) = K(name, "$spoken menu") { showMenu(i) }

    private lateinit var lcd: LcdView
    private lateinit var soft: LinearLayout
    private lateinit var keys: View
    private lateinit var penArea: View
    private lateinit var pen: PenView
    private var session = Session()
    private var menu = VAR
    private var shift = ""
    private var softShown: List<Shifted>? = null
    private var writing = false
    private val prefs by lazy { getSharedPreferences("calculator", MODE_PRIVATE) }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        session = Session.decode(prefs.getString("session", null))
        menu = prefs.getInt("menu", 2).coerceIn(menus.indices)
        setContentView(build())
        showPen(prefs.getBoolean("pen", false))
        show()
    }

    override fun onPause() {
        super.onPause()
        prefs.edit().putString("session", session.encode()).putInt("menu", menu).putBoolean("pen", writing).apply()
    }

    private fun press(key: Key) = show(Calculator.press(session, key))

    private fun show(next: Session = session) {
        session = next
        shift = ""
        lcd.session = session
        refresh()
    }

    private fun shift(arrow: String) { shift = if (shift == arrow) "" else arrow; refresh() }
    private fun showMenu(i: Int) { menu = i; shift = ""; refresh() }

    private fun showPen(on: Boolean) {
        writing = on
        shift = ""
        pen.clear()
        keys.visibility = if (on) View.INVISIBLE else View.VISIBLE
        penArea.visibility = if (on) View.VISIBLE else View.GONE
        refresh()
    }

    /** Brings the shift arrow and the menu on the display up to date. As on the HP, a shifted VAR key stores. */
    private fun refresh() {
        lcd.shift = shift
        val now = if (session.pointer > 0) stackMenu else if (menu == VAR && shift == LEFT) storeMenu else menus[menu]
        if (now === softShown) return
        softShown = now
        soft.removeAllViews()
        for (k in now) soft.addView(plainButton(k.label, k.spoken, Look.SOFT, 21f) { press(k.key) }, cell(1f, 2))
    }

    /** A plain key does its own job. After a shift key it does what is printed above it, if anything. */
    private fun tap(k: K) {
        val s = when (shift) { LEFT -> k.left; RIGHT -> k.right; else -> null }
        if (s != null) press(s.key) else if (shift.isEmpty() || k.look != Look.GREY) k.run() else { shift = ""; refresh() }
    }

    // --- Pen ---

    private fun written(ink: Ink): String {
        show(Calculator.write(session, ink))
        val t = Format.formula(ink.text.orEmpty()) + when (ink.sign) { null -> ""; '/' -> " ÷"; else -> " " + Format.formula("${ink.sign}") }
        return session.message.ifEmpty { getString(if (ink.sign == null) R.string.pen_read_enter else R.string.pen_read, t.trim()) }
    }

    private fun gesture(g: Gesture): String {
        val typing = session.now.line.isNotEmpty()
        val (key, name) = when (g) {
            Gesture.ENTER -> Key.ENTER to if (typing || session.pointer > 0) "ENTER" else "DUP"
            Gesture.DROP -> if (typing) Key.ON to getString(R.string.pen_cleared) else Key.DROP to "DROP"
            Gesture.UNDO -> Key.UNDO to "UNDO"
            Gesture.SWAP -> Key.SWAP to "SWAP"
        }
        press(key)
        performFeedback(lcd)
        return session.message.ifEmpty { name }
    }

    private fun strike(level: Int) {
        if (level == 0) { if (session.now.line.isNotEmpty()) press(Key.ON); return }
        if (level > session.now.stack.size) return
        show(Calculator.remove(session, level).let { if (it.message.isEmpty()) it.copy(message = getString(R.string.removed, level)) else it })
        performFeedback(lcd)
    }

    private fun performFeedback(v: View) = v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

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
            KeyEvent.KEYCODE_FORWARD_DEL -> Key.DEL
            KeyEvent.KEYCODE_DPAD_LEFT -> Key.LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> Key.RIGHT; KeyEvent.KEYCODE_DPAD_UP -> Key.UP; KeyEvent.KEYCODE_DPAD_DOWN -> Key.DOWN
            else -> when (val c = e.unicodeChar.toChar()) {
                in '0'..'9' -> Key.digit(c - '0')
                '.', ',' -> Key.DOT; '+' -> Key.ADD; '-' -> Key.SUB; '*' -> Key.MUL; '/' -> Key.DIV; '^' -> Key.POW; '%' -> Key.PCT
                ' ' -> Key.SPC; '=' -> Key.EVAL; '\'' -> Key.FORMULA; '(' -> Key.PAREN; ')' -> Key.RIGHT; 'e', 'E' -> Key.EEX; 'u' -> Key.UNDO
                in Evaluator.MEMORIES, in Evaluator.MEMORIES.lowercase() -> Key.recall(Evaluator.MEMORIES.indexOf(c.uppercaseChar()))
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
        val short = c.screenHeightDp < 640
        lcd = LcdView(this, ::strike) { showPen(true) }.apply { setOnLongClickListener { copyLevel1() } }
        soft = LinearLayout(this).apply { setBackgroundColor(getColor(R.color.lcd)); setPadding(dp(2), dp(2), dp(2), dp(2)) }

        val screen = column().apply {
            background = GradientDrawable().apply { setColor(getColor(R.color.lcd)); cornerRadius = dp(8).toFloat(); setStroke(dp(4), DARK) }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            addView(lcd, row(1f))
            addView(soft, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(if (short) 42 else 48)))
        }
        keys = column().apply { for (r in rows) addView(keyRow(r), row(if (r.any { it.left != null || it.right != null }) 1.2f else 1f)) }
        pen = PenView(this, ::written, ::gesture)
        penArea = column().apply {
            addView(pen, row(1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            addView(keyRow(penRow), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58)))
        }
        val below = FrameLayout(this).apply { addView(keys); addView(penArea) }

        val all = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            if (wide) { addView(screen, cell(1f, 3)); addView(below, cell(1.15f, 0)) } else {
                addView(screen, row(1f).apply { setMargins(dp(3), 0, dp(3), dp(6)) })
                addView(below, row(if (short) 2f else 1.75f))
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

    private fun keyRow(ks: List<K>) = LinearLayout(this).apply {
        val labels = ks.any { it.left != null || it.right != null }
        for (k in ks) addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            if (labels) addView(shiftLabel(k), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(13)))
            val size = if (k.label.length > 2) 15f else if (ks.sumOf { it.span.toDouble() } > 5) 18f else 24f
            addView(plainButton(k.label, listOfNotNull(k.spoken, k.left?.let { "purple shift: ${it.spoken}" }, k.right?.let { "green shift: ${it.spoken}" }).joinToString(", "), k.look, size) { tap(k) }, row(1f))
        }, cell(k.span, 0).apply { setMargins(dp(3), dp(if (labels) 0 else 3), dp(3), dp(3)) })
    }

    private fun shiftLabel(k: K) = TextView(this).apply {
        val t = SpannableStringBuilder()
        k.left?.let { t.append(it.label, ForegroundColorSpan(PURPLE_TEXT), 0) }
        k.right?.let { if (t.isNotEmpty()) t.append(" "); t.append(it.label, ForegroundColorSpan(GREEN_TEXT), 0) }
        text = t
        setAutoSizeTextTypeUniformWithConfiguration(7, 11, 1, TypedValue.COMPLEX_UNIT_DIP) // Two labels only just fit over one key.
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        gravity = Gravity.CENTER
        includeFontPadding = false
        maxLines = 1
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO // The key itself says it.
    }

    private fun plainButton(label: String, spoken: String, look: Look, size: Float, onTap: () -> Unit) = Button(this).apply {
        text = label
        contentDescription = spoken
        isAllCaps = false
        typeface = if (look == Look.SOFT) resources.getFont(R.font.vt323) else Typeface.create("sans-serif-condensed", Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, size)
        setTextColor(when (look) { Look.GREY, Look.PURPLE, Look.GREEN -> KEY_TEXT; Look.LIGHT -> DARK; Look.SOFT -> getColor(R.color.lcd) })
        setPadding(0, 0, 0, 0); minWidth = 0; minHeight = 0; minimumWidth = 0; minimumHeight = 0
        stateListAnimator = null
        maxLines = 1
        background = when (look) {
            Look.GREY -> keyShape(0xFF5D6168.toInt(), 0xFF484B51.toInt())
            Look.PURPLE -> keyShape(0xFF8A5DB0.toInt(), 0xFF6E4593.toInt())
            Look.GREEN -> keyShape(0xFF1F8A75.toInt(), 0xFF166B5A.toInt())
            Look.LIGHT -> keyShape(0xFFCFD2CB.toInt(), 0xFFAEB2AA.toInt())
            Look.SOFT -> RippleDrawable(ColorStateList.valueOf(RIPPLE), GradientDrawable().apply { setColor(getColor(R.color.lcd_ink)); cornerRadius = dp(3).toFloat() }, null)
        }
        setOnClickListener { performFeedback(it); onTap() }
    }

    private fun keyShape(top: Int, bottom: Int): RippleDrawable {
        val r = dp(7).toFloat()
        val shadow = GradientDrawable().apply { setColor(DARK); cornerRadius = r }
        val face = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)).apply { cornerRadius = r }
        return RippleDrawable(ColorStateList.valueOf(RIPPLE), LayerDrawable(arrayOf(shadow, InsetDrawable(face, 0, 0, 0, dp(3)))), null)
    }

    private companion object {
        const val MAX_WIDTH = 560
        const val VAR = 3
        const val LEFT = "↰"
        const val RIGHT = "↱"
        const val PURPLE_TEXT = 0xFFD2B0EC.toInt()
        const val GREEN_TEXT = 0xFF7AD9C0.toInt()
        const val DARK = 0xFF141518.toInt()
        const val KEY_TEXT = 0xFFF7F7F1.toInt()
        const val RIPPLE = Color.GRAY
    }
}
