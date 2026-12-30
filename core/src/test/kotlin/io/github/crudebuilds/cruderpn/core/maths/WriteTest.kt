package io.github.crudebuilds.cruderpn.core.maths

import io.github.crudebuilds.cruderpn.core.Spec
import kotlin.test.Test
import kotlin.test.assertEquals

class WriteTest {
    @Spec("SHOW-1")
    @Test
    fun `maths looks as it does in print`() {
        fun tex(typed: String) = Print().tex(Expr.parse(typed))
        assertEquals("\\frac{1}{3}+\\frac{1}{4}", tex("1/3+1/4"))
        assertEquals("2\\sqrt{2}", tex("2√2"))
        assertEquals("\\left(x+1\\right)^{2}", tex("(x+1)^2"))
        assertEquals("\\sqrt[3]{x}", tex("root(3,x)"))
        assertEquals("2\\cdot 3x", tex("2*3x"))
        assertEquals("x=\\frac{-b+\\sqrt{b^{2}-4ac}}{2a}", tex("x=(-b+√(b^2-4a*c))/(2a)"))
        assertEquals("1.5\\times 10^{30}", tex("1.5E30"))
        assertEquals("10^{30}", tex("1E30"))
        assertEquals("\\sin\\left(30{}^{\\circ}\\right)", tex("sin(30°)"))
        assertEquals("\\arctan\\left(x\\right)", tex("atan(x)"))
        assertEquals("\\ln\\left(2\\right)+\\log\\left(2\\right)", tex("ln(2)+log(2)"))
        assertEquals("\\frac{d}{dx}\\left(x^{2}\\right)", tex("diff(x^2,x)"))
        assertEquals("\\int \\left(x+1\\right)\\,dx", tex("int(x+1,x)"))
        assertEquals("17\\bmod 5", tex("mod(17,5)"))
        assertEquals("x\\cdot \\frac{1}{3}", tex("x*(1/3)"))
        assertEquals("-\\frac{1}{3}", Print().tex(Num(Rational.parse("-1/3"))))
    }

    @Spec("SHOW-7")
    @Test
    fun `decimals can be rounded to look at them`() {
        fun shown(places: Int, typed: String) = Print(places).show(Expr.parse(typed).asCalculated().toValue()).replace('−', '-')
        assertEquals("1.22", shown(2, "1.22444545"))
        assertEquals("12.50", shown(2, "12.5"))
        assertEquals("-0.67", shown(2, "-0.666"))
        assertEquals("1", shown(0, "1.22444545"))
        assertEquals("0.00", shown(2, "0.0"))
        // These say exactly what they are.
        for (exact in listOf("5", "1/3", "√2", "123456789012345678")) assertEquals(exact, shown(2, exact))
        // Nothing is shown as less than it is.
        assertEquals("1.23E-3", shown(2, "0.00123"))
        assertEquals("1.00E-3", shown(2, "0.0009999"))
        assertEquals("1E-3", shown(0, "0.0012"))
        assertEquals("1.23E15", shown(2, "1234567890123456.7"))
        assertEquals("1234567890.12", shown(2, "1234567890.123"))
        assertEquals("12345678901.2", shown(2, "12345678901.234"))
        assertEquals("1.22444545", Print().show(Num.parse("1.22444545")!!))
        // Formulas too, and what is small there needs brackets of its own.
        assertEquals("1.22x", Print(2).tex(Expr.parse("1.22444545x")))
        assertEquals("\\left(1.00\\times 10^{-3}\\right)^{x}", Print(2).tex(Expr.parse("0.001^x")))
    }

    @Spec("SHARE-4")
    @Test
    fun `a decimal without an end keeps enough digits`() {
        val third = Num(Rational.parse("1/3"), decimal = true)
        assertEquals("0.333333333333333", Write.text(third))
        val again = Expr.parse(Write.text(third)).toValue() as Num
        assertEquals("1", Format.plain(Num(again.r * Rational.parse("3"), decimal = true)))
        assertEquals("1/3", Write.text(Num(Rational.parse("1/3"))))
    }

    @Test
    fun `what is written can be read again`() {
        val typed = listOf(
            "(x+1)^2/3",
            "-x^2",
            "2^(-1)",
            "√(x+1)",
            "root(3,x)",
            "(-2)^2",
            "a-(b-c)",
            "a/(b/c)",
            "x=(1+√5)/2",
            "2*3x",
            "(1/2)*x",
            "Sin(x)^2",
            "-(-x)",
            "2^(1/2)",
            "1E30x",
            "2sin(x°)",
            "sin((x+1)°)^2",
            "sin((2x)°)",
            "cos((1/3)°)",
            "x*asin(x)",
            "log(x)/ln(2)",
            "abs(x)",
            "4*EX",
            "4*Ey",
            "sin(sin(x°)°)",
        )
        for (t in typed) {
            val e = Expr.parse(t)
            assertEquals(SymjaText.write(e), SymjaText.write(Expr.parse(Write.text(e))), "$t became ${Write.text(e)}")
        }
    }

    @Spec("CALC-12")
    @Test
    fun `functions are read as people and Symja write them`() {
        fun shown(typed: String) = Write.text(Expr.parse(typed))
        assertEquals(shown("A*x*(x+1)"), shown("Ax(x+1)"))
        assertEquals(shown("2*C*π"), shown("2Cπ"))
        assertEquals("sin(x)+cos(x)", shown("Sin(x)+cos(x)"))
        assertEquals("asin(x)", shown("arcsin(x)"))
        assertEquals("ln(x)", shown("Log(x)"))
        assertEquals("log(x)", shown("Log(10,x)"))
        assertEquals("√x", shown("sqrt(x)"))
        assertEquals("sin(30°)", shown("sin(30 °)"))
    }
}
