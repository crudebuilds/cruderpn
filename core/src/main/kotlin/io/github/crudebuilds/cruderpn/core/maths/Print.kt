package io.github.crudebuilds.cruderpn.core.maths

/** How values look on the screen and on paper: as LaTeX. Decimals are rounded to [places], or show all their digits without it. */
data class Print(val places: Int? = null) {
    /** In words and signs, for a screen reader. */
    fun show(v: Value): String = Format.pretty(if (v is Num) plain(v) else Format.plain(v))

    /** The number with typed signs. */
    fun plain(n: Num): String = Format.plain(n, places)

    fun tex(v: Value): String = tex(v.expr)

    private fun number(n: Num): String {
        val s = plain(n)
        val t = s.removePrefix("-")
        val body = when {
            '/' in t -> "\\frac{${t.substringBefore('/')}}{${t.substringAfter('/')}}"
            t.startsWith("1E") -> "10^{${t.drop(2)}}"
            'E' in t -> "${t.substringBefore('E')}\\times 10^{${t.substringAfter('E')}}"
            else -> t
        }
        return if (s.startsWith("-")) "-$body" else body
    }

    fun tex(e: Expr): String = when (e) {
        is Expr.Lit -> number(e.n)
        is Expr.Sym -> SIGNS[e.name] ?: e.name
        is Expr.Neg ->
            "-" +
                if (level(e.a) == Write.ADD || e.a is Expr.Neg || (e.a is Expr.Lit && e.a.n.isNegative)) bracketed(e.a) else tex(e.a)
        is Expr.Add -> Write.joinTerms(e.terms.map { tex(it, Write.MUL) })
        is Expr.Mul -> product(e.factors)
        is Expr.Div -> "\\frac{${tex(e.a)}}{${tex(e.b)}}"
        is Expr.Pow -> (if (e.a is Expr.Call) bracketed(e.a) else tex(e.a, Write.ATOM)) + "^{${tex(e.b)}}"
        is Expr.Root -> (if (e.n == 2) "\\sqrt" else "\\sqrt[${e.n}]") + "{${tex(e.a)}}"
        is Expr.Call -> call(e)
        is Expr.Eq -> tex(e.a) + "=" + tex(e.b)
        is Expr.Items -> e.items.joinToString(", ") { tex(it) }
    }

    private fun level(e: Expr) = Write.level(e, ::plain)

    /** In brackets if it holds together less tightly than [min]. */
    internal fun tex(e: Expr, min: Int) = if (level(e) < min) bracketed(e) else tex(e)

    private fun bracketed(e: Expr) = "\\left(${tex(e)}\\right)"

    /** A minus sign can't follow another sign. */
    internal fun factor(f: Expr, first: Boolean) = if (!first && Write.startsWithMinus(f)) bracketed(f) else tex(f, Write.MUL)

    private fun product(factors: List<Expr>) = factors.withIndex().joinToString("") { (k, f) ->
        val t = factor(f, first = k == 0)
        // 2x and 2√3 need no sign, 2·3 does.
        if (k > 0 && (t[0].isDigit() || t.startsWith("\\frac"))) "\\cdot $t" else t
    }

    private fun call(e: Expr.Call): String {
        val args = e.args.map { tex(it) }
        val first = args.firstOrNull().orEmpty()
        return when (e.name to e.args.size) {
            "Abs" to 1 -> "\\left|$first\\right|"
            "D" to 2 -> "\\frac{d}{d${args[1]}}\\left($first\\right)"
            "Integrate" to 2 -> "\\int ${tex(e.args[0], Write.MUL)}\\,d${args[1]}"
            "Mod" to 2 -> "${tex(e.args[0], Write.MUL)}\\bmod ${tex(e.args[1], Write.POW)}"
            else -> {
                val (name, shown) = Functions.typed(e)
                (FUNCTIONS[name] ?: "\\mathrm{$name}") + shown.joinToString(", ", "\\left(", "\\right)") { tex(it) }
            }
        }
    }

    private companion object {
        val FUNCTIONS = listOf("sin", "cos", "tan", "ln", "log", "min", "max").associateWith { "\\$it" } +
            listOf("sin", "cos", "tan").associate { "a$it" to "\\arc$it" }

        /** The degree sign has a base of its own, because x² has something up there already. */
        val SIGNS = mapOf("π" to "\\pi ", "°" to "{}^{\\circ}")
    }
}
