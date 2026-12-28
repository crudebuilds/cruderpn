package io.github.crudebuilds.cruderpn.pen

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import io.github.crudebuilds.cruderpn.core.pen.InkPoint

/** Turns what a pen draws here into [ink]. A [finger] may write too until a pen comes near. Then the resting hand is ignored. */
fun Modifier.handwriting(ink: InkState, finger: Boolean) = pointerInput(ink, finger) {
    ink.width = (size.width / density).toDouble()
    ink.height = (size.height / density).toDouble()
    val writer = Writer(ink, finger, density)
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach(writer::take)
    }
}

/** Keeps the hand that holds a pen from touching what is here. */
fun Modifier.ignoreHand() = pointerInput(Unit) {
    // Fingers have to work again soon after the pen.
    val pen = PenNear(milliseconds = 700)
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (pen.isHand(it)) it.consume() }
    }
}

/** For so many [milliseconds] after a pen was near, a touch is the hand that holds it. */
private class PenNear(private val milliseconds: Long) {
    private var at = Long.MIN_VALUE / 2

    fun isHand(p: PointerInputChange): Boolean {
        if (p.isPen) at = p.uptimeMillis
        return p.type == PointerType.Touch && p.uptimeMillis - at < milliseconds
    }
}

/** Decides which touches are writing, and turns them into ink. */
private class Writer(private val ink: InkState, private val finger: Boolean, private val density: Float) {
    /** The pen or finger that is writing. */
    private var id: PointerId? = null
    private val pen = PenNear(milliseconds = 60_000)

    fun take(p: PointerInputChange) {
        when {
            pen.isHand(p) -> ignore(p)
            p.changedToDownIgnoreConsumed() -> if (id == null && (p.isPen || finger)) down(p)
            p.id != id -> Unit
            p.changedToUpIgnoreConsumed() -> up(p)
            else -> move(p)
        }
    }

    private fun point(o: Offset) = InkPoint((o.x / density).toDouble(), (o.y / density).toDouble())

    private fun ignore(p: PointerInputChange) {
        // The hand may have come down just before the pen.
        if (p.id == id) {
            ink.cancel()
            id = null
        }
        p.consume()
    }

    private fun down(p: PointerInputChange) {
        id = p.id
        ink.begin(point(p.position), p.uptimeMillis)
        p.consume()
    }

    private fun move(p: PointerInputChange) {
        p.historical.forEach { ink.add(point(it.position)) }
        ink.add(point(p.position))
        p.consume()
    }

    private fun up(p: PointerInputChange) {
        if (p.isConsumed) {
            ink.cancel()
        } else {
            ink.add(point(p.position))
            ink.end(p.uptimeMillis)
        }
        p.consume()
        id = null
    }
}
