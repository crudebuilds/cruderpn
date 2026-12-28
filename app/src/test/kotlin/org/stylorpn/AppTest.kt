package org.stylorpn

import android.content.ClipData
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.DragEvent
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import org.stylorpn.core.Format
import org.stylorpn.core.Key

/** The requirements in SPEC.md that a test checks. The `core` module makes sure that none is left out. */
annotation class Spec(vararg val ids: String)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class AppTest {
    @get:Rule(order = 0) val fresh = object : ExternalResource() {
        override fun before() { RuntimeEnvironment.getApplication().getSharedPreferences("calculator", 0).edit().clear().commit() }
    }
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()
    private val m get() = ui.activity.model

    private fun settle() { ui.waitUntil(30_000) { !m.busy }; ui.waitForIdle() }
    private fun stack() = m.session.now.stack.joinToString(" | ") { Format.show(it).replace('−', '-').replace('×', '*') }
    private fun line() = m.session.now.entry.text
    private fun key(k: Key): SemanticsNodeInteraction = ui.onNodeWithTag("key $k")
    private fun tap(vararg keys: Key) { for (k in keys) { key(k).performClick(); settle() } }
    private fun functions() { ui.onNodeWithTag("functions").performClick(); settle() }
    private fun type(vararg keys: Key) { for (k in keys) { ui.runOnUiThread { m.press(k) }; settle() } }
    private fun box(tag: String): Rect = ui.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    // --- Pen ---

    private val d get() = ui.activity.resources.displayMetrics.density

    private fun event(start: Long, action: Int, at: Offset, tool: Int): MotionEvent {
        val id = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = tool })
        val c = arrayOf(MotionEvent.PointerCoords().apply { x = at.x; y = at.y; pressure = 1f; size = 1f })
        return MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 1, id, c, 0, 0, 1f, 1f, 0, 0, 0, 0)
    }

    /** One stroke through these points, in dp from the corner of [tag]. */
    private fun pen(tag: String, vararg at: Int, tool: Int = MotionEvent.TOOL_TYPE_STYLUS) {
        val o = box(tag).topLeft
        val ps = at.toList().chunked(2) { (x, y) -> Offset(o.x + x * d, o.y + y * d) }
        val path = listOf(ps[0]) + ps.zipWithNext().flatMap { (a, b) -> (1..10).map { a + (b - a) * (it / 10f) } }
        val t0 = SystemClock.uptimeMillis()
        fun send(action: Int, p: Offset) = ui.runOnUiThread { ui.activity.window.decorView.dispatchTouchEvent(event(t0, action, p, tool)) }
        send(MotionEvent.ACTION_DOWN, path[0])
        for (p in path.drop(1)) { SystemClock.sleep(4); send(MotionEvent.ACTION_MOVE, p) }
        send(MotionEvent.ACTION_UP, path.last()); SystemClock.sleep(60)
    }

    private fun rest(ms: Long = 1300) { ui.mainClock.advanceTimeBy(ms); settle() }

    @Spec("PEN-6") @Test fun penWritesOverTheKeys() {
        val k = "pad"
        pen(k, 60, 120, 60, 200); pen(k, 90, 120, 135, 120, 105, 200)
        assertEquals("", line()); rest(); assertEquals("17", line())
        // For a moment a double-tap is still the pen's.
        pen(k, 100, 150); pen(k, 102, 151); settle(); assertEquals("17", stack())
        pen(k, 60, 120, 60, 200); rest(); pen(k, 60, 160, 120, 160); pen(k, 90, 130, 90, 190); rest(600); assertEquals("18", stack())
        // Later a pen that taps presses the key below.
        rest(2500)
        val five = box("key D5"); val pad = box(k)
        pen(k, ((five.center.x - pad.left) / d).toInt(), ((five.center.y - pad.top) / d).toInt()); settle(); assertEquals("5", line())
        type(Key.CANCEL)
        // A finger never writes here.
        pen(k, 60, 120, 60, 200, tool = MotionEvent.TOOL_TYPE_FINGER); rest(); assertEquals("18", stack())
    }

    @Spec("PEN-7", "PEN-9", "PEN-10") @Test fun paperReadsFractionsRootsAndGestures() {
        ui.runOnUiThread { m.paper = true }; ui.waitForIdle()
        val p = "paper"
        pen(p, 60, 120, 60, 200); rest(); type(Key.ENTER); assertEquals("1", stack())
        // One seventh with a bar, entered by a double-tap before the pause is over.
        pen(p, 80, 90, 80, 130); pen(p, 60, 140, 110, 140); pen(p, 65, 152, 100, 152, 78, 200); pen(p, 200, 150); pen(p, 201, 151); settle(); assertEquals("1 | 1/7", stack())
        pen(p, 200, 210, 203, 40); settle(); assertEquals("1/7 | 1", stack())
        pen(p, 60, 120, 200, 130, 70, 140, 205, 150, 75, 160, 210, 170); settle(); assertEquals("1/7", stack())
        pen(p, 330, 150, 90, 155); settle(); assertEquals("1/7 | 1", stack())
        // The root of 7.
        pen(p, 60, 150, 68, 145, 80, 190, 98, 90, 170, 90); pen(p, 110, 110, 150, 110, 122, 180); rest(); assertEquals("√(7)", line())
        type(Key.ENTER); assertEquals("1/7 | 1 | √7", stack())
        // With ink on the paper, a scribble only erases it. The resting hand is ignored.
        pen(p, 60, 120, 60, 200); pen(p, 60, 120, 200, 130, 70, 140, 205, 150, 75, 160, 210, 170); rest()
        pen(p, 60, 120, 60, 200, tool = MotionEvent.TOOL_TYPE_FINGER); rest(); assertEquals("1/7 | 1 | √7", stack()); assertEquals("", line())
        pen(p, 60, 120, 60, 200); pen(p, 90, 120, 135, 120, 105, 200); shoot("paper")
    }

    @Spec("PEN-10") @Test fun fingersWriteOnPaper() {
        ui.runOnUiThread { m.paper = true }; ui.waitForIdle()
        pen("paper", 60, 120, 60, 200, tool = MotionEvent.TOOL_TYPE_FINGER); rest(); assertEquals("1", line())
    }

    // --- Pen on the stack ---

    /** A stroke on an item, from its middle, in dp. */
    private fun stroke(tag: String, vararg by: Int, tool: Int = MotionEvent.TOOL_TYPE_STYLUS) {
        val b = box(tag); val x = (b.width / 2 / d).toInt(); val y = (b.height / 2 / d).toInt()
        pen(tag, *IntArray(by.size) { by[it] + if (it % 2 == 0) x else y }, tool = tool); settle()
    }

    @Spec("GEN-2", "PEN-1") @Test fun penPicksUpAtOnce() {
        fill(); stroke("row3", 0, 0, 2, 40); assertEquals(Dragged.Level(3), m.dragged); assertEquals("1 | 2 | 3 | 4", stack())
        ui.runOnUiThread { m.dragged = null }
        stroke("row2", 0, 0, 4, -40); assertEquals(Dragged.Level(2), m.dragged)
        ui.runOnUiThread { m.dragged = null }
        // A finger scrolls instead.
        stroke("row3", 0, 0, 2, 40, tool = MotionEvent.TOOL_TYPE_FINGER); assertEquals(null, m.dragged)
        // A line that leaves the level takes it along.
        stroke("row3", 0, 0, 60, 4, 70, 90); assertEquals(Dragged.Level(3), m.dragged); assertEquals("1 | 2 | 3 | 4", stack())
        ui.runOnUiThread { m.dragged = null; m.act { store(it, 'A') } }; settle()
        stroke("memoryA", 0, 0, 2, -40); assertEquals(Dragged.Memory('A'), m.dragged)
    }

    @Spec("GEN-2", "PEN-2", "PEN-5") @Test fun penCrossesOut() {
        fill(); stroke("row3", -40, 2, 40, -3); assertEquals("1 | 3 | 4", stack())
        // Leftwards, and as a scribble.
        stroke("row1", 40, 2, -40, -3); assertEquals("1 | 3", stack())
        stroke("row2", -40, -6, 40, -2, -38, 2, 40, 6, -38, 8); assertEquals("3", stack())
        type(Key.UNDO, Key.UNDO, Key.UNDO); assertEquals("1 | 2 | 3 | 4", stack()); assertEquals(null, m.dragged)
        // A slip does nothing, a tap edits level 1.
        stroke("row2", 0, 0, 25, 1); assertEquals("1 | 2 | 3 | 4", stack())
        stroke("row1", 0, 0); assertEquals("1 | 2 | 3", stack()); assertEquals("4", line())
    }

    @Spec("PEN-2") @Test fun theLineShows() {
        fill(); val before = red(); val b = box("row3").center
        val t0 = SystemClock.uptimeMillis()
        fun send(action: Int, x: Float) = ui.runOnUiThread { ui.activity.window.decorView.dispatchTouchEvent(event(t0, action, Offset(x, b.y), MotionEvent.TOOL_TYPE_STYLUS)) }
        send(MotionEvent.ACTION_DOWN, b.x - 60 * d); for (i in -5..6) send(MotionEvent.ACTION_MOVE, b.x + i * 10 * d)
        ui.waitForIdle(); draw("crossing"); assertTrue(red() > before + 200)
        send(MotionEvent.ACTION_UP, b.x + 60 * d); settle(); assertEquals("1 | 3 | 4", stack()); draw("crossed")
    }

    @Spec("PEN-3") @Test fun eraserDeletes() { fill(); stroke("row2", 0, 0, 3, 1, tool = MotionEvent.TOOL_TYPE_ERASER); assertEquals("1 | 2 | 4", stack()); assertEquals(null, m.dragged) }

    @Spec("PEN-4", "DRAG-4", "DRAG-6") @Test fun penClearsTheLineAndMemories() {
        fill(); type(Key.D7, Key.D5); pen("entry", 10, 25, 100, 27); settle(); assertEquals("", line()); assertEquals("1 | 2 | 3 | 4", stack())
        type(Key.UNDO); assertEquals("75", line())
        ui.runOnUiThread { for (n in "AB") m.act { store(it, n, 2) } }; settle()
        stroke("memoryA", -15, 0, 40, 2); assertEquals(setOf('B'), m.session.now.memory.keys)
        drop(Dragged.Memory('B'), box("action Remove").center); assertEquals(emptySet<Char>(), m.session.now.memory.keys)
        assertEquals("75", line()); assertEquals("1 | 2 | 3 | 4", stack())
    }

    // --- Drag and drop ---

    private fun drag(action: Int, at: Offset, clip: ClipData) = ui.runOnUiThread {
        val e = ReflectionHelpers.callConstructor(DragEvent::class.java)
        for ((f, v) in listOf("mAction" to action, "mX" to at.x, "mY" to at.y, "mClipData" to clip, "mClipDescription" to clip.description)) ReflectionHelpers.setField(e, f, v)
        ui.activity.window.decorView.dispatchDragEvent(e)
    }

    private fun drop(what: Dragged?, at: Offset, text: String = "", look: (() -> Unit)? = null) {
        val clip = ClipData.newPlainText("", text)
        ui.runOnUiThread { m.dragged = what }
        drag(DragEvent.ACTION_DRAG_STARTED, at, clip); drag(DragEvent.ACTION_DRAG_LOCATION, at, clip); ui.waitForIdle(); look?.invoke()
        drag(DragEvent.ACTION_DROP, at, clip); drag(DragEvent.ACTION_DRAG_ENDED, at, clip); settle()
        assertEquals(null, m.dragged)
    }

    /** The middle, or an edge, of a level; [x] says how far to the right. */
    private fun level(n: Int, x: Float = .5f, y: Float = .5f): Offset { val s = box("stack"); val r = box("row$n"); return Offset(s.left + s.width * x, r.top + r.height * y) }
    private fun fill() { type(Key.CLEAR, Key.D1, Key.ENTER, Key.D2, Key.ENTER, Key.D3, Key.ENTER, Key.D4, Key.ENTER); assertEquals("1 | 2 | 3 | 4", stack()) }

    @Spec("DRAG-1", "DRAG-2", "DRAG-3", "DRAG-4") @Test fun levelsCanBeDroppedAnywhere() {
        fill(); drop(Dragged.Level(1), level(2, .1f)); assertEquals("1 | 2 | 7", stack())
        fill(); drop(Dragged.Level(1), level(2, .3f)); assertEquals("1 | 2 | -1", stack())
        fill(); drop(Dragged.Level(3), level(1, .7f)); assertEquals("1 | 3 | 2", stack())
        fill(); drop(Dragged.Level(1), level(3, y = .04f)); assertEquals("1 | 4 | 2 | 3", stack())
        fill(); drop(Dragged.Level(4), level(1, y = .96f)); assertEquals("2 | 3 | 4 | 1", stack())
        fill(); drop(Dragged.Level(2), level(2)); assertEquals("1 | 2 | 3 | 4", stack())
        fill(); drop(Dragged.Level(1), Offset(level(4).x, box("stack").top + 5)); assertEquals("4 | 1 | 2 | 3", stack())
        fill(); drop(Dragged.Level(3), box("key SQRT").center); assertEquals("1 | √2 | 3 | 4", stack())
        fill(); drop(Dragged.Level(3), box("key D7").center); assertEquals("1 | 2 | 3 | 4", stack())
        fill(); drop(Dragged.Level(2), box("action Remove").center); assertEquals("1 | 2 | 4", stack())
        fill(); drop(Dragged.Level(4), box("action Duplicate").center); assertEquals("1 | 2 | 3 | 4 | 1", stack())
        fill(); drop(Dragged.Level(3), box("action Edit").center); assertEquals("1 | 3 | 4", stack()); assertEquals("2", line())
        fill(); drop(Dragged.Level(3), box("memoryB").center); assertEquals("1 | 2 | 3 | 4", stack()); assertEquals("2", Format.show(m.session.now.memory['B']!!))
        drop(Dragged.Memory('B'), level(2, y = .9f)); assertEquals("1 | 2 | 3 | 2 | 4", stack())
    }

    @Spec("DRAG-2", "DRAG-5") @Test fun keysAndTextCanBeDroppedOnTheStack() {
        fill(); drop(Dragged.OfKey(Key.SQUARE), level(3)); assertEquals("1 | 4 | 3 | 4", stack())
        drop(null, level(1, y = .9f), "0,5"); assertEquals("1 | 4 | 3 | 4 | 0.5", stack())
    }

    @Spec("DRAG-1", "DRAG-2") @Test fun holdingStartsADrag() {
        fill()
        ui.onNodeWithTag("row3").performTouchInput { down(center); advanceEventTime(700); move(); up() }
        ui.waitForIdle(); assertEquals(Dragged.Level(3), m.dragged)
        ui.runOnUiThread { m.dragged = null }
        key(Key.SQRT).performTouchInput { down(center); advanceEventTime(700); move(); up() }
        ui.waitForIdle(); assertEquals(Dragged.OfKey(Key.SQRT), m.dragged); assertEquals("1 | 2 | 3 | 4", stack())
    }

    @Spec("DRAG-7") @Test fun swipingRemovesALevel() {
        fill(); ui.onNodeWithTag("row3").performTouchInput { swipeLeft() }; settle(); assertEquals("1 | 3 | 4", stack())
        ui.onNodeWithContentDescription("Undo").performClick(); settle(); assertEquals("1 | 2 | 3 | 4", stack())
    }

    // --- Keys ---

    @Spec("CALC-1", "ALG-1", "GEN-5") @Test fun calculatesAndRemembers() {
        tap(Key.D1, Key.ENTER, Key.D3, Key.DIV, Key.D1, Key.ENTER, Key.D4, Key.DIV, Key.ADD); assertEquals("7/12", stack())
        tap(Key.APPROX); assertEquals("0.583333333333", stack()); tap(Key.APPROX); assertEquals("7/12", stack())
        tap(Key.D2, Key.SQRT, Key.D8, Key.SQRT, Key.ADD); assertEquals("7/12 | 3√2", stack())
        tap(Key.D1, Key.D0, Key.D0, Key.ENTER, Key.D1, Key.D9); functions(); tap(Key.PCT_ADD); assertEquals("7/12 | 3√2 | 119", stack()); key(Key.D7).assertIsDisplayed()
        tap(Key.PAREN, Key.X, Key.ADD, Key.D1, Key.PAREN, Key.ENTER, Key.D2, Key.POW); functions(); tap(Key.EXPAND); assertEquals("7/12 | 3√2 | 119 | x^2+2x+1", stack())
        tap(Key.D4, Key.D2)
        ui.activityRule.scenario.recreate(); ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED); ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        assertEquals("7/12 | 3√2 | 119 | x^2+2x+1", stack()); assertEquals("42", line())
        val saved = ui.activity.getSharedPreferences("calculator", 0).getString("session", null)
        assertEquals(5 + 1, saved!!.lines().size)
    }

    @Spec("ALG-2") @Test fun solvesWhileYouGoOn() {
        ui.runOnUiThread { for (k in listOf(Key.X, Key.ENTER, Key.D2, Key.POW, Key.D9, Key.SUB, Key.SOLVE, Key.D5, Key.ENTER)) m.press(k) }
        settle(); assertEquals("x=-3 | x=3 | 5", stack())
    }

    @Spec("KEY-4") @Test fun hardwareKeyboard() {
        for (k in listOf(KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_PLUS))
            for (a in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) ui.runOnUiThread { ui.activity.dispatchKeyEvent(KeyEvent(a, k)) }
        settle(); assertEquals("15", stack())
    }

    // --- Settings ---

    @Spec("SET-1", "SHOW-2", "PEN-10") @Test fun settingsAreKept() {
        ui.onNodeWithContentDescription("Settings").performClick(); ui.waitForIdle(); draw("settings")
        ui.onNodeWithTag("choose DARK").performClick(); ui.onNodeWithText("Write with a finger").performClick(); ui.waitForIdle(); draw("settingsdark")
        val wanted = Settings(theme = Theme.DARK, fingerWrites = false)
        assertEquals(wanted, m.settings); assertEquals(wanted, Settings.load(ui.activity.getSharedPreferences("calculator", 0)))
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle(); assertEquals(false, m.settingsOpen)
        ui.runOnUiThread { m.paper = true }; ui.waitForIdle()
        pen("paper", 60, 120, 60, 200, tool = MotionEvent.TOOL_TYPE_FINGER); rest(); assertEquals("", line())
        pen("paper", 60, 120, 60, 200); rest(); assertEquals("1", line())
    }

    @Spec("GEN-4", "CALC-5") @Test fun problemsAreExplained() {
        type(Key.D5, Key.ADD); ui.onNodeWithText("Needs 2 values").assertIsDisplayed(); assertEquals("5", line())
        type(Key.ENTER, Key.D0, Key.DIV); ui.onNodeWithText("Division by zero").assertIsDisplayed()
    }

    // --- Key layout ---

    @Spec("KEY-2", "KEY-3") @Test fun keysCanBeRearranged() {
        ui.onNodeWithContentDescription("Settings").performClick(); ui.waitForIdle()
        ui.onNodeWithText("Arrange the keys").performClick(); ui.waitForIdle(); draw("arrange")
        val at = { board: Board, k: Key -> m.settings.layout[board].indexOf(k) }
        val seven = at(Board.CLASSIC, Key.D7); val pi = at(Board.CLASSIC, Key.SPACE)
        // On the page two keys swap. A key from the spare ones takes the other's place.
        drop(Dragged.OfKey(Key.D7), box("place SPACE").center); assertEquals(pi to seven, at(Board.CLASSIC, Key.D7) to at(Board.CLASSIC, Key.SPACE))
        drop(Dragged.OfKey(Key.SQUARE), box("place SPACE").center); assertEquals(seven to -1, at(Board.CLASSIC, Key.SQUARE) to at(Board.CLASSIC, Key.SPACE))
        // The same by tapping.
        ui.onNodeWithTag("place SWAP").performClick(); ui.onNodeWithTag("place ENTER").performClick(); ui.waitForIdle()
        assertEquals(Board.CLASSIC.standard.indexOf(Key.ENTER), at(Board.CLASSIC, Key.SWAP))
        functions(); drop(Dragged.OfKey(Key.UNDO), box("place FACTOR").center); assertEquals(2, at(Board.FUNCTIONS, Key.UNDO))
        val changed = m.settings.layout
        assertEquals(changed, Settings.load(ui.activity.getSharedPreferences("calculator", 0)).layout); assertEquals("", line()); assertEquals("", stack())
        functions(); ui.onNodeWithText("Done").performClick(); ui.waitForIdle(); shoot("rearranged")
        tap(Key.D7, Key.SQUARE); assertEquals("49", stack())
        ui.runOnUiThread { m.arranging = true }; ui.waitForIdle(); ui.onNodeWithText("Reset").performClick(); ui.waitForIdle()
        // Only the board in front is set back.
        assertEquals(Board.CLASSIC.standard, m.settings.layout[Board.CLASSIC]); assertEquals(2, at(Board.FUNCTIONS, Key.UNDO))
        functions(); ui.onNodeWithText("Reset").performClick(); ui.waitForIdle(); assertEquals(KeyLayout(), m.settings.layout)
    }

    @Spec("KEY-1") @Test fun twoLayouts() {
        // At first Enter is wide, on the left, above the 7.
        val enter = box("key ENTER"); assertTrue(enter.width > 1.9 * box("key D7").width && enter.bottom < box("key D7").top && enter.left < box("key D7").left)
        example(); shoot("classic")
        ui.onNodeWithContentDescription("Settings").performClick(); ui.waitForIdle()
        ui.onNodeWithTag("choose MODERN").performClick(); ui.runOnUiThread { m.settingsOpen = false }; ui.waitForIdle()
        assertTrue(box("key ENTER").top > box("key D0").bottom); shoot("modern")
        assertEquals(Board.MODERN, Settings.load(ui.activity.getSharedPreferences("calculator", 0)).layout.main)
    }

    @Spec("CALC-7") @Test fun space() {
        tap(Key.D1, Key.SPACE, Key.D3); assertEquals("1 3", line()); draw("space"); tap(Key.ADD); assertEquals("4", stack())
    }

    @Spec("KEY-5", "GEN-5") @Test fun layoutsSurviveAnUpdate() {
        // What version 0.3.1 saved, as soon as any setting was changed.
        val then = "MODERN;MODERN=X,PAREN,POW,SQRT,D7,D8,D9,DIV,BACK,D4,D5,D6,MUL,PCT,D1,D2,D3,SUB,NEG,D0,DOT,APPROX,ADD,EQUALS,SWAP,ENTER,PI;" +
            "CLASSIC=X,PAREN,POW,SQRT,ENTER,NEG,EEX,BACK,SWAP,D7,D8,D9,DIV,APPROX,D4,D5,D6,MUL,PCT,D1,D2,D3,SUB,EQUALS,D0,DOT,PI,ADD;" +
            "FUNCTIONS=SIMPLIFY,EXPAND,FACTOR,SOLVE,DIFF,INTEGRATE,EQUATION,Y,EEX,SQUARE,INV,ROOT,ABS,MOD,PCT_ADD,PCT_SUB,PCT_CHANGE,PCT_TOTAL,ROUND2,WHOLE,FRACTION,MIN,MAX,BACK,ROT,OVER,DUP,CLEAR,ENTER"
        assertEquals(KeyLayout(), KeyLayout.decodeOld(then))
        val arranged = KeyLayout.decodeOld(then.replace("DUP,CLEAR", "CLEAR,DUP"))
        assertEquals(listOf(Key.ROT, Key.OVER, Key.CLEAR, Key.DUP, Key.ENTER), arranged[Board.FUNCTIONS].takeLast(5)); assertEquals(Board.CLASSIC.standard, arranged[Board.CLASSIC])
        assertEquals(arranged, KeyLayout.decode(arranged.encode()))
    }

    @Spec("KEY-1", "GEN-5") @Test fun everyKeyHasAPlaceAndDamagedLayoutsAreIgnored() {
        for (p in Board.entries) { assertEquals(p.places.sumOf { it.size }, p.standard.size); assertTrue(KEYS.keys.containsAll(p.standard)) }
        // CANCEL is for the Escape key and the pen.
        assertEquals(setOf(Key.CANCEL), Key.entries.toSet() - KEYS.keys)
        val arranged = KeyLayout().put(Board.CLASSIC, Key.SQUARE, 0).encode()
        for (s in listOf(null, "", "X,Y;Z", "NEW;MODERN=X", arranged.replace("D7", "D8"), arranged.replace("D7", "NEW"))) assertEquals(KeyLayout(), KeyLayout.decode(s))
    }

    // --- Principles ---

    @Spec("GEN-1") @Test fun stackAboveKeys() { fill(); for (k in m.settings.layout[m.board]) assertTrue(box("stack").bottom <= box("key $k").top) }

    @Spec("GEN-5") @Test fun nothingIsLostWithoutWarning() {
        fun check() = assertEquals(m.session.encode(), ui.activity.getSharedPreferences("calculator", 0).getString("session", null))
        fill(); type(Key.D7, Key.D5); check()
        ui.runOnUiThread { m.act { store(it, 'A') } }; type(Key.X, Key.ENTER, Key.D2, Key.POW, Key.D9, Key.SUB, Key.SOLVE); check()
    }

    @Spec("GEN-3") @Test fun noInternet() {
        val wanted = ui.activity.packageManager.getPackageInfo(ui.activity.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        // The only one is a permission of its own that the support library adds.
        assertEquals(emptyList<String>(), wanted.filter { it.startsWith("android.permission") })
    }

    // --- Looks ---

    private fun picture(): Bitmap {
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        return Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { ui.runOnUiThread { v.draw(Canvas(it)) } }
    }

    /** How many points are clearly red. */
    private fun red(): Int { val b = picture(); return IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }.count { Color.red(it) > 150 && Color.green(it) < 80 && Color.blue(it) < 80 } }

    private fun draw(name: String) {
        val b = picture()
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Takes a picture and checks it. */
    private fun shoot(name: String) {
        draw(name)
        val v = ui.activity.window.decorView
        // Every key must be on the screen and large enough to hit.
        for (k in if (m.paper) PAPER_KEYS else m.settings.layout[m.board]) {
            val r = ui.onAllNodesWithTag("key $k").fetchSemanticsNodes().first().boundsInRoot
            assertTrue("$name $k $r", r.left >= 0 && r.top >= 0 && r.right <= v.width && r.bottom <= v.height && r.width / d >= 44 && r.height / d >= 36)
        }
    }

    private fun modern() = ui.runOnUiThread { m.change(m.settings.copy(layout = KeyLayout(Board.MODERN))) }

    private fun example() {
        type(Key.D1, Key.ENTER, Key.D3, Key.DIV, Key.PAREN, Key.X, Key.ADD, Key.D1, Key.PAREN, Key.ENTER, Key.D2, Key.ROOT, Key.D2, Key.D7, Key.INV, Key.D1, Key.D9, Key.DOT, Key.D9, Key.D9, Key.ENTER); ui.runOnUiThread { m.act { store(it, 'A') } }; type(Key.D8, Key.SQRT)
        ui.runOnUiThread { m.act { paste(it, "(1+√5)/2") } }; settle(); type(Key.D4, Key.D2)
        assertEquals("1/3 | √(x+1) | 1/27 | 19.99 | 2√2 | (1+√5)/2", stack())
    }

    @Spec("SHOW-1", "SHOW-3") @Test fun phone() { example(); shoot("phone"); ui.runOnUiThread { m.functions = true }; shoot("functions") }
    @Spec("SHOW-2") @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi", sdk = [36]) fun night() { example(); shoot("night") }
    @Spec("SHOW-2") @Test @Config(qualifiers = "w411dp-h891dp-xhdpi", sdk = [30]) fun ownColours() { example(); shoot("own"); drop(Dragged.Level(1), level(3, .3f)) { shoot("drag") } }
    @Spec("SHOW-2") @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi", sdk = [30]) fun ownColoursAtNight() { example(); shoot("ownnight") }
    @Spec("SHOW-3") @Test @Config(qualifiers = "w320dp-h568dp-xhdpi", sdk = [36]) fun smallPhone() { example(); shoot("small"); modern(); shoot("smallmodern") }
    @Spec("SHOW-3") @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi", sdk = [36]) fun landscape() { example(); shoot("landscape"); modern(); shoot("landscapemodern") }
    @Spec("SHOW-3") @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi", sdk = [36]) fun tablet() { example(); shoot("tablet") }
    @Spec("SHOW-3") @Test @Config(qualifiers = "w411dp-h891dp-xhdpi", sdk = [36]) fun empty() { shoot("empty") }
}
