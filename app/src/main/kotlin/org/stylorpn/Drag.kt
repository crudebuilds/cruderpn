package org.stylorpn

import android.content.ClipData
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.toSize
import org.stylorpn.core.Key

/** What is being dragged. */
sealed interface Dragged {
    data class Level(val level: Int) : Dragged
    data class OfKey(val key: Key) : Dragged
    data class Memory(val name: Char) : Dragged
}

/** Where something would land: on a level, with the [On.sign] to use if two values meet, or in the gap that makes it [level]. */
sealed interface Landing {
    val level: Int
    data class On(override val level: Int, val sign: Key) : Landing
    data class Gap(override val level: Int) : Landing
}

val DragAndDropEvent.position get() = toAndroidDragEvent().let { Offset(it.x, it.y) }

/** The text brought in from another app, if any. */
val DragAndDropEvent.text get() = toAndroidDragEvent().clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()

/** Tap to use, hold to drag. With [pen], a pen picks up without holding, and can delete. The drag is Android's own, so a value can also be dropped into another app as [text]. */
@Composable
fun Modifier.tapOrDrag(m: CalcModel, what: Dragged?, text: String, press: MutableInteractionSource? = null, pen: PenOnItem? = null, onTap: (() -> Unit)?): Modifier {
    val haptic = LocalHapticFeedback.current
    val dragging = if (what == null) this else this then DragElement(what, text, pen) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        m.dragged = it
    }
    return if (onTap == null) dragging else dragging.clickable(press, indication = null, role = Role.Button) {
        if (m.settings.vibrate) haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        onTap()
    }
}

/** Compose's own dragAndDropSource can't be combined with a tap, and its picture misses what was drawn late. */
private data class DragElement(val what: Dragged, val text: String, val pen: PenOnItem?, val onStart: (Dragged) -> Unit) : ModifierNodeElement<DragNode>() {
    override fun create() = DragNode(this)
    override fun update(node: DragNode) { node.now = this }
    override fun InspectorInfo.inspectableProperties() { name = "tapOrDrag" }
    // The callback is a new object each time and doesn't change what is drawn.
    override fun equals(other: Any?) = other is DragElement && what == other.what && text == other.text && pen === other.pen
    override fun hashCode() = 31 * what.hashCode() + text.hashCode()
}

private class DragNode(var now: DragElement) : DelegatingNode(), DrawModifierNode {
    private var picture: GraphicsLayer? = null

    private val source = delegate(DragAndDropSourceModifierNode {
        val p = picture ?: return@DragAndDropSourceModifierNode
        val d = now
        d.onStart(d.what)
        // Keys mean nothing to other apps.
        val flags = if (d.what is Dragged.OfKey) 0 else View.DRAG_FLAG_GLOBAL
        startDragAndDropTransfer(DragAndDropTransferData(ClipData.newPlainText("", d.text), flags = flags), p.size.toSize()) { drawLayer(p) }
    })

    init {
        delegate(SuspendingPointerInputModifierNode {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pen = now.pen.takeIf { down.isPen }
                val held = if (pen != null) follow(pen, down) else awaitLongPressOrCancellation(down.id) != null
                if (!held) return@awaitEachGesture
                source.requestDragAndDropTransfer(down.position)
                // Letting go after this is not a tap.
                swallow()
            }
        })
    }

    override fun onAttach() { picture = requireGraphicsContext().createGraphicsLayer() }
    override fun onDetach() { picture?.let(requireGraphicsContext()::releaseGraphicsLayer); picture = null }

    override fun ContentDrawScope.draw() {
        val p = picture ?: return drawContent()
        p.record { this@draw.drawContent() }
        drawLayer(p)
    }
}

/** Accepts what [wants] accepts, and tells [onHover] while something is held over it. */
@Composable
fun <T : Dragged> Modifier.dropTarget(m: CalcModel, wants: (Dragged?) -> T?, onHover: (Boolean) -> Unit, onDrop: (T) -> Unit): Modifier {
    val now by rememberUpdatedState(Triple(wants, onHover, onDrop))
    val target = remember(m) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { if (now.first(m.dragged) != null) now.second(true) }
            override fun onExited(event: DragAndDropEvent) = now.second(false)
            override fun onEnded(event: DragAndDropEvent) { now.second(false); m.dragged = null }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                now.second(false)
                now.third(now.first(m.dragged) ?: return false)
                return true
            }
        }
    }
    return dragAndDropTarget({ true }, target)
}

/** Accepts a stack level. */
@Composable
fun Modifier.levelTarget(m: CalcModel, onHover: (Boolean) -> Unit, onDrop: (level: Int) -> Unit) = dropTarget(m, { it as? Dragged.Level }, onHover) { onDrop(it.level) }
