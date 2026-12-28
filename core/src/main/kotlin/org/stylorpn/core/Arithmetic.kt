package org.stylorpn.core

import java.math.BigInteger

/** What the keys do to values: at once and exactly where that is possible, with [algebra] where it takes more. */
internal class Arithmetic(private val memory: Map<Char, Value>, private val algebra: Algebra?) {
    // --- Two values ---

    fun combine(k: Key, a: Value, b: Value): Value = when (k) {
        Key.ADD -> both(a, b) { p, q -> Expr.Add(listOf(p, q)) }
        Key.SUB -> both(a, b) { p, q -> Expr.Add(listOf(p, Expr.Neg(q))) }
        Key.MUL -> both(a, b) { p, q -> Expr.Mul(listOf(p, q)) }
        Key.DIV -> both(a, b) { p, q -> Expr.Div(p, q) }
        Key.POW -> both(a, b) { p, q -> Expr.Pow(p, q) }
        Key.ROOT -> both(a, b) { p, q -> Expr.Pow(p, Expr.Div(Expr.int(1), q)) }
        Key.EQUATION -> {
            val x = fill(a); val y = fill(b)
            if (x is Expr.Eq || y is Expr.Eq) throw CalcError(Problem.ALREADY_EQUATION)
            Form(Expr.Eq(x, y))
        }
        else -> numbers(k, number(a), number(b))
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
        val x = fill(a); val y = fill(b)
        if (x !is Expr.Eq && y !is Expr.Eq) return work(build(x, y))
        val l = x as? Expr.Eq ?: Expr.Eq(x, x); val r = y as? Expr.Eq ?: Expr.Eq(y, y)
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
        Key.SIMPLIFY -> ask("Simplify", v)
        Key.EXPAND -> ask("Expand", v)
        Key.FACTOR -> exact(fill(v))?.let(::primes) ?: ask("Factor", v)
        Key.DIFF -> sides(fill(v)) { symja("D(${SymjaText.write(it)},${letter(it)})").toValue() }
        Key.INTEGRATE -> sides(fill(v)) { symja("Integrate(${SymjaText.write(it)},${letter(it)})").toValue() }
        else -> error("$k doesn't take one value")
    }

    private fun root(e: Expr): Value {
        val n = exact(e)?.takeIf { it.r.sign >= 0 } ?: return work(Expr.Root(e))
        val s = n.sqrt()
        return if (!s.decimal || n.decimal) s else surd(n.r)
    }

    private fun negative(e: Expr): Value = exact(e)?.let { -it } ?: if (e is Expr.Neg) e.a.toValue() else symja(SymjaText.write(Expr.Neg(e))).toValue()

    private fun evaluate(v: Value): Value {
        if (v is Num) return v
        val e = fill(v)
        // x = 2 becomes 2.
        if (e is Expr.Eq && e.a is Expr.Sym && e.b.unknowns.isEmpty()) return work(e.b)
        return sides(e, ::work)
    }

    /** Switches between exact and decimal: 1/3 and 0.333, √2 and 1.414. */
    private fun switchDecimal(v: Value): Value {
        if (v is Num) return when {
            v.exact != null -> v.exact
            v.r.isInteger && !v.decimal -> v
            !v.decimal -> v.copy(decimal = true)
            Format.fitsAsFraction(v) -> v.copy(decimal = false)
            else -> throw CalcError(Problem.NO_FRACTION)
        }
        val r = sides(fill(v)) { exact(it)?.copy(decimal = true) ?: decimal(it) ?: symja("N(${SymjaText.write(it)})").toValue() }
        return if (r is Num) r.copy(exact = v as Form) else r
    }

    private fun primes(n: Num): Value {
        if (!n.r.isInteger || n.r.bits > MAX_FACTOR_BITS) throw CalcError(Problem.NEEDS_WHOLE_NUMBER)
        val powers = (symja("FactorInteger(${n.r.num})") as Expr.Items).items.map { (it as Expr.Items).items }
        val f = powers.map { (prime, times) -> if (times == Expr.int(1)) prime else Expr.Pow(prime, times) }
        return (f.singleOrNull() ?: Expr.Mul(f)).toValue()
    }

    // --- Equations ---

    /** The solutions as x = 2 and x = 3, one value each. */
    fun solve(v: Value): List<Value> {
        val e = fill(v)
        val x = letter(e)
        val equation = SymjaText.write(if (e is Expr.Eq) e else Expr.Eq(e, Expr.int(0)))
        val single = e.unknowns.size == 1
        var found = try { solutions("Solve($equation,$x)") } catch (c: CalcError) { if (single) null else throw c }
        // Nobody wants to read the exact roots of most cubics.
        if (single && (found == null || found.any { Write.text(it).length > MAX_READABLE })) found = solutions("NSolve($equation,$x)") ?: found
        if (found == null) throw CalcError(Problem.NO_ANSWER)
        if (found.isEmpty()) throw CalcError(Problem.NO_SOLUTION)
        return found.distinct().map(::Form)
    }

    private fun solutions(command: String): List<Expr>? = (symja(command) as? Expr.Items)?.items?.flatMap { (it as? Expr.Items)?.items ?: return null }

    private fun letter(e: Expr): String = e.unknowns.let { u -> listOf("x", "y").firstOrNull { it in u } ?: u.firstOrNull() } ?: throw CalcError(Problem.NEEDS_LETTER)

    // --- Working things out ---

    private fun fill(v: Value) = Evaluator.fill(v.expr, memory)
    private fun exact(e: Expr) = Evaluator.exact(e)
    private fun decimal(e: Expr) = Evaluator.decimal(e)
    private fun number(v: Value): Num = fill(v).let { exact(it) ?: decimal(it) } ?: throw CalcError(Problem.NEEDS_NUMBER)

    private fun sides(e: Expr, f: (Expr) -> Value): Value = if (e is Expr.Eq) Form(Expr.Eq(f(e.a).expr, f(e.b).expr)) else f(e)

    private fun work(e: Expr): Value {
        val rounded = e.any { it is Expr.Lit && it.n.decimal }
        return exact(e) ?: (if (rounded) decimal(e) else null) ?: symja(SymjaText.write(e)).toValue()
    }

    private fun ask(function: String, v: Value): Value = if (v is Num) v else sides(fill(v)) { symja("$function(${SymjaText.write(it)})").toValue() }

    private fun symja(command: String): Expr = SymjaText.read((algebra ?: throw NeedsAlgebra()).run(command))

    private companion object {
        const val MAX_FACTOR_BITS = 200
        const val MAX_READABLE = 50
        const val MAX_SQUARE = 5000L

        /** √8 is 2√2, √(1/2) is √2/2. */
        fun surd(r: Rational): Value {
            var inside = r.num * r.den; var outside = BigInteger.ONE
            for (p in 2L..MAX_SQUARE) {
                val square = BigInteger.valueOf(p * p)
                if (square > inside) break
                while (inside.mod(square).signum() == 0) { inside /= square; outside *= BigInteger.valueOf(p) }
            }
            return Form(SymjaText.tidy(Expr.Mul(listOf(Expr.Lit(Num(Rational.of(outside, r.den))), Expr.Root(Expr.Lit(Num(Rational.of(inside))))))))
        }
    }
}
