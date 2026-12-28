package io.github.crudebuilds.cruderpn.ui

import android.content.ClipboardManager
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Menu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a level does in its place: the field, and adding up to its number. */
class FieldTest : UiTest() {
    private fun doubleTap(level: Int, tool: Int) {
        repeat(2) { stroke("row$level", 0, 0, tool = tool) }
        settle()
    }

    private fun tapNumber(level: Int) {
        pen("row$level", 25, 20, tool = MotionEvent.TOOL_TYPE_FINGER)
        rest(400)
    }

    @Spec("EDIT-1", "EDIT-2", "GEN-5")
    @Test
    fun aDoubleTapEditsALevelInItsPlace() {
        for (tool in listOf(MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_STYLUS)) {
            fill()
            doubleTap(3, tool)
            assertEquals(3, state.session.now.entry.level)
            tap(Key.D5, Key.ADD, Key.X)
            assertEquals("25+x", line())
            assertEquals("1 | 2 | 3 | 4", stack())
            checkSaved()
            // A tap sets the cursor.
            pen("field3", 60, 26, tool = tool)
            settle()
            assertEquals(0, state.session.now.entry.cursor)
            tap(Key.D1)
            shoot("field")
            tap(Key.ENTER)
            assertEquals("1 | 125+x | 3 | 4" to "", stack() to line())
            ui.onAllNodesWithTag("field3").assertCountEquals(0)
            tapNamed("Undo")
            assertEquals("1 | 2 | 3 | 4" to "", stack() to line())
        }
    }

    @Spec("EDIT-3", "PEN-4")
    @Test
    fun theFieldCanBeGivenUp() {
        fill()
        val ways = listOf<() -> Unit>(
            { tap(Key.CLEAR) },
            { tapNamed("Undo") },
            { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() } },
            { stroke("field2", -40, 2, 40, -3) },
        )
        for (giveUp in ways) {
            doubleTap(2, MotionEvent.TOOL_TYPE_FINGER)
            tap(Key.D9)
            assertEquals("39", line())
            giveUp()
            settle()
            assertEquals("1 | 2 | 3 | 4" to "", stack() to line())
            assertNull(state.notice)
        }
    }

    @Spec("EDIT-3")
    @Test
    fun aTapBesideTheFieldGivesItUp() {
        for (tool in listOf(MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_STYLUS)) {
            val beside = listOf<() -> Unit>(
                { stroke("row4", 0, 0, tool = tool) },
                { pen("row3", 25, 20, tool = tool) },
                { pen("stack", 100, 12, tool = tool) },
                { stroke("entry", 0, 0, tool = tool) },
            )
            for (tapThere in beside) {
                fill()
                doubleTap(2, tool)
                tap(Key.D9)
                // The edge still belongs to the field.
                pen("field2", 4, 4, tool = tool)
                rest(400)
                assertEquals("39" to 2, line() to state.session.now.entry.level)
                tapThere()
                rest(400)
                assertEquals("1 | 2 | 3 | 4" to "", stack() to line())
                assertNull(state.menu)
                assertNull(state.notice)
            }
        }
    }

    @Spec("EDIT-1", "EDIT-3")
    @Test
    fun aDoubleTapGoesOnToAnotherLevel() {
        fill()
        doubleTap(2, MotionEvent.TOOL_TYPE_FINGER)
        tap(Key.D9)
        doubleTap(4, MotionEvent.TOOL_TYPE_FINGER)
        assertEquals("1" to 4, line() to state.session.now.entry.level)
        assertEquals("1 | 2 | 3 | 4", stack())
    }

    @Spec("EDIT-1")
    @Test
    fun farUpTheFieldStaysInSight() {
        for (i in 1..30) on(Action.Paste("$i"))
        on(Action.EditInPlace(25))
        val field = box("field25")
        val stack = box("stack")
        assertEquals(true, field.top >= stack.top && field.bottom <= stack.bottom)
        type(Key.D0, Key.ENTER)
        rest(1000)
        assertEquals(true, box("row25").top >= stack.top)
        type(Key.D1, Key.ENTER)
        rest(1000)
        assertEquals(true, box("row1").bottom <= stack.bottom)
    }

    @Spec("CALC-10")
    @Test
    fun onlyTheMenuAddsUp() {
        fill()
        for (level in 1..4) {
            tapNumber(level)
            assertEquals(Menu.OfLevel(level), state.menu)
            on(Action.Show(null))
        }
        // Holding the number and letting go is no more than that anywhere else on the row.
        val row = ui.onNodeWithTag("row3")
        row.performTouchInput { down(Offset(25 * density, centerY)) }
        ui.mainClock.advanceTimeBy(1500)
        settle()
        assertNull(state.held)
        row.performTouchInput { up() }
        settle()
        assertEquals("1 | 2 | 3 | 4", stack())
        choose(3, "Add up to here")
        assertEquals("1 | 9", stack())
    }

    /** Opens the menu of a level with a tap, and taps something in it. */
    private fun choose(level: Int, what: String, tool: Int = MotionEvent.TOOL_TYPE_FINGER) {
        fill()
        stroke("row$level", 0, 0, tool = tool)
        rest(400)
        assertEquals(Menu.OfLevel(level), state.menu)
        tapText(what)
        assertNull(state.menu)
    }

    @Spec("MENU-1", "PEN-5")
    @Test
    fun aTapOnALevelOpensItsMenu() {
        choose(3, "Edit", MotionEvent.TOOL_TYPE_STYLUS)
        assertEquals("2" to 3, line() to state.session.now.entry.level)
        choose(3, "Duplicate")
        assertEquals("1 | 2 | 3 | 4 | 2", stack())
        choose(3, "Move to level 1")
        assertEquals("1 | 3 | 4 | 2", stack())
        choose(3, "Add up to here")
        assertEquals("1 | 9", stack())
        choose(3, "Remove")
        assertEquals("1 | 3 | 4", stack())
        choose(3, "Copy")
        assertEquals("1 | 2 | 3 | 4", stack())
        val clipboard = ui.activity.getSystemService(ClipboardManager::class.java)
        assertEquals("2", clipboard.primaryClip?.getItemAt(0)?.text.toString())
    }

    @Spec("MENU-1", "MENU-2")
    @Test
    fun aMenuClosesWithoutAChange() {
        fill()
        on(Action.Show(Menu.OfLevel(1)))
        ui.onNodeWithText("Remove").assertExists()
        ui.onNodeWithText("Move to level 1").assertDoesNotExist()
        ui.onNodeWithText("Add up to here").assertDoesNotExist()
        Espresso.pressBack()
        settle()
        assertNull(state.menu)
        assertEquals("1 | 2 | 3 | 4", stack())
        // The level may be another one after that.
        on(Action.Show(Menu.OfLevel(2)))
        type(Key.SWAP)
        assertNull(state.menu)
    }

    @Spec("MENU-3")
    @Test
    fun whatAMenuIsAboutIsMarked() {
        fill()

        fun marked() = (1..4).filter { SemanticsProperties.Selected in ui.onNodeWithTag("row$it").fetchSemanticsNode().config }
        assertEquals(emptyList<Int>(), marked())
        stroke("row3", 0, 0, tool = MotionEvent.TOOL_TYPE_FINGER)
        rest(400)
        assertEquals(listOf(3), marked())
        on(Action.Show(Menu.Combine(1, 3)))
        assertEquals(listOf(1, 3), marked())
        on(Action.Show(null))
        assertEquals(emptyList<Int>(), marked())
    }
}
