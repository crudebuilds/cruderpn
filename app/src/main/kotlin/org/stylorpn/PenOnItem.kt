package org.stylorpn

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** What a pen can do to an item besides tapping and dragging it: a line through it deletes it, and so does the eraser end. */
class PenOnItem(val delete: () -> Unit) {
    /** The line while it is being drawn. */
    var ink by mutableStateOf(emptyList<Offset>())
}

private val SHORTEST = 48.dp
private val SLACK = 12.dp

/**
 * Follows a pen that has just come down on an item. A pen is precise, so moving it up or down picks the item up at once, without the wait a finger needs.
 * Returns whether it did. The pen may have left the item by then.
 */
suspend fun AwaitPointerEventScope.follow(pen: PenOnItem, down: PointerInputChange): Boolean {
    if (down.type == PointerType.Eraser) { swallow(); pen.delete(); return false }
    var now = down.uptimeMillis
    try {
        while (true) {
            // Holding still picks up too, as with a finger.
            val left = if (pen.ink.isEmpty()) viewConfiguration.longPressTimeoutMillis - (now - down.uptimeMillis) else Long.MAX_VALUE
            val e = (if (left > 0) withTimeoutOrNull(left) { awaitPointerEvent(PointerEventPass.Initial) } else null) ?: return true
            val c = e.changes.find { it.id == down.id } ?: return false
            now = c.uptimeMillis
            val d = c.position - down.position
            if (pen.ink.isEmpty() && d.getDistance() < viewConfiguration.touchSlop) { if (c.pressed) continue else return false }
            c.consume()
            // A line that wanders off the item was meant to take it along.
            val outside = c.position.y < -SLACK.toPx() || c.position.y > size.height + SLACK.toPx()
            if (outside || pen.ink.isEmpty() && abs(d.x) < 1.5f * abs(d.y)) return c.pressed
            pen.ink = pen.ink.ifEmpty { listOf(down.position) } + c.position
            if (!c.pressed) {
                if (pen.ink.maxOf { it.x } - pen.ink.minOf { it.x } > SHORTEST.toPx()) pen.delete()
                return false
            }
        }
    } finally { pen.ink = emptyList() }
}

/** For an item that can be crossed out but not dragged. */
fun Modifier.crossOut(pen: PenOnItem) = pointerInput(pen) { awaitEachGesture { val down = awaitFirstDown(requireUnconsumed = false); if (down.isPen) follow(pen, down) } }

/** Draws the pen's line over the item. */
fun Modifier.inkOf(pen: PenOnItem, color: Color) = drawWithContent {
    drawContent()
    for ((a, b) in pen.ink.zipWithNext()) drawLine(color, a, b, 3.dp.toPx(), StrokeCap.Round)
}

val PointerInputChange.isPen get() = type == PointerType.Stylus || type == PointerType.Eraser

/** Keeps the rest of a touch from everyone else. */
suspend fun AwaitPointerEventScope.swallow() {
    do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
}
