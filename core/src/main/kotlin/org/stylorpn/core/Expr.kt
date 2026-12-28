package org.stylorpn.core

/** A mathematical expression, kept in the shape it was written in. */
sealed interface Expr {
    data class Lit(val n: Num) : Expr
    /** A letter. π, e and i are the constants, A to C the memories. */
    data class Sym(val name: String) : Expr
    data class Neg(val a: Expr) : Expr
    data class Add(val terms: List<Expr>) : Expr
    data class Mul(val factors: List<Expr>) : Expr
    data class Div(val a: Expr, val b: Expr) : Expr
    data class Pow(val a: Expr, val b: Expr) : Expr
    data class Root(val a: Expr, val n: Int = 2) : Expr
    data class Call(val name: String, val args: List<Expr>) : Expr
    data class Eq(val a: Expr, val b: Expr) : Expr
    /** What Symja answers when there can be several results: {{x->2},{x->3}}. */
    data class Items(val items: List<Expr>) : Expr

    val parts: List<Expr> get() = when (this) {
        is Lit, is Sym -> emptyList()
        is Neg -> listOf(a); is Root -> listOf(a)
        is Add -> terms; is Mul -> factors; is Call -> args; is Items -> items
        is Div -> listOf(a, b); is Pow -> listOf(a, b); is Eq -> listOf(a, b)
    }

    fun map(f: (Expr) -> Expr): Expr = when (this) {
        is Lit, is Sym -> this
        is Neg -> Neg(f(a)); is Root -> Root(f(a), n)
        is Add -> Add(terms.map(f)); is Mul -> Mul(factors.map(f)); is Call -> Call(name, args.map(f)); is Items -> Items(items.map(f))
        is Div -> Div(f(a), f(b)); is Pow -> Pow(f(a), f(b)); is Eq -> Eq(f(a), f(b))
    }

    fun any(p: (Expr) -> Boolean): Boolean = p(this) || parts.any { it.any(p) }
    val unknowns: Set<String> get() = if (this is Sym) if (name in CONSTANTS) emptySet() else setOf(name) else parts.flatMapTo(LinkedHashSet()) { it.unknowns }

    companion object {
        val CONSTANTS = setOf("π", "e", "i")
        fun int(n: Long) = Lit(Num(Rational.of(n)))
        fun parse(s: String): Expr = Parser(s).all()
    }
}
