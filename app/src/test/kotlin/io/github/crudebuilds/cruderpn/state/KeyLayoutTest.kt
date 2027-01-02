package io.github.crudebuilds.cruderpn.state

import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyLayoutTest {
    @Spec("KEY-1")
    @Test
    fun `every board is full, and has no key twice`() {
        for (board in Board.entries) {
            assertEquals("$board", board.places.sumOf { it.size }, board.standard.size)
            assertEquals("$board", board.standard.size, board.standard.toSet().size)
            assertEquals("$board", emptySet<Key>(), board.standard.toSet() - PLACEABLE_KEYS.toSet())
        }
        for (board in Board.MAIN) {
            assertEquals(
                "$board",
                emptySet<Key>(),
                setOf(Key.ENTER, Key.SPACE, Key.CLEAR, Key.BACK) - board.standard.toSet(),
            )
        }
    }

    @Spec("KEY-8")
    @Test
    fun `the groups of functions end alike, and leave no key out`() {
        assertEquals(1, Board.FUNCTIONS.map { it.standard.takeLast(5) }.distinct().size)
        val within = (listOf(Board.CLASSIC) + Board.FUNCTIONS).flatMap { it.standard }.toSet()
        val elsewhere = setOf(Key.EQUALS_SIGN, Key.LEFT, Key.RIGHT, Key.UNDO, Key.REDO, Key.DROP)
        assertEquals(elsewhere, OFFERED_KEYS.toSet() - within)
    }

    @Spec("CALC-14")
    @Test
    fun `keys of earlier versions aren't offered, but stay where they are`() {
        val retired = setOf(Key.EQUALS, Key.APPROX)
        assertEquals(retired, PLACEABLE_KEYS.toSet() - OFFERED_KEYS.toSet())
        assertEquals(emptySet<Key>(), Board.FILTERED.intersect(retired))
        for (key in retired) {
            val layout = KeyLayout().put(Board.CLASSIC, key, 0)
            assertEquals(layout, Json.decodeFromString<KeyLayout>(Json.encodeToString(layout)))
        }
    }

    /** Someone who arranged a board has a list of keys of this length on their phone. */
    @Spec("KEY-5")
    @Test
    fun `boards keep their size`() = assertEquals(listOf(28, 27, 20, 20, 20), Board.entries.map { it.standard.size })

    @Spec("KEY-2")
    @Test
    fun `a key from the board swaps, another one replaces`() {
        val swapped = KeyLayout().put(Board.CLASSIC, Key.SQRT, 0)
        assertEquals(listOf(Key.SQRT, Key.PAREN, Key.POW, Key.X), swapped[Board.CLASSIC].take(4))
        val replaced = swapped.put(Board.CLASSIC, Key.SQUARE, 0)
        assertEquals(listOf(Key.SQUARE, Key.PAREN, Key.POW, Key.X), replaced[Board.CLASSIC].take(4))
        assertEquals(setOf(Board.CLASSIC), replaced.changed.keys)
        assertEquals(KeyLayout(), replaced.reset(Board.CLASSIC))
        // Arranging it back is the same as never having touched it.
        assertEquals(KeyLayout(), swapped.put(Board.CLASSIC, Key.X, 0))
    }

    @Spec("KEY-5", "GEN-5")
    @Test
    fun `layouts are saved by name, and only what was arranged`() {
        assertEquals("{}", Json.encodeToString(KeyLayout()))
        val layout = KeyLayout(Board.MODERN).put(Board.MODERN, Key.SQUARE, 0)
        val saved = Json.encodeToString(layout)
        assertEquals("""{"main":"MODERN","arranged":{"MODERN":["SQUARE","PAREN"""", saved.take(55))
        assertEquals(layout, Json.decodeFromString<KeyLayout>(saved))
        // A board that can't be used goes back to its standard. The rest stays.
        for (damage in listOf("\"PAREN\"" to "\"SQUARE\"", "\"PAREN\"" to "\"NEW\"", "\"PAREN\"," to "")) {
            assertEquals(KeyLayout(Board.MODERN), Json.decodeFromString<KeyLayout>(saved.replace(damage.first, damage.second)))
        }
        assertEquals(
            layout.copy(main = Board.CLASSIC),
            Json.decodeFromString<KeyLayout>(saved.replace("\"main\":\"MODERN\"", "\"main\":\"NEW\"")),
        )
    }
}
