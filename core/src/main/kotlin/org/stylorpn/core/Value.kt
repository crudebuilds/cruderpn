package org.stylorpn.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** What a stack level or a memory can hold. */
sealed interface Value

/**
 * A number. [r] is the value itself; [decimal] only says to show it as 0.75 rather than 3/4.
 * A result is a decimal if any number that went into it was, as on the HP.
 */
data class Num(val r: Rational, val decimal: Boolean = false) : Value {
    operator fun plus(o: Num) = of(r + o.r, decimal || o.decimal)
    operator fun minus(o: Num) = of(r - o.r, decimal || o.decimal)
    operator fun times(o: Num) = of(r * o.r, decimal || o.decimal)
    operator fun div(o: Num) = of(r / o.r, decimal || o.decimal)
    operator fun unaryMinus() = Num(-r, decimal)

    fun pow(o: Num): Num {
        if (r.sign == 0 && o.r.sign < 0) throw CalcError("Division by zero")
        val n = o.r.num
        if (o.r.isInteger && n.bitLength() < 31 && r.bits.toLong() * n.abs().toLong() <= MAX_BITS)
            return of(r.pow(n.toInt()), decimal || o.decimal)
        if (o.r == HALF.r) return sqrt()
        return approx(Math.pow(r.toDouble(), o.r.toDouble()))
    }

    /** Exact when it can be: √(9/4) is 3/2, but √2 is a decimal. */
    fun sqrt(): Num {
        if (r.sign < 0) throw CalcError("No real result")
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

        /** Newton's method. BigInteger.sqrt() is missing before Android 13. */
        private fun floorSqrt(n: BigInteger): BigInteger {
            if (n.signum() == 0) return n
            var x = BigInteger.ONE.shiftLeft((n.bitLength() + 1) / 2)
            while (true) { val y = (x + n / x).shiftRight(1); if (y >= x) return x; x = y }
        }
        val HALF = Num(Rational.of(1) / Rational.of(2))
        val HUNDRED = Num(Rational.of(100))
        val PI = Num(Rational.of(BigDecimal("3.14159265358979323846264338328")), true)

        /** Keeps the exact value until it becomes unreasonably long, then 30 digits of it. */
        private fun of(r: Rational, decimal: Boolean) =
            if (r.bits <= MAX_BITS) Num(r, decimal) else Num(Rational.of(r.toDecimal()), true)

        private fun approx(d: Double): Num {
            if (d.isNaN()) throw CalcError("No real result")
            if (d.isInfinite()) throw CalcError("Overflow")
            return Num(Rational.of(BigDecimal(d).round(MathContext(15))), true)
        }

        /** Reads 12, 12.5, .5 or 1.5E-3. */
        fun parse(s: String): Num? {
            if (!Regex("-?(\\d+\\.?\\d*|\\.\\d+)(E-?\\d{1,9})?").matches(s)) return null
            if (Math.abs(s.substringAfter('E', "0").toInt()) > 999) throw CalcError("Overflow")
            return Num(Rational.of(BigDecimal(s)), '.' in s || 'E' in s)
        }
    }
}

/** A sum kept as it was written, such as 1/3+1/4, until EVAL works it out. */
data class Formula(val text: String) : Value

/** Reads a formula: + - * / ^ √ ( ), π, numbers, and memories such as A. 2(3+4) and 2A multiply. */
class Evaluator(private val s: String, private val memory: Map<Char, Num>, private val dryRun: Boolean = false) {
    private var i = 0
    private var depth = 0

    fun run(): Num = sum().also { if (i != s.length) bad() }

    private fun bad(): Nothing = throw CalcError("Syntax error")
    private fun peek() = s.getOrNull(i)
    private fun eat(c: Char) = (peek() == c).also { if (it) i++ }
    private inline fun calc(f: () -> Num) = if (dryRun) ONE else f()

    private fun sum(): Num {
        var a = product()
        while (true) a = if (eat('+')) product().let { b -> calc { a + b } } else if (eat('-')) product().let { b -> calc { a - b } } else return a
    }

    private fun product(): Num {
        var a = signed()
        while (true) a = when {
            eat('*') -> signed().let { b -> calc { a * b } }
            eat('/') -> signed().let { b -> calc { a / b } }
            peek().let { it != null && (it in "(√π" || it in MEMORIES) } -> power().let { b -> calc { a * b } }
            else -> return a
        }
    }

    private fun signed(): Num {
        if (++depth > 100) bad()
        return (if (eat('-')) signed().let { a -> calc { -a } } else power()).also { depth-- }
    }

    private fun power(): Num {
        val a = atom()
        return if (eat('^')) signed().let { b -> calc { a.pow(b) } } else a
    }

    private fun atom(): Num {
        if (++depth > 100) bad()
        val c = peek() ?: bad()
        val v = when {
            eat('(') -> sum().also { if (!eat(')')) bad() }
            eat('√') -> atom().let { a -> calc { a.sqrt() } }
            eat('π') -> Num.PI
            c in MEMORIES -> { i++; memory[c] ?: if (dryRun) ONE else throw CalcError("$c is empty") }
            else -> {
                val m = NUMBER.find(s, i)?.takeIf { it.range.first == i } ?: bad()
                i = m.range.last + 1
                Num.parse(m.value) ?: bad()
            }
        }
        depth--
        return v
    }

    companion object {
        /** One per key under the display. E is left out: it means "times ten to the power". */
        const val MEMORIES = "ABCXYZ"
        private val ONE = Num(Rational.ONE)
        private val NUMBER = Regex("(\\d+\\.?\\d*|\\.\\d+)(E-?\\d+)?")
    }
}

/** Turns values into what the display shows. */
object Format {
    private const val DIGITS = 12
    private const val MAX_FRACTION = 24

    fun show(v: Value): String = when (v) {
        is Formula -> formula(v.text)
        is Num -> if (v.decimal || !fitsAsFraction(v)) number(v.r.toDecimal()) else "${v.r}"
    }

    fun fitsAsFraction(v: Num) = v.r.bits < 200 && "${v.r}".length <= MAX_FRACTION

    /** The value as it could have been typed. */
    fun edit(v: Value): String = when {
        v is Formula -> "'" + v.text
        v !is Num -> ""
        v.r.isInteger && v.r.bits < 200 -> "${v.r.num}"
        !v.decimal && fitsAsFraction(v) -> "'${v.r}"
        else -> v.r.toDecimal(25).let { d -> if (Rational.of(d) == v.r && d.toPlainString().length <= 26) d.toPlainString() else number(d) }
    }

    fun formula(t: String) = t.replace('*', '×').replace("-", "−")

    fun number(v: BigDecimal): String {
        if (v.signum() == 0) return "0"
        val r = v.round(MathContext(DIGITS, RoundingMode.HALF_UP)).stripTrailingZeros()
        val exp = r.precision() - r.scale() - 1
        if (exp >= DIGITS || exp < -6) return r.movePointLeft(exp).toPlainString() + "E" + exp
        return r.toPlainString()
    }
}
