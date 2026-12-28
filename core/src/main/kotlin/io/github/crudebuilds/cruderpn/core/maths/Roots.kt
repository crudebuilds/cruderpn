package io.github.crudebuilds.cruderpn.core.maths

import java.math.BigInteger

private const val MAX_SQUARE = 5000L

/** The square root of a number that isn't negative: √9 is 3, √8 is 2√2, √(1/2) is √2/2, and that of a decimal is one too. */
internal fun rootOf(n: Num): Value {
    val s = n.sqrt()
    return if (!s.decimal || n.decimal) s else surd(n.r)
}

private fun surd(r: Rational): Value {
    var inside = r.num * r.den
    var outside = BigInteger.ONE
    for (p in 2L..MAX_SQUARE) {
        val square = BigInteger.valueOf(p * p)
        if (square > inside) break
        while (inside.mod(square).signum() == 0) {
            inside /= square
            outside *= BigInteger.valueOf(p)
        }
    }
    val before = Expr.Lit(Num(Rational.of(outside, r.den)))
    val root = Expr.Root(Expr.Lit(Num(Rational.of(inside))))
    return Form(SymjaText.tidy(Expr.Mul(listOf(before, root))))
}
