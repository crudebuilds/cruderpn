package io.github.crudebuilds.cruderpn.ui

import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.KeyLayout
import io.github.crudebuilds.cruderpn.state.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The keys, on the screen and on a keyboard. */
class KeysTest : UiTest() {
    @Spec("CALC-1", "ALG-1", "GEN-5")
    @Test
    fun calculatesAndRemembers() {
        tap(Key.D1, Key.ENTER, Key.D3, Key.DIV, Key.D1, Key.ENTER, Key.D4, Key.DIV, Key.ADD)
        assertEquals("7/12", stack())
        tap(Key.WORK_OUT)
        assertEquals("0.583333333333", stack())
        key(Key.WORK_OUT).performSemanticsAction(SemanticsActions.OnLongClick)
        settle()
        assertEquals("7/12", stack())
        tap(Key.D2, Key.SQRT, Key.D8, Key.SQRT, Key.ADD)
        assertEquals("7/12 | 3√2", stack())
        tap(Key.D1, Key.D0, Key.D0, Key.ENTER, Key.D1, Key.D9)
        tapTag("functions")
        tapTag("group NUMBERS")
        tap(Key.PCT_ADD)
        assertEquals("7/12 | 3√2 | 119", stack())
        key(Key.D7).assertIsDisplayed()
        tap(Key.PAREN, Key.X, Key.ADD, Key.D1, Key.PAREN, Key.ENTER, Key.D2, Key.POW)
        tapTag("functions")
        tapTag("group ALGEBRA")
        tap(Key.EXPAND)
        assertEquals("7/12 | 3√2 | 119 | x^2+2x+1", stack())
        tap(Key.D4, Key.D2)
        assertEquals("42", line())
        checkSaved()
    }

    @Spec("ALG-2")
    @Test
    fun solvesWhileYouGoOn() {
        val keys = listOf(Key.X, Key.ENTER, Key.D2, Key.POW, Key.D9, Key.SUB, Key.SOLVE, Key.D5, Key.ENTER)
        ui.runOnUiThread { for (k in keys) model.on(Action.Press(k)) }
        settle()
        assertEquals("x=-3 | x=3 | 5", stack())
    }

    @Spec("KEY-4")
    @Test
    fun hardwareKeyboard() {
        for (k in listOf(KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_PLUS)) {
            for (a in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) ui.runOnUiThread { ui.activity.dispatchKeyEvent(KeyEvent(a, k)) }
        }
        settle()
        assertEquals("15", stack())
    }

    @Spec("GEN-4", "CALC-5")
    @Test
    fun problemsAreExplained() {
        type(Key.D5, Key.ADD)
        ui.onNodeWithText("Needs 2 values").assertIsDisplayed()
        assertEquals("5", line())
        type(Key.ENTER, Key.D0, Key.DIV)
        ui.onNodeWithText("Division by zero").assertIsDisplayed()
    }

    @Spec("CALC-7")
    @Test
    fun space() {
        tap(Key.D1, Key.SPACE, Key.D3)
        assertEquals("1 3", line())
        draw("space")
        tap(Key.ADD)
        assertEquals("4", stack())
    }

    @Spec("KEY-8", "CALC-11", "CALC-12")
    @Test
    fun functionsAreInGroups() {
        type(Key.D3, Key.D0)
        tapTag("functions")
        draw("science")
        ui.onNodeWithTag("group SCIENCE").assertIsSelected()
        tap(Key.SIN)
        assertEquals("1/2", stack())
        type(Key.D1, Key.D0)
        tapTag("functions")
        tapNamed("Angles in degrees")
        ui.onNodeWithContentDescription("Angles in radians").assertIsDisplayed()
        draw("radians")
        tapNamed("Angles in radians")
        tap(Key.SIN)
        assertEquals("1/2 | 0.173648177667", stack())
        key(Key.WORK_OUT).performSemanticsAction(SemanticsActions.OnLongClick)
        settle()
        assertEquals("1/2 | sin(10°)", stack())
        for (group in Board.FUNCTIONS) {
            tapTag("functions")
            tapTag("group $group")
            draw("group$group")
            tapTag("functions")
        }
        // Whatever was used last is in front again.
        tapTag("functions")
        ui.onNodeWithTag("group NUMBERS").assertIsSelected()
    }

    @Spec("KEY-2", "KEY-3")
    @Test
    fun keysCanBeRearranged() {
        tapNamed("Settings")
        tapText("Arrange the keys")
        draw("arrange")
        val at = { board: Board, k: Key -> state.settings.layout[board].indexOf(k) }
        val seven = at(Board.CLASSIC, Key.D7)
        val space = at(Board.CLASSIC, Key.SPACE)
        // On the page two keys swap. A key from the spare ones takes the other's place.
        drop(Dragged.OfKey(Key.D7), box("place SPACE").center)
        assertEquals(space to seven, at(Board.CLASSIC, Key.D7) to at(Board.CLASSIC, Key.SPACE))
        drop(Dragged.OfKey(Key.SQUARE), box("place SPACE").center)
        assertEquals(seven to -1, at(Board.CLASSIC, Key.SQUARE) to at(Board.CLASSIC, Key.SPACE))
        // The same by tapping.
        tapTag("place SWAP")
        tapTag("place ENTER")
        assertEquals(Board.CLASSIC.standard.indexOf(Key.ENTER), at(Board.CLASSIC, Key.SWAP))
        tapTag("functions")
        tapTag("group ALGEBRA")
        drop(Dragged.OfKey(Key.UNDO), box("place FACTOR").center)
        assertEquals(2, at(Board.ALGEBRA, Key.UNDO))
        checkSaved()
        assertEquals("", line())
        assertEquals("", stack())
        tapTag("functions")
        tapText("Done")
        shoot("rearranged")
        tap(Key.D7, Key.SQUARE)
        assertEquals("49", stack())
        on(Action.Open(Page.ARRANGE_KEYS))
        tapText("Reset")
        // Only the board in front is set back.
        assertEquals(Board.CLASSIC.standard, state.settings.layout[Board.CLASSIC])
        assertEquals(2, at(Board.ALGEBRA, Key.UNDO))
        tapTag("functions")
        tapText("Reset")
        assertEquals(KeyLayout(), state.settings.layout)
    }

    @Spec("KEY-1")
    @Test
    fun twoLayouts() {
        // At first Enter is wide, on the left, above the 7.
        val enter = box("key ENTER")
        assertTrue(enter.width > 1.9 * box("key D7").width && enter.bottom < box("key D7").top && enter.left < box("key D7").left)
        example()
        shoot("classic")
        tapNamed("Settings")
        tapText("Key layout")
        tapTag("choose MODERN")
        on(Action.Open(Page.CALCULATOR))
        assertTrue(box("key ENTER").top > box("key D0").bottom)
        shoot("modern")
        checkSaved()
    }

    @Spec("SHOW-6")
    @Test
    fun anEmptyStackIsJustEmpty() {
        val words = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and hasAnyAncestor(hasTestTag("stack"))
        ui.onAllNodes(words, useUnmergedTree = true).assertCountEquals(0)
        for (key in listOf(Key.ADD, Key.SWAP, Key.NEG)) {
            tap(key)
            assertNull(state.notice)
        }
        // Where something is there but not enough, that is worth a word.
        tap(Key.D1, Key.ENTER, Key.ADD)
        assertNotNull(state.notice)
    }

    @Spec("CALC-8", "KEY-1")
    @Test
    fun clear() {
        tap(Key.D1, Key.ENTER, Key.D2, Key.CLEAR)
        assertEquals("", line())
        assertEquals("1", stack())
        tap(Key.CLEAR)
        assertEquals("", stack())
        tapNamed("Undo")
        assertEquals("1", stack())
    }
}
