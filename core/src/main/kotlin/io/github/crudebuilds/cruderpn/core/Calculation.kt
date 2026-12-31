package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Evaluator
import io.github.crudebuilds.cruderpn.core.maths.Expr
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Num
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Rational
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.asCalculated
import io.github.crudebuilds.cruderpn.core.maths.expr
import io.github.crudebuilds.cruderpn.core.maths.toValue
import java.math.BigDecimal

/** A line of the worksheet: what was to be worked out, and what came of it. Only an equation can have several [results]. */
data class Calculation(val task: Expr, val results: List<Value>) {
    /** Whether there is anything to see. 1/3 = 1/3 says nothing. */
    val saysSomething get() = Write.text(task) != results.joinToString(BETWEEN, transform = Write::text)

    /** Whether it is small enough to be drawn and saved. */
    val fits get() = task.fits && results.all { it.expr.fits }

    // --- As text ---

    /** With all digits, for people to read and for [read] to go on with. */
    val text get() = "${line(task)} ${sign(Write::text)} ${results.joinToString(BETWEEN) { result(it.expr) }}"

    /** What stands between the task and the result. It goes by how numbers are [written], so that the line is true as it stands. */
    private fun sign(written: (Num) -> String): Char {
        if (task is Expr.Eq || results.any { it.expr is Expr.Eq }) return FOLLOWS
        val result = written(results.singleOrNull() as? Num ?: return EQUAL)
        val shown = Expr.parse(result).asCalculated().toValue() as Num
        val said = task.withNumbers { Expr.parse(written(it)).asCalculated() }
        val (exact, near) = try {
            Evaluator.exact(said) to Evaluator.decimal(said)
        } catch (_: CalcError) {
            null to null
        }
        val isTrue = when {
            exact != null -> exact.r == shown.r
            // A root or a function: as many digits as there can be are never all.
            '/' !in result && result.count(Char::isDigit) >= MANY -> false
            else -> near == null || short(near.r) == short(shown.r)
        }
        return if (isTrue) EQUAL else ABOUT
    }

    private fun Expr.withNumbers(f: (Num) -> Expr): Expr = if (this is Expr.Lit) f(n) else map { it.withNumbers(f) }

    // --- As in print ---

    /** As LaTeX, in pieces between which a new row can begin. */
    fun tex(print: Print): List<String> {
        val sign = TEX.getValue(sign(print::plain))
        return texPieces(task, print) + results.mapIndexed { k, v -> (if (k == 0) "$sign " else "") + v.tex(print, k < results.lastIndex) }
    }

    private fun Value.tex(print: Print, more: Boolean) = print.tex(this) + if (more) "," else ""

    companion object {
        private const val EQUAL = '='
        private const val ABOUT = '≈'
        private const val FOLLOWS = '⇒'
        private val TEX = mapOf(EQUAL to "=", ABOUT to "\\approx", FOLLOWS to "\\Rightarrow")
        private const val BETWEEN = ", "
        private const val EQUATION = " = "
        private const val TIMES = " × "
        private const val OVER = " / "
        private val PLUS_OR_MINUS = Regex(" (?=[+−] )")

        /** Digits that count when two numbers are compared. Text keeps 15, so with much less the last ones hardly ever matter. */
        private const val DIGITS = 10

        /** What the display has room for. */
        private const val MANY = 12

        private fun short(r: Rational): BigDecimal = r.toDecimal(DIGITS).stripTrailingZeros()

        /** There is room around the outermost signs, and only there. That is how [expression] knows what belongs together. */
        private fun line(e: Expr): String = when (e) {
            is Expr.Eq -> line(e.a) + EQUATION + line(e.b)
            is Expr.Add -> signed(e.terms.map { Write.text(it, Write.MUL) }).joinToString("")
            is Expr.Mul if hasSign(e) -> e.factors.withIndex().joinToString(TIMES) { (k, f) -> Write.factor(f, first = k == 0) }
            is Expr.Div -> Write.text(e.a, Write.MUL) + OVER + Write.text(e.b, Write.POW)
            else -> Write.text(e)
        }.replace('*', '×').replace('-', '−')

        /** Nothing is to be done there any more, so only an equation has room. */
        private fun result(e: Expr): String =
            if (e is Expr.Eq) result(e.a) + EQUATION + result(e.b) else Write.text(e).replace('*', '×').replace('-', '−')

        private fun texPieces(e: Expr, print: Print): List<String> = when (e) {
            is Expr.Eq -> texPieces(e.a, print) + texPieces(e.b, print).let { listOf("= " + it.first()) + it.drop(1) }
            is Expr.Add -> signed(e.terms.map { print.tex(it, Write.MUL) }).map(String::trim)
            is Expr.Mul if hasSign(e) -> e.factors.mapIndexed { k, f -> (if (k == 0) "" else "\\times ") + print.factor(f, k == 0) }
            else -> listOf(print.tex(e))
        }

        /** 2x and 2√3 stay together. */
        private fun hasSign(e: Expr.Mul) = e.factors.drop(1).any { it is Expr.Lit || Write.level(it) < Write.POW }

        /** Each with its sign, but for a plus in front of all. */
        private fun signed(terms: List<String>) = terms.mapIndexed { k, t ->
            when {
                k == 0 -> t
                t.startsWith("-") -> " - ${t.drop(1)}"
                else -> " + $t"
            }
        }

        // --- Reading ---

        /** Reads what [text] writes, or throws a [CalcError]. */
        fun read(text: String): Calculation {
            val at = text.indexOf(" $FOLLOWS ").takeIf { it >= 0 } ?: maxOf(text.lastIndexOf(" $EQUAL "), text.lastIndexOf(" $ABOUT "))
            if (at < 0) throw CalcError(Problem.UNREADABLE)
            return Calculation(expression(text.take(at)), text.drop(at + SIGN).split(BETWEEN).map { expression(it).toValue() })
        }

        /** The sign and the space on both sides of it. */
        private const val SIGN = 3

        private fun expression(t: String): Expr {
            val sides = t.split(EQUATION)
            if (sides.size == 2) return Expr.Eq(expression(sides[0]), expression(sides[1]))
            val terms = t.split(PLUS_OR_MINUS)
            val factors = t.split(TIMES)
            val parts = t.split(OVER)
            return when {
                terms.size > 1 -> Expr.Add(
                    listOf(part(terms[0])) +
                        terms.drop(1).map { part(it.drop(2)).let { e -> if (it[0] == '+') e else Expr.Neg(e).asCalculated() } },
                )
                factors.size > 1 -> Expr.Mul(factors.map(::part))
                parts.size == 2 -> Expr.Div(part(parts[0]), part(parts[1]))
                else -> part(t)
            }
        }

        private fun part(t: String) = Expr.parse(t.replace('×', '*').replace('−', '-')).asCalculated()

        // --- What led where ---

        /**
         * Those of [all] that led to [values]: each with a result that is there, or that went into one that comes after it.
         * It goes by the values themselves, so nothing has to keep track of them while they are moved, kept, and saved. A number that
         * was typed counts as calculated if it has been.
         */
        fun leadingTo(values: Collection<Value>, all: List<Calculation>): List<Calculation> {
            if (all.isEmpty()) return all
            val needed = Needed()
            values.forEach { needed.add(it.expr) }
            return all
                .asReversed()
                .filter { c ->
                    // All of them, because each may be needed.
                    val used = c.results.count { needed.take(it.expr) } > 0
                    if (used) needed.add(c.task)
                    used
                }.asReversed()
        }
    }

    /** Expressions with all their parts, each as often as it occurs. */
    private class Needed {
        private val counts = HashMap<Any, Int>()

        /** 1/3 and 0.333 are the same number here, and so is what is left of one with 15 digits. A minus sign can end up elsewhere. */
        private fun key(e: Expr): Any = when (e) {
            is Expr.Lit -> short(e.n.r).abs()
            is Expr.Neg -> key(e.a)
            else -> e
        }

        fun add(e: Expr) {
            if (e !is Expr.Neg) counts.merge(key(e), 1, Int::plus)
            e.parts.forEach(::add)
            // 1 and 3 are in 1/3, where that is what is shown.
            val r = (e as? Expr.Lit)?.n?.takeIf { !it.decimal && !it.r.isInteger && Format.fitsAsFraction(it) }?.r ?: return
            for (part in listOf(r.num, r.den)) add(Expr.Lit(Num(Rational.of(part))))
        }

        /** Whether [e] is needed. If so, that is once less from now on. */
        fun take(e: Expr): Boolean {
            // Often only the 2 of x = 2 is used, or both sides on their own.
            if (e is Expr.Eq && key(e) !in counts) return if (e.a is Expr.Sym) take(e.b) else take(e.a) && take(e.b)
            val left = counts[key(e)] ?: return false
            if (left > 1) counts[key(e)] = left - 1 else counts.remove(key(e))
            return true
        }
    }
}
