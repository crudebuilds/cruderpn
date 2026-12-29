package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.AppState
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Notice
import io.github.crudebuilds.cruderpn.state.Page

/** Takes the place of the stack while a macro is being edited: its keys, and what they would do to the stack. */
@Composable
fun MacroPanel(state: AppState, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    val cursor = state.macroCursor ?: return
    val macro = state.macros.first()
    BackHandler { onAction(Action.Open(Page.CALCULATOR)) }
    Column(modifier) {
        Title(macro.name, onAction)
        val scroll = rememberScrollState()
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .scrollbar(scroll.scrollIndicatorState)
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            if (macro.keys.isEmpty()) {
                Text(stringResource(R.string.macro_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Keys(macro.keys, cursor) { onAction(Action.MoveMacroCursor(it)) }
            }
        }
        Effect(state.session, state.preview, state.settings.redNegatives)
        MoreKeys(state, onAction)
    }
}

@Composable
private fun Title(name: String, onAction: (Action) -> Unit) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        val rename = stringResource(R.string.macro_rename)
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = rename) { renaming = true }
                .testTag("macro name")
                .padding(horizontal = 12.dp, vertical = 8.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically,
        ) {
            val title = name.ifEmpty { stringResource(R.string.macro_untitled) }
            val style = MaterialTheme.typography.titleLarge
            Text(title, Modifier.weight(1f, fill = false), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(painterResource(R.drawable.ic_edit), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton({ onAction(Action.DeleteMacro) }) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.remove)) }
        Button({ onAction(Action.Open(Page.CALCULATOR)) }) { Text(stringResource(R.string.done)) }
    }
    if (renaming) {
        Rename(name, { renaming = false }) {
            renaming = false
            onAction(Action.NameMacro(it))
        }
    }
}

@Composable
private fun Rename(before: String, onCancel: () -> Unit, onName: (String) -> Unit) {
    val name = rememberTextFieldState(before)
    val focus = remember { FocusRequester() }
    val done = { onName(name.text.trim().toString()) }
    AlertDialog(
        onCancel,
        confirmButton = { TextButton(done, Modifier.testTag("name done")) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.macro_name)) },
        text = {
            OutlinedTextField(
                name,
                Modifier.focusRequester(focus).testTag("name field"),
                inputTransformation = atMost(MAX_NAME),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                onKeyboardAction = { done() },
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
    )
}

private const val MAX_NAME = 20

/** The keys in their order. Tap one to put the cursor behind it, and again to put it before it. */
@Composable
private fun Keys(keys: List<Key>, cursor: Int, onCursor: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val sight = remember { BringIntoViewRequester() }
    LaunchedEffect(keys, cursor) { sight.bringIntoView() }
    FlowRow(
        Modifier.fillMaxWidth().testTag("macro keys"),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (i in 0..keys.size) {
            val here = if (i ==
                cursor
            ) {
                Modifier.bringIntoViewRequester(sight).background(colors.primary).testTag("macro cursor")
            } else {
                Modifier
            }
            Box(Modifier.width(3.dp).height(40.dp).then(here))
            val key = keys.getOrNull(i) ?: break
            val name = nameOf(key.look)
            Box(
                Modifier
                    .height(40.dp)
                    .widthIn(min = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerHigh)
                    .clickable(onClickLabel = stringResource(R.string.macro_cursor)) { onCursor(if (cursor == i + 1) i else i + 1) }
                    .testTag("step $i")
                    .semantics { contentDescription = name }
                    .padding(horizontal = 10.dp),
                Alignment.Center,
            ) { SmallFace(key.look.face, colors.onSurface, 17.sp) }
        }
    }
}

/** The stack before and after. */
@Composable
private fun Effect(before: Session, after: Session?, redNegatives: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f).testTag("before")) {
            Caption(R.string.macro_now)
            Top(before, redNegatives)
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.outlineVariant))
        Column(Modifier.weight(1f).testTag("after")) {
            Caption(R.string.macro_after)
            val error = after?.error
            when {
                after == null -> CircularProgressIndicator(Modifier.padding(8.dp).width(24.dp).height(24.dp), strokeWidth = 3.dp)
                error != null -> Text(wordsFor(Notice.Problem(error)), color = colors.error, fontSize = 15.sp)
                else -> Top(after, redNegatives)
            }
        }
    }
}

@Composable
private fun Caption(text: Int) =
    Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)

/** The lowest levels, and the line below them if something is typed. */
@Composable
private fun ColumnScope.Top(session: Session, redNegatives: Boolean) {
    val (stack, entry) = session.now
    val typing = entry.text.isNotEmpty() && entry.level == null
    if (stack.isEmpty() && !typing) return Caption(R.string.macro_empty_result)
    val shown = stack.takeLast(if (typing) 1 else 2)
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Bottom, Alignment.End) {
        if (stack.size >
            shown.size
        ) {
            Text("+${stack.size - shown.size}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        for (value in shown) MathText(Write.tex(value), Format.show(value), 20.sp, colorOf(value, redNegatives), Modifier.fillMaxWidth())
        if (typing) Text(Format.pretty(entry.text) + "_", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp, maxLines = 1)
    }
}

/** Keys that are on no board, and Backspace. */
@Composable
private fun MoreKeys(state: AppState, onAction: (Action) -> Unit) {
    val layout = state.settings.layout
    val more = Macro.KEYS - (listOf(layout.main) + Board.FUNCTIONS).flatMap { layout[it] }.toSet() + Key.BACK
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = 6,
        maxLines = 2,
    ) {
        for (key in more) RecordingKey(key, onAction, Modifier.weight(1f).height(44.dp).testTag("more $key"))
    }
}
