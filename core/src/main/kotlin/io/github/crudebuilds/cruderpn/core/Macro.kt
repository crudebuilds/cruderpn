package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Problem
import kotlinx.serialization.Serializable

/** Keys that are pressed together, see [Calculator.run]. It is saved, with the keys by name. */
@Serializable
data class Macro(val name: String = "", val keys: List<Key> = emptyList()) {
    private val line get() = (if (name.isEmpty()) "" else name.replace(SPACE, " ") + ": ") + keys.joinToString(" ") { it.word }

    companion object {
        const val MAX_NAME = 20

        /**
         * Undo would undo what came before the macro. The angle unit would be the other one every second time. The rest only move the
         * cursor or take back what the macro itself has typed.
         */
        val KEYS = Key.entries - setOf(Key.UNDO, Key.REDO, Key.ANGLE_UNIT, Key.CANCEL, Key.LEFT, Key.RIGHT, Key.BACK)

        /** It is how the text is recognised, so it has to stay, in any language. */
        private const val HEAD = "CrudeRPN macros:"

        /** Hundreds of them. More would only make the list of them slow. */
        private const val MAX_LENGTH = 20_000

        /** To keep or to pass on, a line for each. */
        fun text(macros: List<Macro>): String = (listOf(HEAD, "") + macros.map { it.line }).joinToString("\n")

        /** Reads what [text] writes, or gives null if it is something else. Throws a [CalcError] if a line has been spoilt. */
        fun read(text: String): List<Macro>? {
            val lines = text.lines().map(String::trim)
            val at = lines.indexOf(HEAD)
            if (at < 0) return null
            if (text.length > MAX_LENGTH) throw CalcError(Problem.UNREADABLE_MACROS)
            return lines.drop(at + 1).filter { it.isNotEmpty() }.map(::macro)
        }

        /** No key has a colon, but a name may. */
        private fun macro(line: String): Macro {
            val (name, keys) = line.lastIndexOf(':').let { line.take(it.coerceAtLeast(0)).trim() to line.drop(it + 1).trim() }
            return Macro(
                name.take(MAX_NAME),
                keys.split(SPACE).map { BY_NAME[it.uppercase()] ?: throw CalcError(Problem.UNREADABLE_MACROS) },
            )
        }

        private val SPACE = Regex("\\s+")

        /** The names are those that are saved, but for the digits. */
        private val Key.word get() = if (this in Key.D0..Key.D9) name.drop(1) else name

        private val BY_NAME = KEYS.associateBy { it.word }

        /** Keys that write something on the line. */
        internal val WRITING = (0..9).map(Key::digit) + listOf(Key.DOT, Key.EEX, Key.X, Key.Y, Key.PAREN)
    }
}
