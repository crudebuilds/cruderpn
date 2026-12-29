package io.github.crudebuilds.cruderpn.ui

import android.content.ClipData
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.MEMORIES
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.pen.PenOnItem
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.AppState
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Notice
import io.github.crudebuilds.cruderpn.state.Page
import kotlinx.coroutines.launch

/** The memories, and tools. While something is dragged that can be removed, a bin takes the tools' place. */
@Composable
fun ToolBar(state: AppState, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    val dragged = LocalDrag.current.dragged
    val removable = dragged != null && dragged !is Dragged.OfKey
    Row(
        modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        for (name in MEMORIES) Memory(name, state.session.now.memory[name], onAction)
        // Both are always there, because a drop target has to exist before the drag begins.
        Box(Modifier.weight(1f)) {
            Tools(state, onAction, Modifier.shown(!removable))
            Box(Modifier.shown(removable)) { Bin(onAction) }
        }
    }
}

private fun Modifier.shown(yes: Boolean) = if (yes) this else alpha(0f).clearAndSetSemantics { }

@Composable
private fun Tools(state: AppState, onAction: (Action) -> Unit, modifier: Modifier) = Row(modifier.fillMaxWidth()) {
    Tool(R.drawable.ic_undo, R.string.undo, state.session.past.isNotEmpty()) { onAction(Action.Press(Key.UNDO)) }
    Tool(R.drawable.ic_redo, R.string.redo, state.session.future.isNotEmpty()) { onAction(Action.Press(Key.REDO)) }
    if (state.paper) {
        Tool(R.drawable.ic_dialpad, R.string.show_keys) { onAction(Action.SwitchPaper) }
    } else {
        Tool(R.drawable.ic_draw, R.string.show_paper) { onAction(Action.SwitchPaper) }
    }
    val selected = state.session.now.run { selected?.let(::level) }
    val copy = copyToClipboard(onAction)
    if (selected == null) {
        Tool(R.drawable.ic_share, R.string.share, state.session.now.stack.isNotEmpty()) { onAction(Action.Open(Page.WORKSHEET)) }
    } else {
        Tool(R.drawable.ic_content_copy, R.string.copy) { copy(selected) }
    }
    Tool(R.drawable.ic_settings, R.string.settings) { onAction(Action.Open(Page.SETTINGS)) }
}

@Composable
private fun copyToClipboard(onAction: (Action) -> Unit): (Value) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return { value ->
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("", Format.plain(value))))
            // Android 13 and later show their own confirmation.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) onAction(Action.Say(Notice.Copied))
        }
    }
}

@Composable
private fun RowScope.Tool(
    @DrawableRes icon: Int,
    @StringRes name: Int,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val color = MaterialTheme.colorScheme.onSurface
    IconButton(onClick, Modifier.weight(1f), enabled) {
        Icon(painterResource(icon), stringResource(name), tint = if (enabled) color else color.copy(alpha = .35f))
    }
}

/** One wide target, which is hard to miss. */
@Composable
private fun Bin(onAction: (Action) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var hover by remember { mutableStateOf(false) }
    val front = if (hover) colors.onError else colors.onErrorContainer
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (hover) colors.error else colors.errorContainer)
            .dropTarget({ d -> d.takeIf { it !is Dragged.OfKey } }, { hover = it }) { onAction(Action.Remove(it)) }
            .testTag("bin"),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_delete), null, tint = front)
        Text(stringResource(R.string.remove), color = front, fontSize = 16.sp)
    }
}

/**
 * A memory: drop a level on it to keep it. Tap to get it back, or drag it to where it should go.
 * An empty one keeps level 1 on a tap. Drag it to the bin to empty it.
 */
@Composable
private fun Memory(name: Char, value: Value?, onAction: (Action) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var hover by remember { mutableStateOf(false) }
    val currentOnAction by rememberUpdatedState(onAction)
    val pen = remember(name) { PenOnItem { currentOnAction(Action.Remove(Dragged.Memory(name))) } }
    val description = if (value == null) {
        stringResource(R.string.memory_empty, name)
    } else {
        stringResource(R.string.memory_full, name, Format.show(value))
    }
    val (back, front) = when {
        hover -> colors.primary to colors.onPrimary
        value != null -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.surfaceContainer to colors.onSurfaceVariant
    }
    Box(
        Modifier
            .size(44.dp, 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(back)
            .testTag("memory$name")
            .levelTarget({ hover = it }) { onAction(Action.Store(name, it)) }
            .tapOrDrag(value?.let { Dragged.Memory(name) }, value?.let(Format::plain).orEmpty(), pen = pen) {
                onAction(if (value == null) Action.Store(name) else Action.Recall(name))
            }.semantics { contentDescription = description },
        Alignment.Center,
    ) {
        val weight = if (value != null) FontWeight.Bold else FontWeight.Normal
        Text("$name", Modifier.clearAndSetSemantics { }, front, fontSize = 17.sp, fontWeight = weight)
    }
}
