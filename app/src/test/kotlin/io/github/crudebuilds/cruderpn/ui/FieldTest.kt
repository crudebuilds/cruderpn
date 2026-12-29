package io.github.crudebuilds.cruderpn.ui

import android.view.MotionEvent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Editing a level in its place. */
class FieldTest : UiTest() {
    private fun doubleTap(level: Int, tool: Int) {
        repeat(2) { stroke("row$level", 0, 0, tool = tool) }
        settle()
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
                assertNull(state.session.now.selected)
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
}
