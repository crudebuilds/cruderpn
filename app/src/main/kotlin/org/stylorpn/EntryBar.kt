package org.stylorpn

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.stylorpn.core.Format
import org.stylorpn.core.Key
import org.stylorpn.core.MEMORIES
import org.stylorpn.core.Value

/** What is being typed. Tap to place the cursor, or drop a level here to edit it. */
@Composable
fun EntryLine(m: CalcModel) {
    val c = MaterialTheme.colorScheme
    var hover by remember { mutableStateOf(false) }
    val pen = remember(m) { PenOnItem { if (m.session.now.entry.text.isNotEmpty()) m.act(Notice(R.string.cleared)) { press(it, Key.CANCEL) } } }
    val entry = m.session.now.entry
    val line = entry.text
    Box(
        Modifier.fillMaxWidth().height(54.dp).background(if (hover) c.primaryContainer else c.surfaceContainerLow)
            .levelTarget(m, { hover = it }) { n -> m.act { open(it, n) } }.crossOut(pen).inkOf(pen, c.error).testTag("entry").padding(horizontal = 20.dp),
        Alignment.CenterStart,
    ) {
        if (line.isNotEmpty()) {
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            val scroll = rememberScrollState()
            LaunchedEffect(line, entry.cursor, scroll.maxValue) {
                val x = layout?.takeIf { it.layoutInput.text.length >= entry.cursor }?.getCursorRect(entry.cursor)?.left?.toInt() ?: return@LaunchedEffect
                if (x < scroll.value || x > scroll.value + scroll.viewportSize - 20) scroll.scrollTo(x - scroll.viewportSize / 2)
            }
            BasicText(
                Format.pretty(line),
                Modifier.testTag("line").horizontalScroll(scroll)
                    .pointerInput(Unit) { detectTapGestures { at -> layout?.let { l -> m.act { cursor(it, l.getOffsetForPosition(at)) } } } }
                    .drawBehind {
                        val l = layout ?: return@drawBehind
                        if (l.layoutInput.text.length < entry.cursor) return@drawBehind
                        val r = l.getCursorRect(entry.cursor)
                        drawRect(c.primary, Offset(r.left, r.top + r.height * .12f), Size(2.5.dp.toPx(), r.height * .76f))
                    }.padding(end = 6.dp),
                style = TextStyle(c.onSurface, 30.sp, FontWeight.Normal), softWrap = false, maxLines = 1, onTextLayout = { layout = it },
            )
        }
        Row(Modifier.align(Alignment.CenterEnd), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            m.notice?.let {
                val back = if (line.isEmpty()) Color.Transparent else c.surfaceContainerHighest
                Text(
                    stringResource(it.text, it.detail), Modifier.clip(RoundedCornerShape(8.dp)).background(back).padding(6.dp).testTag("notice").semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (it.isError) c.error else c.onSurfaceVariant, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (m.busy) CircularProgressIndicator(Modifier.size(24.dp).testTag("busy"), strokeWidth = 3.dp)
        }
    }
}

/** Undo, memories and the pen. While something is being dragged, what can be done with it takes their place. */
@Composable
fun ToolBar(m: CalcModel) {
    val context = LocalContext.current
    val level = m.dragged is Dragged.Level
    val removable = level || m.dragged is Dragged.Memory
    Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        for (name in MEMORIES) Memory(m, name)
        // Both are always there, because a drop target has to exist before the drag begins.
        Box(Modifier.weight(1f)) {
            Row(Modifier.shown(!removable).fillMaxWidth()) {
                Tool(R.drawable.ic_undo, R.string.undo, m.session.past.isNotEmpty()) { m.press(Key.UNDO) }
                Tool(R.drawable.ic_redo, R.string.redo, m.session.future.isNotEmpty()) { m.press(Key.REDO) }
                if (m.paper) Tool(R.drawable.ic_dialpad, R.string.show_keys) { m.paper = false } else Tool(R.drawable.ic_draw, R.string.show_paper) { m.paper = true }
                Tool(R.drawable.ic_settings, R.string.settings) { m.settingsOpen = true }
            }
            Row(Modifier.shown(removable).fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                Action(m, R.drawable.ic_edit, R.string.edit, LEVEL) { d -> m.act { open(it, d.level) } }
                Action(m, R.drawable.ic_content_copy, R.string.copy, LEVEL) { d -> m.session.now.level(d.level)?.let { copy(context, m, it) } }
                Action(m, R.drawable.ic_library_add, R.string.duplicate, LEVEL) { d -> m.session.now.level(d.level)?.let { v -> m.act { insert(it, v, 1) } } }
                Action(m, R.drawable.ic_delete, R.string.remove, { d -> d.takeIf { it is Dragged.Level || it is Dragged.Memory } }) { m.remove(it) }
            }
        }
    }
}

private fun Modifier.shown(yes: Boolean) = if (yes) this else alpha(0f).clearAndSetSemantics { }

private fun copy(context: Context, m: CalcModel, v: Value) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", Format.plain(v)))
    // Android 13 and later show their own confirmation.
    if (Build.VERSION.SDK_INT < 33) m.notice = Notice(R.string.copied)
}

@Composable
private fun RowScope.Tool(@DrawableRes icon: Int, @StringRes name: Int, enabled: Boolean = true, run: () -> Unit) {
    val color = MaterialTheme.colorScheme.onSurface
    IconButton(run, Modifier.weight(1f), enabled = enabled) { Icon(painterResource(icon), stringResource(name), tint = if (enabled) color else color.copy(alpha = .35f)) }
}

private val LEVEL = { d: Dragged? -> d as? Dragged.Level }

@Composable
private fun <T : Dragged> RowScope.Action(m: CalcModel, @DrawableRes icon: Int, @StringRes name: Int, wants: (Dragged?) -> T?, run: (T) -> Unit) {
    val c = MaterialTheme.colorScheme
    var hover by remember { mutableStateOf(false) }
    val usable = wants(m.dragged) != null
    Box(
        Modifier.weight(1f).height(48.dp).alpha(if (usable) 1f else .3f).clip(RoundedCornerShape(14.dp)).background(if (hover) c.primary else c.primaryContainer).dropTarget(m, wants, { hover = it }, run).testTag("action ${stringResource(name)}"),
        Alignment.Center,
    ) { Icon(painterResource(icon), stringResource(name), tint = if (hover) c.onPrimary else c.onPrimaryContainer) }
}

/** A memory: drop a level on it to keep it. Tap to get it back, or drag it to where it should go. An empty one keeps level 1 on a tap. Drag it to the bin to empty it. */
@Composable
private fun Memory(m: CalcModel, name: Char) {
    val c = MaterialTheme.colorScheme
    var hover by remember { mutableStateOf(false) }
    val pen = remember(m) { PenOnItem { m.remove(Dragged.Memory(name)) } }
    val v = m.session.now.memory[name]
    val description = if (v == null) stringResource(R.string.memory_empty, name) else stringResource(R.string.memory_full, name, Format.show(v))
    Box(
        Modifier.size(44.dp, 40.dp).clip(RoundedCornerShape(12.dp)).background(if (hover) c.primary else if (v != null) c.secondaryContainer else c.surfaceContainer).testTag("memory$name")
            .levelTarget(m, { hover = it }) { n -> m.act { store(it, name, n) } }
            .tapOrDrag(m, v?.let { Dragged.Memory(name) }, v?.let(Format::plain).orEmpty(), pen = pen) { m.act { if (v == null) store(it, name) else recall(it, name) } }
            .semantics { contentDescription = description }.fillMaxHeight(),
        Alignment.Center,
    ) { Text("$name", Modifier.clearAndSetSemantics { }, color = if (hover) c.onPrimary else if (v != null) c.onSecondaryContainer else c.onSurfaceVariant, fontSize = 17.sp, fontWeight = if (v != null) FontWeight.Bold else FontWeight.Normal) }
}
