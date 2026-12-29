package io.github.crudebuilds.cruderpn.core.maths

/** Works out an expression without Symja. */
internal object Evaluator {
    private val HALF_TURN = Num(Rational.of(180))

    /** Not an error: the expression has something in it that has no exact, or no numeric, value here. */
    private class Irrational : RuntimeException() {
        override fun fillInStackTrace() = this
    }

    /** The value if it is a plain number, or null when a root, π or a letter stands in the way. */
    fun exact(e: Expr): Num? = orNull { calc(e, round = false) }

    /** The value as a decimal, or null if it has letters in it, or no real value. */
    fun decimal(e: Expr): Num? = orNull { calc(e, round = true).copy(decimal = true) }

    private inline fun orNull(work: () -> Num): Num? = try {
        work()
    } catch (_: Irrational) {
        null
    }

    private fun need(ok: Boolean) {
        if (!ok) throw Irrational()
    }

    private fun calc(e: Expr, round: Boolean): Num {
        fun at(x: Expr) = calc(x, round)
        return when (e) {
            is Expr.Lit -> e.n
            is Expr.Sym -> constant(e.name, round)
            is Expr.Neg -> -at(e.a)
            is Expr.Add -> e.terms.map(::at).reduce(Num::plus)
            is Expr.Mul -> e.factors.map(::at).reduce(Num::times)
            is Expr.Div -> at(e.a) / at(e.b)
            is Expr.Pow -> at(e.b).let { if (it.r.sign == 0) Num(Rational.ONE, it.decimal) else power(at(e.a), it, round) }
            is Expr.Root -> root(at(e.a), e.n, round)
            is Expr.Call -> if (round) Functions.decimal(e.name, e.args.map(::at)) ?: throw Irrational() else throw Irrational()
            is Expr.Eq, is Expr.Items -> throw Irrational()
        }
    }

    private fun constant(name: String, round: Boolean): Num {
        need(round)
        return when (name) {
            "π" -> Num.PI
            "e" -> Num.E
            "°" -> Num.PI / HALF_TURN
            else -> throw Irrational()
        }
    }

    private fun power(a: Num, b: Num, round: Boolean): Num {
        need(b.r.isInteger || ((round || a.decimal || b.decimal) && a.r.sign >= 0))
        return a.pow(b)
    }

    private fun root(a: Num, n: Int, round: Boolean): Num {
        need(a.r.sign >= 0)
        val mayRound = round || a.decimal
        if (n == 2) return a.sqrt().also { need(mayRound || !it.decimal) }
        need(mayRound)
        return a.pow(Num(Rational.ONE / Rational.of(n.toLong())))
    }
}
