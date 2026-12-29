package io.github.crudebuilds.cruderpn.state

import io.github.crudebuilds.cruderpn.core.Key
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A set of keys. [places] says how wide each place is, row by row, and [standard] which key is there at first.
 * The key that switches to the functions and back is always at the top left, and is not listed: it is the first one of a main board, and
 * beside the tabs above the functions.
 *
 * The number of places on a board must not change: a layout that someone arranged wouldn't fit any more.
 */
enum class Board(val places: List<List<Float>>, val standard: List<Key>) {
    /** As on the classic RPN calculators: a wide Enter on the left above the digits, and the signs down the right. */
    CLASSIC(
        listOf(even(4), listOf(2f, 1f, 1f, 1f)) + List(4) { even(5) },
        listOf(
            listOf(Key.X, Key.PAREN, Key.POW, Key.SQRT),
            listOf(Key.ENTER, Key.NEG, Key.CLEAR, Key.BACK),
            listOf(Key.SWAP, Key.D7, Key.D8, Key.D9, Key.DIV),
            listOf(Key.APPROX, Key.D4, Key.D5, Key.D6, Key.MUL),
            listOf(Key.PCT, Key.D1, Key.D2, Key.D3, Key.SUB),
            listOf(Key.EQUALS, Key.D0, Key.DOT, Key.SPACE, Key.ADD),
        ).flatten(),
    ),
    MODERN(
        listOf(4, 5, 5, 5, 5).map(::even) + listOf(listOf(1f, 3f, 1f)),
        listOf(
            listOf(Key.CLEAR, Key.PAREN, Key.POW, Key.SQRT),
            listOf(Key.D7, Key.D8, Key.D9, Key.DIV, Key.BACK),
            listOf(Key.D4, Key.D5, Key.D6, Key.MUL, Key.PCT),
            listOf(Key.D1, Key.D2, Key.D3, Key.SUB, Key.NEG),
            listOf(Key.D0, Key.DOT, Key.APPROX, Key.ADD, Key.EQUALS),
            listOf(Key.SWAP, Key.ENTER, Key.SPACE),
        ).flatten(),
    ),

    // The groups of functions. Their last row is the same, so that it is found without looking.
    SCIENCE(
        List(4) { even(5) },
        listOf(
            listOf(Key.SIN, Key.COS, Key.TAN, Key.PI, Key.ANGLE_UNIT),
            listOf(Key.ASIN, Key.ACOS, Key.ATAN, Key.EULER, Key.SQUARE),
            listOf(Key.LN, Key.EXP, Key.LOG, Key.TEN_POW, Key.INV),
            LAST_ROW,
        ).flatten(),
    ),
    ALGEBRA(
        List(4) { even(5) },
        listOf(
            listOf(Key.SIMPLIFY, Key.EXPAND, Key.FACTOR, Key.SOLVE, Key.EQUATION),
            listOf(Key.DIFF, Key.INTEGRATE, Key.X, Key.Y, Key.PAREN),
            listOf(Key.SQUARE, Key.POW, Key.SQRT, Key.ROOT, Key.INV),
            LAST_ROW,
        ).flatten(),
    ),
    NUMBERS(
        List(4) { even(5) },
        listOf(
            listOf(Key.PCT, Key.PCT_ADD, Key.PCT_SUB, Key.PCT_CHANGE, Key.PCT_TOTAL),
            listOf(Key.ROUND2, Key.WHOLE, Key.FRACTION, Key.ABS, Key.MOD),
            listOf(Key.MIN, Key.MAX, Key.SUM, Key.PRODUCT, Key.APPROX),
            LAST_ROW,
        ).flatten(),
    ),
    ;

    companion object {
        /** The boards that can be in front. */
        val MAIN = listOf(CLASSIC, MODERN)
        val FUNCTIONS = listOf(SCIENCE, ALGEBRA, NUMBERS)

        /** What the filter goes through: the functions in the order of their groups, then what else works on the stack. */
        val FILTERED: List<Key> = (FUNCTIONS.flatMap { it.standard } + Key.entries.filter { it.usesStack }).distinct() - Key.ENTER
    }
}

private fun even(places: Int) = List(places) { 1f }

private val LAST_ROW = listOf(Key.ROT, Key.OVER, Key.DUP, Key.EEX, Key.ENTER)

/** The keys below the paper. */
val PAPER_KEYS = listOf(Key.CLEAR, Key.BACK, Key.APPROX, Key.ENTER, Key.EQUALS)

/** Every key that can be put on a board. CANCEL is for the Escape key and the pen. */
val PLACEABLE_KEYS = Key.entries - Key.CANCEL

/**
 * Which board is in front, and which key is in which place on each of them. A board never has the same key twice.
 * [arranged] only has the boards that were changed, so that an update can still improve the others.
 */
@Serializable(with = KeyLayoutSerializer::class)
data class KeyLayout(val main: Board = Board.CLASSIC, private val arranged: Map<Board, List<Key>> = emptyMap()) {
    val changed: Map<Board, List<Key>> get() = arranged

    operator fun get(board: Board): List<Key> = arranged[board] ?: board.standard

    /** Puts a key in a place. If it was elsewhere on the board, the two swap. */
    fun put(board: Board, key: Key, place: Int): KeyLayout {
        val before = this[board]
        return with(
            board,
            before.mapIndexed { i, k ->
                if (i == place) {
                    key
                } else if (k == key) {
                    before[place]
                } else {
                    k
                }
            },
        )
    }

    fun reset(board: Board) = copy(arranged = arranged - board)

    /** The layout with these keys on [board], if they fit. */
    fun with(board: Board, keys: List<Key>): KeyLayout {
        val fits = keys.size == board.standard.size && keys.toSet().size == keys.size && PLACEABLE_KEYS.containsAll(keys)
        return if (fits && keys != board.standard) copy(arranged = arranged + (board to keys)) else reset(board)
    }
}

/** By name, because one key that a version doesn't know shouldn't cost more than the board it is on. */
@Serializable
private class SavedLayout(val main: String = Board.CLASSIC.name, val arranged: Map<String, List<String>> = emptyMap())

internal object KeyLayoutSerializer : KSerializer<KeyLayout> {
    override val descriptor = SavedLayout.serializer().descriptor

    override fun serialize(encoder: Encoder, value: KeyLayout) {
        val arranged = value.changed.entries.associate { (board, keys) -> board.name to keys.map { it.name } }
        encoder.encodeSerializableValue(SavedLayout.serializer(), SavedLayout(value.main.name, arranged))
    }

    override fun deserialize(decoder: Decoder): KeyLayout {
        val saved = decoder.decodeSerializableValue(SavedLayout.serializer())
        return keyLayout(saved.main, saved.arranged)
    }
}

/** A board that doesn't fit, or isn't known, goes back to the standard one. */
private fun keyLayout(main: String, arranged: Map<String, List<String>>): KeyLayout {
    val start = KeyLayout(Board.MAIN.find { it.name == main } ?: Board.CLASSIC)
    return Board.entries.fold(start) { layout, board ->
        val names = arranged[board.name] ?: return@fold layout
        val keys = names.mapNotNull { name -> Key.entries.find { it.name == name } }
        if (keys.size == names.size) layout.with(board, keys) else layout
    }
}
