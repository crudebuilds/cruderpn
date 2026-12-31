package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.core.maths.Problem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The way to a result, and sending it to someone. The table in SPEC.md has the lines themselves. */
class WorksheetTest {
    private val quick = Calculator()
    private val shelf = quick.type("1 ENTER 3 ÷ 4.2 ENTER 3.5 × 2.2 −")

    private fun steps(s: Session) = s.now.worksheet.steps.map { it.text }

    @Spec("SHARE-7")
    @Test
    fun `the text can be read and taken back in`() {
        val text = shelf.now.worksheet.text("Shelf", "30 December 2026")
        assertEquals(
            """
            Shelf
            30 December 2026

            1. 4.2 × 3.5 = 14.7
            2. 14.7 − 2.2 = 12.5

            Stack:
            1/3
            12.5
            """.trimIndent(),
            text,
        )
        val s = quick.paste(quick.type("2 ENTER 5 +"), text)
        assertEquals("7 | 1/3 | 12.5", s.shown())
        assertEquals(listOf("2 + 5 = 7", "4.2 × 3.5 = 14.7", "14.7 − 2.2 = 12.5"), steps(s))
        // It goes on from there, and one undo takes all of it back.
        assertEquals("12.5 × 2 = 25", steps(quick.type("2 ×", s)).last())
        assertEquals(quick.type("2 ENTER 5 +").now, quick.press(s, Key.UNDO).now)
        // Mail puts other line ends in, and spaces.
        assertEquals(s.now, quick.paste(quick.type("2 ENTER 5 +"), text.replace("\n", " \r\n")).now)
    }

    @Spec("SHARE-7", "CALC-5")
    @Test
    fun `a spoilt worksheet changes nothing`() {
        val text = shelf.now.worksheet.text("", "today")
        for (spoilt in listOf(text.replace("4.2", "4.2)"), text.replace("1/3", "1/(3"), text + "\n1" + " ".repeat(100_000) + "2")) {
            val s = quick.paste(shelf, spoilt)
            assertEquals(Problem.UNREADABLE to shelf.now, s.error?.problem to s.now)
        }
    }

    @Spec("SHARE-10")
    @Test
    fun `it is noticed if a changed text means something else`() {
        val text = shelf.now.worksheet.text("Shelf", "30 December 2026")
        for (fine in listOf(
            text,
            text.replace("Shelf", "For the kitchen,\nwith 3 boards"),
            "Hello!\n$text\n",
            text.replace(" = ", "  =  "),
        )) {
            assertTrue(Worksheet.isSame(text, fine), fine)
        }
        val spoilt = listOf(
            "",
            text.replace("14.7", "14.8"),
            text.replace("4.2 ×", "4.2)"),
            text.replace("\n2.", "\nless the edge\n2."),
            text.replace("Stack:", "Results:"),
            "$text\nfor us",
        )
        for (changed in spoilt) assertFalse(Worksheet.isSame(text, changed), changed)
        // Without steps there is only the stack.
        assertTrue(Worksheet.isSame("1/3\n12.5", "1/3\n\n12.5\n"))
        assertFalse(Worksheet.isSame("1/3\n12.5", "1/3\n12.5\nxy"))
    }

    @Spec("SHARE-8")
    @Test
    fun `notes and papers get LaTeX`() {
        assertEquals(
            """
            # Shelf

            30 December 2026

            1. $4.20 \times 3.50 = 14.70$
            2. $14.70 - 2.20 = 12.50$

            **Stack:**

            - $\frac{1}{3}$
            - $12.50$

            """.trimIndent(),
            shelf.now.worksheet.markdown("Shelf", "30 December 2026", Print(2)),
        )
        val stack = Worksheet(shelf.now.stack).markdown("", "today", Print())
        assertEquals("today\n\n- $\\frac{1}{3}$\n- $12.5$\n", stack)
    }

    /** What the lines look like for LaTeX. */
    @Spec("SHARE-6")
    @Test
    fun `a line has pieces between which it can be broken`() {
        fun last(keys: String, print: Print = Print()) = quick.type(keys).now.worksheet.steps.last().tex(print).joinToString(" | ")
        assertEquals("12.5 | + 3 | - 4 | = 11.5", last("12.5 ENTER 3 ENTER 4 +/− SUM"))
        assertEquals("\\frac{12.5}{7} | \\approx 1.78571428571", last("12.5 ENTER 7 ÷"))
        assertEquals("\\frac{4.90}{4} | \\approx 1.23", last("4.9 ENTER 4 ÷", Print(2)))
        assertEquals("119 | \\times \\left(1-\\frac{19}{100}\\right) | = 96.39", last("119 ENTER 19 −%"))
        assertEquals("\\sin\\left(30{}^{\\circ}\\right) | = \\frac{1}{2}", last("30 SIN"))
    }

    @Spec("SHARE-6")
    @Test
    fun `steps last as long as their result`() {
        val s = quick.type("1 ENTER 2 +")
        // Also while it is only in a memory, or is being edited.
        assertEquals(listOf("1 + 2 = 3", "3 × 5 = 15"), steps(quick.type("STO:A CLEAR 9 ENTER CLEAR RCL:A 5 ×", s)))
        assertEquals(listOf("1 + 2 = 3"), steps(quick.press(quick.edit(s, 1), Key.ENTER)))
        assertEquals(listOf("1 + 2 = 3"), steps(quick.press(quick.open(s, 1), Key.CANCEL)))
        // With it they go, and with undo they come back.
        val cleared = quick.type("CLEAR 3 ENTER 2 ×", s)
        assertEquals(listOf("3 × 2 = 6"), steps(cleared))
        assertEquals(listOf("1 + 2 = 3"), steps(quick.type("UNDO UNDO UNDO", cleared)))
        // A key that changes nothing isn't one.
        assertEquals(steps(s), steps(quick.press(s, Key.ABS)))
    }

    @Spec("SHARE-6")
    @Test
    fun `it doesn't matter how the values are put together`() {
        val s = quick.type("8 ENTER 2 ENTER 5")
        assertEquals(listOf("8 / 2 = 4"), steps(quick.combine(quick.press(s, Key.ENTER), 2, 3, Key.DIV)))
        assertEquals(listOf("√(1/4) = 1/2"), steps(quick.pressAt(quick.type("1 ENTER 4 ÷ 7 ENTER"), 2, Key.SQRT)))
        val macro = Macro(keys = listOf(Key.DUP, Key.MUL, Key.D3, Key.ADD))
        assertEquals(listOf("5 × 5 = 25", "25 + 3 = 28"), steps(quick.run(s, macro)))
    }

    @Spec("SHARE-6")
    @Test
    fun `only the last hundred steps are kept`() {
        val s = (1..120).fold(quick.type("1 ENTER")) { s, _ -> quick.type("2 +", s) }
        assertEquals(100, s.now.worksheet.steps.size)
        assertEquals("239 + 2 = 241", steps(s).last())
        // The file has each of them once, however often undo needs it.
        assertEquals(1, Regex("\"239\"").findAll(kotlinx.serialization.json.Json.encodeToString(s).substringAfter("\"steps\":[{")).count())
    }

    @Spec("SHARE-9")
    @Test
    fun `a result can be used again`() {
        val (first) = shelf.now.worksheet.steps
        val s = quick.reuse(quick.type("8", shelf), first.results)
        assertEquals("1/3 | 12.5 | 8 | 14.7", s.shown())
        assertEquals("1/3 | 12.5", quick.press(s, Key.UNDO).shown())
    }
}
