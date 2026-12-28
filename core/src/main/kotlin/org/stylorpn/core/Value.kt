package org.stylorpn.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** What a stack level or a memory can hold. */
sealed interface Value

/** Something with a root or a letter in it, or a sum that hasn't been worked out yet. */
data class Form(val e: Expr) : Value

/**
 * A number. [r] is the value itself; [decimal] only says to show it as 0.75 rather than 3/4.
 * A result is a decimal if any number that went into it was. [exact] is what it was before it was rounded, such as √2.
 */
data class Num(val r: Rational, val decimal: Boolean = false, val exact: Form? = null) : Value {
    operator fun plus(o: Num) = of(r + o.r, decimal || o.decimal)
    operator fun minus(o: Num) = of(r - o.r, decimal || o.decimal)
    operator fun times(o: Num) = of(r * o.r, decimal || o.decimal)
    operator fun div(o: Num) = of(r / o.r, decimal || o.decimal)
    operator fun unaryMinus() = Num(-r, decimal)

    fun pow(o: Num): Num {
        if (r.sign == 0 && o.r.sign < 0) throw CalcError(Problem.DIVISION_BY_ZERO)
        val n = o.r.num
        if (o.r.isInteger && n.bitLength() < 31 && r.bits.toLong() * n.abs().toLong() <= MAX_BITS)
            return of(r.pow(n.toInt()), decimal || o.decimal)
        if (o.r == HALF.r) return sqrt()
        return approx(Math.pow(r.toDouble(), o.r.toDouble()))
    }

    /** Exact when it can be: √(9/4) is 3/2, but √2 is a decimal. */
    fun sqrt(): Num {
        if (r.sign < 0) throw CalcError(Problem.NOT_REAL)
        val a = floorSqrt(r.num); val b = floorSqrt(r.den)
        if (a * a == r.num && b * b == r.den) return Num(Rational.of(a, b), decimal)
        // An even power of ten can be moved outside the root, leaving a whole number to work on.
        var d = r.toDecimal(60)
        val places = maxOf(d.scale(), d.scale() + 60 - d.precision()).let { it + Math.floorMod(it, 2) }
        d = d.setScale(places)
        return Num(Rational.of(BigDecimal(floorSqrt(d.unscaledValue()), places / 2).round(MathContext(28))), true)
    }

    fun whole() = Num(Rational.of(r.num / r.den), decimal)
    fun mod(o: Num): Num = (this / o).r.let { q -> this - o * Num(Rational.of(q.num.subtract(q.num.mod(q.den)) / q.den)) }
    operator fun compareTo(o: Num) = (r - o.r).sign

    fun round(places: Int) = Num(Rational.of(r.toDecimal(60).setScale(places, RoundingMode.HALF_UP)), true)

    companion object {
        private const val MAX_BITS = 40_000L
        private const val MAX_EXPONENT = 50_000

        /** Newton's method. BigInteger.sqrt() is missing before Android 13. */
        private fun floorSqrt(n: BigInteger): BigInteger {
            if (n.signum() == 0) return n
            var x = BigInteger.ONE.shiftLeft((n.bitLength() + 1) / 2)
            while (true) { val y = (x + n / x).shiftRight(1); if (y >= x) return x; x = y }
        }
        val HALF = Num(Rational.of(1) / Rational.of(2))
        val HUNDRED = Num(Rational.of(100))
        val E = Num(Rational.of(BigDecimal("2.71828182845904523536028747135")), true)
        val PI = Num(Rational.of(BigDecimal("3.14159265358979323846264338328")), true)

        /** Keeps the exact value until it becomes unreasonably long, then 30 digits of it. */
        private fun of(r: Rational, decimal: Boolean) =
            if (r.bits <= MAX_BITS) Num(r, decimal) else if (r.bits > 3 * MAX_EXPONENT) throw CalcError(Problem.OVERFLOW) else Num(Rational.of(r.toDecimal()), true)

        private fun approx(d: Double): Num {
            if (d.isNaN()) throw CalcError(Problem.NOT_REAL)
            if (d.isInfinite()) throw CalcError(Problem.OVERFLOW)
            return Num(Rational.of(BigDecimal(d).round(MathContext(15))), true)
        }

        /** Reads 12, 12.5, .5 or 1.5E-3. */
        fun parse(s: String): Num? {
            if (!Regex("-?(\\d+\\.?\\d*|\\.\\d+)(E-?\\d{1,9})?").matches(s)) return null
            if (Math.abs(s.substringAfter('E', "0").toInt()) > MAX_EXPONENT) throw CalcError(Problem.OVERFLOW)
            return Num(Rational.of(BigDecimal(s)), '.' in s || 'E' in s)
        }
    }
}

val Value.expr: Expr get() = when (this) { is Form -> e; is Num -> Expr.Lit(this) }
fun Expr.toValue(): Value = if (this is Expr.Lit) n else Form(this)
