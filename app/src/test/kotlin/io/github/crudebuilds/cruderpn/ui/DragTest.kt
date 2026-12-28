package io.github.crudebuilds.cruderpn.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Aim
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Landing
import io.github.crudebuilds.cruderpn.state.Menu
import org.junit.Assert.assertEquals
import org.junit.Test

/** Drag and drop with a finger. */
class DragTest : UiTest() {
    @Spec("DRAG-1", "DRAG-10")
    @Test
    fun draggingRearranges() {
        fill()
        // Anywhere on a level: above its middle it goes above, below that below.
        drop(Dragged.Level(1), level(3, .1f, .4f)) {
            assertEquals(Aim(Dragged.Level(1), Landing.Gap(4)), state.aim)
            ui.onNodeWithText("to level 3").assertIsDisplayed()
            ui.onNode(hasText("3") and hasAnyAncestor(hasTestTag("gap")), useUnmergedTree = true).assertExists()
        }
        assertEquals("1 | 4 | 2 | 3", stack())
        assertEquals(null, state.aim)
        fill()
        drop(Dragged.Level(4), level(2, .9f, .6f))
        assertEquals("2 | 3 | 1 | 4", stack())
        fill()
        // Next to its own place it stays, and nothing is announced.
        for (at in listOf(level(2, y = .5f), level(3, y = .8f), level(1, y = .2f))) {
            drop(Dragged.Level(2), at) { assertEquals(null, state.aim) }
            assertEquals("1 | 2 | 3 | 4", stack())
        }
    }

    @Spec("DRAG-8", "DRAG-10")
    @Test
    fun restingOnALevelCombines() {
        fill()
        drop(Dragged.Level(1), level(2)) {
            rest(400)
            assertEquals(Landing.Gap(3), state.aim?.at)
            rest(200)
            assertEquals(Aim(Dragged.Level(1), Landing.On(2)), state.aim)
            ui.onNodeWithText("combine").assertIsDisplayed()
        }
        // Nothing happens before a sign is chosen.
        assertEquals("1 | 2 | 3 | 4", stack())
        assertEquals(Menu.Combine(1, 2), state.menu)
        ui.onNode(hasContentDescription("3−4"), useUnmergedTree = true).assertExists()
        tapTag("sign SUB")
        assertEquals("1 | 2 | -1", stack())
        assertEquals(null, state.menu)
        fill()
        drop(Dragged.Level(3), level(1)) { rest(700) }
        tapTag("sign MUL")
        assertEquals("1 | 3 | 8", stack())
        fill()
        drop(Dragged.Level(3), level(1)) { rest(700) }
        on(Action.Show(null))
        assertEquals("1 | 2 | 3 | 4", stack())
    }

    @Spec("DRAG-9", "DRAG-10")
    @Test
    fun whatIsTypedCanBePutAnywhere() {
        fill()
        type(Key.D7, Key.SPACE, Key.D8)
        drop(Dragged.Line, level(3, y = .8f)) { ui.onNodeWithText("as level 3").assertIsDisplayed() }
        assertEquals("1 | 2 | 7 | 8 | 3 | 4", stack())
        assertEquals("", line())
        type(Key.UNDO)
        assertEquals("1 | 2 | 3 | 4" to "7 8", stack() to line())
        // The pen pulls it up at once.
        stroke("entry", 0, 0, 2, -40)
        assertEquals(Dragged.Line, drag.dragged)
        ui.runOnUiThread { drag.dragged = null }
        drop(Dragged.Line, box("bin").center)
        assertEquals("1 | 2 | 3 | 4" to "", stack() to line())
    }

    @Spec("DRAG-2", "DRAG-3", "DRAG-4")
    @Test
    fun levelsCanBeDroppedAnywhere() {
        fill()
        drop(Dragged.Level(1), level(3, y = .04f))
        assertEquals("1 | 4 | 2 | 3", stack())
        fill()
        drop(Dragged.Level(4), level(1, y = .96f))
        assertEquals("2 | 3 | 4 | 1", stack())
        fill()
        drop(Dragged.Level(2), level(2))
        assertEquals("1 | 2 | 3 | 4", stack())
        fill()
        drop(Dragged.Level(1), Offset(level(4).x, box("stack").top + 5))
        assertEquals("4 | 1 | 2 | 3", stack())
        fill()
        drop(Dragged.Level(3), box("key SQRT").center)
        assertEquals("1 | √2 | 3 | 4", stack())
        fill()
        drop(Dragged.Level(3), box("key D7").center)
        assertEquals("1 | 2 | 3 | 4", stack())
        fill()
        drop(Dragged.Level(2), box("bin").center)
        assertEquals("1 | 2 | 4", stack())
        fill()
        drop(Dragged.Level(3), box("entry").center)
        assertEquals("1 | 3 | 4", stack())
        assertEquals("2", line())
        fill()
        drop(Dragged.Level(3), box("memoryB").center)
        assertEquals("1 | 2 | 3 | 4", stack())
        assertEquals("2", Format.show(state.session.now.memory['B']!!))
        drop(Dragged.Memory('B'), level(2, y = .9f))
        assertEquals("1 | 2 | 3 | 2 | 4", stack())
    }

    @Spec("DRAG-2", "DRAG-5", "DRAG-10")
    @Test
    fun keysAndTextCanBeDroppedOnTheStack() {
        fill()
        drop(Dragged.OfKey(Key.SQUARE), level(3)) {
            ui.onNode(hasContentDescription("4") and hasAnyAncestor(hasTestTag("aim")), useUnmergedTree = true).assertExists()
        }
        assertEquals("1 | 4 | 3 | 4", stack())
        drop(null, level(1, y = .9f), "0,5")
        assertEquals("1 | 4 | 3 | 4 | 0.5", stack())
    }

    @Spec("DRAG-1", "DRAG-2")
    @Test
    fun holdingStartsADrag() {
        fill()
        ui.onNodeWithTag("row3").performTouchInput {
            down(center)
            advanceEventTime(700)
            move()
            up()
        }
        ui.waitForIdle()
        assertEquals(Dragged.Level(3), drag.dragged)
        ui.runOnUiThread { drag.dragged = null }
        key(Key.SQRT).performTouchInput {
            down(center)
            advanceEventTime(700)
            move()
            up()
        }
        ui.waitForIdle()
        assertEquals(Dragged.OfKey(Key.SQRT), drag.dragged)
        assertEquals("1 | 2 | 3 | 4", stack())
    }

    @Spec("DRAG-7")
    @Test
    fun swipingRemovesALevel() {
        fill()
        ui.onNodeWithTag("row3").performTouchInput { swipeLeft() }
        settle()
        assertEquals("1 | 3 | 4", stack())
        ui.onNodeWithContentDescription("Undo").performClick()
        settle()
        assertEquals("1 | 2 | 3 | 4", stack())
    }
}
