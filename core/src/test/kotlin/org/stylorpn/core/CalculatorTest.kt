package org.stylorpn.core

import kotlin.test.*

class CalculatorTest {
    companion object { private val symja = Symja() }
    private val c = Calculator(symja)
    private val quick = Calculator()

    private fun keys(t: String, s: Session = Session(), calc: Calculator = c) = calc.type(t, s)
    private fun Session.shown() = now.stack.joinToString(" | ") { Format.show(it).replace('−', '-').replace('×', '*') }
    private fun tex(t: String) = Write.tex(Form(Expr.parse(t)))

    @Spec("ALG-1") @Test fun numbersWhereThereIsNoFormula() {
        val cubic = keys("x ENTER 3 xʸ x − 1 − SOLVE").shown(); assertTrue(cubic.contains("x=1.3247179572"), cubic)
    }

    @Spec("CALC-1") @Test fun needsAlgebraOnlyWhenItMust() {
        assertFailsWith<NeedsAlgebra> { keys("2 √ 3 √ +", calc = quick) }; assertFailsWith<NeedsAlgebra> { keys("x ENTER x +", calc = quick) }
    }

    @Spec("DRAG-6", "CALC-6") @Test fun dragAndDrop() {
        val s = keys("1 ENTER 2 ENTER 3 ENTER 4 ENTER")
        assertEquals("1 | 3 | 4", c.remove(s, 3).shown()); assertEquals("1 | 2 | 4 | 3", c.move(s, 1, 2).shown()); assertEquals("4 | 1 | 2 | 3", c.move(s, 1, 4).shown()); assertEquals("2 | 3 | 4 | 1", c.move(s, 4, 1).shown())
        assertEquals("1 | 2 | -1", c.combine(s, 1, 2, Key.SUB).shown()); assertEquals("1 | 3 | 2", c.combine(s, 3, 1, Key.DIV).shown())
        assertEquals("1 | √2 | 3 | 4", c.pressAt(s, 3, Key.SQRT).shown()); assertEquals("3 | 3 | 4", c.pressAt(s, 3, Key.ADD).shown()); assertEquals("1 | 2 | 9 | 3 | 4", c.insert(s, Num(Rational.of(9)), 3).shown())
        c.open(s, 3).let { assertEquals("1 | 3 | 4" to "2", it.shown() to it.now.entry.text); assertEquals("1 | 3 | 4 | 2", keys("CANCEL", it).shown()) }
        c.store(s, 'B', 2).let { assertEquals("3", Format.show(it.now.memory['B']!!)); assertEquals(4, it.now.stack.size) }
        // What is being typed stays.
        val t = keys("77", s); assertEquals("1 | 2 | 9 | 4" to "77", c.pressAt(t, 2, Key.SQUARE).let { it.shown() to it.now.entry.text }); assertEquals("1 | 3 | 4" to "77", c.remove(t, 3).let { it.shown() to it.now.entry.text })
        assertEquals("1 | 2 | 3 | 4", keys("UNDO", c.remove(s, 2)).shown()); assertEquals("0.5", c.paste(Session(), "0,5").shown()); assertEquals("UNREADABLE", c.paste(Session(), "hello, world!").error?.message?.trim())
    }

    @Spec("PEN-7") @Test fun writing() {
        fun w(vararg i: Ink) = i.fold(Session(), c::write)
        assertEquals("12", w(Ink("12")).now.entry.text); assertEquals("42", w(Ink("12"), Ink("30", '+')).shown()); assertEquals("7/12", w(Ink("1/3+1/4", '=')).shown()); assertEquals("2√2", w(Ink("√(8)", '=')).shown())
        assertEquals("5", w(Ink("12"), Ink("7"), Ink(null, '-')).shown()); assertEquals("x=2 | x=3", keys("SOLVE", w(Ink("x^2-5x+6=0"))).shown())
    }

    @Spec("GEN-5") @Test fun savingAndLoading() {
        val s = keys("1 ENTER 3 ÷ 2 √ 1.5 ENTER () x + 1 ENTER 7 STO:B 42"); val b = Session.decode(s.encode())
        assertEquals("1/3 | √2 | 1.5 | x+1 | 7", b.shown()); assertEquals("42", b.now.entry.text); assertEquals("7", Format.show(b.now.memory['B']!!))
        assertEquals("19.99 | 1/3+1/4", Session.decode("stylo1\n42\nAf5\nXf6\nd1999/100\n'1/3+1/4").shown()); assertEquals("", Session.decode("rubbish").shown())
        for (t in listOf("(x+1)^2/3", "-x^2", "2^(-1)", "√(x+1)", "root(3,x)", "(-2)^2", "a-(b-c)", "a/(b/c)", "x=(1+√5)/2", "2*3x", "(1/2)*x", "Sin(x)^2", "-(-x)", "2^(1/2)", "1E30x")) {
            val e = Expr.parse(t); assertEquals(SymjaText.write(e), SymjaText.write(Expr.parse(Write.text(e))), t + " became " + Write.text(e))
        }
    }

    @Spec("SHOW-1") @Test fun typesetting() {
        assertEquals("\\frac{1}{3}+\\frac{1}{4}", tex("1/3+1/4")); assertEquals("2\\sqrt{2}", tex("2√2")); assertEquals("\\left(x+1\\right)^{2}", tex("(x+1)^2")); assertEquals("\\sqrt[3]{x}", tex("root(3,x)")); assertEquals("2\\cdot 3x", tex("2*3x"))
        assertEquals("x=\\frac{-b+\\sqrt{b^{2}-4ac}}{2a}", tex("x=(-b+√(b^2-4a*c))/(2a)")); assertEquals("-\\frac{1}{3}", Write.tex(keys("1 ENTER 3 ÷ +/−", calc = quick).now.stack[0])); assertEquals("1.5\\times 10^{30}", Write.tex(keys("1.5E30 ENTER").now.stack[0]))
    }

    @Spec("ALG-3") @Test fun symjaSurvivesTrouble() {
        val s = Symja(2); s.run("1")
        assertFailsWith<CalcError> { s.run("While(True,1)") }; assertEquals("3", s.run("1+2"))
    }

    @Spec("GEN-4") @Test fun neverCrashes() {
        val r = java.util.Random(7); val all = Key.entries.filter { it !in Key.SIMPLIFY..Key.INTEGRATE }
        var s = Session()
        repeat(3000) { n ->
            val k = if (r.nextInt(3) == 0) Key.digit(r.nextInt(10)) else all[r.nextInt(all.size)]
            s = try { quick.press(s, k) } catch (_: NeedsAlgebra) { Session() }
            s.now.stack.forEach { Format.show(it); Write.tex(it) }
            if (n % 7 == 0) assertEquals(s.now.stack.map(Format::show), Session.decode(s.copy(now = s.now.copy(entry = Entry())).encode()).now.stack.map(Format::show))
        }
    }
}
