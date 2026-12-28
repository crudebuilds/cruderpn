package org.stylorpn.core

import org.stylorpn.core.maths.Format
import org.stylorpn.core.maths.NeedsAlgebra
import org.stylorpn.core.maths.Num
import org.stylorpn.core.maths.Problem
import org.stylorpn.core.maths.Rational
import org.stylorpn.core.maths.Symja
import org.stylorpn.core.maths.Write
import org.stylorpn.core.pen.Ink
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
        assertEquals("1 | 2 | 9 | 3 | 4", quick.insert(four, Num(Rational.of(9)), 3).shown())
        assertEquals("1 | 2 | 3 | 4", quick.type("UNDO", quick.remove(four, 2)).shown())
        assertEquals(four, quick.remove(four, 5))
    }

    @Test
    fun `levels can be combined`() {
        assertEquals("1 | 2 | -1", quick.combine(four, 1, 2, Key.SUB).shown())
        assertEquals("1 | 3 | 2", quick.combine(four, 3, 1, Key.DIV).shown())
        assertEquals(four, quick.combine(four, 2, 2, Key.ADD))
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
        assertEquals(emptyMap(), quick.forget(s, 'B').now.memory)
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
        assertEquals("UNREADABLE", paste("hello, world!"))
        assertEquals("UNREADABLE", paste("1".repeat(10_001)))
    }

    @Spec("PEN-7")
    @Test
    fun `handwriting goes to the line, and its sign is carried out`() {
        fun write(vararg ink: Ink) = ink.fold(Session(), calculator::write)
        assertEquals("12", write(Ink("12")).now.entry.text)
        assertEquals("42", write(Ink("12"), Ink("30", '+')).shown())
        assertEquals("7/12", write(Ink("1/3+1/4", '=')).shown())
        assertEquals("2√2", write(Ink("√(8)", '=')).shown())
        assertEquals("5", write(Ink("12"), Ink("7"), Ink(null, '-')).shown())
        assertEquals("x=2 | x=3", calculator.type("SOLVE", write(Ink("x^2-5x+6=0"))).shown())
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
                Write.tex(v)
            }
        }
    }

    private companion object {
        val symja = Symja()
    }
}
