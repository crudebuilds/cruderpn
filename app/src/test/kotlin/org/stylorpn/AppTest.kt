package org.stylorpn

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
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
        for (k in a.all().filterIsInstance<Button>()) {
            val at = IntArray(2).also(k::getLocationInWindow)
            assertTrue("$name ${k.text} off screen", at[0] >= 0 && at[1] >= 0 && at[0] + k.width <= v.width && at[1] + k.height <= v.height)
            assertTrue("$name ${k.text} is ${k.width / d}x${k.height / d}", k.width / d >= 40 && k.height / d >= 32)
            assertTrue("$name ${k.text} text is cut", k.paint.measureText(k.text.toString()) <= k.width)
        }
    }

    private fun fill(a: Activity) {
        a.tap("1", "ENTER", "3", "÷", "2", "√x", "1", "9", ".", "9", "9", "ENTER", "MEMORY", "1", "9", "→A", "' ( )", "1", "÷", "3", "+", "1", "÷", "4", "ENTER", "4", "2")
        assertEquals("1/3 | 1.41421356237 | 19.99 | 1/3+1/4", a.stack())
    }

    @Test fun calculatesAndRemembers() {
        val c = open(); val a = c.get()
        a.tap("1", "ENTER", "3", "÷", "1", "ENTER", "4", "÷", "+"); assertEquals("7/12", a.stack())
        a.tap("a/b"); assertEquals("0.583333333333", a.stack())
        a.tap("UNDO", "PERCENT", "2", "0", "0", "ENTER", "1", "9", "+%"); assertEquals("7/12 | 238", a.stack())
        a.tap("' ( )", "2", "×", "' ( )", "3", "+", "4", "EVAL", "5"); assertEquals("7/12 | 238 | 14", a.stack())
        c.pause().stop().destroy()
        val b = open().get()
        assertEquals("7/12 | 238 | 14", b.stack()); assertEquals("5", b.lcd().session.now.line)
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
