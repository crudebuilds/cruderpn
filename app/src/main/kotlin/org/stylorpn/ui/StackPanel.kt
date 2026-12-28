package org.stylorpn.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.stylorpn.R
import org.stylorpn.core.Key
import org.stylorpn.core.maths.Format
import org.stylorpn.core.maths.Value
import org.stylorpn.core.maths.Write
import org.stylorpn.core.maths.isNegative
import org.stylorpn.pen.PenOnItem
import org.stylorpn.pen.inkOf
import org.stylorpn.state.Action
import org.stylorpn.state.Dragged
import org.stylorpn.state.Landing

/** With [takingPart], all levels light up, one after the other from the bottom. */
@Composable
fun StackPanel(stack: List<Value>, redNegatives: Boolean, takingPart: Boolean, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val drag = LocalDrag.current
    val stackItems = remember { StackItems() }
    val items = remember(stack) { stackItems.match(stack) }
    var landing by remember { mutableStateOf<Landing?>(null) }
    LaunchedEffect(items) { if (drag.dragged == null) list.animateScrollToItem(0) }

    Box(modifier.stackTarget(list, onAction) { landing = it }.testTag("stack")) {
        if (items.isEmpty()) Empty(Modifier.align(Alignment.Center))
        LazyColumn(
            Modifier.fillMaxSize().scrollbar(list.scrollIndicatorState),
            list,
            PaddingValues(vertical = 8.dp),
            reverseLayout = true,
        ) {
            itemsIndexed(items.asReversed(), key = { _, item -> item.id }) { i, item ->
                val level = i + 1
                val at = landing
                Swipeable({ onAction(Action.Remove(Dragged.Level(level))) }, Modifier.animateItem()) {
                    Level(
                        level,
                        item.value,
                        colorOf(item.value, redNegatives),
                        back(takingPart, level),
                        onAction,
                        on = (at as? Landing.On)?.takeIf { it.level == level },
                        gapBelow = at == Landing.Gap(level),
                        gapAbove = i == items.lastIndex && at == Landing.Gap(level + 1),
                    )
                }
            }
        }
    }
}

/** How far negative values go from the colour of the text to a full red. */
private const val REDNESS = .7f

@Composable
fun colorOf(value: Value, redNegatives: Boolean): Color {
    val colors = MaterialTheme.colorScheme
    val red = redNegatives && remember(value) { value.isNegative }
    return if (red) lerp(colors.onSurface, colors.error, REDNESS) else colors.onSurface
}

@Composable
private fun back(takingPart: Boolean, level: Int): Color {
    val colors = MaterialTheme.colorScheme
    val wait = if (takingPart) minOf(level, 8) * 40 else 0
    val back by animateColorAsState(if (takingPart) colors.primaryContainer else colors.surface, tween(180, wait), label = "takes part")
    return back
}

/** Accepts levels, keys, memories and text, and tells [onLanding] where they would go. */
@Composable
private fun Modifier.stackTarget(list: LazyListState, onAction: (Action) -> Unit, onLanding: (Landing?) -> Unit): Modifier {
    val drag = LocalDrag.current
    val currentOnAction by rememberUpdatedState(onAction)
    val target = remember(list, drag) {
        object : DragAndDropTarget {
            var origin = Offset.Zero

            private fun land(event: DragAndDropEvent) = locate(list, event.position - origin, drag.dragged)

            override fun onEntered(event: DragAndDropEvent) = onLanding(land(event))

            override fun onMoved(event: DragAndDropEvent) = onLanding(land(event))

            override fun onExited(event: DragAndDropEvent) = onLanding(null)

            override fun onEnded(event: DragAndDropEvent) {
                onLanding(null)
                drag.dragged = null
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val at = land(event)
                val what = drag.dragged
                onLanding(null)
                if (what == null) {
                    event.text?.let { currentOnAction(Action.Paste(it)) }
                } else if (at != null) {
                    currentOnAction(Action.Drop(what, at))
                }
                return true
            }
        }
    }
    return onGloballyPositioned { target.origin = it.positionInRoot() }.dragAndDropTarget({ true }, target)
}

/** Swiping sideways removes it. */
@Composable
private fun Swipeable(onRemove: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(state, { Removing(state.dismissDirection) }, modifier, onDismiss = { onRemove() }) { content() }
}

/** What shows below a level that is being swiped away. */
@Composable
private fun Removing(direction: SwipeToDismissBoxValue) {
    if (direction == SwipeToDismissBoxValue.Settled) return
    val colors = MaterialTheme.colorScheme
    val side = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
    Box(Modifier.fillMaxSize().background(colors.errorContainer).padding(horizontal = 24.dp), side) {
        Icon(painterResource(R.drawable.ic_delete), null, tint = colors.onErrorContainer)
    }
}

@Composable
private fun Level(
    level: Int,
    value: Value,
    color: Color,
    back: Color,
    onAction: (Action) -> Unit,
    on: Landing.On?,
    gapBelow: Boolean,
    gapAbove: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val dragged = LocalDrag.current.dragged
    val currentLevel by rememberUpdatedState(level)
    val currentOnAction by rememberUpdatedState(onAction)
    val pen = remember { PenOnItem { currentOnAction(Action.Remove(Dragged.Level(currentLevel))) } }
    val onTap: (() -> Unit)? = if (level == 1) ({ onAction(Action.Edit(1)) }) else null
    Box(
        Modifier
            .fillMaxWidth()
            .background(back)
            .gaps(colors.primary, below = gapBelow, above = gapAbove)
            .inkOf(pen, colors.error)
            .testTag("row$level")
            .tapOrDrag(Dragged.Level(level), Format.plain(value), pen = pen, onTap = onTap),
    ) {
        val meets = on != null && dragged !is Dragged.OfKey
        val faded = meets || dragged == Dragged.Level(level)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 5.dp).alpha(if (faded) .25f else 1f),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            Text("$level", color = colors.onSurfaceVariant, fontSize = 14.sp)
            val size = if (level == 1) 32.sp else 24.sp
            MathText(Write.tex(value), Format.show(value), size, color, Modifier.weight(1f).testTag("level$level"))
        }
        if (meets) {
            Signs(on.sign)
        } else if (on != null) {
            Box(Modifier.matchParentSize().background(colors.primary.copy(alpha = .18f)))
        }
    }
}

/** A line where something would be put in. */
private fun Modifier.gaps(color: Color, below: Boolean, above: Boolean) = drawWithContent {
    drawContent()
    val height = 3.dp.toPx()
    if (below) drawRect(color, Offset(0f, size.height - height), size.copy(height = height))
    if (above) drawRect(color, Offset.Zero, size.copy(height = height))
}

/** What two values that meet can do. */
private val MEETING_SIGNS = listOf(Key.ADD to "+", Key.SUB to "−", Key.MUL to "×", Key.DIV to "÷", Key.POW to "xʸ")

@Composable
private fun BoxScope.Signs(chosen: Key) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.matchParentSize().padding(vertical = 4.dp)) {
        for ((key, text) in MEETING_SIGNS) {
            val (back, front) = if (key ==
                chosen
            ) {
                colors.primary to colors.onPrimary
            } else {
                colors.primaryContainer to colors.onPrimaryContainer
            }
            Box(
                Modifier.weight(1f).fillMaxHeight().padding(horizontal = 3.dp).clip(RoundedCornerShape(14.dp)).background(back),
                Alignment.Center,
            ) { Text(text, color = front, fontSize = 24.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

/**
 * Where [at] is on the list. The middle of a level takes a value or a key; its edges make room for a value of its own.
 * The list grows upwards from level 1, so positions count from the bottom.
 */
private fun locate(list: LazyListState, at: Offset, dragged: Dragged?): Landing? {
    val info = list.layoutInfo
    val up = info.viewportSize.height - at.y + info.viewportStartOffset
    val items = info.visibleItemsInfo
    if (items.isEmpty() || up < items.first().offset) return Landing.Gap(1)
    val hit = items.firstOrNull { up < it.offset + it.size } ?: return Landing.Gap(items.last().index + 2)
    val level = hit.index + 1
    if (dragged is Dragged.OfKey) return Landing.On(level, dragged.key)
    if (dragged == Dragged.Level(level)) return null
    // Only a level can meet another one. Everything else goes above or below.
    val edge = if (dragged is Dragged.Level) .25f else .5f
    val part = (up - hit.offset) / hit.size
    if (part <= edge) return Landing.Gap(level)
    if (part >= 1 - edge) return Landing.Gap(level + 1)
    val across = (at.x / info.viewportSize.width * MEETING_SIGNS.size).toInt()
    return Landing.On(level, MEETING_SIGNS[across.coerceIn(MEETING_SIGNS.indices)].first)
}

@Composable
private fun Empty(modifier: Modifier) {
    Column(modifier.padding(32.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.empty_text),
            Modifier.widthIn(max = 340.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
