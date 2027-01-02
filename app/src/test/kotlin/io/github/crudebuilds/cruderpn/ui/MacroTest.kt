package io.github.crudebuilds.cruderpn.ui

import android.content.Intent
import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import io.github.crudebuilds.cruderpn.PHONE_AT_NIGHT
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.KeyLayout
import io.github.crudebuilds.cruderpn.state.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.robolectric.annotation.Config

/** Keys that do more: held ones, and macros. */
class MacroTest : UiTest() {
    private fun press(key: Key) {
        key(key).performTouchInput { down(center) }
        ui.mainClock.advanceTimeBy(700)
        settle()
    }

    /** Whether something with this description is shown inside. */
    private fun assertShown(tag: String, value: String) =
        ui.onNode(hasContentDescription(value) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).assertExists()

    @Spec("KEY-6")
    @Test
    fun holdingPlusShowsTheSumAndLettingGoTakesIt() {
        for (text in listOf("1/3", "1/4", "-2", "√2")) on(Action.Paste(text))
        type(Key.D5)
        press(Key.ADD)
        assertShown("result", "43/12+√2")
        assertEquals("1/3 | 1/4 | -2 | √2", stack())
        // Nothing of it is cut off.
        ui.mainClock.advanceTimeBy(1000)
        draw("sum")
        key(Key.ADD).performTouchInput { up() }
        settle()
        assertEquals("43/12+√2", stack())
        assertNull(state.held)
        type(Key.UNDO)
        assertEquals("1/3 | 1/4 | -2 | √2" to "5", stack() to line())
    }

    @Spec("KEY-6")
    @Test
    fun movingAwayFromAHeldKeyChangesNothing() {
        fill()
        press(Key.MUL)
        assertShown("result", "24")
        key(Key.MUL).performTouchInput { moveBy(Offset(-60 * density, -60 * density)) }
        settle()
        assertNull(state.held)
        ui.onAllNodesWithTag("result").assertCountEquals(0)
        key(Key.MUL).performTouchInput { up() }
        settle()
        assertEquals("1 | 2 | 3 | 4", stack())
    }

    @Spec("KEY-6")
    @Test
    fun aShortTapStillAddsTwoAndAScreenReaderCanAddAll() {
        fill()
        tap(Key.ADD)
        assertEquals("1 | 2 | 7", stack())
        key(Key.ADD).performSemanticsAction(SemanticsActions.OnLongClick)
        settle()
        assertEquals("10", stack())
        type(Key.CLEAR)
        press(Key.ADD)
        ui.onNodeWithText("The stack is empty").assertIsDisplayed()
        key(Key.ADD).performTouchInput { up() }
        settle()
        assertEquals("", stack())
    }

    @Spec("KEY-6")
    @Test
    fun sumCanBeAKeyOfItsOwn() {
        on(Action.Change(state.settings.copy(layout = KeyLayout().put(Board.CLASSIC, Key.SUM, 0))))
        fill()
        tap(Key.SUM)
        assertEquals("10", stack())
    }

    @Spec("KEY-12")
    @Test
    fun holdingEvalOrDivideShowsTheExactValueAndLettingGoTakesIt() {
        for (key in listOf(Key.WORK_OUT, Key.DIV)) {
            type(Key.CANCEL, Key.CLEAR)
            for (text in listOf("7", "0.75")) on(Action.Paste(text))
            press(key)
            assertShown("result", "3/4")
            assertEquals("7 | 0.75", stack())
            draw("exact$key")
            key(key).performTouchInput { up() }
            settle()
            assertEquals("7 | 3/4", stack())
            // A tap on Eval goes the other way.
            tap(Key.WORK_OUT)
            assertEquals("7 | 0.75", stack())
            // It works on a selected level, and moving away changes nothing.
            tapTag("row2")
            press(key)
            assertShown("result", "7")
            key(key).performTouchInput { moveBy(Offset((if (key == Key.DIV) -60 else 60) * density, -60 * density)) }
            settle()
            assertNull(state.held)
            key(key).performTouchInput { up() }
            settle()
            assertEquals("7 | 0.75", stack())
            on(Action.Select(null))
            // It works on what is typed, too, and doesn't divide anything.
            type(Key.DOT, Key.D5)
            press(key)
            assertShown("result", "1/2")
            key(key).performTouchInput { up() }
            settle()
            assertEquals("7 | 0.75 | 1/2" to "", stack() to line())
        }
        // A short tap on ÷ still divides.
        tap(Key.DIV)
        assertEquals("7 | 1.5", stack())
    }

    @Spec("KEY-11")
    @Test
    fun holdingXWritesTheEqualsSign() {
        tap(Key.D2, Key.X)
        press(Key.X)
        assertEquals("2x=", line())
        key(Key.X).performTouchInput { up() }
        settle()
        tap(Key.D7, Key.D8, Key.ENTER)
        assertEquals("2x=78" to "", stack() to line())
        // On an empty line it takes two levels.
        type(Key.CLEAR, Key.X, Key.ENTER, Key.D4, Key.ENTER)
        press(Key.X)
        key(Key.X).performTouchInput { up() }
        assertEquals("x=4" to "", stack() to line())
    }

    @Spec("KEY-10")
    @Test
    fun holdingThreeGivesPi() {
        type(Key.D2)
        press(Key.D3)
        // At once, and letting go adds nothing.
        assertEquals("2 | π" to "", stack() to line())
        key(Key.D3).performTouchInput { up() }
        settle()
        assertEquals("2 | π" to "", stack() to line())
        tap(Key.D3)
        assertEquals("2 | π" to "3", stack() to line())
        type(Key.UNDO)
        assertEquals("" to "2", stack() to line())
        // For a screen reader, and between brackets.
        type(Key.CLEAR, Key.CLEAR, Key.PAREN, Key.D2, Key.MUL)
        key(Key.D3).performSemanticsAction(SemanticsActions.OnLongClick)
        type(Key.ENTER)
        assertEquals("2π", stack())
        on(Action.EditInPlace(1))
        press(Key.D3)
        key(Key.D3).performTouchInput { up() }
        assertEquals("2ππ" to 1, line() to state.session.now.entry.level)
        // Not after the finger has slipped off.
        type(Key.CANCEL, Key.CLEAR)
        key(Key.D3).performTouchInput {
            down(center)
            moveBy(Offset(300f, -300f))
        }
        ui.mainClock.advanceTimeBy(700)
        key(Key.D3).performTouchInput { up() }
        settle()
        assertEquals("" to "", stack() to line())
    }

    @Spec("MAC-1", "MAC-3", "MAC-4", "MAC-5")
    @Test
    fun writeAMacroAndRunIt() {
        on(Action.Paste("7/2"))
        type(Key.D5)
        // There is none to run yet, so a tap opens the list.
        tapTag("shortcut M")
        drawMenu("macrosnone")
        tapText("New macro")
        assertEquals(Page.EDIT_MACRO, state.page)
        draw("macroempty")
        tapTag("functions")
        tap(Key.DUP, Key.DUP)
        tapTag("group NUMBERS")
        tap(Key.SUM)
        ui.mainClock.advanceTimeBy(1000)
        // The sum takes the 7/2 as well.
        assertShown("after", "37/2")
        assertEquals("7/2" to "5", stack() to line())
        draw("macroeditor")
        tapTag("macro name")
        ui.onNodeWithTag("name field").performTextInput("Triple ")
        settle()
        tapTag("name done")
        assertEquals(listOf(Macro("Triple", listOf(Key.DUP, Key.DUP, Key.SUM))), state.macros)
        checkSaved()
        // A long text, such as a pasted one, loses its end.
        tapTag("macro name")
        ui.onNodeWithTag("name field").performTextReplacement("Triple and then some more")
        settle()
        tapTag("name done")
        assertEquals("Triple and then some", state.macros.single().name)
        tapTag("macro name")
        ui.onNodeWithTag("name field").performTextReplacement("Triple")
        settle()
        tapTag("name done")
        tapText("Done")
        assertEquals(Page.CALCULATOR, state.page)
        shoot("macros")
        tapNamed("Macros: Triple")
        assertEquals("37/2", stack())
        key(Key.D7).assertIsDisplayed()
    }

    @Spec("KEY-3", "MAC-1", "MAC-4")
    @Test
    fun switchesBetweenTheBoardsInTheEditor() {
        type(Key.D5)
        tapTag("shortcut M")
        tapText("New macro")
        // Enter and + are right there.
        tap(Key.ENTER, Key.ENTER, Key.ADD)
        tapTag("functions")
        tap(Key.SQUARE)
        tapNamed("Digits and signs")
        tap(Key.D1, Key.SUB)
        tapTag("functions")
        tapNamed("Digits and signs")
        assertEquals(listOf(Key.ENTER, Key.ENTER, Key.ADD, Key.SQUARE, Key.D1, Key.SUB), state.macros.single().keys)
        assertShown("after", "99")
        tapText("Done")
        assertEquals("5", line())
        tapTag("shortcut M")
        assertEquals("99", stack())
    }

    @Spec("MAC-7")
    @Test
    fun macrosGoFromOneAppToAnother() {
        val vat = Macro("VAT", listOf(Key.D1, Key.D9, Key.PCT_ADD))
        val double = Macro(keys = listOf(Key.ENTER, Key.ENTER, Key.ADD))
        tapTag("shortcut M")
        ui.onAllNodesWithTag("share macros").assertCountEquals(0)
        on(Action.Show(null))
        receive(Macro.text(listOf(vat)))
        ui.onNodeWithText("1 macro added. Hold M for the list.").assertIsDisplayed()
        on(Action.NewMacro, Action.Record(Key.ENTER), Action.Record(Key.ENTER), Action.Record(Key.ADD), Action.Open(Page.CALCULATOR))
        ui.onNodeWithTag("shortcut M").performTouchInput { longClick() }
        settle()
        drawMenu("macrosshare")
        tapTag("share macros")
        assertNull(state.menu)
        val send = handedOver()
        assertEquals("text/plain", send.type)
        val text = send.getStringExtra(Intent.EXTRA_TEXT)!!
        assertEquals("CrudeRPN macros:\n\nENTER ENTER ADD\nVAT: 1 9 PCT_ADD", text)

        // They are there already, and nothing else happens.
        type(Key.D5)
        receive(text)
        ui.onNodeWithText("You have these macros already").assertIsDisplayed()
        assertEquals(listOf(double, vat), state.macros)
        // Another one with the same name is another one. It comes last, so M still runs the same.
        receive("CrudeRPN macros:\nVAT: 7 PCT_ADD\nVAT: 1 9 PCT_ADD\nVAT: 7 PCT_ADD\nTriple: DUP DUP SUM")
        ui.onNodeWithText("2 macros added. Hold M for the list.").assertIsDisplayed()
        assertEquals(listOf("", "VAT", "VAT", "Triple"), state.macros.map { it.name })
        checkSaved()
        receive("CrudeRPN macros:\nFourth: 4\nFifth: LATER")
        ui.onNodeWithText("Can’t read these macros").assertIsDisplayed()
        assertEquals(4, state.macros.size)
        assertEquals("" to "5", stack() to line())
    }

    @Spec("KEY-4", "MAC-4")
    @Test
    fun hardwareKeyboardInTheEditor() {
        on(Action.NewMacro)
        for (k in listOf(
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_PLUS,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_7,
            KeyEvent.KEYCODE_DEL,
            KeyEvent.KEYCODE_U,
        )) {
            for (a in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) ui.runOnUiThread { ui.activity.dispatchKeyEvent(KeyEvent(a, k)) }
            settle()
        }
        assertEquals(listOf(Key.ENTER, Key.ENTER, Key.ADD), state.macros.single().keys)
        assertEquals("", line())
        // The cursor stays within.
        on(Action.MoveMacroCursor(-1))
        assertEquals(0, state.macroCursor)
        on(Action.MoveMacroCursor(9))
        assertEquals(3, state.macroCursor)
    }

    @Spec("MAC-3", "MAC-4", "MAC-5")
    @Test
    fun changeAndDeleteAMacro() {
        on(Action.NewMacro, Action.Record(Key.D1), Action.Record(Key.D9), Action.Record(Key.PCT_ADD), Action.Open(Page.CALCULATOR))
        ui.onNodeWithTag("shortcut M").performTouchInput { longClick() }
        settle()
        tapTag("edit macro 0")
        assertEquals(Page.EDIT_MACRO, state.page)
        // Behind the 9, then before it.
        tapTag("step 1")
        tapTag("more BACK")
        tap(Key.D6)
        assertEquals(listOf(Key.D1, Key.D6, Key.PCT_ADD), state.macros.single().keys)
        tapTag("step 0")
        tapTag("step 0")
        tap(Key.D2, Key.DOT)
        assertEquals(listOf(Key.D2, Key.DOT, Key.D1, Key.D6, Key.PCT_ADD), state.macros.single().keys)
        tapNamed("Remove")
        assertEquals(Page.CALCULATOR to 0, state.page to state.macros.size)
        tapText("Bring back")
        assertEquals(5, state.macros.single().keys.size)
        checkSaved()
    }

    /** It slides in, and the page behind the dialog takes every height on the way. */
    @Spec("MAC-3", "SHOW-5")
    @Test
    fun aNameCanBeTypedHoweverLittleRoomTheKeyboardLeaves() {
        on(Action.NewMacro, *Array(12) { Action.Record(Key.SQUARE) })
        tapTag("macro name")
        for (height in 0..600 step 2) keyboard(height)
        ui.onNodeWithTag("name field").performTextInput("Often")
        settle()
        tapTag("name done")
        assertEquals("Often", state.macros.single().name)
    }

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w360dp-h640dp-night-xhdpi")
    fun fitsOnASmallPhone() = manyMacros("small")

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun fitsInLandscape() = manyMacros("land")

    @Spec("SHOW-2")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT)
    fun looksGoodAtNight() = manyMacros("night")

    /** They are on no board any more, whatever their faces are made of. */
    @Spec("KEY-2", "MAC-1")
    @Test
    fun keysThatWereReplacedCanStillBeRecorded() {
        val off = listOf(Key.ASIN, Key.ACOS, Key.ATAN, Key.EXP, Key.TEN_POW, Key.SIN)
        val others = listOf(Key.UNDO, Key.REDO, Key.LEFT, Key.RIGHT, Key.DROP, Key.EQUALS_SIGN)
        val layout = off.zip(others).fold(KeyLayout()) { layout, (key, other) ->
            layout.put(Board.SCIENCE, other, Board.SCIENCE.standard.indexOf(key))
        }
        on(Action.Change(state.settings.copy(layout = layout)), Action.NewMacro)
        draw("morekeys")
        for (key in off) tapTag("more $key")
        assertEquals(off, state.macros.first().keys)
        ui.onNodeWithTag("more ${Key.BACK}").assertIsDisplayed()
    }

    private fun manyMacros(name: String) {
        example()
        for (keys in listOf(
            listOf(Key.DUP, Key.DUP, Key.SUM),
            listOf(Key.D1, Key.D9, Key.PCT_ADD, Key.ROUND2),
            listOf(Key.SQUARE, Key.SWAP, Key.SQUARE, Key.ADD, Key.SQRT, Key.INV, Key.APPROX, Key.NEG, Key.FACTOR, Key.DIFF, Key.D1, Key.D2),
        )) {
            on(Action.NewMacro, *Array(keys.size) { Action.Record(keys[it]) })
        }
        on(Action.EditMacro(1), Action.NameMacro("VAT"))
        // The long one.
        on(Action.EditMacro(1))
        draw("macroeditor$name")
        ui.onNodeWithTag("macro cursor", useUnmergedTree = true).assertIsDisplayed()
        on(Action.Open(Page.CALCULATOR))
        shoot("macros$name")
    }
}
