package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.state.Action

/** All macros. Tap one to run it, or hold it to edit it. The key for a new one stays in sight. */
@Composable
fun MacroRow(macros: List<Macro>, canRestore: Boolean, onAction: (Action) -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp),
    Arrangement.spacedBy(6.dp),
) {
    if (macros.isNotEmpty() || canRestore) Macros(macros, canRestore, onAction, Modifier.weight(1f, fill = false))
    Chip(MaterialTheme.colorScheme.surfaceContainer, { onAction(Action.NewMacro) }, Modifier.testTag("new macro")) {
        val name = stringResource(R.string.macro_new).takeIf { macros.isNotEmpty() }
        Icon(painterResource(R.drawable.ic_add), name, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurface)
        if (macros.isEmpty()) ChipText(R.string.macro_new)
    }
}

@Composable
private fun Macros(macros: List<Macro>, canRestore: Boolean, onAction: (Action) -> Unit, modifier: Modifier) {
    val list = rememberLazyListState()
    LazyRow(
        modifier.scrollbar(list.scrollIndicatorState, Orientation.Horizontal).testTag("macros"),
        list,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(macros) { i, macro ->
            val name = nameOf(macro)
            Chip(
                MaterialTheme.colorScheme.tertiaryContainer,
                { onAction(Action.RunMacro(i)) },
                Modifier.testTag("macro $i").semantics { contentDescription = name },
                onHold = { onAction(Action.EditMacro(i)) },
            ) { MacroLabel(macro, MaterialTheme.colorScheme.onTertiaryContainer) }
        }
        if (canRestore) {
            item {
                Chip(MaterialTheme.colorScheme.surfaceContainerHigh, { onAction(Action.RestoreMacro) }) { ChipText(R.string.macro_restore) }
            }
        }
    }
}

@Composable
private fun Chip(
    back: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    onHold: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier
        .height(44.dp)
        .widthIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(back)
        .combinedClickable(
            role = Role.Button,
            onLongClickLabel = stringResource(R.string.macro_edit).takeIf { onHold != null },
            onLongClick = onHold,
            onClick = onTap,
        ).padding(horizontal = 14.dp),
    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    Alignment.CenterVertically,
    content = content,
)

@Composable
private fun ChipText(text: Int) =
    Text(stringResource(text), color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)

/** Its name, or else its first keys. */
@Composable
private fun MacroLabel(macro: Macro, color: Color) {
    if (macro.name.isNotEmpty()) {
        return Text(macro.name, Modifier.clearAndSetSemantics { }, color, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
    Row(Modifier.clearAndSetSemantics { }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        for (key in macro.keys.take(KEYS_SHOWN)) SmallFace(key.look.face, color)
        if (macro.keys.size > KEYS_SHOWN) Text("…", color = color)
    }
}

private const val KEYS_SHOWN = 5

@Composable
private fun nameOf(macro: Macro): String = if (macro.name.isNotEmpty()) macro.name else macro.keys.map { nameOf(it.look) }.joinToString()
