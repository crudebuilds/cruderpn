package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.CONSTANTS
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.MEMORIES
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.State
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.AppState
import io.github.crudebuilds.cruderpn.state.Menu

/** C, M and L. A tap uses the last constant, macro or function again, which the key shows. Holding opens the list. */
@Composable
fun Shortcuts(state: AppState, onAction: (Action) -> Unit) {
    val constant = state.lastConstant
    var hover by remember { mutableStateOf(false) }
    Shortcut(
        Kind("C", R.string.constants, constant?.let { spoken(it) }, hover),
        again = constant?.let { Action.Recall(it) },
        list = Menu.Constants(),
        open = state.menu is Menu.Constants,
        onAction,
        Modifier.levelTarget({ hover = it }) { onAction(Action.Show(Menu.Constants(it))) },
        face = constant?.let { { color -> ConstantFace(it, color) } },
    ) { Constants(state, (state.menu as? Menu.Constants)?.level, onAction) }

    val macro = state.lastMacro
    Shortcut(
        Kind("M", R.string.macros, macro?.let { nameOf(it) }),
        again = macro?.let { Action.RunMacro(0) },
        list = Menu.Macros,
        open = state.menu == Menu.Macros,
        onAction,
        face = macro?.let { { color -> SmallFace(if (it.name.isEmpty()) it.keys.first().look.face else Face.Sign(it.name), color) } },
    ) { Macros(state.macros, canRestore = state.deletedMacro != null, onAction) }

    val function = state.lastFunction
    Shortcut(
        Kind("L", R.string.last_function, function?.let { nameOf(it.look) }),
        again = function?.let { Action.Press(it) },
        list = Menu.Functions,
        open = state.menu == Menu.Functions,
        onAction,
        face = function?.let { { color -> SmallFace(it.look.face, color) } },
    ) { Functions(state.lastFunctions, onAction) }
}

/** What a shortcut is for: its [letter] and [name], what it would use now, and whether something is held over it that it takes. */
private class Kind(
    val letter: String,
    @param:StringRes val name: Int,
    val last: String?,
    val hover: Boolean = false,
)

@Composable
private fun Shortcut(
    kind: Kind,
    again: Action?,
    list: Menu,
    open: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    face: (@Composable (Color) -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val (back, front) = when {
        kind.hover -> colors.primary to colors.onPrimary
        face != null -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.surfaceContainer to colors.onSurfaceVariant
    }
    val name = stringResource(kind.name)
    val description = if (kind.last == null) name else stringResource(R.string.shortcut, name, kind.last)
    Box(
        modifier
            .size(42.dp, 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(back)
            .testTag("shortcut ${kind.letter}")
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.list),
                onLongClick = { onAction(Action.Show(list)) },
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onAction(again ?: Action.Show(list))
            }.semantics { contentDescription = description },
        Alignment.Center,
    ) {
        if (face == null) {
            Text(kind.letter, Modifier.clearAndSetSemantics { }, front, fontSize = 17.sp)
        } else {
            Box(Modifier.padding(start = 4.dp, end = 4.dp, top = 11.dp).clearAndSetSemantics { }, Alignment.Center) { face(front) }
            val corner = Modifier.align(Alignment.TopEnd).padding(end = 7.dp).clearAndSetSemantics { }
            Text(kind.letter, corner, front.copy(alpha = .7f), fontSize = 9.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
        }
        if (open) {
            val scroll = rememberScrollState()
            DropdownMenu(
                true,
                { onAction(Action.Show(null)) },
                Modifier.widthIn(min = 200.dp).scrollbar(scroll.scrollIndicatorState).testTag("menu"),
                scrollState = scroll,
                content = content,
            )
        }
    }
}

// --- Constants ---

@Composable
private fun spoken(constant: Char): String = CONSTANTS[constant]?.let { nameOf(it.look) } ?: "$constant"

@Composable
private fun ConstantFace(constant: Char, color: Color) {
    val key = CONSTANTS[constant]
    if (key != null) SmallFace(key.look.face, color, 17.sp) else SmallFace(Face.Sign("$constant"), color, 17.sp)
}

/** All there are, and a line to keep [level] or what a key would work on. */
@Composable
private fun Constants(state: AppState, level: Int?, onAction: (Action) -> Unit) {
    val color = MaterialTheme.colorScheme.onSurface
    val now = state.session.now
    if (level == null) {
        for (name in state.lastConstants) {
            Entry("constant $name", { onAction(Action.Recall(name)) }, { ConstantFace(name, color) }) {
                when (val kept = now.memory[name]) {
                    null -> Text(spoken(name))
                    else -> ValueText(kept, 20.sp, color, width = 170.dp, smallest = .3f)
                }
            }
        }
    }
    val typed = now.entry.takeIf { level == null && it.isOpen }?.text?.let(Format::pretty)
    val kept = typed ?: now.level(level ?: now.selected ?: 1)?.let(LocalPrint.current::show) ?: return
    if (level == null) HorizontalDivider()
    Text(
        stringResource(R.string.keep_as, kept),
        Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).widthIn(max = 220.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.spacedBy(8.dp)) {
        for (name in MEMORIES) {
            FilledTonalButton(
                { onAction(Action.Store(name, level)) },
                Modifier.size(56.dp, 44.dp).testTag("keep $name"),
                contentPadding = PaddingValues(0.dp),
            ) { Text("$name", fontSize = 17.sp) }
        }
    }
}

// --- Macros ---

@Composable
private fun Macros(macros: List<Macro>, canRestore: Boolean, onAction: (Action) -> Unit) {
    val color = MaterialTheme.colorScheme.onSurface
    macros.forEachIndexed { i, macro ->
        val name = nameOf(macro)
        DropdownMenuItem(
            { Box(Modifier.size(190.dp, 28.dp), Alignment.CenterStart) { MacroLabel(macro, color) } },
            { onAction(Action.RunMacro(i)) },
            Modifier.testTag("macro $i").semantics { contentDescription = name },
            trailingIcon = {
                IconButton({ onAction(Action.EditMacro(i)) }, Modifier.testTag("edit macro $i")) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit))
                }
            },
        )
    }
    if (canRestore) DropdownMenuItem({ Text(stringResource(R.string.macro_restore)) }, { onAction(Action.RestoreMacro) })
    if (macros.isNotEmpty() || canRestore) HorizontalDivider()
    DropdownMenuItem(
        { Text(stringResource(R.string.macro_new)) },
        { onAction(Action.NewMacro) },
        Modifier.testTag("new macro"),
        leadingIcon = { Icon(painterResource(R.drawable.ic_add), null) },
    )
    if (macros.isEmpty()) return
    val activity = LocalActivity.current
    DropdownMenuItem(
        { Text(stringResource(R.string.macros_share)) },
        {
            onAction(Action.Show(null))
            activity?.share(Macro.text(macros), "")
        },
        Modifier.testTag("share macros"),
        leadingIcon = { Icon(painterResource(R.drawable.ic_share), null) },
    )
}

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

// --- The last functions ---

@Composable
private fun Functions(keys: List<Key>, onAction: (Action) -> Unit) {
    if (keys.isEmpty()) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        return Text(stringResource(R.string.no_functions), Modifier.widthIn(max = 240.dp).padding(16.dp), color)
    }
    for (key in keys) {
        Entry("last $key", { onAction(Action.Press(key)) }, { SmallFace(key.look.face, MaterialTheme.colorScheme.onSurface, 17.sp) }) {
            Text(nameOf(key.look))
        }
    }
}

/** In a list. The [face] gets a fixed size, because a menu asks what is in it for its size, which maths can't tell. */
@Composable
private fun Entry(tag: String, onTap: () -> Unit, face: @Composable () -> Unit, content: @Composable () -> Unit) = DropdownMenuItem(
    content,
    onTap,
    Modifier.testTag(tag),
    leadingIcon = { Box(Modifier.size(52.dp, 28.dp).clearAndSetSemantics { }, Alignment.Center) { face() } },
)
