package io.github.crudebuilds.cruderpn.core.maths

/** Writes expressions as typed text, exactly, so that they can be read again. For how they look, see [Print]. */
object Write {
    private const val EQUATION = 0
    internal const val ADD = 1
    internal const val MUL = 2
    internal const val POW = 3
    internal const val ATOM = 4

    /** How tightly an expression holds together, which decides where it needs brackets. That depends on how numbers are [written]. */
    internal fun level(e: Expr, written: (Num) -> String = Format::edit): Int = when (e) {
        is Expr.Eq -> EQUATION
        is Expr.Add -> ADD
        is Expr.Neg, is Expr.Mul, is Expr.Div -> MUL
        is Expr.Pow -> POW
        is Expr.Lit -> if (e.n.r.sign < 0 || written(e.n).any { it == '/' || it == 'E' }) MUL else ATOM
        is Expr.Sym, is Expr.Root, is Expr.Call, is Expr.Items -> ATOM
    }

    internal fun startsWithMinus(e: Expr) = e is Expr.Neg || (e is Expr.Lit && e.n.r.sign < 0)

    internal fun joinTerms(terms: List<String>) =
        terms.withIndex().joinToString("") { (k, t) -> if (k == 0 || t.startsWith("-")) t else "+$t" }

    fun text(v: Value): String = text(v.expr)

    fun text(e: Expr): String = when (e) {
        is Expr.Lit -> Format.edit(e.n)
        is Expr.Sym -> e.name
        is Expr.Neg -> "-" + text(e.a, MUL).let { if (it.startsWith("-")) "($it)" else it }
        is Expr.Add -> joinTerms(e.terms.map { text(it, MUL) })
        is Expr.Mul -> productText(e.factors)
        is Expr.Div -> text(e.a, MUL) + "/" + text(e.b, POW)
        is Expr.Pow -> text(e.a, ATOM) + "^" + text(e.b, ATOM)
        is Expr.Root -> rootText(e)
        is Expr.Call -> Functions.typed(e).let { (name, args) -> name + args.joinToString(",", "(", ")") { text(it) } }
        is Expr.Eq -> text(e.a) + "=" + text(e.b)
        is Expr.Items -> e.items.joinToString(",", "{", "}") { text(it) }
    }

    /** In brackets if it holds together less tightly than [min]. */
    internal fun text(e: Expr, min: Int) = if (level(e) < min) "(${text(e)})" else text(e)

    /** Beside others with a sign between them. */
    internal fun factor(f: Expr, first: Boolean) = text(f, MUL).let { if (!first && it.startsWith("-")) "($it)" else it }

    private fun productText(factors: List<Expr>): String {
        withoutMinus(factors[0])?.let { return "-" + productText(listOf(it) + factors.drop(1)) }
        val b = StringBuilder()
        factors.forEachIndexed { k, f ->
            val apart = f is Expr.Mul || isFraction(f) || (k > 0 && level(f) == MUL)
            val t = if (apart) "(${text(f)})" else text(f, MUL)
            // 2x, 2√3, 2(x+1) and x° need no sign.
            val ended = b.lastOrNull()?.let { it.isDigit() || it in ")°" } == true
            val starts = t[0].isLetter() || t[0] in "√("
            if (k > 0 && t != "°" && !(ended && starts)) b.append('*')
            b.append(t)
        }
        return b.toString()
    }

    private fun isFraction(e: Expr) = e is Expr.Div || (e is Expr.Lit && '/' in text(e))

    private fun rootText(e: Expr.Root): String {
        if (e.n != 2) return "root(${e.n},${text(e.a)})"
        val t = text(e.a, ATOM)
        return if (t.length == 1 || t.all(Char::isDigit) || t.startsWith("(")) "√$t" else "√($t)"
    }
}
