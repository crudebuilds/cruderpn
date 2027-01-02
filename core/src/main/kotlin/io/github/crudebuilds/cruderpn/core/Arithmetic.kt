package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Algebra
import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Check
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
import io.github.crudebuilds.cruderpn.core.maths.isNegative
import io.github.crudebuilds.cruderpn.core.maths.rootOf
import io.github.crudebuilds.cruderpn.core.maths.toValue

/** The keys that put two values together as a formula. */
internal val SIGNS = listOf(Key.ADD, Key.SUB, Key.MUL, Key.DIV, Key.POW)

/** Two values with one of the [SIGNS] between them, before anything is worked out. */
internal fun together(sign: Key, a: Expr, b: Expr): Expr = when (sign) {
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
        Key.ROOT -> both(a, b, ::root)
        Key.MIN -> if (number(b) < number(a)) plain(b) else plain(a)
        Key.MAX -> if (number(b) > number(a)) plain(b) else plain(a)
        Key.EQUATION -> equation(a, b)
        else -> numbers(k, number(a), number(b))
    }

    /** The [n]th root. An odd one of a negative number is negative, while a power of 1/3 is the complex one, as in most of mathematics. */
    private fun root(x: Expr, n: Expr): Expr {
        val odd = exact(n)?.r?.let { it.isInteger && it.num.testBit(0) } == true
        val negative = odd && decimal(x)?.let { it.r.sign < 0 } == true
        val power = Expr.Pow(if (negative) Expr.Neg(x) else x, Expr.Div(Expr.int(1), n))
        return if (negative) Expr.Neg(power) else power
    }

    private fun equation(a: Value, b: Value): Value {
        val left = fill(a)
        val right = fill(b)
        if (left is Expr.Eq || right is Expr.Eq) throw CalcError(Problem.ALREADY_EQUATION)
        return Form(Expr.Eq(left, right), open = listOf(a, b).any { it is Form && it.open })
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
        Key.WORK_OUT -> if (v is Form) workOut(v) else asDecimal(v)
        Key.EXACT -> asExact(v)
        Key.EQUALS -> evaluate(v)
        Key.APPROX -> if (v is Num && v.decimal) asExact(v) else asDecimal(v)
        Key.ROUND2 -> number(v).round(2)
        Key.ABS -> if (number(v).r.sign < 0) change(Key.NEG, plain(v)) else plain(v)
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
        Key.DIFF -> sides(fill(v)) { derivative(it, letter(it)).toValue() }
        Key.INTEGRATE -> sides(fill(v), ::integral)
        else -> error("$k doesn't take one value")
    }

    private fun root(e: Expr): Value = exact(e)?.takeIf { it.r.sign >= 0 }?.let(::rootOf) ?: work(Expr.Root(e))

    private fun negative(e: Expr): Value = exact(e)?.let { -it } ?: if (e is Expr.Neg) e.a.toValue() else simplified(Expr.Neg(e))

    /** Only what was written by hand is looked at again. What has been worked out would only change its looks, and take its time. */
    private fun workOut(v: Form): Value {
        val answer = answer(fill(v))
        val done = if (v.open) line(answer?.toValue() ?: v) else answer?.toValue() ?: v
        return if (done.expr == v.e) asDecimal(done) else done
    }

    private fun evaluate(v: Value): Value {
        if (v is Num) return v
        val e = fill(v)
        return answer(e)?.let(::work) ?: sides(e, ::work)
    }

    private fun derivative(e: Expr, x: String) = symja("D(${SymjaText.write(e)},$x)", isRounded(e))

    /** Symja sometimes leaves out a part of it, mostly of a product with roots. Without its brackets that can be done. */
    private fun integral(e: Expr): Value {
        val x = letter(e)
        for (way in listOf("", "Expand")) {
            val found = symja("Integrate($way(${SymjaText.write(e)}),$x)", isRounded(e))
            if (Check.same(e, derivative(found, x), unsure = true)) return found.toValue()
        }
        throw CalcError(Problem.NO_ANSWER)
    }

    /** 1/3 as 0.333, and √2 as 1.414, which remembers what it was. */
    private fun asDecimal(v: Value): Value {
        if (v is Num) return if (v.r.isInteger) v else v.copy(decimal = true)
        val result = sides(fill(v)) { exact(it)?.copy(decimal = true) ?: decimal(it) ?: simplified(it, "N", decimals = true) }
        return if (result is Num) result.copy(exact = v as Form) else result
    }

    /** What a decimal was before, or else the fraction that it is. In a formula, that goes for every number. */
    private fun asExact(v: Value): Value = when {
        v is Form && (v.open || isRounded(v.e)) -> {
            val e = fractions(fill(v))
            line((answer(e) ?: e).toValue()).let { (it as? Num)?.exact ?: it }
        }
        v !is Num || !v.decimal -> v
        v.exact != null -> v.exact
        Format.fitsAsFraction(v) -> v.copy(decimal = false)
        else -> throw CalcError(Problem.NO_FRACTION)
    }

    private fun fractions(e: Expr): Expr = if (e is Expr.Lit) asExact(e.n).expr else e.map(::fractions)

    private fun primes(n: Num): Value {
        if (!n.r.isInteger || n.r.bits > MAX_FACTOR_BITS) throw CalcError(Problem.NEEDS_WHOLE_NUMBER)
        // Of a large negative number it forgets the sign.
        val powers = (symja("FactorInteger(${n.r.num.abs()})", decimals = false) as Expr.Items).items.map { (it as Expr.Items).items }
        val f = powers.map { (prime, times) -> if (times == Expr.int(1)) prime else Expr.Pow(prime, times) }
        val product = f.singleOrNull() ?: Expr.Mul(f)
        return (if (n.r.sign < 0) opposite(product) else product).toValue()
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

    /** A number as an angle in the unit that is set, if it isn't one already. */
    private fun angle(x: Expr) = if (degrees) Functions.angle(x) else x

    /** What the inverse function [e] is worth in the unit that is set, or in [degrees]. */
    private fun angleOf(e: Expr.Call, degrees: Boolean = this.degrees): Value {
        val known = Functions.knownAngle(e)
        val rounded = isRounded(e)
        return when {
            known != null && (degrees || known.sign == 0) -> Num(known, rounded)
            known != null && !rounded -> Form(SymjaText.tidy(Expr.Mul(listOf(Expr.Lit(Num(known / HALF_TURN)), PI))))
            else -> worth(inUnit(e, degrees))
        }
    }

    private fun inUnit(e: Expr.Call, degrees: Boolean = this.degrees) = if (degrees) Functions.inDegrees(e) ?: e else e

    /** Works out what was written, with every function as its key would do it. */
    fun line(v: Value): Value = if (v is Num) v else sides(fill(v)) { work(functions(it)) }

    /** From the inside out. */
    private fun functions(e: Expr): Expr {
        Functions.givenInDegrees(e)?.let { return angleOf(it.map(::functions) as Expr.Call, degrees = true).expr }
        val f = e.map(::functions)
        return when {
            f is Expr.Call && Functions.givesAngle(f) -> angleOf(f, degrees = false).expr
            Functions.hasKey(f) -> worth(f).expr
            else -> f
        }
    }

    // --- What was done ---

    /** What [k] is about to do to [values], or has done, as people write it: with the memories in it, on both sides of an equation. */
    fun task(k: Key, values: List<Value>): Expr {
        val given = values.map { fill(it) }
        val one = given[0]
        if (k == Key.EQUATION) return Expr.Eq(one, given[1])
        if (k == Key.SOLVE) return one as? Expr.Eq ?: Expr.Eq(one, Expr.int(0))
        if (k in listOf(Key.EQUALS, Key.WORK_OUT, Key.EXACT)) answer(one)?.let { return it }
        if (given.none { it is Expr.Eq }) return written(k, given)
        return Expr.Eq(written(k, given.map { (it as? Expr.Eq)?.a ?: it }), written(k, given.map { (it as? Expr.Eq)?.b ?: it }))
    }

    private fun written(k: Key, given: List<Expr>): Expr {
        val a = given[0]

        fun call(name: String, vararg args: Expr) = Expr.Call(name, args.toList())

        fun percent(b: Expr) = Expr.Div(b, HUNDRED)
        return when (k) {
            Key.SUM -> given.singleOrNull() ?: Expr.Add(given)
            Key.PRODUCT -> given.singleOrNull() ?: Expr.Mul(given)
            in SIGNS -> together(k, a, given[1])
            Key.ROOT -> {
                val n = exact(given[1])?.r?.takeIf { it.isInteger && it.num.bitLength() < 31 && it.sign != 0 }?.num?.toInt()
                when {
                    n == null -> Expr.Pow(a, Expr.Div(Expr.int(1), given[1]))
                    n > 0 -> Expr.Root(a, n)
                    else -> Expr.Div(Expr.int(1), Expr.Root(a, -n))
                }
            }
            Key.MIN -> call("Min", a, given[1])
            Key.MAX -> call("Max", a, given[1])
            Key.MOD -> call("Mod", a, given[1])
            Key.PCT -> Expr.Mul(listOf(a, percent(given[1])))
            Key.PCT_ADD -> Expr.Mul(listOf(a, together(Key.ADD, Expr.int(1), percent(given[1]))))
            Key.PCT_SUB -> Expr.Mul(listOf(a, together(Key.SUB, Expr.int(1), percent(given[1]))))
            Key.PCT_CHANGE -> Expr.Mul(listOf(Expr.Div(together(Key.SUB, given[1], a), a), HUNDRED))
            Key.PCT_TOTAL -> Expr.Mul(listOf(Expr.Div(given[1], a), HUNDRED))
            Key.SQUARE -> Expr.Pow(a, Expr.int(2))
            Key.INV -> Expr.Div(Expr.int(1), a)
            Key.SQRT -> Expr.Root(a)
            Key.NEG -> Expr.Neg(a)
            Key.ABS -> call("Abs", a)
            Key.WHOLE -> call("IntegerPart", a)
            Key.FRACTION -> call("FractionalPart", a)
            Key.SIN -> call("Sin", angle(a))
            Key.COS -> call("Cos", angle(a))
            Key.TAN -> call("Tan", angle(a))
            Key.ASIN -> inUnit(call("ArcSin", a))
            Key.ACOS -> inUnit(call("ArcCos", a))
            Key.ATAN -> inUnit(call("ArcTan", a))
            Key.LN -> call("Log", a)
            Key.LOG -> Functions.log(a)
            Key.EXP -> Expr.Pow(Expr.Sym("e"), a)
            Key.TEN_POW -> Expr.Pow(Expr.int(10), a)
            Key.DIFF -> call("D", a, Expr.Sym(letter(a)))
            Key.INTEGRATE -> call("Integrate", a, Expr.Sym(letter(a)))
            // The rest only gives it another shape.
            else -> a
        }
    }

    // --- Equations ---

    /** The 2 of x = 2, or null if [e] is something else. */
    private fun answer(e: Expr): Expr? = (e as? Expr.Eq)?.takeIf { it.a is Expr.Sym && it.b.unknowns.isEmpty() }?.b

    /** The solutions as x = 2 and x = 3, one value each. */
    fun solve(v: Value): List<Value> {
        val e = fill(v)
        val x = letter(e)
        val equation = SymjaText.write(if (e is Expr.Eq) e else Expr.Eq(e, Expr.int(0)))
        val exactly = "Solve($equation,$x)"
        // Symja makes mistakes here, but not the same ones in every way.
        val asNumbers = if (e.unknowns.size == 1) listOf("NSolve($equation,$x)", "NSolve(N($equation),$x)") else emptyList()
        var long: List<Value>? = null
        for (way in listOf(exactly) + asNumbers) {
            val found = solutions(way, e, x, decimals = isRounded(e) || way != exactly, last = way != exactly) ?: continue
            // Nobody wants to read the exact roots of most cubics, so long ones become decimals.
            if (way != exactly || asNumbers.isEmpty() || found.all { isReadable(it.expr) }) return found
            long = found
        }
        return long ?: throw CalcError(Problem.NO_ANSWER)
    }

    /** Null if there is no answer this way, or a wrong one. */
    private fun solutions(way: String, e: Expr, x: String, decimals: Boolean, last: Boolean): List<Value>? {
        val sets = try {
            (symja(way, decimals) as? Expr.Items)?.items ?: return null
        } catch (problem: CalcError) {
            if (problem.problem == Problem.TOO_SLOW && last) throw problem
            return null
        }
        // A solution that asks nothing of the letter.
        if (Expr.Items(emptyList()) in sets) throw CalcError(Problem.ALWAYS_TRUE)
        val found = sets.flatMap { (it as? Expr.Items)?.items ?: return null }.distinct().groupBy {
            Check.solution(
                e,
                x,
                (it as Expr.Eq).b,
            )
        }
        val right = found[Check.Solution.RIGHT]
        return when {
            Check.Solution.WRONG in found -> null
            right != null -> right.map(::Form)
            // It says so too when it only hasn't found one of e^x = x + 7.
            e.any { it is Expr.Call || (it is Expr.Pow && it.b.unknowns.isNotEmpty()) } -> null
            else -> throw CalcError(Problem.NO_SOLUTION)
        }
    }

    /** Not all three roots of x³ = −5 as something times (−5)^(1/3), and nothing with ProductLog. */
    private fun isReadable(e: Expr): Boolean {
        val strange = e.any {
            ((it is Expr.Pow || it is Expr.Root) && it.parts[0].toValue().isNegative) || (it is Expr.Call && !Functions.isCommon(it))
        }
        return !strange && Write.text(e).length <= MAX_READABLE
    }

    /** The letter to solve for: x or y if there is one. */
    private fun letter(e: Expr): String {
        val letters = e.unknowns
        return listOf("x", "y").firstOrNull { it in letters } ?: letters.firstOrNull() ?: throw CalcError(Problem.NEEDS_LETTER)
    }

    // --- Working things out ---

    /** With the memories in it. */
    fun fill(v: Value) = fill(v.expr)

    /** Puts in the memories. */
    private fun fill(e: Expr): Expr {
        if (e is Expr.Sym && e.name[0] in MEMORIES) return (memory[e.name[0]] ?: throw CalcError(Problem.EMPTY_MEMORY, e.name)).expr
        // An equation can be kept in a memory, but not be a part of something else.
        val filled = e.map { part -> fill(part).also { if (it is Expr.Eq) throw CalcError(Problem.ALREADY_EQUATION) } }
        // As with the key for roots.
        val isOddOfNegative = filled is Expr.Root && filled.n % 2 == 1 && filled.a.toValue().isNegative
        return if (isOddOfNegative) Expr.Neg(filled.copy(a = opposite(filled.a))) else filled
    }

    private fun opposite(e: Expr) = if (e is Expr.Lit) Expr.Lit(-e.n) else Expr.Neg(e)

    private fun exact(e: Expr) = Evaluator.exact(e)

    private fun decimal(e: Expr) = Evaluator.decimal(e)

    /** With the memories in it, but not worked out further than a number can be exactly. */
    private fun plain(v: Value): Value = fill(v).let { exact(it) ?: it.toValue() }

    private fun number(v: Value): Num = fill(v).let { exact(it) ?: decimal(it) } ?: throw CalcError(Problem.NEEDS_NUMBER)

    /** Does the same to both sides of an equation. */
    private fun sides(e: Expr, f: (Expr) -> Value): Value = if (e is Expr.Eq) Form(Expr.Eq(f(e.a).expr, f(e.b).expr)) else f(e)

    private fun work(e: Expr): Value {
        return exact(e) ?: (if (isRounded(e)) decimal(e) else null) ?: simplified(e)
    }

    /** What Symja makes of [e], by itself or with one of its functions. If that is worth something else, [e] stays as it is. */
    private fun simplified(e: Expr, function: String = "", decimals: Boolean = isRounded(e)): Value {
        val answer = symja("$function(${SymjaText.write(e)})", decimals)
        return (if (Check.same(e, answer)) answer else SymjaText.tidy(e, decimals)).toValue()
    }

    private fun isRounded(e: Expr) = e.any { it is Expr.Lit && it.n.decimal }

    private fun ask(function: String, v: Value): Value = if (v is Num) v else sides(fill(v)) { simplified(it, function) }

    private fun symja(command: String, decimals: Boolean): Expr = SymjaText.read((algebra ?: throw NeedsAlgebra()).run(command), decimals)

    private companion object {
        const val MAX_FACTOR_BITS = 200
        const val MAX_READABLE = 50
        val HALF_TURN = Rational.of(180)
        val HUNDRED = Expr.int(100)
        val PI = Expr.Sym("π")
    }
}
