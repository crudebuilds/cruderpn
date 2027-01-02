package io.github.crudebuilds.cruderpn

import android.view.KeyEvent
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.AppState
import io.github.crudebuilds.cruderpn.state.Page

/** The key that a press on a real keyboard stands for, or null if it means nothing to the calculator. */
fun keyFor(event: KeyEvent): Key? {
    if (event.isCtrlPressed && event.keyCode == KeyEvent.KEYCODE_Z) return if (event.isShiftPressed) Key.REDO else Key.UNDO
    if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return null
    return when (event.keyCode) {
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Key.ENTER
        KeyEvent.KEYCODE_DEL -> Key.BACK
        KeyEvent.KEYCODE_FORWARD_DEL -> Key.CLEAR
        KeyEvent.KEYCODE_ESCAPE -> Key.CANCEL
        KeyEvent.KEYCODE_DPAD_LEFT -> Key.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> Key.RIGHT
        else -> CHARACTERS[event.unicodeChar.toChar()]
    }
}

/** What a key on a hardware keyboard does on this page, or null if the page has its own use for it. */
internal fun actionFor(key: Key, state: AppState): Action? = when (state.page) {
    // While the filter is open, the letters are for its field.
    Page.CALCULATOR -> when {
        state.filtering -> Action.Filter(false).takeIf { key == Key.CANCEL }
        state.session.regular && key == Key.WORK_OUT -> Action.Press(Key.ENTER)
        // Those who type 2 + 3 with spaces don't mean the last result. The cursor stays where it is.
        state.session.regular && key == Key.SPACE -> Action.MoveCursor(state.session.now.entry.cursor)
        else -> Action.Press(key)
    }
    Page.EDIT_MACRO -> {
        val cursor = state.macroCursor ?: 0
        when (key) {
            Key.LEFT -> Action.MoveMacroCursor(cursor - 1)
            Key.RIGHT -> Action.MoveMacroCursor(cursor + 1)
            Key.CANCEL -> Action.Open(Page.CALCULATOR)
            else -> Action.Record(key)
        }
    }
    else -> null
}

private val CHARACTERS = (0..9).associate { '0' + it to Key.digit(it) } + mapOf(
    ' ' to Key.SPACE,
    '.' to Key.DOT,
    ',' to Key.DOT,
    '+' to Key.ADD,
    '-' to Key.SUB,
    '*' to Key.MUL,
    '/' to Key.DIV,
    '^' to Key.POW,
    '%' to Key.PCT,
    '=' to Key.WORK_OUT,
    '(' to Key.PAREN,
    ')' to Key.PAREN,
    'e' to Key.EEX,
    'E' to Key.EEX,
    'x' to Key.X,
    'y' to Key.Y,
    'p' to Key.PI,
    'r' to Key.SQRT,
    's' to Key.SWAP,
    'u' to Key.UNDO,
)
