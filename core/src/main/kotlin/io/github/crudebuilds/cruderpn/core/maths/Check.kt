package io.github.crudebuilds.cruderpn.core.maths

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh

/**
 * Checks what Symja answers by working out question and answer with plain numbers. It is needed: Symja takes the root of a product apart
 * as if everything in it were positive, and so makes a negative number of √(−2(π−4)).
 */
internal object Check {
    /** For the letters. Nothing special happens at these. */
    private val TRIED = listOf(-1.37, 0.73, 3.21, -2.9)
    private const val PRECISION = 1e-6
    private const val TINY = 1e-12

    /**
     * Whether [answer] is worth the same as [question]. With letters in it, that only has to be so where it is a real number.
     * [unsure] is said if there is something in the answer whose value isn't known here.
     */
    fun same(question: Expr, answer: Expr, unsure: Boolean = false): Boolean {
        val letters = (question.unknowns + answer.unknowns).toList()
        return TRIED.indices.all { k ->
            val numbers = letters.indices.associate { letters[it] to Complex(TRIED[(k + it) % TRIED.size]) }
            val a = worth(question, numbers)?.takeIf { it.exists && (letters.isEmpty() || abs(it.im) <= TINY * it.size) } ?: return@all true
            val b = worth(answer, numbers) ?: return unsure
            (a - b).size <= maxOf(a.size, b.size) * PRECISION + TINY
        }
    }

    enum class Solution {
        RIGHT,
        WRONG,

        /** The equation has no value there, as x²/x = 0 has none at the 0 that Symja finds. */
        NOWHERE,
    }

    /** What [letter] = [value] is for the equation [e]. With other letters, as in √x = y, it has to be right for some of their values. */
    fun solution(e: Expr, letter: String, value: Expr): Solution {
        val others = (e.unknowns + value.unknowns - letter).toList()
        val answers = TRIED.indices.map { k ->
            val numbers = others.indices.associate { others[it] to Complex(TRIED[(k + it) % TRIED.size]) }
            val there = worth(value, numbers) ?: return Solution.RIGHT

            fun rest(at: Complex) = worth(e, numbers + (letter to at))
            val rest = rest(there) ?: return Solution.RIGHT
            // It is rounded, and so what is left over may be as much as a small step away makes.
            val step = maxOf(1.0, there.size) * PRECISION
            val near = listOf(Complex(step), Complex(-step), Complex(0.0, step)).mapNotNull { rest(there + it) }.filter { it.exists }
            when {
                !rest.exists -> Solution.NOWHERE
                rest.size <= (near.maxOfOrNull { (it - rest).size } ?: 0.0) + TINY -> Solution.RIGHT
                else -> Solution.WRONG
            }
        }
        return Solution.RIGHT.takeIf { it in answers } ?: answers.first()
    }

    /** Null if it can't be said. */
    private fun worth(e: Expr, letters: Map<String, Complex>): Complex? {
        val p = e.parts.map { worth(it, letters) ?: return null }
        return when (e) {
            is Expr.Lit -> Complex(e.n.r.toDouble())
            is Expr.Sym -> CONSTANTS[e.name] ?: letters[e.name]
            is Expr.Neg -> ZERO - p[0]
            is Expr.Add -> p.reduce(Complex::plus)
            is Expr.Mul -> p.reduce(Complex::times)
            is Expr.Div -> p[0] / p[1]
            is Expr.Pow -> p[0].pow(p[1])
            is Expr.Root -> p[0].root(e.n, real = e.a.unknowns.isEmpty())
            is Expr.Call -> function(e.name, p)
            // For an equation it only matters that both sides exist.
            is Expr.Eq -> p[0] - p[1]
            is Expr.Items -> null
        }
    }

    private fun function(name: String, p: List<Complex>): Complex? {
        val x = p.lastOrNull() ?: return null
        if (name == "Log") return if (p.size == 2) x.ln() / p[0].ln() else x.ln()
        if (p.size > 1) return null
        return when (name) {
            "Abs" -> Complex(x.size)
            "Sin" -> x.sin()
            "Cos" -> x.cos()
            "Tan" -> x.sin() / x.cos()
            "Csc" -> ONE / x.sin()
            "Sec" -> ONE / x.cos()
            "Cot" -> x.cos() / x.sin()
            // Not a number if that would be complex.
            "ArcSin" -> x.real(::asin)
            "ArcCos" -> x.real(::acos)
            "ArcTan" -> x.real(::atan)
            else -> null
        }
    }

    private val ZERO = Complex(0.0)
    private val ONE = Complex(1.0)
    private val CONSTANTS = mapOf("π" to Complex(PI), "e" to Complex(Math.E), "°" to Complex(PI / 180), "i" to Complex(0.0, 1.0))
}

/** As exact as a Double. */
private class Complex(val re: Double, im: Double = 0.0) {
    // There is a negative zero too, on whose side a root would be another one.
    val im = im + 0.0
    val size get() = hypot(re, im)

    /** Not after a division by zero. */
    val exists get() = size.isFinite()

    operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)

    operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)

    operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)

    operator fun div(o: Complex): Complex {
        val square = o.re * o.re + o.im * o.im
        return Complex((re * o.re + im * o.im) / square, (im * o.re - re * o.im) / square)
    }

    fun pow(o: Complex): Complex = when {
        o.size == 0.0 -> Complex(1.0)
        size == 0.0 -> Complex(if (o.re > 0) 0.0 else Double.NaN)
        // The way over the logarithm would turn a whole power of a negative number a little.
        im == 0.0 && o.im == 0.0 && (re > 0 || o.re % 1 == 0.0) -> Complex(re.pow(o.re))
        else -> (o * ln()).exp()
    }

    /** An odd one of a negative number is negative if it should be [real]. Symja's are all powers, so that of a letter is not. */
    fun root(n: Int, real: Boolean): Complex {
        val power = Complex(1.0 / n)
        return if (real && im == 0.0 && re < 0 && n % 2 == 1) Complex(-Complex(-re).pow(power).re) else pow(power)
    }

    fun ln() = Complex(ln(size), atan2(im, re))

    private fun exp() = Complex(exp(re) * cos(im), exp(re) * sin(im))

    fun sin() = Complex(sin(re) * cosh(im), cos(re) * sinh(im))

    fun cos() = Complex(cos(re) * cosh(im), -sin(re) * sinh(im))

    fun real(f: (Double) -> Double) = if (im == 0.0) Complex(f(re)) else null
}
