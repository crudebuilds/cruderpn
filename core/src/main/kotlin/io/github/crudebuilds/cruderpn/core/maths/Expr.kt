package io.github.crudebuilds.cruderpn.core.maths

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A mathematical expression, kept in the shape it was written in.
 * It is saved on people's phones, so neither the names in [SerialName] nor those of the properties may ever change.
 */
@Serializable
sealed interface Expr {
    @Serializable
    @SerialName("lit")
    data class Lit(val n: Num) : Expr

    /** A letter. π, e, i and the degree sign, which stands for π/180, are the constants, A to C the memories. */
    @Serializable
    @SerialName("sym")
    data class Sym(val name: String) : Expr

    @Serializable
    @SerialName("neg")
    data class Neg(val a: Expr) : Expr

    @Serializable
    @SerialName("add")
    data class Add(val terms: List<Expr>) : Expr

    @Serializable
    @SerialName("mul")
    data class Mul(val factors: List<Expr>) : Expr

    @Serializable
    @SerialName("div")
    data class Div(val a: Expr, val b: Expr) : Expr

    @Serializable
    @SerialName("pow")
    data class Pow(val a: Expr, val b: Expr) : Expr

    @Serializable
    @SerialName("root")
    data class Root(val a: Expr, val n: Int = 2) : Expr

    /** A function, by the name it has in Symja, see [Functions]. */
    @Serializable
    @SerialName("call")
    data class Call(val name: String, val args: List<Expr>) : Expr

    @Serializable
    @SerialName("eq")
    data class Eq(val a: Expr, val b: Expr) : Expr

    /** What Symja answers when there can be several results: {{x->2},{x->3}}. */
    @Serializable
    @SerialName("items")
    data class Items(val items: List<Expr>) : Expr

    val parts: List<Expr>
        get() = when (this) {
            is Lit, is Sym -> emptyList()
            is Neg -> listOf(a)
            is Root -> listOf(a)
            is Add -> terms
            is Mul -> factors
            is Call -> args
            is Items -> items
            is Div -> listOf(a, b)
            is Pow -> listOf(a, b)
            is Eq -> listOf(a, b)
        }

    /** The letters in it that aren't constants, in the order in which they appear. */
    val unknowns: Set<String>
        get() = when {
            this !is Sym -> parts.flatMapTo(LinkedHashSet()) { it.unknowns }
            name in CONSTANTS -> emptySet()
            else -> setOf(name)
        }

    /** The same expression with [f] applied to each of its [parts]. */
    fun map(f: (Expr) -> Expr): Expr = when (this) {
        is Lit, is Sym -> this
        is Neg -> Neg(f(a))
        is Root -> Root(f(a), n)
        is Add -> Add(terms.map(f))
        is Mul -> Mul(factors.map(f))
        is Call -> Call(name, args.map(f))
        is Items -> Items(items.map(f))
        is Div -> Div(f(a), f(b))
        is Pow -> Pow(f(a), f(b))
        is Eq -> Eq(f(a), f(b))
    }

    /** Whether [p] is true of the expression or of anything in it. */
    fun any(p: (Expr) -> Boolean): Boolean = p(this) || parts.any { it.any(p) }

    /** What it is made of all the way down, also what a decimal remembers. */
    private val inside get() = if (this is Lit) listOfNotNull(n.exact?.e) else parts
    private val depth: Int get() = 1 + (inside.maxOfOrNull { it.depth } ?: 0)
    private val size: Int get() = 1 + inside.sumOf { it.size }

    /**
     * Whether it can still be drawn and saved, which goes through it level by level, on threads with little memory for calls.
     * The JSON library gives up on what is much deeper, and then nothing in the file could be read any more.
     */
    val fits get() = depth <= MAX_DEPTH && size <= MAX_SIZE

    companion object {
        private const val MAX_DEPTH = 100
        private const val MAX_SIZE = 10_000
        private val CONSTANTS = setOf("π", "e", "i", "°")

        fun int(n: Long) = Lit(Num(Rational.of(n)))

        /** Reads typed text, or throws a [CalcError]. */
        fun parse(s: String): Expr = Parser(s).all()
    }
}
