package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.AppState
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.PAPER_KEYS
import io.github.crudebuilds.cruderpn.state.Page

/** Between two keys. */
val GAP = 6.dp

/** So high a key has to be. Where a board doesn't fit with that, it scrolls. */
private val LOWEST = 36.dp

/** The board that is in front. While the keys are being arranged they show their places, and in the macro editor they are written down. */
@Composable
fun KeyPad(state: AppState, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    val keys = state.settings.layout[state.board]
    val rows = state.board.places
    BoxWithConstraints(modifier.padding(start = GAP, top = GAP, bottom = GAP)) {
        val fitting = (maxHeight + GAP) / (rows.size + if (state.functions) 1 else 0) - GAP
        val height = maxOf(fitting, LOWEST)
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            if (state.functions) Head(state, onAction, Modifier.height(height).padding(end = GAP))
            var place = 0
            Rows(scrolls = height > fitting) {
                rows.forEachIndexed { row, widths ->
                    KeyRow(Modifier.height(height)) {
                        if (row == 0 && !state.functions) {
                            FunctionsKey(open = false, { onAction(Action.SwitchFunctions) }, Modifier.weight(1f))
                        }
                        for (width in widths) {
                            val at = place++
                            val key = keys[at]
                            when (state.page) {
                                Page.ARRANGE_KEYS -> Place(
                                    key,
                                    picked = state.picked == key,
                                    onKey = { onAction(Action.Place(it, at)) },
                                    onTap = { onAction(Action.TapPlace(at)) },
                                    Modifier.weight(width),
                                )
                                Page.EDIT_MACRO -> RecordingKey(key, onAction, Modifier.weight(width).testTag("key $key"))
                                else -> WorkingKey(key, onAction, Modifier.weight(width), look = lookOf(key, state.session.degrees))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Keys below each other, which only scroll where they have to, because a key that scrolls takes a moving finger for a scroll.
 * They reach to the edge, where the bar has its place beside them.
 */
@Composable
fun Rows(scrolls: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val modifier = if (scrolls) Modifier.scrollbar(scroll.scrollIndicatorState).verticalScroll(scroll) else Modifier
    Column(modifier.padding(end = GAP), Arrangement.spacedBy(GAP), content = content)
}

/** Above the functions: the way back, the tabs of their groups, and the filter. */
@Composable
private fun Head(state: AppState, onAction: (Action) -> Unit, modifier: Modifier) = KeyRow(modifier) {
    val canFilter = state.page == Page.CALCULATOR
    FunctionsKey(open = true, { onAction(Action.SwitchFunctions) }, Modifier.weight(1f))
    Groups(state.group, { onAction(Action.ShowGroup(it)) }, Modifier.weight(if (canFilter) 3f else 4f))
    if (canFilter) {
        KeyButton(FILTER_LOOK, Modifier.weight(1f).testTag("filter")) { press, _ ->
            tapOrDrag(null, "", press) { onAction(Action.Filter(true)) }
        }
    }
}

fun lookOf(key: Key, degrees: Boolean) = if (key == Key.ANGLE_UNIT && !degrees) RADIANS_LOOK else key.look

/** The tabs of the groups of functions. */
@Composable
private fun Groups(shown: Board, onShow: (Board) -> Unit, modifier: Modifier) = SingleChoiceSegmentedButtonRow(modifier.fillMaxHeight()) {
    val haptic = LocalHapticFeedback.current
    Board.FUNCTIONS.forEachIndexed { i, group ->
        val name = stringResource(spokenWordsFor(group))
        SegmentedButton(
            group == shown,
            {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onShow(group)
            },
            SegmentedButtonDefaults.itemShape(i, Board.FUNCTIONS.size, RoundedCornerShape(20.dp)),
            Modifier.fillMaxHeight().testTag("group $group"),
            contentPadding = PaddingValues(horizontal = 4.dp),
            icon = { },
        ) { Text(stringResource(wordsFor(group)), Modifier.semantics { contentDescription = name }, maxLines = 1, softWrap = false) }
    }
}

/** The few keys that are kept at hand below the paper. */
@Composable
fun PaperKeys(onAction: (Action) -> Unit, modifier: Modifier = Modifier) = KeyRow(modifier.padding(GAP)) {
    for (key in PAPER_KEYS) {
        WorkingKey(key, onAction, Modifier.weight(if (key == Key.ENTER) 1.5f else 1f), Action.Press(key))
    }
}

@Composable
fun KeyRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(GAP), content = content)

@Composable
fun FunctionsKey(open: Boolean, onTap: () -> Unit, modifier: Modifier) =
    KeyButton(if (open) FUNCTIONS_OPEN_LOOK else FUNCTIONS_LOOK, modifier.testTag("functions")) { press, _ ->
        tapOrDrag(null, "", press, onTap = onTap)
    }

/** A key that goes into the macro being edited, if it can be in one. Backspace takes the last one away. */
@Composable
fun RecordingKey(key: Key, onAction: (Action) -> Unit, modifier: Modifier) {
    val usable = key in Macro.KEYS || key == Key.BACK
    KeyButton(key.look, modifier.alpha(if (usable) 1f else .3f)) { press, _ ->
        if (usable) tapOrDrag(null, "", press) { onAction(Action.Record(key)) } else semantics { disabled() }
    }
}

/** A key that also accepts a stack level, and can be dropped on one itself. Some do more when they are held. */
@Composable
fun WorkingKey(key: Key, onAction: (Action) -> Unit, modifier: Modifier, tap: Action = Action.Tap(key), look: Look = key.look) {
    var hover by remember { mutableStateOf(false) }
    val held = key.held
    val hold = held?.let { Hold(nameOf(it.look), { onAction(Action.Hold(it)) }, { yes -> onAction(Action.LetGo(yes)) }) }
    KeyButton(look, modifier.testTag("key $key"), hover, hint = (held?.look?.face as? Face.Sign)?.text) { press, name ->
        dropTarget({ d -> (d as? Dragged.Level)?.takeIf { key.usesStack } }, { hover = it }) { onAction(Action.PressAt(it.level, key)) }
            .tapOrDrag(Dragged.OfKey(key).takeIf { key.usesStack }, name, press, hold = hold) { onAction(tap) }
    }
}

/** A place on the pad while the keys are being arranged. Drop a key here, or tap one key and then another. */
@Composable
private fun Place(key: Key, picked: Boolean, onKey: (Key) -> Unit, onTap: () -> Unit, modifier: Modifier) {
    var hover by remember { mutableStateOf(false) }
    KeyButton(key.look, modifier.testTag("place $key"), marked = hover || picked) { press, name ->
        dropTarget({ it as? Dragged.OfKey }, { hover = it }) { onKey(it.key) }
            .tapOrDrag(Dragged.OfKey(key), name, press, onTap = onTap)
    }
}
