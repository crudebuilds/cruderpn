package org.stylorpn.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertEquals
import org.junit.Test
import org.stylorpn.UiTest
import org.stylorpn.core.Key
import org.stylorpn.core.Spec
import org.stylorpn.core.maths.Format
import org.stylorpn.state.Dragged

/** Drag and drop with a finger. */
class DragTest : UiTest() {
    @Spec("DRAG-1", "DRAG-2", "DRAG-3", "DRAG-4")
    @Test
    fun levelsCanBeDroppedAnywhere() {
        fill()
        drop(Dragged.Level(1), level(2, .1f))
        assertEquals("1 | 2 | 7", stack())
        fill()
        drop(Dragged.Level(1), level(2, .3f))
        assertEquals("1 | 2 | -1", stack())
        fill()
        drop(Dragged.Level(3), level(1, .7f))
        assertEquals("1 | 3 | 2", stack())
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
        drop(Dragged.Level(2), box("action Remove").center)
        assertEquals("1 | 2 | 4", stack())
        fill()
        drop(Dragged.Level(4), box("action Duplicate").center)
        assertEquals("1 | 2 | 3 | 4 | 1", stack())
        fill()
        drop(Dragged.Level(3), box("action Edit").center)
        assertEquals("1 | 3 | 4", stack())
        assertEquals("2", line())
        fill()
        drop(Dragged.Level(3), box("memoryB").center)
        assertEquals("1 | 2 | 3 | 4", stack())
        assertEquals("2", Format.show(state.session.now.memory['B']!!))
        drop(Dragged.Memory('B'), level(2, y = .9f))
        assertEquals("1 | 2 | 3 | 2 | 4", stack())
    }

    @Spec("DRAG-2", "DRAG-5")
    @Test
    fun keysAndTextCanBeDroppedOnTheStack() {
        fill()
        drop(Dragged.OfKey(Key.SQUARE), level(3))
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
