package org.stylorpn.pen

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import org.stylorpn.core.pen.InkPoint
import kotlin.math.hypot

/**
 * Lets a pen write on top of whatever is here. A pen that only taps still presses the key below, unless there is ink already.
 * On [paper] everything is writing. A [finger] may write too until a pen comes near. Then the resting hand is ignored.
 */
fun Modifier.handwriting(ink: InkState, paper: Boolean, finger: Boolean) = pointerInput(ink, paper, finger) {
    ink.width = (size.width / density).toDouble()
    ink.height = (size.height / density).toDouble()
    val writer = Writer(ink, paper, finger, density)
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach(writer::take)
    }
}

/** Decides which touches are writing, and turns them into ink. */
private class Writer(private val ink: InkState, private val paper: Boolean, private val finger: Boolean, private val density: Float) {
    /** The pen or finger that is followed, from where and when it came down, and whether that has become writing. */
    private var id: PointerId? = null
    private var start = InkPoint(.0, .0)
    private var startTime = 0L
    private var writing = false
    private var penAt = Long.MIN_VALUE / 2

    fun take(p: PointerInputChange) {
        if (p.isPen) penAt = p.uptimeMillis
        when {
            isPalm(p) -> ignore(p)
            p.changedToDownIgnoreConsumed() -> if (id == null && (p.isPen || finger)) down(p)
            p.id != id -> Unit
            p.changedToUpIgnoreConsumed() -> up(p)
            else -> move(p)
        }
    }

    private fun point(o: Offset) = InkPoint((o.x / density).toDouble(), (o.y / density).toDouble())

    private fun isPalm(p: PointerInputChange) =
        p.type == PointerType.Touch && p.uptimeMillis - penAt < if (paper) PALM_ON_PAPER else PALM_ON_KEYS

    private fun ignore(p: PointerInputChange) {
        // The hand may have come down just before the pen.
        if (p.id == id) {
            if (writing) ink.cancel()
            release()
        }
        p.consume()
    }

    private fun down(p: PointerInputChange) {
        id = p.id
        start = point(p.position)
        startTime = p.uptimeMillis
        if (paper || ink.active) {
            begin()
            p.consume()
        }
    }

    private fun move(p: PointerInputChange) {
        val at = point(p.position)
        if (!writing && hypot(at.x - start.x, at.y - start.y) > TAP_SLACK) begin()
        if (writing) {
            p.historical.forEach { ink.add(point(it.position)) }
            ink.add(at)
            p.consume()
        }
    }

    private fun up(p: PointerInputChange) {
        if (writing) {
            if (p.isConsumed) {
                ink.cancel()
            } else {
                ink.add(point(p.position))
                ink.end(p.uptimeMillis)
            }
            p.consume()
        }
        release()
    }

    private fun begin() {
        writing = true
        ink.begin(start, startTime)
    }

    private fun release() {
        id = null
        writing = false
    }

    private companion object {
        /** For so many milliseconds after the pen was near, a touch is the hand that holds it. Keys have to work again sooner. */
        const val PALM_ON_PAPER = 60_000
        const val PALM_ON_KEYS = 700

        /** A tap may move this far, in dp. */
        const val TAP_SLACK = 7
    }
}
