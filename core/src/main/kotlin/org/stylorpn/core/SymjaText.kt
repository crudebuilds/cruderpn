package org.stylorpn.core

/** Symja's notation. */
internal object SymjaText {
    fun write(e: Expr): String = when (e) {
        is Expr.Lit -> "(${e.n.r})"
        is Expr.Sym -> when (e.name) { "π" -> "Pi"; "e" -> "E"; "i" -> "I"; else -> e.name }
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
        val e = Expr.parse(answer)
        if (e.any { it is Expr.Call && it.name in INFINITE }) throw CalcError(Problem.DIVISION_BY_ZERO)
        if (e.any { it is Expr.Call && it.name in UNANSWERED }) throw CalcError(Problem.NO_ANSWER)
        return tidy(e)
    }

    private val INFINITE = setOf("ComplexInfinity", "DirectedInfinity", "Indeterminate", "Infinity")
    /** Symja returns a question it can't answer. */
    private val UNANSWERED = setOf("Integrate", "Solve", "NSolve", "D", "Failed", "Aborted")

    /** Symja prints -1+x and 1/3*x^2. People write x-1 and x^2/3. */
    fun tidy(x: Expr): Expr {
        val e = x.map(::tidy)
        return when {
            e is Expr.Neg && e.a is Expr.Lit -> Expr.Lit(-e.a.n)
            e is Expr.Div && e.a is Expr.Lit && e.b is Expr.Lit && e.b.n.r.sign != 0 -> Expr.Lit(e.a.n / e.b.n)
            e is Expr.Pow && e.b is Expr.Lit && e.b.n.r.num.bitLength() == 1 && e.b.n.r.sign > 0 && e.b.n.r.den.bitLength() in 2..6 -> Expr.Root(e.a, e.b.n.r.den.toInt())
            e is Expr.Div && e.a is Expr.Neg -> Expr.Neg(Expr.Div(e.a.a, e.b))
            e is Expr.Div && e.a is Expr.Lit && e.a.n.r.sign < 0 -> Expr.Neg(Expr.Div(Expr.Lit(-e.a.n), e.b))
            e is Expr.Mul -> product(e.factors)
            e is Expr.Add -> {
                val t = if (e.unknowns.isEmpty()) e.terms else e.terms.reversed()
                val first = t.indexOfFirst { Write.level(it) != Write.NEG }
                Expr.Add(if (first > 0) listOf(t[first]) + t.filterIndexed { k, _ -> k != first } else t)
            }
            else -> e
        }
    }

    private fun product(factors: List<Expr>): Expr {
        var c = Num(Rational.ONE)
        val rest = ArrayList<Expr>()
        fun add(f: Expr) { when (f) { is Expr.Lit -> c *= f.n; is Expr.Neg -> { c = -c; add(f.a) }; is Expr.Mul -> f.factors.forEach(::add); else -> rest += f } }
        factors.forEach(::add)
        rest.sortBy { if (it == Expr.Sym("i")) 0 else 1 }
        if (rest.isEmpty()) return Expr.Lit(c)
        val top = c.r.num.abs(); val m = if (c.decimal) Expr.Lit(if (c.r.sign < 0) -c else c) else Expr.Lit(Num(Rational.of(top)))
        val up = if (m.n.r == Rational.ONE) rest else listOf(m) + rest
        val div = up.singleOrNull() as? Expr.Div
        var r = up.singleOrNull() ?: Expr.Mul(up)
        if (!c.decimal && !c.r.isInteger) r = if (div != null) Expr.Div(div.a, product(listOf(Expr.Lit(Num(Rational.of(c.r.den))), div.b))) else Expr.Div(r, Expr.Lit(Num(Rational.of(c.r.den))))
        return if (c.r.sign < 0) Expr.Neg(r) else r
    }
}
