package io.github.crudebuilds.cruderpn.core.maths

/** Symja's notation. */
internal object SymjaText {
    fun write(e: Expr): String = when (e) {
        is Expr.Lit -> "(${e.n.r})"
        is Expr.Sym -> CONSTANTS[e.name] ?: e.name
        is Expr.Neg -> "(-${write(e.a)})"
        is Expr.Add -> e.terms.joinToString("+", "(", ")") { write(it) }
        is Expr.Mul -> e.factors.joinToString("*", "(", ")") { write(it) }
        is Expr.Div -> "(${write(e.a)}/${write(e.b)})"
        is Expr.Pow -> "(${write(e.a)}^${write(e.b)})"
        is Expr.Root -> "(${write(e.a)}^(1/${e.n}))"
        is Expr.Call -> e.name + e.args.joinToString(",", "(", ")") { write(it) }
        is Expr.Eq -> "${write(e.a)}==${write(e.b)}"
        is Expr.Items -> e.items.joinToString(",", "{", "}") { write(it) }
    }

    /** Reads an answer, or says that there is none. */
    fun read(answer: String): Expr {
        // It breaks long lines, and with a backslash also in the middle of a number.
        val e = Expr.parse(answer.replace("\\\n", "").replace("\n", ""))
        if (e.any { it is Expr.Call && it.name in INFINITE }) throw CalcError(Problem.DIVISION_BY_ZERO)
        if (e.any { it is Expr.Call && it.name in UNANSWERED }) throw CalcError(Problem.NO_ANSWER)
        return tidy(e)
    }

    private val CONSTANTS = mapOf("π" to "Pi", "e" to "E", "i" to "I", "°" to "(Pi/180)")
    private val INFINITE = setOf("ComplexInfinity", "DirectedInfinity", "Indeterminate", "Infinity")

    /** Symja returns a question it can't answer. */
    private val UNANSWERED = setOf("Integrate", "Solve", "NSolve", "D", "Failed", "Aborted")

    /** Symja prints -1+x and 1/3*x^2. People write x-1 and x^2/3. */
    fun tidy(x: Expr): Expr = when (val e = x.map(::tidy)) {
        is Expr.Neg -> if (e.a is Expr.Lit) Expr.Lit(-e.a.n) else e
        is Expr.Div -> quotient(e.a, e.b)
        is Expr.Pow -> rootIndex(e.b)?.let { Expr.Root(e.a, it) } ?: e
        is Expr.Mul -> product(e.factors)
        is Expr.Add -> sum(e)
        else -> e
    }

    private fun quotient(a: Expr, b: Expr): Expr = when {
        a is Expr.Lit && b is Expr.Lit && b.n.r.sign != 0 -> Expr.Lit(a.n / b.n)
        a is Expr.Neg -> Expr.Neg(Expr.Div(a.a, b))
        a is Expr.Lit && a.n.r.sign < 0 -> Expr.Neg(Expr.Div(Expr.Lit(-a.n), b))
        else -> Expr.Div(a, b)
    }

    /** The 3 of a power of 1/3, which is shown as a root. */
    private fun rootIndex(power: Expr): Int? {
        val r = (power as? Expr.Lit)?.n?.r ?: return null
        return if (r.num.toString() == "1" && r.den.bitLength() in 2..6) r.den.toInt() else null
    }

    /** Symja has the highest power last. A sum shouldn't start with a minus if it can start without. */
    private fun sum(e: Expr.Add): Expr {
        val terms = if (e.unknowns.isEmpty()) e.terms else e.terms.reversed()
        val first = terms.indexOfFirst { Write.level(it) != Write.NEG }
        return Expr.Add(if (first > 0) listOf(terms[first]) + terms.filterIndexed { k, _ -> k != first } else terms)
    }

    /** Puts the number first, its denominator under the whole product, and its sign before it. */
    private fun product(factors: List<Expr>): Expr {
        val (number, others) = collect(factors)
        if (others.isEmpty()) return Expr.Lit(number)
        val size = if (number.r.sign < 0) -number else number
        val top = if (size.decimal) size else Num(Rational.of(size.r.num))
        val above = if (top.r == Rational.ONE) others else listOf(Expr.Lit(top)) + others
        val whole = above.singleOrNull() ?: Expr.Mul(above)
        val result = if (size.decimal || size.r.isInteger) {
            whole
        } else {
            val bottom = Expr.Lit(Num(Rational.of(size.r.den)))
            if (whole is Expr.Div) Expr.Div(whole.a, product(listOf(bottom, whole.b))) else Expr.Div(whole, bottom)
        }
        return if (number.r.sign < 0) Expr.Neg(result) else result
    }

    /** All the numbers among the factors multiplied, and the rest, with an i in front. */
    private fun collect(factors: List<Expr>): Pair<Num, List<Expr>> {
        var number = Num(Rational.ONE)
        val others = ArrayList<Expr>()

        fun add(f: Expr) {
            when (f) {
                is Expr.Lit -> number *= f.n
                is Expr.Mul -> f.factors.forEach(::add)
                is Expr.Neg -> {
                    number = -number
                    add(f.a)
                }
                else -> others += f
            }
        }
        factors.forEach(::add)
        return number to others.sortedBy { it != Expr.Sym("i") }
    }
}
