package io.github.crudebuilds.cruderpn.ui

import android.content.ClipData
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropSourceModifierNode
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toSize
import io.github.crudebuilds.cruderpn.pen.PenOnItem
import io.github.crudebuilds.cruderpn.pen.follow
import io.github.crudebuilds.cruderpn.pen.isPen
import io.github.crudebuilds.cruderpn.pen.swallow
import io.github.crudebuilds.cruderpn.state.Dragged

/** What is in the air. Android tells a target that something is over it, but not what it is. */
class DragState {
    var dragged by mutableStateOf<Dragged?>(null)
}

val LocalDrag = staticCompositionLocalOf<DragState> { error("There is no DragState here") }

val DragAndDropEvent.position get() = toAndroidDragEvent().let { Offset(it.x, it.y) }

/** The text brought in from another app, if any. */
val DragAndDropEvent.text get() = toAndroidDragEvent().clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()

// --- Picking up ---

/** What holding something does: [onStart] shows what would happen, and [onEnd] says whether to carry it out. */
class Hold(val label: String, val onStart: () -> Unit, val onEnd: (carryOut: Boolean) -> Unit)

/**
 * Tap to use, hold to drag. The first half of an [onDoubleTap] counts as a tap, so that none has to wait. With [hold], holding does
 * that first, and only moving away begins the drag. With [pen], a pen picks up without holding, and can delete.
 * The drag is Android's own, so a value can also be dropped into another app as [text].
 */
@Composable
fun Modifier.tapOrDrag(
    what: Dragged?,
    text: String,
    press: MutableInteractionSource? = null,
    pen: PenOnItem? = null,
    hold: Hold? = null,
    onDoubleTap: (() -> Unit)? = null,
    onTap: (() -> Unit)?,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val drag = LocalDrag.current
    val draggable = if (what == null) {
        this
    } else {
        this then DragElement(what, text, pen, hold, haptic) { drag.dragged = it }
    }
    if (onDoubleTap != null) return draggable.doubleTap(onDoubleTap, onTap)
    if (onTap == null) return draggable
    val holdable = if (hold == null) {
        draggable
    } else {
        // For a screen reader, which has no use for looking first.
        draggable.semantics {
            onLongClick(hold.label) {
                hold.onStart()
                hold.onEnd(true)
                true
            }
        }
    }
    if (press != null) AnswerTo(press)
    return holdable.clickable(press, indication = null, role = Role.Button) {
        if (press == null) haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onTap()
    }
}

/** Tap to use, hold for something else, which happens at once. */
@Composable
fun Modifier.tapOrHold(press: MutableInteractionSource, label: String, onHold: () -> Unit, onTap: () -> Unit): Modifier {
    AnswerTo(press)
    return combinedClickable(press, indication = null, role = Role.Button, onLongClickLabel = label, onLongClick = onHold, onClick = onTap)
}

/** A key can be felt when it goes down, as a real one can. */
@Composable
private fun AnswerTo(press: MutableInteractionSource) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(press, haptic) {
        press.interactions.collect { if (it is PressInteraction.Press) haptic.performHapticFeedback(HapticFeedbackType.VirtualKey) }
    }
}

@Composable
private fun Modifier.doubleTap(onDoubleTap: () -> Unit, onTap: (() -> Unit)?): Modifier {
    val haptic = LocalHapticFeedback.current
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val currentOnTap by rememberUpdatedState(onTap)

    fun act(what: (() -> Unit)?) {
        if (what == null) return
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        what()
    }
    return semantics(mergeDescendants = true) {
        role = Role.Button
        onClick {
            currentOnTap?.invoke()
            true
        }
    }.pointerInput(Unit) {
        awaitEachGesture {
            if (!tapped(awaitFirstDown())) return@awaitEachGesture
            act(currentOnTap)
            val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() }
            if (second != null && tapped(second)) act(currentOnDoubleTap)
        }
    }
}

/** Whether the finger is lifted where it came down. */
private suspend fun AwaitPointerEventScope.tapped(down: PointerInputChange): Boolean {
    down.consume()
    val up = waitForUpOrCancellation() ?: return false
    up.consume()
    return true
}

/** Compose's own dragAndDropSource can't be combined with a tap, and its picture misses what was drawn late. */
private class DragElement(
    val what: Dragged,
    val text: String,
    val pen: PenOnItem?,
    val hold: Hold?,
    val haptic: HapticFeedback,
    val onStart: (Dragged) -> Unit,
) : ModifierNodeElement<DragNode>() {
    override fun create() = DragNode(this)

    override fun update(node: DragNode) {
        node.now = this
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tapOrDrag"
    }

    // The callbacks are new objects each time, and the node has to have the latest. That costs next to nothing.
    override fun equals(other: Any?) = this === other

    override fun hashCode() = 31 * what.hashCode() + text.hashCode()
}

/** A held finger is never quite still. It has left when it moves this many times as far as a scroll takes. */
private const val LEAVING = 2.5f

private class DragNode(var now: DragElement) :
    DelegatingNode(),
    DrawModifierNode {
    /** What is drawn under the finger. */
    private var picture: GraphicsLayer? = null

    private val source = delegate(
        DragAndDropSourceModifierNode {
            val layer = picture ?: return@DragAndDropSourceModifierNode
            val item = now
            item.onStart(item.what)
            // Keys mean nothing to other apps.
            val flags = if (item.what is Dragged.OfKey) 0 else View.DRAG_FLAG_GLOBAL
            val data = DragAndDropTransferData(ClipData.newPlainText("", item.text), flags = flags)
            startDragAndDropTransfer(data, layer.size.toSize()) { drawLayer(layer) }
        },
    )

    init {
        delegate(
            SuspendingPointerInputModifierNode {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pen = now.pen.takeIf { down.isPen }
                    val held = if (pen != null) follow(pen, down) else awaitLongPressOrCancellation(down.id) != null
                    if (!held) return@awaitEachGesture
                    now.haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val hold = now.hold
                    if (hold != null && !leaves(down, hold)) return@awaitEachGesture
                    // Compose ignores a place outside the item, where a pen may be by now.
                    source.requestDragAndDropTransfer(down.position)
                    // Letting go after this is not a tap.
                    swallow()
                }
            },
        )
    }

    /** Holds until the finger is lifted, or moves away, which the result says. */
    private suspend fun AwaitPointerEventScope.leaves(down: PointerInputChange, hold: Hold): Boolean {
        var carryOut = false
        hold.onStart()
        try {
            while (true) {
                val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                changes.forEach { it.consume() }
                val finger = changes.find { it.id == down.id } ?: return false
                if ((finger.position - down.position).getDistance() > LEAVING * viewConfiguration.touchSlop) return true
                if (!finger.pressed) {
                    now.haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    carryOut = true
                    return false
                }
            }
        } finally {
            hold.onEnd(carryOut)
        }
    }

    override fun onAttach() {
        picture = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        picture?.let(requireGraphicsContext()::releaseGraphicsLayer)
        picture = null
    }

    override fun ContentDrawScope.draw() {
        val layer = picture ?: return drawContent()
        layer.record { this@draw.drawContent() }
        drawLayer(layer)
    }
}

// --- Dropping ---

/** Accepts what [wants] accepts, and tells [onHover] while something is held over it. */
@Composable
fun <T : Dragged> Modifier.dropTarget(wants: (Dragged?) -> T?, onHover: (Boolean) -> Unit, onDrop: (T) -> Unit): Modifier {
    val drag = LocalDrag.current
    val currentWants by rememberUpdatedState(wants)
    val currentOnHover by rememberUpdatedState(onHover)
    val currentOnDrop by rememberUpdatedState(onDrop)
    val target = remember(drag) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) = currentOnHover(currentWants(drag.dragged) != null)

            override fun onExited(event: DragAndDropEvent) = currentOnHover(false)

            override fun onEnded(event: DragAndDropEvent) {
                currentOnHover(false)
                drag.dragged = null
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                currentOnHover(false)
                currentOnDrop(currentWants(drag.dragged) ?: return false)
                return true
            }
        }
    }
    return dragAndDropTarget({ true }, target)
}

/** Accepts a stack level. */
@Composable
fun Modifier.levelTarget(onHover: (Boolean) -> Unit, onDrop: (level: Int) -> Unit) =
    dropTarget({ it as? Dragged.Level }, onHover) { onDrop(it.level) }
