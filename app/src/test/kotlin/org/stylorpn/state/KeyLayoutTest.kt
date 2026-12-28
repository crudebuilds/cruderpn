package org.stylorpn.state

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import org.stylorpn.core.Key
import org.stylorpn.core.Spec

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

    /** Someone who arranged a board has a list of keys of this length on their phone. */
    @Spec("KEY-5")
    @Test
    fun `boards keep their size`() = assertEquals(listOf(28, 27, 29), Board.entries.map { it.standard.size })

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

    @Spec("KEY-5", "GEN-5")
    @Test
    fun `layouts from old versions`() {
        // What version 0.3.1 saved as soon as any setting was changed.
        val then = "MODERN;" +
            "MODERN=X,PAREN,POW,SQRT,D7,D8,D9,DIV,BACK,D4,D5,D6,MUL,PCT,D1,D2,D3,SUB,NEG,D0,DOT,APPROX,ADD,EQUALS,SWAP,ENTER,PI;" +
            "CLASSIC=X,PAREN,POW,SQRT,ENTER,NEG,EEX,BACK,SWAP,D7,D8,D9,DIV,APPROX,D4,D5,D6,MUL,PCT,D1,D2,D3,SUB,EQUALS,D0,DOT,PI,ADD;" +
            "FUNCTIONS=SIMPLIFY,EXPAND,FACTOR,SOLVE,DIFF,INTEGRATE,EQUATION,Y,EEX,SQUARE,INV,ROOT,ABS,MOD," +
            "PCT_ADD,PCT_SUB,PCT_CHANGE,PCT_TOTAL,ROUND2,WHOLE,FRACTION,MIN,MAX,BACK,ROT,OVER,DUP,CLEAR,ENTER"
        assertEquals(KeyLayout(), readFirstLayout(then))
        val arranged = readFirstLayout(then.replace("DUP,CLEAR", "CLEAR,DUP"))
        assertEquals(listOf(Key.ROT, Key.OVER, Key.CLEAR, Key.DUP, Key.ENTER), arranged[Board.FUNCTIONS].takeLast(5))
        assertEquals(setOf(Board.FUNCTIONS), arranged.changed.keys)
        // Version 0.3.2.
        assertEquals(KeyLayout(Board.MODERN), readLayout("MODERN"))
        val function = "FUNCTIONS=" + Board.FUNCTIONS.standard.reversed().joinToString(",")
        assertEquals(KeyLayout().with(Board.FUNCTIONS, Board.FUNCTIONS.standard.reversed()), readLayout("CLASSIC;$function"))
        for (damaged in listOf("", "X,Y;Z", "NEW;MODERN=X")) assertEquals(KeyLayout(), readLayout(damaged))
    }
}
