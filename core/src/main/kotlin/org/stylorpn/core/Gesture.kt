package org.stylorpn.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Strokes that act at once. No digit or sign looks like them. */
enum class Gesture {
    ENTER, DROP, UNDO, SWAP;

    companion object {
        /** A long stroke left or up, or a wide zigzag, on a writing area of this size. */
        fun read(s: Stroke, width: Double, height: Double): Gesture? {
            val b = Box(s)
            val dx = s.last().x - s[0].x; val dy = s.last().y - s[0].y
            val ink = length(s)
            if (-dx > min(width * .42, 180.0) && b.h < -dx * .3 && ink < -dx * 1.25) return Gesture.UNDO
            if (-dy > min(height * .42, 150.0) && b.w < -dy * .4 && ink < -dy * 1.25) return Gesture.SWAP
            return if (turns(s) >= 4 && b.w > b.h * .8 && b.w > 40) Gesture.DROP else null
        }

        /** How often the stroke swings back from left to right or right to left. */
        private fun turns(s: Stroke): Int {
            val swing = max(18.0, Box(s).w * .4)
            var n = 0; var far = s[0].x; var dir = 0
            for ((x, _) in s) {
                if (dir == 0) { if (abs(x - far) > 4) { dir = if (x > far) 1 else -1; far = x } }
                else if ((x - far) * dir > 0) far = x
                else if (abs(x - far) > swing) { n++; dir = -dir; far = x }
            }
            return n
        }

        fun isTap(s: Stroke) = Box(s).let { max(it.w, it.h) < 10 }
        fun near(a: Stroke, b: Stroke) = dist(a[0], b[0]) < 32
    }
}
