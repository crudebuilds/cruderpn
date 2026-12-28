package org.stylorpn.core.maths

import org.stylorpn.core.Spec
import kotlin.test.Test
import kotlin.test.assertEquals

class WriteTest {
    private fun tex(typed: String) = Write.tex(Expr.parse(typed).toValue())

    @Spec("SHOW-1")
    @Test
    fun `maths looks as it does in print`() {
        assertEquals("\\frac{1}{3}+\\frac{1}{4}", tex("1/3+1/4"))
        assertEquals("2\\sqrt{2}", tex("2√2"))
        assertEquals("\\left(x+1\\right)^{2}", tex("(x+1)^2"))
        assertEquals("\\sqrt[3]{x}", tex("root(3,x)"))
        assertEquals("2\\cdot 3x", tex("2*3x"))
        assertEquals("x=\\frac{-b+\\sqrt{b^{2}-4ac}}{2a}", tex("x=(-b+√(b^2-4a*c))/(2a)"))
        assertEquals("1.5\\times 10^{30}", tex("1.5E30"))
        assertEquals("10^{30}", tex("1E30"))
        assertEquals("-\\frac{1}{3}", Write.tex(Num(Rational.parse("-1/3"))))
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
        )
        for (t in typed) {
            val e = Expr.parse(t)
            assertEquals(SymjaText.write(e), SymjaText.write(Expr.parse(Write.text(e))), "$t became ${Write.text(e)}")
        }
    }
}
