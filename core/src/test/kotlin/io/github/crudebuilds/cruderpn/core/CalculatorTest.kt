package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Symja
import kotlinx.serialization.json.Json
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** What the examples in SPEC.md can't show. */
class CalculatorTest {
    private val calculator = Calculator(symja)
    private val quick = Calculator()
    private val four = quick.type("1 ENTER 2 ENTER 3 ENTER 4 ENTER")

    @Spec("ALG-1")
    @Test
    fun `equations without a handy formula are solved with numbers`() {
        val cubic = calculator.type("x ENTER 3 xʸ x − 1 − SOLVE").shown()
        assertTrue("x=1.3247179572" in cubic, cubic)
    }

    @Spec("CALC-1")
    @Test
    fun `Symja is only asked when it has to be`() {
        assertFailsWith<NeedsAlgebra> { quick.type("2 √ 3 √ +") }
        assertFailsWith<NeedsAlgebra> { quick.type("x ENTER x +") }
    }

    @Test
    fun `levels can be moved`() {
        assertEquals("1 | 3 | 4", quick.remove(four, 3).shown())
        assertEquals("1 | 2 | 4 | 3", quick.move(four, 1, 2).shown())
        assertEquals("4 | 1 | 2 | 3", quick.move(four, 1, 4).shown())
        assertEquals("2 | 3 | 4 | 1", quick.move(four, 4, 1).shown())
        assertEquals("1 | 2 | 3 | 4", quick.type("UNDO", quick.remove(four, 2)).shown())
        assertEquals(four, quick.remove(four, 5))
    }

    @Spec("EDIT-1", "EDIT-2")
    @Test
    fun `a level can be edited in its place`() {
        val open = quick.edit(four, 3)
        assertEquals("1 | 2 | 3 | 4", open.shown())
        assertEquals(Entry("2", level = 3), open.now.entry)
        val written = listOf(Key.BACK, Key.X, Key.ADD, Key.D5).fold(open, quick::press)
        assertEquals("x+5", written.now.entry.text)
        val done = quick.press(written, Key.ENTER)
        assertEquals("1 | x+5 | 3 | 4", done.shown())
        // One step back, without the field.
        assertEquals(four.now, quick.press(done, Key.UNDO).now)
        // A key that can't be written does its own work afterwards.
        assertEquals("1 | 25 | 4 | 3", quick.press(quick.press(open, Key.D5), Key.SWAP).shown())
        // What was being typed goes on the stack first.
        val shifted = quick.edit(quick.type("7", four), 4)
        assertEquals(5, shifted.now.entry.level)
        assertEquals("19 | 2 | 3 | 4 | 7", quick.type("9 ENTER", shifted).shown())
    }

    @Spec("EDIT-3")
    @Test
    fun `the old value stays when the field is given up`() {
        val written = quick.press(quick.edit(four, 3), Key.D5)
        for (key in listOf(Key.CLEAR, Key.CANCEL, Key.UNDO)) {
            val closed = quick.press(written, key)
            assertEquals(four.now, closed.now)
            assertEquals(four.past, closed.past)
        }
        // Emptied. Backspace and Clear never reach the stack from here.
        val empty = quick.press(quick.press(written, Key.BACK), Key.BACK)
        assertEquals(Entry("", level = 3), quick.press(empty, Key.BACK).now.entry)
        assertEquals(four.now, quick.press(empty, Key.CLEAR).now)
        assertEquals(four.now, quick.press(empty, Key.ENTER).now)
        val wrong = quick.press(quick.press(written, Key.ADD), Key.ENTER)
        assertEquals(Problem.UNREADABLE, wrong.error?.problem)
        assertEquals("25+", wrong.now.entry.text)
    }

    @Spec("EDIT-2")
    @Test
    fun `a field is closed before something else happens to the stack`() {
        val written = quick.press(quick.edit(four, 3), Key.D5)
        assertEquals("1 | 25 | 3", quick.remove(written, 1).shown())
        assertEquals("4 | 1 | 25 | 3", quick.move(written, 1, 4).shown())
        assertEquals("1 | 5 | 3 | 4", quick.pressAt(written, 3, Key.SQRT).shown())
        assertEquals("1 | 25 | 3 | 4 | 4", quick.run(written, Macro("", listOf(Key.DUP))).shown())
        assertEquals("1 | 25 | 7", quick.run(written, Macro("", listOf(Key.ADD))).shown())
        // Without a level, a memory takes what is in the field.
        assertEquals("1 | 25 | 3 | 4 | 25", quick.recall(quick.store(written, 'A'), 'A').shown())
    }

    @Spec("DRAG-9")
    @Test
    fun `the line can be put between levels`() {
        assertEquals("1 | 2 | 3 | 7 | 4", quick.insertLine(quick.type("7", four), 2).shown())
        assertEquals("7 | 1 | 2 | 3 | 4", quick.insertLine(quick.type("7", four), 5).shown())
        assertEquals(Problem.UNREADABLE, quick.insertLine(quick.type("7 +/− () 2 +", four), 2).error?.problem)
    }

    private fun Session.shownSelected() = shown() to now.selected

    @Spec("SEL-2")
    @Test
    fun `macros and memories work at the selected level`() {
        val at3 = quick.select(four, 3)
        assertEquals("1 | 4 | 3 | 4" to 3, quick.run(at3, Macro("", listOf(Key.DUP, Key.ADD))).shownSelected())
        // One that removes the value goes on with what is above, not with level 1.
        assertEquals("2 | 3 | 4" to null, quick.run(at3, Macro("", listOf(Key.DROP, Key.DUP, Key.ADD))).shownSelected())
        val stored = quick.store(at3, 'A')
        assertEquals("1 | 2 | 3 | 4" to 3, stored.shownSelected())
        assertEquals("2", stored.now.memory['A']?.let(Format::show))
        assertEquals("1 | 2 | 2 | 3 | 4" to 3, quick.recall(stored, 'A').shownSelected())
        // What fails changes nothing, the selection included.
        val failed = quick.type("0 ÷", at3)
        assertEquals("1 | 2 | 3 | 4" to 3, failed.shownSelected())
        assertEquals(Problem.DIVISION_BY_ZERO, failed.error?.problem)
    }

    @Spec("SEL-3", "SEL-4")
    @Test
    fun `what comes of a step is selected, until that ends`() {
        assertEquals("1 | 2 | 7 | 3 | 4" to 3, quick.select(quick.type("7", four), 3).shownSelected())
        assertEquals("1 | 2 | 3 | 4 | 7" to null, quick.select(quick.type("7", four), 1).shownSelected())
        val at3 = quick.select(four, 3)
        assertEquals("3 | 3 | 4" to 3, quick.press(at3, Key.ADD).shownSelected())
        assertEquals("1 | 2 | 3 | 4" to 3, quick.press(quick.press(at3, Key.ADD), Key.UNDO).shownSelected())
        assertEquals("2 | 1 | 3 | 4" to 3, quick.press(at3, Key.SWAP).shownSelected())
        val ends = listOf(
            quick.select(at3, 3),
            quick.select(at3, null),
            quick.press(at3, Key.CLEAR),
            quick.press(at3, Key.CANCEL),
            quick.move(at3, 1, 1),
        )
        for (s in ends) assertEquals("1 | 2 | 3 | 4" to null, s.shownSelected())
        // The line goes first, then the selection.
        val typed = quick.press(quick.type("7", at3), Key.CLEAR)
        assertEquals("" to 3, typed.now.entry.text to typed.now.selected)
        // The last one of the levels above is gone, and a level that isn't there can't be selected.
        assertEquals("2 | 3 | 4" to null, quick.press(quick.select(four, 4), Key.DROP).shownSelected())
        assertEquals(null, quick.select(four, 5).now.selected)
    }

    @Spec("KEY-6")
    @Test
    fun `everything from the selected level up can be added up`() {
        assertEquals("6 | 4" to 2, quick.press(quick.select(four, 2), Key.SUM).shownSelected())
    }

    @Spec("EDIT-3")
    @Test
    fun `a tap beside a field only gives it up`() {
        for (level in listOf(1, null)) {
            val s = quick.select(quick.type("9", quick.edit(four, 3)), level)
            assertEquals("1 | 2 | 3 | 4" to null, s.shownSelected())
            assertEquals(Entry(), s.now.entry)
        }
    }

    @Test
    fun `a key can be used on any level`() {
        assertEquals("1 | √2 | 3 | 4", quick.pressAt(four, 3, Key.SQRT).shown())
        assertEquals("3 | 3 | 4", quick.pressAt(four, 3, Key.ADD).shown())
        assertEquals(four, quick.pressAt(four, 3, Key.D1))
        assertEquals(Problem.NEEDS_VALUES, quick.pressAt(four, 4, Key.ADD).error?.problem)
    }

    @Test
    fun `a level that is edited can go back`() {
        val open = quick.open(four, 3)
        assertEquals("1 | 3 | 4" to "2", open.shown() to open.now.entry.text)
        assertEquals("1 | 3 | 4 | 2", quick.type("CANCEL", open).shown())
        assertEquals("1 | 3 | 4 | 2", quick.type("5 CLEAR", open).shown())
    }

    @Test
    fun `an equation can be edited`() {
        val s = quick.open(quick.type("x ENTER 2 a=b"), 1)
        assertEquals("x=2", s.now.entry.text)
        assertEquals("x=25", quick.type("5 ENTER", s).shown())
    }

    @Test
    fun `any level can be stored`() {
        val s = quick.store(four, 'B', 2)
        assertEquals("3", Format.show(s.now.memory.getValue('B')))
        assertEquals(four.now.stack, s.now.stack)
    }

    @Spec("DRAG-6")
    @Test
    fun `what is being typed stays while levels change`() {
        val s = quick.type("77", four)
        for ((want, got) in listOf("1 | 2 | 9 | 4" to quick.pressAt(s, 2, Key.SQUARE), "1 | 3 | 4" to quick.remove(s, 3))) {
            assertEquals(want, got.shown())
            assertEquals("77", got.now.entry.text)
        }
    }

    @Spec("CALC-6")
    @Test
    fun `text can be pasted`() {
        fun paste(text: String) = quick.paste(Session(), text).let { it.error?.problem?.name ?: it.shown() }
        assertEquals("0.5", paste("0,5"))
        assertEquals("x+1", paste(" x + 1 "))
        assertEquals("1 | 3", paste("1 3"))
        assertEquals("1 | 1/2", paste("1 1/2"))
        assertEquals("12 | -7.5 | 3", paste("12\n-7,5\r\n3\n"))
        assertEquals("1 | 2 | -3", paste("1\t2\t-3"))
        assertEquals("5-3", paste("5 -3"))
        assertEquals("2(3+4)", paste("2 × ( 3 + 4 )"))
        assertEquals("1234567.5", paste("1\u202F234\u00A0567,5"))
        assertEquals("root(3,2) | min(√2,1.5)", paste("root(3,2) min(√(2),1.5)"))
        assertEquals("sin(0.5)", paste("sin(0,5)"))
        assertEquals("UNREADABLE", paste("hello, world!"))
        assertEquals("UNREADABLE", paste("1".repeat(10_001)))
    }

    @Spec("GEN-4")
    @Test
    fun `any keys in any order do no harm`() {
        val random = Random(7)
        val keys = Key.entries.filter { it !in Key.SIMPLIFY..Key.INTEGRATE }
        var s = Session()
        repeat(3000) {
            val key = if (random.nextInt(3) == 0) Key.digit(random.nextInt(10)) else keys[random.nextInt(keys.size)]
            s = try {
                quick.press(s, key)
            } catch (_: NeedsAlgebra) {
                Session()
            }
            for (v in s.now.stack) {
                Format.show(v)
                Print().tex(v)
            }
        }
    }

    /** What is on the stack at first, after each of three presses of Eval, and then after holding it. */
    private fun Calculator.workedOut(start: Session): String {
        val forward = generateSequence(start) { press(it, Key.WORK_OUT) }.take(4).toList()
        return (forward + press(forward.last(), Key.EXACT)).joinToString(" > ") { it.error?.problem?.name ?: it.shown() }
    }

    @Spec("CALC-2", "CALC-3")
    @Test
    fun `what was written by hand is worked out before it becomes a decimal`() {
        val full = Calculator(symja)
        for (seen in listOf(
            "√8+√2 > 3√2 > 4.24264068712 > 4.24264068712 > 3√2",
            "x=√8+√2 > 3√2 > 4.24264068712 > 4.24264068712 > 3√2",
            "√2 > 1.41421356237 > 1.41421356237 > 1.41421356237 > √2",
            "x=√2 > √2 > 1.41421356237 > 1.41421356237 > √2",
            "2x+3x > 5x > 5x > 5x > 5x",
            "x/2+x/4 > 3x/4 > 0.75x > 0.75x > 3x/4",
            "2x+3x=78 > 5x=78 > 5x=78 > 5x=78 > 5x=78",
            "sin(30°)+1 > 3/2 > 1.5 > 1.5 > 3/2",
            "sin(10°) > 0.173648177667 > 0.173648177667 > 0.173648177667 > sin(10°)",
            "log(2) > 0.301029995664 > 0.301029995664 > 0.301029995664 > log(2)",
        )) {
            assertEquals(seen, full.workedOut(full.paste(Session(), seen.substringBefore(" > "))))
        }
        // That goes for an equation of two of them too, also after everything was saved.
        val equation = full.press(full.paste(full.paste(Session(), "2x+3x"), "78"), Key.EQUATION)
        val saved = Json.decodeFromString<Session>(Json.encodeToString(equation))
        assertEquals("2x+3x=78 > 5x=78", full.workedOut(saved).split(" > ").take(2).joinToString(" > "))
    }

    @Spec("CALC-2", "CALC-11", "CALC-13")
    @Test
    fun `what a key has worked out is a decimal at once`() {
        // Without Symja, which would take its time, and write some of it in another way.
        for ((keys, seen) in listOf(
            "2 √" to "√2 > 1.41421356237 > 1.41421356237 > 1.41421356237 > √2",
            "π" to "π > 3.14159265359 > 3.14159265359 > 3.14159265359 > π",
            "10 SIN" to "0.173648177667 > 0.173648177667 > 0.173648177667 > 0.173648177667 > sin(10°)",
            "2 LOG" to "0.301029995664 > 0.301029995664 > 0.301029995664 > 0.301029995664 > log(2)",
            "1 EXP" to "2.71828182846 > 2.71828182846 > 2.71828182846 > 2.71828182846 > e^1",
            "0.75 ENTER" to "0.75 > 0.75 > 0.75 > 0.75 > 3/4",
            "5 ENTER" to "5 > 5 > 5 > 5 > 5",
        )) {
            assertEquals(seen, quick.workedOut(quick.type(keys)), keys)
        }
    }

    @Spec("CALC-2")
    @Test
    fun `holding Eval shows the exact value of anything`() {
        val full = Calculator(symja)
        for ((start, exact) in listOf(
            // Still to be worked out, so that holding shows what a tap would.
            "√8+√2" to "3√2",
            "x=√8+√2" to "3√2",
            "1/3+1/4" to "7/12",
            "0.5" to "1/2",
            "sin(10°)" to "sin(10°)",
            "0.5+1/4" to "3/4",
            // Already exact.
            "√2" to "√2",
            "7/12" to "7/12",
            "42" to "42",
            "0.5x" to "x/2",
            "0.5x=3" to "x/2=3",
            "0.123456789123/7" to "NO_FRACTION",
        )) {
            val seen = full.press(full.paste(Session(), start), Key.EXACT)
            assertEquals(exact, seen.error?.problem?.name ?: seen.shown(), start)
        }
    }

    private companion object {
        val symja = Symja()
    }

    @Spec("CALC-11", "CALC-12")
    @Test
    fun `functions at their edges`() {
        fun shown(keys: String) = quick.type(keys).run { error?.problem?.name ?: shown() }
        val expected = mapOf(
            "30 TAN" to "√3/3",
            "45 +/− SIN" to "-√2/2",
            "1 +/− ATAN" to "-45",
            "1E20 ATAN" to "90",
            "3600000000000000000030 SIN" to "1/2",
            "0 LN" to "NOT_REAL",
            "1 EXP ½" to "e^1",
            "2 LOG ½" to "log(2)",
            "0.01 LOG" to "-2",
            "x ENTER 2 a=b LN" to "ln(x)=0.693147180559945",
            "ANGLE_UNIT 0 ASIN" to "0",
            "ANGLE_UNIT 0.5 ASIN" to "0.523598775598",
            "ANGLE_UNIT 0.5 ASIN SIN" to "0.5",
        )
        assertEquals(expected, expected.mapValues { shown(it.key) })
    }
}
