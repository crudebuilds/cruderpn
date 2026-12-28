package org.stylorpn

import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.stylorpn.core.Format
import org.stylorpn.core.Key
import org.stylorpn.core.Write

/**
 * Where [at] is on the list. The middle of a level takes a value or a key; its edges make room for a value of its own.
 * The list grows upwards from level 1, so positions count from the bottom.
 */
fun locate(list: LazyListState, at: Offset, d: Dragged?): Landing? {
    val info = list.layoutInfo
    val up = info.viewportSize.height - at.y + info.viewportStartOffset
    val items = info.visibleItemsInfo
    if (items.isEmpty() || up < items.first().offset) return Landing.Gap(1)
    val hit = items.firstOrNull { up < it.offset + it.size } ?: return Landing.Gap(items.last().index + 2)
    val n = hit.index + 1
    val part = (up - hit.offset) / hit.size
    if (d is Dragged.OfKey) return Landing.On(n, d.key)
    if (d is Dragged.Level && d.level == n) return null
    val edge = if (d is Dragged.Level) .25f else .5f
    if (part <= edge) return Landing.Gap(n)
    if (part >= 1 - edge) return Landing.Gap(n + 1)
    return Landing.On(n, SIGNS[(at.x / info.viewportSize.width * SIGNS.size).toInt().coerceIn(SIGNS.indices)])
}

@Composable
fun StackPanel(m: CalcModel, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    var landing by remember { mutableStateOf<Landing?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val items = m.items
    LaunchedEffect(items) { if (m.dragged == null) list.animateScrollToItem(0) }

    val target = remember(m) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) = onMoved(event)
            override fun onMoved(event: DragAndDropEvent) { landing = locate(list, event.position - origin, m.dragged) }
            override fun onExited(event: DragAndDropEvent) { landing = null }
            override fun onEnded(event: DragAndDropEvent) { landing = null; m.dragged = null }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val at = locate(list, event.position - origin, m.dragged)
                landing = null
                val d = m.dragged
                if (d != null) { if (at != null) m.drop(d, at) } else event.text?.let { t -> m.act { paste(it, t) } }
                return true
            }
        }
    }

    Box(modifier.onGloballyPositioned { origin = it.positionInRoot() }.dragAndDropTarget({ true }, target).testTag("stack")) {
        if (items.isEmpty()) Empty(Modifier.align(Alignment.Center))
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(vertical = 8.dp), reverseLayout = true) {
            itemsIndexed(items.asReversed(), key = { _, r -> r.id }) { i, r ->
                val at = landing
                val state = rememberSwipeToDismissBoxState()
                SwipeToDismissBox(
                    state, { Removing(state.dismissDirection) }, Modifier.animateItem(),
                    onDismiss = { m.remove(m.items.size - m.items.indexOfFirst { it.id == r.id }) },
                ) { Level(m, i + 1, r, (at as? Landing.On)?.takeIf { it.level == i + 1 }, below = at == Landing.Gap(i + 1), above = i == items.lastIndex && at == Landing.Gap(i + 2)) }
            }
        }
    }
}

@Composable
private fun Removing(d: SwipeToDismissBoxValue) {
    if (d == SwipeToDismissBoxValue.Settled) return
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp), if (d == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd) {
        Icon(painterResource(R.drawable.ic_delete), null, tint = MaterialTheme.colorScheme.onErrorContainer)
    }
}

@Composable
private fun Level(m: CalcModel, n: Int, item: StackItem, on: Landing.On?, below: Boolean, above: Boolean) {
    val c = MaterialTheme.colorScheme
    val spoken = Format.show(item.value)
    val meets = m.dragged !is Dragged.OfKey
    val level by rememberUpdatedState(n)
    val pen = remember(m) { PenOnItem { m.remove(level) } }
    Box(
        Modifier.fillMaxWidth().background(c.surface).drawWithContent {
            drawContent()
            val h = 3.dp.toPx()
            if (below) drawRect(c.primary, Offset(0f, size.height - h), size.copy(height = h))
            if (above) drawRect(c.primary, Offset.Zero, size.copy(height = h))
        }.inkOf(pen, c.error).testTag("row$n").tapOrDrag(m, Dragged.Level(n), Format.plain(item.value), pen = pen, onTap = if (n == 1) ({ m.act { open(it, 1) } }) else null),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 5.dp).alpha(if (m.dragged == Dragged.Level(n) || on != null && meets) .25f else 1f), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Text("$n", color = c.onSurfaceVariant, fontSize = 14.sp)
            MathText(Write.tex(item.value), spoken, if (n == 1) 32.sp else 24.sp, c.onSurface, Modifier.weight(1f).testTag("level$n"))
        }
        if (on != null && !meets) Box(Modifier.matchParentSize().background(c.primary.copy(alpha = .18f)))
        if (on != null && meets) Row(Modifier.matchParentSize().padding(vertical = 4.dp)) {
            for (s in SIGNS) Box(Modifier.weight(1f).padding(horizontal = 3.dp).fillMaxSize().clip(RoundedCornerShape(14.dp)).background(if (s == on.sign) c.primary else c.primaryContainer), Alignment.Center) {
                Text(signText(s), color = if (s == on.sign) c.onPrimary else c.onPrimaryContainer, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** What two values that meet can do. */
private val SIGNS = listOf(Key.ADD, Key.SUB, Key.MUL, Key.DIV, Key.POW)

private fun signText(k: Key) = when (k) { Key.ADD -> "+"; Key.SUB -> "−"; Key.MUL -> "×"; Key.DIV -> "÷"; else -> "xʸ" }

@Composable
private fun Empty(modifier: Modifier) {
    Column(modifier.padding(32.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(stringResource(R.string.empty_text), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 340.dp))
    }
}
