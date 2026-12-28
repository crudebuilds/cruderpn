package org.stylorpn

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.stylorpn.core.Key

/**
 * A set of keys. [places] says how wide each place is, row by row, and [standard] which key is there at first.
 * The very first place always holds the key that switches to the functions and back, and is not listed.
 */
enum class Board(val places: List<List<Float>>, val standard: List<Key>) {
    MODERN(
        listOf(4, 5, 5, 5, 5).map(::even) + listOf(listOf(1f, 3f, 1f)),
        listOf(
            Key.X, Key.PAREN, Key.POW, Key.SQRT,
            Key.D7, Key.D8, Key.D9, Key.DIV, Key.BACK,
            Key.D4, Key.D5, Key.D6, Key.MUL, Key.PCT,
            Key.D1, Key.D2, Key.D3, Key.SUB, Key.NEG,
            Key.D0, Key.DOT, Key.APPROX, Key.ADD, Key.EQUALS,
            Key.SWAP, Key.ENTER, Key.SPACE,
        ),
    ),

    /** As on the classic RPN calculators: a wide Enter on the left above the digits, and the signs down the right. */
    CLASSIC(
        listOf(even(4), listOf(2f, 1f, 1f, 1f)) + List(4) { even(5) },
        listOf(
            Key.X, Key.PAREN, Key.POW, Key.SQRT,
            Key.ENTER, Key.NEG, Key.EEX, Key.BACK,
            Key.SWAP, Key.D7, Key.D8, Key.D9, Key.DIV,
            Key.APPROX, Key.D4, Key.D5, Key.D6, Key.MUL,
            Key.PCT, Key.D1, Key.D2, Key.D3, Key.SUB,
            Key.EQUALS, Key.D0, Key.DOT, Key.SPACE, Key.ADD,
        ),
    ),
    FUNCTIONS(
        listOf(4, 5, 5, 5, 5, 5).map(::even),
        listOf(
            Key.SIMPLIFY, Key.EXPAND, Key.FACTOR, Key.SOLVE,
            Key.DIFF, Key.INTEGRATE, Key.EQUATION, Key.Y, Key.EEX,
            Key.SQUARE, Key.INV, Key.ROOT, Key.ABS, Key.MOD,
            Key.PCT_ADD, Key.PCT_SUB, Key.PCT_CHANGE, Key.PCT_TOTAL, Key.ROUND2,
            Key.WHOLE, Key.FRACTION, Key.MIN, Key.MAX, Key.PI,
            Key.ROT, Key.OVER, Key.DUP, Key.CLEAR, Key.ENTER,
        ),
    ),
}

private fun even(places: Int) = List(places) { 1f }

/** Which board is in front, and which key is in which place on each of them. A board never has the same key twice. */
data class KeyLayout(val main: Board = Board.CLASSIC, private val keys: Map<Board, List<Key>> = Board.entries.associateWith { it.standard }) {
    operator fun get(board: Board): List<Key> = keys.getValue(board)

    /** Puts a key in a place. If it was elsewhere on the board, the two swap. */
    fun put(board: Board, key: Key, place: Int): KeyLayout {
        val now = this[board]
        return with(board, now.mapIndexed { i, k -> if (i == place) key else if (k == key) now[place] else k })
    }

    fun reset(board: Board) = with(board, board.standard)

    private fun with(board: Board, new: List<Key>) = copy(keys = keys + (board to new))

    /** The front board's name, then the keys of the boards that were arranged. The others follow the standard, even when an update changes it. */
    fun encode() = (listOf(main.name) + keys.filter { (board, k) -> k != board.standard }.map { (board, k) -> "$board=${k.joinToString(",")}" }).joinToString(";")

    companion object {
        /** A board that doesn't fit, for example after an update, goes back to the standard one. */
        fun decode(saved: String?): KeyLayout {
            val parts = saved?.split(';').orEmpty()
            return KeyLayout(
                listOf(Board.MODERN, Board.CLASSIC).find { it.name == parts.firstOrNull() } ?: Board.CLASSIC,
                Board.entries.associateWith { board ->
                    val names = parts.find { it.startsWith("$board=") }?.substringAfter('=')?.split(',').orEmpty()
                    val found = names.mapNotNull { n -> KEYS.keys.find { it.name == n } }.distinct()
                    if (found.size == board.standard.size && found.size == names.size) found else board.standard
                },
            )
        }

        /** Until version 0.3.1 every board was saved, arranged or not, and so was the one in front, chosen or not. */
        fun decodeOld(saved: String?): KeyLayout {
            val old = decode(saved)
            return KeyLayout(keys = Board.entries.associateWith { board ->
                val standardThen = board.standard.map { when (it) { Key.SPACE -> Key.PI; Key.PI -> Key.BACK; else -> it } }
                old[board].takeIf { it != standardThen } ?: board.standard
            })
        }
    }
}

// --- What the keys look like ---

enum class Tone { DIGIT, SIGN, FUNCTION, ENTER }

sealed interface Face {
    data class Sign(val text: String) : Face
    data class Word(@param:StringRes val text: Int) : Face
    data class Maths(val tex: String) : Face
    data class Icon(@param:DrawableRes val id: Int) : Face
}

/** What is on a key, and how it is read aloud if not by its face. */
class Look(val face: Face, @param:StringRes val name: Int? = null, val tone: Tone = Tone.FUNCTION)

private fun digit(n: Int) = Key.digit(n) to Look(Face.Sign("$n"), tone = Tone.DIGIT)
private fun sign(k: Key, @StringRes name: Int, text: String, tone: Tone = Tone.SIGN) = k to Look(Face.Sign(text), name, tone)
private fun maths(k: Key, @StringRes name: Int, tex: String) = k to Look(Face.Maths(tex), name)
private fun word(k: Key, @StringRes text: Int, @StringRes name: Int = text) = k to Look(Face.Word(text), name)
private fun icon(k: Key, @StringRes name: Int, @DrawableRes id: Int) = k to Look(Face.Icon(id), name)

/** Every key that can be on the pad. */
val KEYS: Map<Key, Look> = ((0..9).map(::digit) + listOf(
    sign(Key.DOT, R.string.key_point, ".", Tone.DIGIT),
    sign(Key.ADD, R.string.key_plus, "+"), sign(Key.SUB, R.string.key_minus, "−"), sign(Key.MUL, R.string.key_times, "×"), sign(Key.DIV, R.string.key_divide, "÷"),
    sign(Key.EQUALS, R.string.key_evaluate, "="),
    Key.ENTER to Look(Face.Word(R.string.enter), tone = Tone.ENTER),
    word(Key.SPACE, R.string.space), icon(Key.BACK, R.string.key_delete, R.drawable.ic_backspace), sign(Key.NEG, R.string.key_change_sign, "+/−", Tone.FUNCTION), maths(Key.APPROX, R.string.key_exact, "\\frac{1}{2}\\,.5"),
    maths(Key.PAREN, R.string.key_brackets, "(\\;)"), maths(Key.EEX, R.string.key_exponent, "10^{n}"),
    maths(Key.X, R.string.key_x, "x"), maths(Key.Y, R.string.key_y, "y"), maths(Key.PI, R.string.key_pi, "\\pi"),
    maths(Key.POW, R.string.key_power, "x^{y}"), maths(Key.SQUARE, R.string.key_square, "x^{2}"), maths(Key.SQRT, R.string.key_square_root, "\\sqrt{x}"), maths(Key.ROOT, R.string.key_root, "\\sqrt[y]{x}"),
    maths(Key.INV, R.string.key_inverse, "\\frac{1}{x}"), maths(Key.ABS, R.string.key_absolute, "|x|"),
    sign(Key.PCT, R.string.key_percent, "%", Tone.FUNCTION), sign(Key.PCT_ADD, R.string.key_add_percent, "+%", Tone.FUNCTION), sign(Key.PCT_SUB, R.string.key_take_percent, "−%", Tone.FUNCTION),
    sign(Key.PCT_CHANGE, R.string.key_percent_change, "Δ%", Tone.FUNCTION), word(Key.PCT_TOTAL, R.string.percent_of, R.string.key_percent_total), sign(Key.ROUND2, R.string.key_round, ".00", Tone.FUNCTION),
    word(Key.WHOLE, R.string.whole, R.string.key_whole), word(Key.FRACTION, R.string.fraction, R.string.key_fraction), word(Key.MOD, R.string.mod, R.string.key_remainder),
    word(Key.MIN, R.string.min, R.string.key_smaller), word(Key.MAX, R.string.max, R.string.key_larger),
    word(Key.SIMPLIFY, R.string.simplify), word(Key.EXPAND, R.string.expand), word(Key.FACTOR, R.string.factor), word(Key.SOLVE, R.string.solve),
    maths(Key.DIFF, R.string.key_derivative, "\\frac{d}{dx}"), maths(Key.INTEGRATE, R.string.key_integral, "\\int dx"), maths(Key.EQUATION, R.string.key_equation, "a=b"),
    icon(Key.SWAP, R.string.key_swap, R.drawable.ic_swap_vert), word(Key.DROP, R.string.key_drop), word(Key.DUP, R.string.copy, R.string.duplicate), word(Key.OVER, R.string.over), word(Key.ROT, R.string.rotate), word(Key.CLEAR, R.string.clear),
    icon(Key.UNDO, R.string.undo, R.drawable.ic_undo), icon(Key.REDO, R.string.redo, R.drawable.ic_redo),
    sign(Key.LEFT, R.string.key_left, "‹", Tone.FUNCTION), sign(Key.RIGHT, R.string.key_right, "›", Tone.FUNCTION),
)).toMap()
