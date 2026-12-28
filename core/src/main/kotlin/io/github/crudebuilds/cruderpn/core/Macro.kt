package io.github.crudebuilds.cruderpn.core

import kotlinx.serialization.Serializable

/** Keys that are pressed together, see [Calculator.run]. It is saved, with the keys by name. */
@Serializable
data class Macro(val name: String = "", val keys: List<Key> = emptyList()) {
    companion object {
        /** Undo would undo what came before the macro, and the others only move the cursor or take back what the macro itself has typed. */
        val KEYS = Key.entries - setOf(Key.UNDO, Key.REDO, Key.CANCEL, Key.LEFT, Key.RIGHT, Key.BACK)

        /** Keys that write something on the line. */
        internal val WRITING = (0..9).map(Key::digit) + listOf(Key.DOT, Key.EEX, Key.X, Key.Y, Key.PAREN)
    }
}
