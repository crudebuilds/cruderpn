package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.pen.Ink
import io.github.crudebuilds.cruderpn.pen.InkState
import io.github.crudebuilds.cruderpn.pen.PenActions
import io.github.crudebuilds.cruderpn.pen.ignoreHand
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.AppState
import io.github.crudebuilds.cruderpn.state.Menu
import io.github.crudebuilds.cruderpn.state.Notice
import io.github.crudebuilds.cruderpn.state.Page

/** The stack on top, the keys or the paper below; side by side if the screen is wide. */
@Composable
fun CalculatorPage(state: AppState, onAction: (Action) -> Unit) = // The phone's keyboard makes less room, but no other arrangement.
    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime)),
        Alignment.TopCenter,
    ) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize().imePadding()) {
                Desk(state, onAction, Modifier.weight(1f).fillMaxHeight())
                Input(state, onAction, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            // On a small phone the keys keep their size and the stack gets less.
            val keys = if (maxHeight < 640.dp) .52f else .5f
            Column(Modifier.widthIn(max = 640.dp).fillMaxSize().imePadding()) {
                Desk(state, onAction, Modifier.weight(1 - keys).fillMaxWidth())
                Input(state, onAction, Modifier.weight(keys).fillMaxWidth())
            }
        }
    }

/** Everything but the keys. */
@Composable
private fun Desk(state: AppState, onAction: (Action) -> Unit, modifier: Modifier) {
    if (state.page == Page.ARRANGE_KEYS) {
        val onBoard = state.settings.layout[state.board]
        return ArrangePanel(
            onBoard,
            state.picked,
            onPick = { onAction(Action.Pick(it)) },
            onReset = { onAction(Action.ResetBoard) },
            onDone = { onAction(Action.Open(Page.CALCULATOR)) },
            modifier,
        )
    }
    if (state.page == Page.EDIT_MACRO) return MacroPanel(state, onAction, modifier)
    val now = state.session.now
    val focused = now.entry.level != null || now.selected != null
    val leave = { onAction(Action.Select(null)) }
    Column(if (focused) modifier.onTapBeside(leave) else modifier) {
        BackHandler(focused, leave)
        StackPanel(
            now,
            state.settings.redNegatives,
            state.held,
            state.aim,
            state.menu as? Menu.Combine,
            onAction,
            Modifier.weight(1f).fillMaxWidth(),
        )
        if (state.held != null) {
            ResultLine(state.held, now.entry, state.preview)
        } else {
            // The line stays below, because a drop target has to be there all the time.
            Box {
                EntryLine(
                    now.entry,
                    state.notice,
                    state.busy,
                    onCursor = { onAction(Action.MoveCursor(it)) },
                    onEdit = { onAction(Action.Edit(it)) },
                    onClear = { onAction(Action.ClearLine) },
                )
                if (state.aim != null) {
                    // What is tall, such as a fraction, reaches over the stack.
                    AimLine(state.aim, now, state.preview, Modifier.matchParentSize().wrapContentHeight(Alignment.Bottom, unbounded = true))
                }
            }
        }
        ToolBar(state, onAction)
    }
}

/** Where nothing else answers to a tap. */
@Composable
private fun Modifier.onTapBeside(onTap: () -> Unit): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    return pointerInput(Unit) { detectTapGestures { currentOnTap() } }
}

@Composable
private fun Input(state: AppState, onAction: (Action) -> Unit, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val typing by rememberUpdatedState(state.typing)
    val currentOnAction by rememberUpdatedState(onAction)
    val ink = remember { InkState(penActions({ typing }, { currentOnAction(it) }), scope) }
    when {
        state.page != Page.CALCULATOR -> KeyPad(state, onAction, modifier)
        state.paper -> Column(modifier) {
            Paper(ink, state.settings.fingerWrites, Modifier.weight(1f).fillMaxWidth())
            PaperKeys(onAction, Modifier.height(74.dp))
        }
        state.functions && state.filtering -> FilteredKeys(state.session.degrees, onAction, modifier.ignoreHand())
        else -> KeyPad(state, onAction, modifier.ignoreHand())
    }
}

private fun penActions(isTyping: () -> Boolean, onAction: (Action) -> Unit) = object : PenActions {
    override val typing get() = isTyping()

    override fun write(ink: Ink) = onAction(Action.Write(ink))

    override fun press(key: Key) = onAction(Action.Press(key))

    override fun unreadable() = onAction(Action.Say(Notice.UnreadablePen))
}
