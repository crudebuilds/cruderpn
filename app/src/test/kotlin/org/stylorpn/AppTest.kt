package org.stylorpn

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.stylorpn.core.Format
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class AppTest {
    private fun open() = Robolectric.buildActivity(MainActivity::class.java).setup()
    private fun views(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun Activity.all() = views(window.decorView)
    private fun Activity.lcd() = all().filterIsInstance<LcdView>().single()
    private fun Activity.stack() = lcd().session.now.stack.joinToString(" | ") { Format.show(it) }
    private fun Activity.tap(vararg labels: String) = labels.forEach { l -> assertTrue(l, all().filterIsInstance<Button>().first { it.text.toString() == l }.performClick()) }

    private fun shoot(a: Activity, name: String) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val v = a.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // Every key must be on the screen, readable and large enough to hit.
        val d = a.resources.displayMetrics.density
        for (t in a.labels()) assertTrue("$name label ${t.text} is cut", t.layout.lineCount == 1 && t.layout.getLineWidth(0) <= t.width && t.layout.getLineEnd(0) == t.text.length)
        for (k in a.all().filterIsInstance<Button>().filter { it.isShown }) {
            val at = IntArray(2).also(k::getLocationInWindow)
            assertTrue("$name ${k.text} off screen", at[0] >= 0 && at[1] >= 0 && at[0] + k.width <= v.width && at[1] + k.height <= v.height)
            assertTrue("$name ${k.text} is ${k.width / d}x${k.height / d}", k.width / d >= 40 && k.height / d >= 32)
            assertTrue("$name ${k.text} text is cut", k.paint.measureText(k.text.toString()) <= k.width)
        }
    }

    /** The purple and green labels above the keys. */
    private fun Activity.labels() = all().filterIsInstance<TextView>().filter { it !is Button && it.isShown && it.text.isNotEmpty() }

    private fun fill(a: Activity) {
        a.tap("1", "ENTER", "3", "÷", "2", "√x", "1", "9", ".", "9", "9", "ENTER", "VAR", "1", "9", "↰", "→A", "'", "1", "÷", "3", "+", "1", "÷", "4", "ENTER", "4", "2")
        assertEquals("1/3 | 1.41421356237 | 19.99 | 1/3+1/4", a.stack())
    }

    private fun idle(ms: Long = 0) = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms))

    /** Draws one stroke through these points (in dp) on a view. */
    private fun draw(v: View, vararg at: Int, tool: Int = MotionEvent.TOOL_TYPE_STYLUS) {
        val d = v.resources.displayMetrics.density
        val ps = at.toList().chunked(2) { (x, y) -> x * d to y * d }
        val path = listOf(ps[0]) + ps.zipWithNext().flatMap { (a, b) -> (1..10).map { a.first + (b.first - a.first) * it / 10 to a.second + (b.second - a.second) * it / 10 } }
        val t0 = android.os.SystemClock.uptimeMillis()
        fun send(action: Int, p: Pair<Float, Float>) {
            val id = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = tool })
            val c = arrayOf(MotionEvent.PointerCoords().apply { x = p.first; y = p.second; pressure = 1f; size = 1f })
            v.dispatchTouchEvent(MotionEvent.obtain(t0, android.os.SystemClock.uptimeMillis(), action, 1, id, c, 0, 0, 1f, 1f, 0, 0, 0, 0))
        }
        send(MotionEvent.ACTION_DOWN, path[0]); for (p in path.drop(1)) { idle(5); send(MotionEvent.ACTION_MOVE, p) }
        send(MotionEvent.ACTION_UP, path.last()); idle(60)
    }

    private fun Activity.pad() = all().filterIsInstance<PenView>().single()
    private fun Activity.line() = lcd().session.now.line

    @Test @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi") fun penWritesAndActs() {
        val a = open().get(); idle(); a.tap("PEN"); idle()
        val p = a.pad()
        fun seven(x: Int) = draw(p, x, 120, x + 45, 120, x + 15, 200)
        fun one(x: Int) = draw(p, x, 120, x, 200)
        one(60); seven(90); assertEquals("", a.line()); idle(1300); assertEquals("17", a.line())
        draw(p, 100, 150); draw(p, 102, 151); assertEquals("17", a.stack()); assertEquals("", a.line())
        one(60); idle(1300); draw(p, 60, 160, 120, 160); draw(p, 90, 130, 90, 190); idle(600); assertEquals("18", a.stack())
        // A fraction written with a bar, entered by double-tap before the pause is over.
        draw(p, 80, 110, 80, 150); draw(p, 60, 160, 110, 160); draw(p, 65, 172, 100, 172, 78, 220); draw(p, 200, 150); draw(p, 201, 151)
        assertEquals("18 | 1/7", a.stack())
        draw(p, 200, 230, 203, 40); assertEquals("1/7 | 18", a.stack())
        draw(p, 60, 120, 200, 130, 70, 140, 205, 150, 75, 160, 210, 170); assertEquals("1/7", a.stack())
        draw(p, 330, 150, 90, 155); assertEquals("1/7 | 18", a.stack())
        // With ink on the pad, a scribble only erases it.
        one(60); draw(p, 60, 120, 200, 130, 70, 140, 205, 150, 75, 160, 210, 170); idle(1300); assertEquals("1/7 | 18", a.stack()); assertEquals("", a.line())
        // Once a pen was used, the palm is ignored.
        draw(p, 60, 120, 60, 200, tool = MotionEvent.TOOL_TYPE_FINGER); idle(1300); assertEquals("", a.line())
        one(60); seven(90); shoot(a, "pen")
        idle(1300); shoot(a, "pen_read")
        a.tap("KEYS", "PEN"); draw(a.pad(), 60, 120, 60, 200, tool = MotionEvent.TOOL_TYPE_FINGER); idle(1300); assertEquals("1", a.line())
    }

    @Test @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi") fun strikeOutRemovesALevel() {
        val a = open().get(); idle()
        a.tap("1", "ENTER", "2", "ENTER", "3", "ENTER"); val l = a.lcd()
        val h = (l.height / l.resources.displayMetrics.density).toInt(); val rows = maxOf(5, (h - 26) / 44); val row = (h - 26) / rows
        fun strike(level: Int, tool: Int = MotionEvent.TOOL_TYPE_STYLUS) { val y = h - level * row - row / 2; draw(l, 120, y, 330, y + 3, tool = tool) }
        strike(2); assertEquals("1 | 3", a.stack()); assertEquals("Removed level 2", l.session.message)
        a.tap("↱", "EVAL"); assertEquals("1 | 2 | 3", a.stack())
        strike(3, MotionEvent.TOOL_TYPE_FINGER); assertEquals("2 | 3", a.stack())
        strike(4); assertEquals("2 | 3", a.stack())
        a.tap("4", "5"); strike(0); assertEquals("2 | 3", a.stack()); assertEquals("", a.line())
        draw(l, 200, 40, 205, 160); assertEquals("2 | 3", a.stack())
        draw(l, 200, 100, tool = MotionEvent.TOOL_TYPE_FINGER); assertFalse(a.pad().isShown); draw(l, 200, 100); assertTrue(a.pad().isShown)
    }

    @Test fun shiftKeysAndInteractiveStack() {
        val a = open().get()
        a.tap("9", "↰", "√x"); assertEquals("81", a.stack()); a.tap("↱", "EVAL"); assertEquals("", a.stack()); a.tap("ON")
        a.tap("8", "ENTER", "3", "↱", "√x"); assertEquals("2", a.stack()); a.tap("↰", "SPC", "↰", "⌫"); assertEquals("2", a.stack())
        a.tap("↰", "7", "↰", "↰", "5", "ENTER"); assertEquals("2 | 5", a.stack())
        a.tap("6", "ENTER", "▲", "▲", "▲", "ROLL", "ENTER"); assertEquals("5 | 6 | 2", a.stack())
        a.tap("▲", "▲", "⌫", "ON"); assertEquals("5 | 2", a.stack())
        a.tap("VAR", "↰", "→B", "B"); assertEquals("5 | 2", a.stack()); a.tap("3", "'", "C", "STO", "C"); assertEquals("5 | 2 | 3", a.stack())
        a.tap("↰", "÷", "1", "+", "2", "▶", "×", "3", "EVAL"); assertEquals("5 | 2 | 3 | 9", a.stack()); a.tap("↰", "DEL"); assertEquals("", a.stack())
    }

    @Test @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi") fun pointer() = open().get().let { a -> fill(a); a.tap("ENTER", "▲", "▲", "▲", "↰"); shoot(a, "pointer") }

    @Test fun calculatesAndRemembers() {
        val c = open(); val a = c.get()
        a.tap("1", "ENTER", "3", "÷", "1", "ENTER", "4", "÷", "+"); assertEquals("7/12", a.stack())
        a.tap("a/b"); assertEquals("0.583333333333", a.stack())
        a.tap("↱", "EVAL", "CST", "2", "0", "0", "ENTER", "1", "9", "+%"); assertEquals("7/12 | 238", a.stack())
        a.tap("'", "2", "×", "↰", "÷", "3", "+", "4", "EVAL", "5"); assertEquals("7/12 | 238 | 14", a.stack())
        c.pause().stop().destroy()
        val b = open().get()
        assertEquals("7/12 | 238 | 14", b.stack()); assertEquals("5", b.line())
        assertTrue(b.lcd().contentDescription.toString().contains("Level 1: 14"))
    }

    @Test fun hardwareKeyboard() {
        val a = open().get()
        for (k in listOf(KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_PLUS))
            for (act in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) a.dispatchKeyEvent(KeyEvent(act, k))
        assertEquals("15", a.stack())
    }

    @Test @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi") fun phone() = open().get().let { fill(it); shoot(it, "phone") }
    @Test @Config(sdk = [36], qualifiers = "w320dp-h568dp-xhdpi") fun smallPhone() = open().get().let { fill(it); shoot(it, "small") }
    @Test @Config(sdk = [36], qualifiers = "w891dp-h411dp-land-xhdpi") fun landscape() = open().get().let { fill(it); shoot(it, "landscape") }
    @Test @Config(sdk = [36], qualifiers = "w800dp-h1280dp-xhdpi") fun tablet() = open().get().let { fill(it); shoot(it, "tablet") }
    @Test @Config(sdk = [26]) fun oldestAndroid() = open().get().let { fill(it) }
}
