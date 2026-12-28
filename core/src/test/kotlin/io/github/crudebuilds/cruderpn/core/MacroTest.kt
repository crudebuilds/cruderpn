package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Symja
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MacroTest {
    private val quick = Calculator()
    private val triple = Macro("Triple", listOf(Key.DUP, Key.DUP, Key.SUM))
    private val tax = Macro(keys = listOf(Key.D1, Key.D9, Key.PCT_ADD))

    @Spec("MAC-1")
    @Test
    fun `a macro presses its keys`() {
        assertEquals("15", quick.run(quick.type("5"), triple).shown())
        assertEquals("15", quick.run(quick.type("5 ENTER"), triple).shown())
        // Enter on an empty line copies, as ever.
        val double = Macro(keys = listOf(Key.ENTER, Key.ENTER, Key.ADD))
        assertEquals("10", quick.run(quick.type("5"), double).shown())
        assertEquals("7 | 10", quick.run(quick.type("7 ENTER 5"), double).shown())
        // The sum takes everything, also what was there before.
        assertEquals("16", quick.run(quick.type("1 ENTER 5"), triple).shown())
    }

    @Spec("MAC-1")
    @Test
    fun `numbers in a macro don't run into the line`() {
        assertEquals("119", quick.run(quick.type("100"), tax).shown())
        assertEquals("119", quick.run(quick.type("100 ENTER"), tax).shown())
        // Enter means the line, if there is one.
        assertEquals("5", quick.run(quick.type("5"), Macro(keys = listOf(Key.ENTER))).shown())
        // What a macro types last can be typed on.
        val typed = quick.run(quick.type("5"), Macro(keys = listOf(Key.D1, Key.D2)))
        assertEquals("5" to "12", typed.shown() to typed.now.entry.text)
    }

    @Spec("MAC-2")
    @Test
    fun `it is one step, or none`() {
        val before = quick.type("7 ENTER 100")
        val after = quick.run(before, tax)
        assertEquals(before.now, quick.press(after, Key.UNDO).now)
        assertEquals(before.past.size + 1, after.past.size)
        val half = quick.run(before, Macro(keys = listOf(Key.SQUARE, Key.D0, Key.DIV)))
        assertEquals(before.now, half.now)
        assertEquals(before.past, half.past)
        assertEquals(Problem.DIVISION_BY_ZERO, half.error?.problem)
        assertEquals(before, quick.run(before, Macro()))
        // A problem from before doesn't stop it.
        assertEquals("15", quick.run(quick.type("5 ENTER +"), triple).shown())
    }

    @Test
    fun `algebra is asked for before anything happens`() {
        val needsIt = Macro(keys = listOf(Key.X, Key.ENTER, Key.DIFF))
        assertFailsWith<NeedsAlgebra> { quick.run(Session(), needsIt) }
        assertEquals("1", Calculator(Symja()).run(Session(), needsIt).shown())
    }

    @Spec("MAC-5")
    @Test
    fun `macros are saved with their keys by name`() {
        val saved = """{"name":"Triple","keys":["DUP","DUP","SUM"]}"""
        assertEquals(saved, Json.encodeToString(triple))
        assertEquals(triple, Json.decodeFromString<Macro>(saved))
    }
}
