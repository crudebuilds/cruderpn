package io.github.crudebuilds.cruderpn.ui

import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import org.junit.Assert.assertEquals
import org.junit.Test

/** The app for those who don't know RPN. */
class RegularTest : UiTest() {
    private fun choose(way: String) {
        tapNamed("Settings")
        tapText("Way of calculating")
        if (way == "true") drawMenu("way")
        tapTag("choose $way")
        ui.onNodeWithText("Way of calculating").assertTextEquals(
            "Way of calculating",
            if (way == "true") "Regular, 2 + 3 =" else "RPN, 2 Enter 3 +",
        )
        checkSaved()
        tapNamed("Back")
    }

    @Spec("REG-1", "REG-2", "REG-3", "REG-5")
    @Test
    fun calculatesTheRegularWay() {
        ui.onNodeWithContentDescription("Enter").assertIsDisplayed()
        choose("true")
        ui.onNodeWithContentDescription("Equals").assertIsDisplayed()
        ui.onNodeWithContentDescription("Last result").assertIsDisplayed()
        tap(Key.D1, Key.DIV, Key.D3, Key.ADD, Key.D1, Key.DIV, Key.D4)
        assertEquals("1/3+1/4", line())
        draw("regular")
        tap(Key.ENTER)
        assertEquals("7/12", stack())
        tap(Key.MUL, Key.D1, Key.D2, Key.ENTER)
        assertEquals("7/12 | 7", stack())
        tap(Key.D1, Key.D0, Key.D0, Key.SUB, Key.SPACE)
        assertEquals("100-7", line())
        // A result that is tapped comes into the line.
        tap(Key.SUB)
        tapTag("row2")
        assertEquals("100-7-(7/12)", line())
        draw("regularline")
        type(Key.CANCEL)
        type(Key.D1, Key.D0, Key.D0, Key.ADD, Key.D1, Key.D9, Key.PCT, Key.ENTER)
        assertEquals("7/12 | 7 | 119", stack())
        type(Key.D5, Key.ADD, Key.ENTER)
        ui.onNodeWithText("Can’t read that formula").assertIsDisplayed()
        assertEquals("5+", line())
        type(Key.CANCEL)
        choose("false")
        ui.onNodeWithContentDescription("Enter").assertIsDisplayed()
        tap(Key.ADD)
        assertEquals("7/12 | 126", stack())
    }

    @Spec("REG-4")
    @Test
    fun functionsAreWrittenBeforeTheirValue() {
        on(Action.Choose(regular = true))
        tap(Key.D2, Key.ADD)
        tapTag("functions")
        draw("regularfunctions")
        tap(Key.SIN)
        // The digits are back for what goes between the brackets.
        tap(Key.D3, Key.D0)
        assertEquals("2+sin°(30)", line())
        draw("regularsine")
        tap(Key.ENTER)
        assertEquals("5/2", stack())
    }

    @Spec("REG-1", "REG-3")
    @Test
    fun hardwareKeyboard() {
        on(Action.Choose(regular = true), Action.Paste("7"))
        val typed = listOf(
            KeyEvent.KEYCODE_2,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_PLUS,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_3,
            KeyEvent.KEYCODE_EQUALS,
            KeyEvent.KEYCODE_STAR,
            KeyEvent.KEYCODE_4,
            KeyEvent.KEYCODE_ENTER,
        )
        for (k in typed) {
            for (a in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) ui.runOnUiThread { ui.activity.dispatchKeyEvent(KeyEvent(a, k)) }
            settle()
        }
        assertEquals("7 | 5 | 20", stack())
    }

    @Spec("REG-6")
    @Test
    fun macrosStayRpn() {
        on(Action.Choose(regular = true), Action.NewMacro)
        ui.onNodeWithContentDescription("Enter").assertIsDisplayed()
        on(Action.Record(Key.ENTER), Action.Record(Key.ADD))
        draw("regularmacro")
        tapText("Done")
        assertEquals(listOf(Macro(keys = listOf(Key.ENTER, Key.ADD))), state.macros)
        type(Key.D5, Key.MUL, Key.D2)
        on(Action.RunMacro(0))
        assertEquals("20", stack())
    }
}
