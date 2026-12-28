package org.stylorpn.core

/** Works out an expression without Symja. */
internal object Evaluator {
    private class Irrational : RuntimeException() { override fun fillInStackTrace() = this }

    /** Puts in the memories. */
    fun fill(e: Expr, memory: Map<Char, Value>): Expr =
        if (e is Expr.Sym && e.name[0] in MEMORIES) (memory[e.name[0]] ?: throw CalcError(Problem.EMPTY_MEMORY, e.name)).expr else e.map { fill(it, memory) }

    /** The value if it is a plain number, or null when a root, π or a letter stands in the way. */
    fun exact(e: Expr): Num? = try { calc(e, false) } catch (_: Irrational) { null }

    /** The value as a decimal, or null if it has letters or functions in it. */
    fun decimal(e: Expr): Num? = try { calc(e, true).copy(decimal = true) } catch (_: Irrational) { null }

    private fun calc(e: Expr, round: Boolean): Num {
        fun at(x: Expr) = calc(x, round)
        fun need(ok: Boolean) { if (!ok) throw Irrational() }
        return when (e) {
            is Expr.Lit -> e.n
            is Expr.Sym -> { need(round); when (e.name) { "π" -> Num.PI; "e" -> Num.E; else -> throw Irrational() } }
            is Expr.Neg -> -at(e.a)
            is Expr.Add -> e.terms.map(::at).reduce(Num::plus)
            is Expr.Mul -> e.factors.map(::at).reduce(Num::times)
            is Expr.Div -> at(e.a) / at(e.b)
            is Expr.Pow -> { val a = at(e.a); val b = at(e.b); need(b.r.isInteger || (round || a.decimal || b.decimal) && a.r.sign >= 0); a.pow(b) }
            is Expr.Root -> {
                val a = at(e.a); need(a.r.sign >= 0)
                if (e.n == 2) a.sqrt().also { need(round || a.decimal || !it.decimal) } else { need(round || a.decimal); a.pow(Num(Rational.ONE / Rational.of(e.n.toLong()))) }
            }
            else -> throw Irrational()
        }
    }
}
