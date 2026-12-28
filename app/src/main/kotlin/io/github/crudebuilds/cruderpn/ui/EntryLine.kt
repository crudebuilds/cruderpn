package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.core.Entry
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.pen.PenOnItem
import io.github.crudebuilds.cruderpn.pen.inkOf
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Notice

/** What is being typed. Tap to place the cursor, drag it into the stack, or drop a level here to edit it. */
@Composable
fun EntryLine(
    entry: Entry,
    notice: Notice?,
    busy: Boolean,
    onCursor: (Int) -> Unit,
    onEdit: (level: Int) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var hover by remember { mutableStateOf(false) }
    // A field further up shows its text itself.
    val typed = entry.text.isNotEmpty() && entry.level == null
    val currentOnClear by rememberUpdatedState(onClear)
    val pen = remember { PenOnItem { currentOnClear() } }
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(if (hover) colors.primaryContainer else colors.surfaceContainerLow)
            .levelTarget({ hover = it }, onEdit)
            .inkOf(pen, colors.error)
            .testTag("entry")
            .tapOrDrag(Dragged.Line.takeIf { typed }, entry.text, pen = pen, onTap = null)
            .padding(horizontal = 20.dp),
        Alignment.CenterStart,
    ) {
        if (typed) TypedLine(entry, onCursor)
        Row(Modifier.align(Alignment.CenterEnd), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (notice != null) NoticeText(notice, overText = entry.text.isNotEmpty())
            if (busy) CircularProgressIndicator(Modifier.size(24.dp).testTag("busy"), strokeWidth = 3.dp)
        }
    }
}

/** Text with a cursor, for the keys of this app instead of the phone's keyboard. */
@Composable
fun TypedLine(entry: Entry, onCursor: (Int) -> Unit, size: TextUnit = 30.sp) {
    val colors = MaterialTheme.colorScheme
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val scroll = rememberScrollState()
    val currentOnCursor by rememberUpdatedState(onCursor)
    // The cursor stays in sight.
    LaunchedEffect(entry, scroll.maxValue) {
        val x = layout?.cursor(entry)?.left?.toInt() ?: return@LaunchedEffect
        if (x < scroll.value || x > scroll.value + scroll.viewportSize - EDGE) scroll.scrollTo(x - scroll.viewportSize / 2)
    }
    BasicText(
        Format.pretty(entry.text),
        Modifier
            .testTag("line")
            .horizontalScroll(scroll)
            .pointerInput(Unit) { detectTapGestures { at -> layout?.let { currentOnCursor(it.getOffsetForPosition(at)) } } }
            .drawBehind {
                val r = layout?.cursor(entry) ?: return@drawBehind
                drawRect(colors.primary, Offset(r.left, r.top + r.height * .12f), Size(2.5.dp.toPx(), r.height * .76f))
            }.padding(end = 6.dp),
        TextStyle(colors.onSurface, size, FontWeight.Normal),
        onTextLayout = { layout = it },
        softWrap = false,
        maxLines = 1,
    )
}

/** So many pixels from the end the cursor counts as out of sight. */
private const val EDGE = 20

/** Null while the layout is still that of a shorter text. */
private fun TextLayoutResult.cursor(entry: Entry) = if (layoutInput.text.length < entry.cursor) null else getCursorRect(entry.cursor)

@Composable
private fun NoticeText(notice: Notice, overText: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        wordsFor(notice),
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (overText) colors.surfaceContainerHighest else Color.Transparent)
            .padding(6.dp)
            .testTag("notice")
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = if (notice.isError) colors.error else colors.onSurfaceVariant,
        fontSize = 15.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
