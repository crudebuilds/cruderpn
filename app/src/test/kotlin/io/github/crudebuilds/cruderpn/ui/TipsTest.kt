package io.github.crudebuilds.cruderpn.ui

import android.view.MotionEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import io.github.crudebuilds.cruderpn.NEWEST
import io.github.crudebuilds.cruderpn.PHONE_AT_NIGHT
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Menu
import io.github.crudebuilds.cruderpn.state.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** The page with the tips, and whether they are true. */
class TipsTest : UiTest() {
    private fun words(id: Int, vararg details: Any) = ui.activity.getString(id, *details)

    private fun hold(tag: String) {
        ui.onNodeWithTag(tag).performTouchInput { longClick() }
        settle()
    }

    private fun clear() = type(Key.CANCEL, Key.CLEAR)

    /** Does what the tip says with a finger, a pen or the keys on the screen. */
    private fun follow(tip: Tip) {
        // The level that is marked in the picture.
        val level = tip.before?.run { marked.size - marked.indexOf(true) }
        val row = "row$level"
        when (tip) {
            Tip.INSERT -> {
                tapTag(row)
                tap(Key.D4, Key.ENTER)
            }
            Tip.WORK_INSIDE -> {
                tapTag(row)
                tap(Key.ADD)
            }
            Tip.CHANGE -> {
                repeat(2) { stroke(row, 0, 0, tool = MotionEvent.TOOL_TYPE_FINGER) }
                tap(Key.BACK, Key.D7, Key.ENTER)
            }
            Tip.USE_KEY_ON -> drop(Dragged.Level(level!!), box("key ${Key.SQRT}").center)
            Tip.SWIPE -> {
                ui.onNodeWithTag(row).performTouchInput { swipeLeft() }
                settle()
            }
            Tip.CROSS_OUT -> stroke(row, -40, 2, 40, -3)
            Tip.SUM -> {
                hold("key ${Key.MUL}")
                assertEquals("15", stack())
                type(Key.UNDO)
                hold("key ${Key.ADD}")
            }
            Tip.FRACTION -> {
                hold("key ${Key.DIV}")
                assertEquals("3/4", stack())
                tap(Key.WORK_OUT)
                assertEquals("0.75", stack())
                hold("key ${Key.WORK_OUT}")
            }
            Tip.COPY -> tap(Key.ENTER)
            Tip.SPACE -> {
                tap(Key.D1, Key.SPACE, Key.D3, Key.ADD)
                assertEquals("4", stack())
            }
            Tip.HIDDEN_SIGNS -> {
                hold("key ${Key.D3}")
                assertEquals("π", stack() + line())
                clear()
                tap(Key.X)
                hold("key ${Key.X}")
                assertEquals("x=", line())
            }
            Tip.LISTS -> {
                // A tap would open them as well as long as nothing was used.
                on(Action.Tap(Key.PI), Action.Tap(Key.SQUARE))
                for ((name, menu) in listOf("C" to Menu.Constants(), "M" to Menu.Macros, "L" to Menu.Functions)) {
                    hold("shortcut $name")
                    assertEquals(menu, state.menu)
                    on(Action.Show(null))
                }
            }
        }
    }

    @Spec("SET-4")
    @Test
    fun everyTipIsTrue() {
        for (regular in listOf(false, true)) {
            on(Action.Choose(regular))
            for (tip in Tip.all(regular)) {
                clear()
                tip.before?.values?.forEach { on(Action.Paste(it)) }
                follow(tip)
                if (tip.after != null) assertEquals("$tip, $regular", tip.after.values.joinToString(" | ") to "", stack() to line())
            }
        }
    }

    @Spec("SET-4")
    @Test
    fun thePageShowsThoseThatFit() {
        tapNamed("Settings")
        ui.onNodeWithText("Tips").assertIsDisplayed()
        tapText("Tips")
        assertEquals(Page.TIPS, state.page)
        draw("tips")
        check(regular = false)
        draw("tipsend")
        tapNamed("Back")
        assertEquals(Page.SETTINGS, state.page)
        on(Action.Choose(regular = true), Action.Open(Page.TIPS))
        check(regular = true)
        ui.onAllNodesWithText("Enter", substring = true).fetchSemanticsNodes().let { assertTrue("$it", it.isEmpty()) }
        draw("tipsregular")
    }

    private fun check(regular: Boolean) {
        val enter = if (regular) "=" else "Enter"
        for (tip in Tip.entries) {
            val title = words(tip.title)
            if (tip !in Tip.all(regular)) {
                assertEquals(title, 0, ui.onAllNodesWithText(title).fetchSemanticsNodes().size)
                continue
            }
            ui.onNodeWithText(title).performScrollTo().assertIsDisplayed().assertTextEquals(title, words(tip.text, enter))
        }
        assertEquals(2, ui.onAllNodes(isHeading()).fetchSemanticsNodes().size)
    }

    @Spec("SET-4", "GEN-9")
    @Test
    fun aScreenReaderSaysWhatChanges() {
        on(Action.Open(Page.TIPS))
        ui.onNodeWithContentDescription("1, 6, 9 becomes 1, 6, 4, 9").assertIsDisplayed()
    }

    @Spec("SET-4", "SHOW-2", "SHOW-3")
    @Test
    @Config(qualifiers = "w320dp-h568dp-night-xhdpi", sdk = [NEWEST])
    fun theyFitOnASmallPhone() {
        on(Action.Open(Page.TIPS))
        draw("tipssmall")
    }
}
