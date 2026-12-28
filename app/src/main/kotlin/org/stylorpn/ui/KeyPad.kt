package org.stylorpn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.stylorpn.core.Key
import org.stylorpn.state.Action
import org.stylorpn.state.AppState
import org.stylorpn.state.Dragged
import org.stylorpn.state.PAPER_KEYS
import org.stylorpn.state.Page

private val GAP = 6.dp

/** The board that is in front. While the keys are being arranged, they show their places instead of working. */
@Composable
fun KeyPad(state: AppState, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    val keys = state.settings.layout[state.board]
    val arranging = state.page == Page.ARRANGE_KEYS
    var place = 0
    Column(modifier.padding(GAP), Arrangement.spacedBy(GAP)) {
        state.board.places.forEachIndexed { row, widths ->
            KeyRow(Modifier.weight(1f)) {
                if (row == 0) FunctionsKey(state.functions, { onAction(Action.SwitchFunctions) }, Modifier.weight(1f))
                for (width in widths) {
                    val at = place++
                    val key = keys[at]
                    if (arranging) {
                        Place(
                            key,
                            picked = state.picked == key,
                            onKey = { onAction(Action.Place(it, at)) },
                            onTap = { onAction(Action.TapPlace(at)) },
                            Modifier.weight(width),
                        )
                    } else {
                        WorkingKey(key, onAction, Action.Tap(key), Modifier.weight(width))
                    }
                }
            }
        }
    }
}

/** The few keys that are kept at hand below the paper. */
@Composable
fun PaperKeys(onAction: (Action) -> Unit, modifier: Modifier = Modifier) = KeyRow(modifier.padding(GAP)) {
    for (key in PAPER_KEYS) {
        WorkingKey(key, onAction, Action.Press(key), Modifier.weight(if (key == Key.ENTER) 1.5f else 1f))
    }
}

@Composable
private fun KeyRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(GAP), content = content)

@Composable
private fun FunctionsKey(open: Boolean, onTap: () -> Unit, modifier: Modifier) =
    KeyButton(if (open) FUNCTIONS_OPEN_LOOK else FUNCTIONS_LOOK, modifier.testTag("functions")) { press, _ ->
        tapOrDrag(null, "", press, onTap = onTap)
    }

/** A key that also accepts a stack level, and can be dropped on one itself. */
@Composable
private fun WorkingKey(key: Key, onAction: (Action) -> Unit, tap: Action, modifier: Modifier) {
    var hover by remember { mutableStateOf(false) }
    KeyButton(key.look, modifier.testTag("key $key"), hover) { press, name ->
        dropTarget({ d -> (d as? Dragged.Level)?.takeIf { key.usesStack } }, { hover = it }) { onAction(Action.PressAt(it.level, key)) }
            .tapOrDrag(Dragged.OfKey(key).takeIf { key.usesStack }, name, press) { onAction(tap) }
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
