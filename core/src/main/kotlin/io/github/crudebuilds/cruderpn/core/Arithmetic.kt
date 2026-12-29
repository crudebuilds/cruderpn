package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Algebra
import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Evaluator
import io.github.crudebuilds.cruderpn.core.maths.Expr
import io.github.crudebuilds.cruderpn.core.maths.Form
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Functions
import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Num
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Rational
import io.github.crudebuilds.cruderpn.core.maths.SymjaText
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.expr
import io.github.crudebuilds.cruderpn.core.maths.rootOf
import io.github.crudebuilds.cruderpn.core.maths.toValue

/** The keys that put two values together as a formula. */
val SIGNS = listOf(Key.ADD, Key.SUB, Key.MUL, Key.DIV, Key.POW)

/** Two values with one of the [SIGNS] between them, before anything is worked out. */
fun together(sign: Key, a: Expr, b: Expr): Expr = when (sign) {
    Key.ADD -> Expr.Add(listOf(a, b))
    Key.SUB -> Expr.Add(listOf(a, Expr.Neg(b)))
    Key.MUL -> Expr.Mul(listOf(a, b))
    Key.DIV -> Expr.Div(a, b)
    Key.POW -> Expr.Pow(a, b)
    else -> error("$sign isn't a sign")
}

/** What the keys do to values: at once and exactly where that is possible, with [algebra] where it takes more. */
internal class Arithmetic(private val memory: Map<Char, Value>, private val algebra: Algebra?, private val degrees: Boolean) {
    // --- Two values ---

    fun combine(k: Key, a: Value, b: Value): Value = when (k) {
        in SIGNS -> both(a, b) { p, q -> together(k, p, q) }
        Key.ROOT -> both(a, b) { p, q -> Expr.Pow(p, Expr.Div(Expr.int(1), q)) }
        Key.EQUATION -> equation(fill(a), fill(b))
        else -> numbers(k, number(a), number(b))
    }

    private fun equation(a: Expr, b: Expr): Value {
        if (a is Expr.Eq || b is Expr.Eq) throw CalcError(Problem.ALREADY_EQUATION)
        return Form(Expr.Eq(a, b))
    }

    private fun numbers(k: Key, a: Num, b: Num): Num {
        // Nobody wants 9639/100 as a price.
        fun price(n: Num) = n.copy(decimal = n.decimal || !n.r.isInteger)
        return when (k) {
            Key.PCT -> price(a * b / Num.HUNDRED)
            Key.PCT_ADD -> price(a + a * b / Num.HUNDRED)
            Key.PCT_SUB -> price(a - a * b / Num.HUNDRED)
            Key.PCT_CHANGE -> price((b - a) * Num.HUNDRED / a)
            Key.PCT_TOTAL -> price(b * Num.HUNDRED / a)
            Key.MOD -> a.mod(b)
            Key.MIN -> if (b < a) b else a
            Key.MAX -> if (b > a) b else a
            else -> error("$k doesn't take two values")
        }
    }

    /** On an equation, the same is done to both sides. */
    private fun both(a: Value, b: Value, build: (Expr, Expr) -> Expr): Value {
        val x = fill(a)
        val y = fill(b)
        if (x !is Expr.Eq && y !is Expr.Eq) return work(build(x, y))
        val l = x as? Expr.Eq ?: Expr.Eq(x, x)
        val r = y as? Expr.Eq ?: Expr.Eq(y, y)
        return Form(Expr.Eq(work(build(l.a, r.a)).expr, work(build(l.b, r.b)).expr))
    }

    // --- One value ---

    fun change(k: Key, v: Value): Value = when (k) {
        Key.SQUARE -> combine(Key.POW, v, Num(Rational.of(2)))
        Key.INV -> combine(Key.DIV, Num(Rational.ONE), v)
        Key.SQRT -> sides(fill(v), ::root)
        Key.NEG -> if (v is Num) -v else sides(fill(v), ::negative)
        Key.EQUALS -> evaluate(v)
        Key.APPROX -> switchDecimal(v)
        Key.ROUND2 -> number(v).round(2)
        Key.ABS -> number(v).let { if (it.r.sign < 0) -it else it }
        Key.WHOLE -> number(v).whole()
        Key.FRACTION -> number(v).let { it - it.whole() }
        Key.SIN -> sides(fill(v)) { worth(Expr.Call("Sin", listOf(angle(it)))) }
        Key.COS -> sides(fill(v)) { worth(Expr.Call("Cos", listOf(angle(it)))) }
        Key.TAN -> sides(fill(v)) { worth(Expr.Call("Tan", listOf(angle(it)))) }
        Key.ASIN -> sides(fill(v)) { angleOf(Expr.Call("ArcSin", listOf(it))) }
        Key.ACOS -> sides(fill(v)) { angleOf(Expr.Call("ArcCos", listOf(it))) }
        Key.ATAN -> sides(fill(v)) { angleOf(Expr.Call("ArcTan", listOf(it))) }
        Key.LN -> sides(fill(v)) { worth(Expr.Call("Log", listOf(it))) }
        Key.LOG -> sides(fill(v)) { worth(Functions.log(it)) }
        Key.EXP -> sides(fill(v)) { worth(Expr.Pow(Expr.Sym("e"), it)) }
        Key.TEN_POW -> combine(Key.POW, Num(Rational.of(10)), v)
        Key.SIMPLIFY -> ask("Simplify", v)
        Key.EXPAND -> ask("Expand", v)
        Key.FACTOR -> exact(fill(v))?.let(::primes) ?: ask("Factor", v)
        Key.DIFF -> sides(fill(v)) { symja("D(${SymjaText.write(it)},${letter(it)})").toValue() }
        Key.INTEGRATE -> sides(fill(v)) { symja("Integrate(${SymjaText.write(it)},${letter(it)})").toValue() }
        else -> error("$k doesn't take one value")
    }

    private fun root(e: Expr): Value = exact(e)?.takeIf { it.r.sign >= 0 }?.let(::rootOf) ?: work(Expr.Root(e))

    private fun negative(e: Expr): Value =
        exact(e)?.let { -it } ?: if (e is Expr.Neg) e.a.toValue() else symja(SymjaText.write(Expr.Neg(e))).toValue()

    private fun evaluate(v: Value): Value {
        if (v is Num) return v
        val e = fill(v)
        // x = 2 becomes 2.
        if (e is Expr.Eq && e.a is Expr.Sym && e.b.unknowns.isEmpty()) return work(e.b)
        return sides(e, ::work)
    }

    /** Switches between exact and decimal: 1/3 and 0.333, √2 and 1.414. */
    private fun switchDecimal(v: Value): Value {
        if (v is Num) {
            return when {
                v.exact != null -> v.exact
                v.r.isInteger && !v.decimal -> v
                !v.decimal -> v.copy(decimal = true)
                Format.fitsAsFraction(v) -> v.copy(decimal = false)
                else -> throw CalcError(Problem.NO_FRACTION)
            }
        }
        val result = sides(fill(v)) { exact(it)?.copy(decimal = true) ?: decimal(it) ?: symja("N(${SymjaText.write(it)})").toValue() }
        return if (result is Num) result.copy(exact = v as Form) else result
    }

    private fun primes(n: Num): Value {
        if (!n.r.isInteger || n.r.bits > MAX_FACTOR_BITS) throw CalcError(Problem.NEEDS_WHOLE_NUMBER)
        val powers = (symja("FactorInteger(${n.r.num})") as Expr.Items).items.map { (it as Expr.Items).items }
        val f = powers.map { (prime, times) -> if (times == Expr.int(1)) prime else Expr.Pow(prime, times) }
        return (f.singleOrNull() ?: Expr.Mul(f)).toValue()
    }

    // --- Functions ---

    /** What a function is worth: exactly, or else as a decimal that remembers it. With letters in it, it is only written down. */
    private fun worth(e: Expr): Value {
        if (e.unknowns.isNotEmpty()) return Form(e)
        val rounded = isRounded(e)
        val exact = exact(e) ?: (e as? Expr.Call)?.takeIf { !rounded }?.let(Functions::exact)
        if (exact != null) return exact
        val n = decimal(e) ?: throw CalcError(Problem.NOT_REAL)
        return if (rounded) n else n.copy(exact = Form(e))
    }

    /** A number as an angle in the unit that is set. */
    private fun angle(x: Expr) = if (degrees && !x.any { it == DEGREE }) Expr.Mul(listOf(x, DEGREE)) else x

    /** What the inverse function [e] is worth in the unit that is set. */
    private fun angleOf(e: Expr.Call): Value {
        val known = Functions.knownAngle(e)
        val rounded = isRounded(e)
        return when {
            known != null && (degrees || known.sign == 0) -> Num(known, rounded)
            known != null && !rounded -> Form(SymjaText.tidy(Expr.Mul(listOf(Expr.Lit(Num(known / HALF_TURN)), PI))))
            degrees -> worth(Expr.Div(Expr.Mul(listOf(Expr.Lit(Num(HALF_TURN)), e)), PI))
            else -> worth(e)
        }
    }

    // --- Equations ---

    /** The solutions as x = 2 and x = 3, one value each. */
    fun solve(v: Value): List<Value> {
        val e = fill(v)
        val x = letter(e)
        val equation = SymjaText.write(if (e is Expr.Eq) e else Expr.Eq(e, Expr.int(0)))
        val found = if (e.unknowns.size == 1) solveForNumbers(equation, x) else solutions("Solve($equation,$x)")
        if (found == null) throw CalcError(Problem.NO_ANSWER)
        if (found.isEmpty()) throw CalcError(Problem.NO_SOLUTION)
        return found.distinct().map(::Form)
    }

    /** Nobody wants to read the exact roots of most cubics, so long ones become decimals. */
    private fun solveForNumbers(equation: String, x: String): List<Expr>? {
        val exact = try {
            solutions("Solve($equation,$x)")
        } catch (_: CalcError) {
            null
        }
        if (exact != null && exact.all { Write.text(it).length <= MAX_READABLE }) return exact
        return solutions("NSolve($equation,$x)") ?: exact
    }

    /** Null if Symja has answered with something else. */
    private fun solutions(command: String): List<Expr>? {
        val sets = (symja(command) as? Expr.Items)?.items ?: return null
        return sets.flatMap { (it as? Expr.Items)?.items ?: return null }
    }

    /** The letter to solve for: x or y if there is one. */
    private fun letter(e: Expr): String {
        val letters = e.unknowns
        return listOf("x", "y").firstOrNull { it in letters } ?: letters.firstOrNull() ?: throw CalcError(Problem.NEEDS_LETTER)
    }

    // --- Working things out ---

    private fun fill(v: Value) = fill(v.expr)

    /** Puts in the memories. */
    private fun fill(e: Expr): Expr {
        if (e !is Expr.Sym || e.name[0] !in MEMORIES) return e.map(::fill)
        return (memory[e.name[0]] ?: throw CalcError(Problem.EMPTY_MEMORY, e.name)).expr
    }

    private fun exact(e: Expr) = Evaluator.exact(e)

    private fun decimal(e: Expr) = Evaluator.decimal(e)

    private fun number(v: Value): Num = fill(v).let { exact(it) ?: decimal(it) } ?: throw CalcError(Problem.NEEDS_NUMBER)

    /** Does the same to both sides of an equation. */
    private fun sides(e: Expr, f: (Expr) -> Value): Value = if (e is Expr.Eq) Form(Expr.Eq(f(e.a).expr, f(e.b).expr)) else f(e)

    private fun work(e: Expr): Value {
        return exact(e) ?: (if (isRounded(e)) decimal(e) else null) ?: symja(SymjaText.write(e)).toValue()
    }

    private fun isRounded(e: Expr) = e.any { it is Expr.Lit && it.n.decimal }

    private fun ask(function: String, v: Value): Value =
        if (v is Num) v else sides(fill(v)) { symja("$function(${SymjaText.write(it)})").toValue() }

    private fun symja(command: String): Expr = SymjaText.read((algebra ?: throw NeedsAlgebra()).run(command))

    private companion object {
        const val MAX_FACTOR_BITS = 200
        const val MAX_READABLE = 50
        val HALF_TURN = Rational.of(180)
        val DEGREE = Expr.Sym("°")
        val PI = Expr.Sym("π")
    }
}
