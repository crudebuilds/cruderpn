package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Board

private const val COLUMNS = 5

/** While the phone's keyboard is there, few rows fit. They stay easy to hit, and the others are a scroll away. */
private val HEIGHTS = 46.dp..68.dp

/** The functions of all groups, and a field that leaves those that match. */
@Composable
fun FilteredKeys(session: Session, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    val text = rememberTextFieldState()
    val found = matching(text.text.toString(), Board.FILTERED.associateWith { wordsOf(it) })
    BackHandler { onAction(Action.Filter(false)) }
    BoxWithConstraints(modifier.padding(start = GAP, top = GAP, bottom = GAP)) {
        val height = ((maxHeight + GAP) / COLUMNS - GAP).coerceIn(HEIGHTS)
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            KeyRow(Modifier.height(height).padding(end = GAP)) {
                FunctionsKey(open = true, { onAction(Action.SwitchFunctions) }, Modifier.weight(1f))
                FilterField(
                    text,
                    onDone = { found.singleOrNull()?.let { onAction(Action.Tap(it)) } ?: it() },
                    onEnd = { onAction(Action.Filter(false)) },
                    Modifier.weight(COLUMNS - 1f).fillMaxHeight(),
                )
            }
            if (found.isEmpty()) {
                Text(
                    stringResource(R.string.filter_none),
                    Modifier.padding(16.dp),
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Rows(scrolls = true) {
                for (row in found.chunked(COLUMNS)) {
                    KeyRow(Modifier.height(height)) {
                        for (key in row) WorkingKey(key, lookOf(key, session), onAction, Modifier.weight(1f))
                        if (row.size < COLUMNS) Spacer(Modifier.weight(COLUMNS - row.size.toFloat()))
                    }
                }
            }
        }
    }
}

/** What the filter looks at: the name, the sign and what others call it. */
@Composable
private fun wordsOf(key: Key): String {
    val face = when (val face = key.look.face) {
        is Face.Sign -> face.text
        is Face.Word -> stringResource(face.text)
        is Face.Maths, is Face.Icon -> ""
    }
    return "${nameOf(key.look)} $face ${key.otherNames}"
}

/** The keys with a word that begins with [text], or, if there are none, those that have it anywhere. */
private fun matching(text: String, words: Map<Key, String>): Collection<Key> {
    val wanted = text.trim()
    val begin = words.filterValues { all -> all.split(' ').any { it.startsWith(wanted, ignoreCase = true) } }
    return begin.ifEmpty { words.filterValues { it.contains(wanted, ignoreCase = true) } }.keys
}

@Composable
private fun FilterField(text: TextFieldState, onDone: (byDefault: () -> Unit) -> Unit, onEnd: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        text,
        modifier.focusRequester(focus).testTag("filter field"),
        textStyle = MaterialTheme.typography.titleMedium.copy(colors.onSurface),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        onKeyboardAction = { onDone(it) },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.primary),
        decorator = { field ->
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(colors.surfaceContainerHigh).padding(start = 14.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_search), null, tint = colors.onSurfaceVariant)
                Box(Modifier.weight(1f)) {
                    if (text.text.isEmpty()) Text(stringResource(R.string.filter), color = colors.onSurfaceVariant, maxLines = 1)
                    field()
                }
                IconButton(onEnd) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.filter_end)) }
            }
        },
    )
}
