package io.github.crudebuilds.cruderpn.pen

import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.core.pen.Ink
import io.github.crudebuilds.cruderpn.core.pen.InkPoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/** When ink is read, and what taps and gestures do, in the clock's own time. */
@OptIn(ExperimentalCoroutinesApi::class)
class InkStateTest {
    private val said = ArrayList<String>()

    private inner class Actions : PenActions {
        override var typing = false

        override fun write(ink: Ink) {
            said += listOfNotNull(ink.text, ink.sign).joinToString("")
        }

        override fun press(key: Key) {
            said += key.name
        }

        override fun unreadable() {
            said += "?"
        }
    }

    private val actions = Actions()

    private fun TestScope.ink() = InkState(actions, backgroundScope).apply {
        width = 400.0
        height = 300.0
    }

    /** One stroke through these points, taking [ms]. */
    private fun TestScope.stroke(ink: InkState, vararg at: Int, ms: Long = 100) {
        val points = at.toList().chunked(2) { (x, y) -> InkPoint(x.toDouble(), y.toDouble()) }
        ink.begin(points[0], currentTime)
        for ((a, b) in points.zipWithNext()) for (i in 1..10) ink.add(InkPoint(a.x + (b.x - a.x) * i / 10, a.y + (b.y - a.y) * i / 10))
        advanceTimeBy(ms)
        ink.end(currentTime)
    }

    private fun TestScope.one(ink: InkState, x: Int = 60) = stroke(ink, x, 120, x, 200)

    private fun TestScope.plus(ink: InkState) {
        stroke(ink, 60, 160, 120, 160)
        stroke(ink, 90, 130, 90, 190)
    }

    private fun TestScope.scribble(ink: InkState) = stroke(ink, 60, 120, 200, 130, 70, 140, 205, 150, 75, 160, 210, 170)

    @Spec("PEN-7")
    @Test
    fun `a number is read once the pen rests`() = runTest {
        val ink = ink()
        one(ink)
        advanceTimeBy(InkState.REST - 1)
        // Another stroke in time belongs to the same number.
        one(ink, 100)
        advanceTimeBy(InkState.REST - 1)
        assertEquals(emptyList<String>(), said)
        advanceTimeBy(2)
        assertEquals(listOf("11"), said)
        assertTrue(ink.strokes.isEmpty())
        assertTrue(ink.active)
        advanceTimeBy(InkState.LEAVE + 1)
        assertFalse(ink.active)
    }

    @Test
    fun `a plus doesn't keep anyone waiting`() = runTest {
        val ink = ink()
        plus(ink)
        advanceTimeBy(InkState.SHORT_REST + 1)
        assertEquals(listOf("+"), said)
    }

    @Spec("PEN-9")
    @Test
    fun `a double-tap enters what was written, without a wait`() = runTest {
        val ink = ink()
        one(ink)
        repeat(2) { stroke(ink, 200, 150, ms = 50) }
        assertEquals(listOf("1", "ENTER"), said)
        assertEquals(Done.ENTERED, ink.done)
        advanceTimeBy(InkState.SHOWN + 1)
        assertEquals(null, ink.done)
        repeat(2) { stroke(ink, 200, 150, ms = 50) }
        assertEquals(Done.COPIED, ink.done)
        assertEquals(listOf("1", "ENTER", "ENTER"), said)
    }

    @Spec("PEN-9")
    @Test
    fun `a sign needs no enter`() = runTest {
        val ink = ink()
        plus(ink)
        repeat(2) { stroke(ink, 200, 150, ms = 50) }
        advanceUntilIdle()
        assertEquals(listOf("+"), said)
    }

    @Spec("PEN-9")
    @Test
    fun `slow taps and lone taps mean nothing`() = runTest {
        val ink = ink()
        stroke(ink, 200, 150, ms = 50)
        advanceTimeBy(InkState.DOUBLE_TAP)
        stroke(ink, 200, 150, ms = 50)
        advanceTimeBy(InkState.REST + 1)
        assertEquals(emptyList<String>(), said)
        assertTrue(ink.strokes.isEmpty())
    }

    @Spec("PEN-9")
    @Test
    fun `gestures act at once`() = runTest {
        val ink = ink()
        stroke(ink, 330, 150, 90, 155)
        stroke(ink, 200, 210, 203, 40)
        scribble(ink)
        assertEquals(listOf("UNDO", "SWAP", "DROP"), said)
        assertEquals(Done.DROPPED, ink.done)
        actions.typing = true
        scribble(ink)
        assertEquals("CANCEL", said.last())
        assertEquals(Done.CLEARED, ink.done)
    }

    @Spec("PEN-9")
    @Test
    fun `with ink on the pad a scribble only erases that`() = runTest {
        val ink = ink()
        one(ink)
        scribble(ink)
        assertEquals(Done.ERASED, ink.done)
        advanceTimeBy(5_000)
        assertEquals(emptyList<String>(), said)
    }

    @Spec("PEN-10")
    @Test
    fun `the resting hand leaves no trace`() = runTest {
        val ink = ink()
        ink.begin(InkPoint(10.0, 10.0), currentTime)
        ink.add(InkPoint(30.0, 60.0))
        ink.cancel()
        runCurrent()
        assertTrue(ink.strokes.isEmpty())
        advanceTimeBy(InkState.LEAVE + 1)
        assertFalse(ink.active)
        assertEquals(emptyList<String>(), said)
    }

    @Spec("PEN-8")
    @Test
    fun `what isn't writing is refused`() = runTest {
        val ink = ink()
        stroke(ink, *(0..60).flatMap { listOf(50 + it, (50 + 40 * sin(it * .9)).toInt()) }.toIntArray())
        advanceTimeBy(InkState.REST + 1)
        assertEquals(listOf("?"), said)
    }
}
