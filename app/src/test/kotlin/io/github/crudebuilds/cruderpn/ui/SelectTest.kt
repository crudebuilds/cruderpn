package io.github.crudebuilds.cruderpn.ui

import android.content.ClipboardManager
import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Dragged
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Working on a level other than the lowest. */
class SelectTest : UiTest() {
    private fun tapLevel(level: Int, tool: Int = MotionEvent.TOOL_TYPE_FINGER) = stroke("row$level", 0, 0, tool = tool)

    private fun marked() = (1..4).filter { SemanticsProperties.Selected in ui.onNodeWithTag("row$it").fetchSemanticsNode().config }

    @Spec("SEL-1", "SEL-2", "PEN-5", "GEN-5")
    @Test
    fun aTapSelectsALevelForTheKeys() {
        for (tool in listOf(MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_STYLUS)) {
            fill()
            assertEquals(emptyList<Int>(), marked())
            tapLevel(3, tool)
            assertEquals(listOf(3), marked())
            assertNull(state.menu)
            checkSaved()
            tap(Key.ADD)
            assertEquals("3 | 3 | 4", stack())
            tapLevel(2, tool)
            tap(Key.BACK)
            assertEquals("3 | 4", stack())
        }
        // The number belongs to its level.
        fill()
        pen("row3", 25, 20, tool = MotionEvent.TOOL_TYPE_FINGER)
        settle()
        assertEquals(listOf(3) to "1 | 2 | 3 | 4", marked() to stack())
    }

    @Spec("GEN-9")
    @Test
    fun aScreenReaderFindsEachLevelAsOne() {
        for (text in listOf("1/3", "2√2")) on(Action.Paste(text))
        tapLevel(2)

        fun level() = ui.onNodeWithTag("row2").fetchSemanticsNode().config
        val level = level()
        assertEquals(listOf("2"), level[SemanticsProperties.Text].map { it.text })
        assertEquals(listOf("1/3"), level[SemanticsProperties.ContentDescription])
        assertEquals(true, level[SemanticsProperties.Selected])
        assertEquals(listOf("Edit"), level[SemanticsActions.CustomActions].map { it.label })
        ui.onNodeWithTag("row2").performSemanticsAction(SemanticsActions.OnClick)
        settle()
        assertFalse(SemanticsProperties.Selected in level())
    }

    @Spec("SEL-3")
    @Test
    fun whatIsTypedGoesInBelowTheLevel() {
        fill()
        tap(Key.D7)
        tapLevel(2)
        assertEquals("1 | 2 | 3 | 7 | 4" to "", stack() to line())
        // The other way round, where a line shows the place.
        fill()
        tapLevel(2)
        ui.onAllNodesWithTag("gap", useUnmergedTree = true).assertCountEquals(0)
        tap(Key.D7)
        val gap = ui.onNodeWithTag("gap", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(box("row2"), gap)
        draw("between")
        tap(Key.ENTER)
        ui.onAllNodesWithTag("gap", useUnmergedTree = true).assertCountEquals(0)
        assertEquals("1 | 2 | 3 | 7 | 4", stack())
    }

    @Spec("SEL-4")
    @Test
    fun theSelectionEnds() {
        val ways = listOf<() -> Unit>(
            { tapLevel(3) },
            { pen("stack", 100, 12, tool = MotionEvent.TOOL_TYPE_FINGER) },
            { stroke("entry", 0, 0, tool = MotionEvent.TOOL_TYPE_FINGER) },
            { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() } },
            { tap(Key.CLEAR) },
        )
        for (end in ways) {
            fill()
            tapLevel(3)
            assertEquals(listOf(3), marked())
            // The second tap is a new one, and not half of a double-tap.
            rest(400)
            end()
            settle()
            assertEquals(emptyList<Int>() to "1 | 2 | 3 | 4", marked() to stack())
        }
        tapLevel(3)
        drop(Dragged.Level(1), level(4, y = .1f))
        assertEquals(emptyList<Int>() to "4 | 1 | 2 | 3", marked() to stack())
    }

    @Spec("SEL-4", "EDIT-1")
    @Test
    fun farUpTheSelectedLevelStaysInSight() {
        for (i in 1..30) on(Action.Paste("$i"))
        on(Action.Select(25))
        type(Key.D7, Key.MUL)
        rest(1000)
        val stack = box("stack")
        assertEquals("42", stack().split(" | ")[5])
        assertEquals(true, box("row25").top >= stack.top)
        on(Action.Select(null))
        type(Key.D1, Key.ENTER)
        rest(1000)
        assertEquals(true, box("row1").bottom <= stack.bottom)
    }

    @Spec("SEL-5")
    @Test
    fun copyIsThereForASelectedLevel() {
        fill()
        ui.onAllNodesWithContentDescription("Copy").assertCountEquals(0)
        tapLevel(3)
        ui.onAllNodesWithContentDescription("Share").assertCountEquals(0)
        tapNamed("Copy")
        val clipboard = ui.activity.getSystemService(ClipboardManager::class.java)
        assertEquals("2", clipboard.primaryClip?.getItemAt(0)?.text.toString())
        assertEquals(listOf(3), marked())
    }

    @Spec("KEY-6")
    @Test
    fun holdingPlusAddsUpFromTheSelectedLevel() {
        fill()
        tapLevel(2)
        val plus = key(Key.ADD)
        plus.performTouchInput { down(center) }
        ui.mainClock.advanceTimeBy(1500)
        settle()
        ui.onNode(hasAnyAncestor(hasTestTag("result")) and hasContentDescription("6"), useUnmergedTree = true).assertExists()
        assertEquals(emptyList<Int>(), marked())
        plus.performTouchInput { up() }
        settle()
        assertEquals("6 | 4", stack())
    }

    @Spec("DRAG-8", "SEL-1")
    @Test
    fun levelsToBeCombinedAreMarked() {
        fill()
        drop(Dragged.Level(1), level(3)) { rest(700) }
        assertEquals(listOf(1, 3), marked())
        // The levels may be others after that.
        type(Key.SWAP)
        assertNull(state.menu)
        assertEquals(emptyList<Int>(), marked())
    }
}
