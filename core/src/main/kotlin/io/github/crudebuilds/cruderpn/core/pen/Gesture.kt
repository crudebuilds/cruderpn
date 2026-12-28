package io.github.crudebuilds.cruderpn.core.pen

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Strokes that act at once. No digit or sign looks like them. All lengths are in dp. */
enum class Gesture {
    ENTER,
    DROP,
    UNDO,
    SWAP,
    ;

    companion object {
        private const val TAP_SIZE = 10
        private const val DOUBLE_TAP_DISTANCE = 32

        /** How often a scribble has to turn. */
        private const val SCRIBBLE_TURNS = 4
        private const val SCRIBBLE_WIDTH = 40

        /** A long stroke left or up, or a wide zigzag, on a writing area of this size. */
        fun read(s: Stroke, width: Double, height: Double): Gesture? {
            val b = Bounds(s)
            val left = s.first().x - s.last().x
            val up = s.first().y - s.last().y
            val ink = length(s)
            return when {
                left > min(width * .42, 180.0) && b.h < left * .3 && ink < left * 1.25 -> UNDO
                up > min(height * .42, 150.0) && b.w < up * .4 && ink < up * 1.25 -> SWAP
                turns(s) >= SCRIBBLE_TURNS && b.w > b.h * .8 && b.w > SCRIBBLE_WIDTH -> DROP
                else -> null
            }
        }

        /** How often the stroke swings back from left to right or right to left. */
        private fun turns(s: Stroke): Int {
            val swing = max(18.0, Bounds(s).w * .4)
            var turns = 0
            var far = s[0].x
            var direction = 0
            for ((x, _) in s) {
                when {
                    direction == 0 -> if (abs(x - far) > 4) {
                        direction = if (x > far) 1 else -1
                        far = x
                    }
                    (x - far) * direction > 0 -> far = x
                    abs(x - far) > swing -> {
                        turns++
                        direction = -direction
                        far = x
                    }
                }
            }
            return turns
        }

        fun isTap(s: Stroke) = Bounds(s).let { max(it.w, it.h) < TAP_SIZE }

        fun near(a: Stroke, b: Stroke) = dist(a[0], b[0]) < DOUBLE_TAP_DISTANCE
    }
}
