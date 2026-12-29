package io.github.crudebuilds.cruderpn.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Entry
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.State
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.isNegative
import io.github.crudebuilds.cruderpn.pen.PenOnItem
import io.github.crudebuilds.cruderpn.pen.crossOut
import io.github.crudebuilds.cruderpn.pen.inkOf
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Aim
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Landing
import io.github.crudebuilds.cruderpn.state.Menu
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A tap on a level selects it, a double-tap edits it. While something is [held], the levels that take part light up, one after the
 * other from the bottom.
 */
@Composable
fun StackPanel(
    now: State,
    redNegatives: Boolean,
    held: Key?,
    aim: Aim?,
    combining: Menu.Combine?,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val drag = LocalDrag.current
    val stackItems = remember { StackItems() }
    val items = remember(now.stack) { stackItems.match(now.stack) }
    val field = now.entry.level
    // Level 1 comes back into sight after every step, but not after one further up.
    val focus = field ?: now.selected
    var stay by remember { mutableStateOf(false) }
    LaunchedEffect(items, focus) {
        when {
            focus != null -> if (list.layoutInfo.visibleItemsInfo.none { it.index == focus - 1 }) list.animateScrollToItem(focus - 1)
            !stay && drag.dragged == null -> list.animateScrollToItem(0)
        }
        stay = focus != null
    }

    Box(modifier.stackTarget(list, onAction).testTag("stack")) {
        LazyColumn(
            Modifier.fillMaxSize().scrollbar(list.scrollIndicatorState),
            list,
            PaddingValues(vertical = 8.dp),
            reverseLayout = true,
        ) {
            itemsIndexed(items.asReversed(), key = { _, item -> item.id }) { i, item ->
                val level = i + 1
                val at = aim?.at
                if (level == field) return@itemsIndexed Field(now.entry, level, onAction, Modifier.animateItem())
                Swipeable({ onAction(Action.Remove(Dragged.Level(level))) }, Modifier.animateItem()) {
                    val mark = when {
                        held != null -> if (level >= (now.selected ?: 1)) Mark.TAKES_PART else Mark.NONE
                        level == now.selected || combining?.contains(level) == true -> Mark.CHOSEN
                        else -> Mark.NONE
                    }
                    Level(
                        level,
                        item.value,
                        redNegatives,
                        mark,
                        onAction,
                        on = at == Landing.On(level),
                        typedBelow = level == now.selected && now.entry.isOpen && aim == null,
                        gapBelow = aim?.level?.takeIf { at == Landing.Gap(level) },
                        gapAbove = aim?.level?.takeIf { i == items.lastIndex && at == Landing.Gap(level + 1) },
                    ) { if (combining?.onto == level) CombineMenu(combining, now, onAction) }
                }
            }
        }
    }
}

/** How far negative values go from the colour of the text to a full red. */
private const val REDNESS = .7f

@Composable
fun colorOf(value: Value, redNegatives: Boolean, others: Color = MaterialTheme.colorScheme.onSurface): Color {
    val red = redNegatives && remember(value) { value.isNegative }
    return if (red) lerp(others, MaterialTheme.colorScheme.error, REDNESS) else others
}

/** What makes a level stand out from the others. */
private enum class Mark {
    NONE,

    /** In what a held key would do. */
    TAKES_PART,

    /** Selected, or about to be combined. */
    CHOSEN,
}

@Composable
private fun back(mark: Mark, level: Int): Color {
    val colors = MaterialTheme.colorScheme
    val wait = if (mark == Mark.TAKES_PART) minOf(level, 8) * 40 else 0
    val color = when (mark) {
        Mark.NONE -> colors.surface
        Mark.TAKES_PART -> colors.primaryContainer
        Mark.CHOSEN -> colors.secondaryContainer
    }
    val back by animateColorAsState(color, tween(180, wait), label = "mark")
    return back
}

/** Accepts levels, keys, memories, what is being typed, and text. */
@Composable
private fun Modifier.stackTarget(list: LazyListState, onAction: (Action) -> Unit): Modifier {
    val drag = LocalDrag.current
    val scope = rememberCoroutineScope()
    val currentHaptic by rememberUpdatedState(LocalHapticFeedback.current)
    val currentOnAction by rememberUpdatedState(onAction)
    val slack = with(LocalDensity.current) { RESTING.toPx() }
    val target = remember(list, drag, slack) {
        object : DragAndDropTarget {
            var origin = Offset.Zero
            private var at = Offset.Zero

            /** Waits for the finger to rest, since it came to [restAt]. */
            private var resting: Job? = null
            private var restAt = Offset.Unspecified

            /** The level that would be combined with the dragged one. */
            private var meeting: Int? = null

            private fun aim() = drag.dragged?.let { what -> locate(list, at, what, meeting)?.let { Aim(what, it) } }

            private fun show() = currentOnAction(Action.Hover(aim()))

            private fun follow(event: DragAndDropEvent) {
                at = event.position - origin
                if (meeting != null && levelAt(list, at) != meeting) meeting = null
                val moved = restAt == Offset.Unspecified || (at - restAt).getDistance() > slack
                if (drag.dragged is Dragged.Level && meeting == null && moved) {
                    restAt = at
                    resting?.cancel()
                    resting = scope.launch {
                        delay(REST)
                        meet()
                    }
                }
                show()
            }

            private fun meet() {
                val level = levelAt(list, at) ?: return
                if (drag.dragged == Dragged.Level(level)) return
                meeting = level
                currentHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                show()
            }

            private fun leave() {
                resting?.cancel()
                restAt = Offset.Unspecified
                meeting = null
                currentOnAction(Action.Hover(null))
            }

            override fun onEntered(event: DragAndDropEvent) = follow(event)

            override fun onMoved(event: DragAndDropEvent) = follow(event)

            override fun onExited(event: DragAndDropEvent) = leave()

            override fun onEnded(event: DragAndDropEvent) {
                leave()
                drag.dragged = null
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                at = event.position - origin
                val aim = aim()
                val fromOutside = drag.dragged == null
                leave()
                if (fromOutside) {
                    event.text?.let { currentOnAction(Action.Paste(it)) }
                } else if (aim != null) {
                    currentOnAction(Action.Drop(aim))
                }
                return true
            }
        }
    }
    return onGloballyPositioned { target.origin = it.positionInRoot() }.dragAndDropTarget({ true }, target)
}

/** So many milliseconds over a level mark it to be combined, */
private const val REST = 500L

/** and a finger that moves less than this is resting. */
private val RESTING = 10.dp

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
    redNegatives: Boolean,
    mark: Mark,
    onAction: (Action) -> Unit,
    on: Boolean,
    typedBelow: Boolean,
    gapBelow: Int?,
    gapAbove: Int?,
    menu: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dragged = LocalDrag.current.dragged
    val currentLevel by rememberUpdatedState(level)
    val currentOnAction by rememberUpdatedState(onAction)
    val pen = remember { PenOnItem { currentOnAction(Action.Remove(Dragged.Level(currentLevel))) } }
    val chosen = mark == Mark.CHOSEN
    val edit = stringResource(R.string.edit)
    Box(
        Modifier
            .fillMaxWidth()
            .background(back(mark, level))
            .inkOf(pen, colors.error)
            .testTag("row$level")
            .semantics {
                if (chosen) selected = true
                // A screen reader has no other double-tap than its own.
                customActions = listOf(
                    CustomAccessibilityAction(edit) {
                        currentOnAction(Action.EditInPlace(currentLevel))
                        true
                    },
                )
            }.tapOrDrag(
                Dragged.Level(level),
                Format.plain(value),
                pen = pen,
                onDoubleTap = { onAction(Action.EditInPlace(level)) },
                onTap = { onAction(Action.Select(level)) },
            ),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 5.dp).alpha(
                if (dragged ==
                    Dragged.Level(level)
                ) {
                    .25f
                } else {
                    1f
                },
            ),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            val quiet = if (chosen) colors.onSecondaryContainer else colors.onSurfaceVariant
            Text("$level", Modifier.testTag("number$level"), quiet, fontSize = 14.sp)
            val size = if (level == 1) 32.sp else 24.sp
            val color = colorOf(value, redNegatives, if (chosen) colors.onSecondaryContainer else colors.onSurface)
            MathText(Write.tex(value), Format.show(value), size, color, Modifier.weight(1f).testTag("level$level"))
        }
        if (on) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        colors.primary.copy(alpha = .18f),
                    ).border(3.dp, colors.primary, RoundedCornerShape(14.dp)),
            )
        }
        if (typedBelow) Gap(null, Alignment.BottomStart)
        if (gapBelow != null) Gap(gapBelow, Alignment.BottomStart)
        if (gapAbove != null) Gap(gapAbove, Alignment.TopStart)
        menu()
    }
}

/** A level that is being edited in its place. */
@Composable
private fun Field(entry: Entry, level: Int, onAction: (Action) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val currentOnAction by rememberUpdatedState(onAction)
    val pen = remember { PenOnItem { currentOnAction(Action.ClearLine) } }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            // A tap on its edge isn't one beside it.
            .pointerInput(Unit) { detectTapGestures { } }
            .crossOut(pen)
            .inkOf(pen, colors.error)
            .testTag("field$level")
            .padding(horizontal = 20.dp, vertical = 4.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Text("$level:", color = colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Box(
            Modifier
                .weight(1f)
                .clip(shape)
                .background(colors.surfaceContainerLow)
                .border(2.dp, colors.primary, shape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) { TypedLine(entry, { onAction(Action.MoveCursor(it)) }, 24.sp) }
    }
}

/** A line where something would be put in, with the number of the level that it becomes while it is in the air. */
@Composable
private fun BoxScope.Gap(level: Int?, edge: Alignment) = Box(Modifier.matchParentSize().testTag("gap"), edge) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(4.dp).background(colors.primary))
    if (level == null) return@Box
    val shape = RoundedCornerShape(11.dp)
    Box(Modifier.padding(start = 10.dp).height(22.dp).widthIn(min = 30.dp).clip(shape).background(colors.primary), Alignment.Center) {
        Text("$level", color = colors.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** The level at this point, if there is one. The list grows upwards from level 1, so positions count from the bottom. */
private fun levelAt(list: LazyListState, at: Offset): Int? {
    val up = list.fromBottom(at)
    return list.layoutInfo.visibleItemsInfo.find { up >= it.offset && up < it.offset + it.size }?.let { it.index + 1 }
}

private fun LazyListState.fromBottom(at: Offset) = layoutInfo.run { viewportSize.height - at.y + viewportStartOffset }

/**
 * What a drop at this point would do. Keys go to a level, levels and memories between two, unless a level is [meeting] the dragged one.
 */
private fun locate(list: LazyListState, at: Offset, dragged: Dragged, meeting: Int?): Landing? {
    val up = list.fromBottom(at)
    val items = list.layoutInfo.visibleItemsInfo
    val hit = items.find { up >= it.offset && up < it.offset + it.size }
    val level = hit?.let { it.index + 1 }
    if (level != null && (level == meeting || dragged is Dragged.OfKey)) return Landing.On(level)
    val gap = when {
        hit != null -> if (up < hit.offset + hit.size / 2f) hit.index + 1 else hit.index + 2
        items.isEmpty() || up < items.first().offset -> 1
        else -> items.last().index + 2
    }
    // On both sides of its own place a level would stay where it is.
    val stays = dragged is Dragged.Level && (gap == dragged.level || gap == dragged.level + 1)
    return if (stays) null else Landing.Gap(gap)
}
