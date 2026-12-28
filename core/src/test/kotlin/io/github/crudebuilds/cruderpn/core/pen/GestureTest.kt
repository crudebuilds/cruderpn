package io.github.crudebuilds.cruderpn.core.pen

import io.github.crudebuilds.cruderpn.core.Spec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GestureTest {
    private val hand = Handwriting()

    private fun read(vararg points: Pair<Int, Int>): Gesture? {
        val stroke = points.map { (x, y) -> InkPoint(x.toDouble(), y.toDouble()) }
        return Gesture.read(hand.draw(stroke, .0, .0, 1.0, 1.0, shake = 1.0), WIDTH, HEIGHT)
    }

    @Spec("PEN-9")
    @Test
    fun `long strokes and scribbles are gestures`() {
        assertEquals(Gesture.UNDO, read(300 to 120, 80 to 125))
        assertEquals(Gesture.SWAP, read(180 to 300, 185 to 60))
        assertEquals(Gesture.DROP, read(60 to 90, 200 to 100, 70 to 110, 205 to 120, 75 to 130, 210 to 140))
        // Not to the right, nor down.
        assertNull(read(80 to 120, 300 to 125))
        assertNull(read(180 to 60, 185 to 300))
    }

    @Spec("PEN-9")
    @Test
    fun `writing is never a gesture`() {
        for (h in listOf(50.0, 90.0, 130.0, 180.0)) {
            repeat(20) {
                for ((c, strokes) in Shapes.shapes) {
                    for (s in strokes) {
                        val written = hand.draw(s, 60.0, 40.0, h * (1 + hand.jitter(.5)), h, hand.jitter(.3))
                        assertNull(Gesture.read(written, WIDTH, HEIGHT), "$c at $h")
                    }
                }
            }
        }
    }

    private companion object {
        const val WIDTH = 380.0
        const val HEIGHT = 340.0
    }
}
