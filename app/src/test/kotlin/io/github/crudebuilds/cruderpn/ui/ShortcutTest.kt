package io.github.crudebuilds.cruderpn.ui

import android.view.KeyEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Menu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** Short ways: C, M and L, and the filter over all functions. */
class ShortcutTest : UiTest() {
    private fun hold(tag: String) {
        ui.onNodeWithTag(tag).performTouchInput { longClick() }
        settle()
    }

    @Spec("LAST-1", "LAST-2", "CALC-4", "CALC-13")
    @Test
    fun constants() {
        // Nothing was used yet, so a tap opens the list.
        tapTag("shortcut C")
        assertEquals(Menu.Constants(), state.menu)
        // There is nothing to keep.
        ui.onAllNodesWithTag("keep A").assertCountEquals(0)
        tapTag("constant e")
        assertEquals("e" to null, stack() to state.menu)
        tapNamed("Constants: Constant e")
        assertEquals("e | e", stack())
        type(Key.D1, Key.DOT, Key.D1, Key.D9)
        hold("shortcut C")
        ui.onNodeWithText("Keep 1.19 as").assertExists()
        drawMenu("constants")
        tapTag("keep B")
        assertEquals("e | e | 1.19" to "", stack() to line())
        checkSaved()
        draw("shortcuts")
        tapNamed("Constants: B")
        assertEquals("e | e | 1.19 | 1.19", stack())
        hold("shortcut C")
        drawMenu("constantskept")
        tapTag("constant π")
        assertEquals("e | e | 1.19 | 1.19 | π", stack())
        // What is kept takes the place of what was there, and undo brings that back.
        on(Action.Select(4), Action.Store('B'))
        assertEquals("e", Format.show(state.session.now.memory.getValue('B')))
        type(Key.UNDO)
        assertEquals("1.19", Format.show(state.session.now.memory.getValue('B')))
    }

    @Spec("LAST-1", "LAST-3")
    @Test
    fun theLastFunction() {
        tapTag("shortcut L")
        ui.onNodeWithText("Functions that you use will be here.").assertExists()
        on(Action.Show(null))
        type(Key.D3, Key.ENTER)
        on(Action.Tap(Key.SQUARE))
        tapNamed("Last function: Square")
        assertEquals("81", stack())
        on(Action.Tap(Key.INV))
        hold("shortcut L")
        assertEquals(Menu.Functions, state.menu)
        drawMenu("lastfunctions")
        tapTag("last SQUARE")
        assertEquals("1/6561" to null, stack() to state.menu)
        assertEquals(listOf(Key.SQUARE, Key.INV), state.used.functions)
    }

    private fun shown() = Board.FILTERED.filter { ui.onAllNodesWithTag("key $it").fetchSemanticsNodes().isNotEmpty() }

    @Spec("KEY-9", "SHOW-5")
    @Test
    fun aFilterFindsFunctions() {
        type(Key.D9, Key.D0)
        tapTag("functions")
        tapTag("filter")
        assertEquals(Board.FILTERED, shown())
        for (group in Board.FUNCTIONS) assertTrue(shown().containsAll(group.standard - Key.ENTER))
        draw("filterall")
        // Those that don't fit are a scroll away.
        key(Board.FILTERED.last()).performScrollTo().assertIsDisplayed()
        val field = ui.onNodeWithTag("filter field")
        for ((text, found) in listOf(
            "asin" to setOf(Key.ASIN),
            "LN" to setOf(Key.LN),
            "sqrt" to setOf(Key.SQRT),
            "round" to setOf(Key.ROUND2),
            "% of" to setOf(Key.PCT_TOTAL),
            "√" to setOf(Key.SQRT, Key.ROOT),
            "sin" to setOf(Key.SIN, Key.ASIN),
            // No word begins with it.
            "tegr" to setOf(Key.INTEGRATE),
            "zz" to emptySet(),
        )) {
            field.performTextReplacement(text)
            settle()
            assertEquals(text, found, shown().toSet())
        }
        ui.onNodeWithText("Nothing found").assertIsDisplayed()
        field.performTextReplacement("sin")
        settle()
        draw("filter")
        tap(Key.SIN)
        assertEquals("1", stack())
        // As after any function, the digits are back.
        key(Key.D7).assertIsDisplayed()
        assertFalse(state.filtering)
    }

    @Spec("KEY-9", "KEY-4")
    @Test
    fun theFilterEnds() {
        fun open() {
            if (!state.functions) tapTag("functions")
            tapTag("filter")
        }
        fill()
        open()
        // What a real keyboard types is for the field.
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            ui.runOnUiThread { ui.activity.dispatchKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_7)) }
        }
        settle()
        assertEquals("", line())
        tapNamed("End the filter")
        assertEquals(false to Board.SCIENCE, state.filtering to state.board)
        open()
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        assertEquals(false to true, state.filtering to state.functions)
        open()
        // Done uses the only one there is.
        ui.onNodeWithTag("filter field").performTextInput("absol")
        settle()
        ui.onNodeWithTag("filter field").performImeAction()
        settle()
        assertEquals(listOf(Key.ABS) to false, state.used.functions to state.functions)
        // With more than one it only closes the keyboard.
        open()
        ui.onNodeWithTag("filter field").performTextInput("s")
        ui.onNodeWithTag("filter field").performImeAction()
        settle()
        assertTrue(state.filtering)
        assertEquals("1 | 2 | 3 | 4", stack())
    }

    /** As if the phone's keyboard was open, so many dp high. */
    private fun keyboard(height: Int) {
        val insets = WindowInsetsCompat
            .Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (height * d).toInt()))
            .setVisible(WindowInsetsCompat.Type.ime(), true)
            .build()
        ui.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(ui.activity.window.decorView, insets) }
        settle()
    }

    private fun checkAbove(height: Int) {
        val screen = ui.activity.window.decorView
        val free = Rect(0f, 0f, screen.width.toFloat(), screen.height - height * d)
        for (tag in listOf("stack", "filter field", "key SIN")) {
            val r = box(tag)
            assertTrue("$tag $r $free", r.top >= free.top && r.bottom <= free.bottom + 1 && r.height >= 40 * d)
        }
    }

    @Spec("KEY-9")
    @Test
    fun thePhonesKeyboardCoversNothing() {
        fill()
        on(Action.Filter(true))
        val stack = box("stack")
        keyboard(300)
        checkAbove(300)
        // Still below each other.
        assertEquals(stack.width, box("stack").width)
        draw("filterkeyboard")
    }

    @Spec("KEY-9")
    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun thePhonesKeyboardCoversNothingOnASmallPhone() {
        fill()
        on(Action.Filter(true))
        keyboard(230)
        checkAbove(230)
        draw("filterkeyboardsmall")
    }

    private fun checkLow(name: String) {
        fill()
        for (functions in listOf(false, true)) {
            if (functions) on(Action.SwitchFunctions)
            draw("$name$functions")
            val last = key(state.settings.layout[state.board].last())
            // Not the part of it that is in sight, but all of it.
            assertTrue(last.fetchSemanticsNode().size.height >= 36 * d - 1)
            last.performScrollTo().assertIsDisplayed()
        }
    }

    @Spec("SHOW-3", "SHOW-5")
    @Test
    @Config(qualifiers = "w411dp-h412dp-xhdpi")
    fun keysScrollInHalfOfTheScreen() = checkLow("half")

    @Spec("SHOW-3", "SHOW-5")
    @Test
    @Config(qualifiers = "w411dp-h200dp-xhdpi")
    fun keysScrollInAVeryLowWindow() = checkLow("low")
}
