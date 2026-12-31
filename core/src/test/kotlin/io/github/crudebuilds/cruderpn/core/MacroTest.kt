package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Symja
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    @Spec("REG-6")
    @Test
    fun `macros stay RPN in the regular way`() {
        assertEquals("15", quick.run(quick.type("REGULAR 5"), triple).shown())
        // The line is worked out first.
        val after = quick.run(quick.type("REGULAR 50 + 50"), tax)
        assertEquals("119", after.shown())
        assertEquals(true, after.regular)
        assertEquals("119 | 238", quick.type("× 2 ENTER", after).shown())
        assertEquals("50+50", quick.press(after, Key.UNDO).now.entry.text)
        assertEquals(Problem.UNREADABLE, quick.run(quick.type("REGULAR 5 +"), tax).error?.problem)
    }

    @Spec("MAC-7")
    @Test
    fun `macros come back from their text`() {
        val macros = listOf(triple, tax, tax.copy(name = "VAT"), Macro("a: b", listOf(Key.PI)), Macro("DUP", Macro.KEYS.toList()))
        val text = Macro.text(macros)
        assertTrue(text.startsWith("CrudeRPN macros:\n\nTriple: DUP DUP SUM\n1 9 PCT_ADD\nVAT: 1 9 PCT_ADD\na: b: PI\nDUP: 0 1 2 3"), text)
        assertEquals(macros, Macro.read(text))
        // As it arrives from a chat, or written by hand.
        assertEquals(listOf(triple, tax), Macro.read("Hi!\r\nCrudeRPN macros:\r\n Triple:DUP  dup SUM \r\n\r\n1 9 PCT_ADD\r\n"))
        assertEquals(emptyList(), Macro.read("CrudeRPN macros:"))
    }

    @Spec("MAC-7")
    @Test
    fun `what isn't macros is left alone, and spoilt ones are noticed`() {
        for (other in listOf("", "1/3", "Triple: DUP DUP SUM", quick.type("1 ENTER 2 +").now.worksheet.text("Macros", "today"))) {
            assertNull(Macro.read(other), other)
        }
        for (spoilt in listOf("Triple:", "DUP DAP", "LATER", "UNDO", "D1", "1,9", "DUP ".repeat(6000))) {
            val e = assertFailsWith<CalcError>(spoilt.take(20)) { Macro.read(Macro.text(listOf(triple)) + "\n" + spoilt) }
            assertEquals(Problem.UNREADABLE_MACROS, e.problem)
        }
    }

    @Spec("MAC-5")
    @Test
    fun `macros are saved with their keys by name`() {
        val saved = """{"name":"Triple","keys":["DUP","DUP","SUM"]}"""
        assertEquals(saved, Json.encodeToString(triple))
        assertEquals(triple, Json.decodeFromString<Macro>(saved))
    }
}
