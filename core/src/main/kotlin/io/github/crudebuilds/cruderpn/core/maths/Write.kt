package io.github.crudebuilds.cruderpn.core.maths

/** Writes expressions: as typed text, and as LaTeX for the display. */
object Write {
    private const val EQUATION = 0
    private const val ADD = 1
    private const val MUL = 2
    internal const val NEG = 2
    private const val POW = 3
    private const val ATOM = 4

    /** How tightly an expression holds together, which decides where it needs brackets. */
    internal fun level(e: Expr): Int = when (e) {
        is Expr.Eq -> EQUATION
        is Expr.Add -> ADD
        is Expr.Neg -> NEG
        is Expr.Mul, is Expr.Div -> MUL
        is Expr.Pow -> POW
        is Expr.Lit -> level(e.n)
        is Expr.Sym, is Expr.Root, is Expr.Call, is Expr.Items -> ATOM
    }

    private fun level(n: Num): Int = when {
        n.r.sign < 0 -> NEG
        Format.plain(n).any { it == '/' || it == 'E' } -> MUL
        else -> ATOM
    }

    private fun joinTerms(terms: List<String>) =
        terms.withIndex().joinToString("") { (k, t) -> if (k == 0 || t.startsWith("-")) t else "+$t" }

    // --- As typed ---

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
    private fun text(e: Expr, min: Int) = if (level(e) < min) "(${text(e)})" else text(e)

    private fun productText(factors: List<Expr>): String {
        val b = StringBuilder()
        factors.forEachIndexed { k, f ->
            val t = if (f is Expr.Div || (k > 0 && level(f) == NEG)) "(${text(f)})" else text(f, MUL)
            // 2x, 2√3, 2(x+1) and x° need no sign.
            val ended = b.lastOrNull()?.let { it.isDigit() || it in ")°" } == true
            val starts = t[0].isLetter() || t[0] in "√("
            if (k > 0 && t != "°" && !(ended && starts)) b.append('*')
            b.append(t)
        }
        return b.toString()
    }

    private fun rootText(e: Expr.Root): String {
        if (e.n != 2) return "root(${e.n},${text(e.a)})"
        val t = text(e.a, ATOM)
        return if (t.length == 1 || t.all(Char::isDigit) || t.startsWith("(")) "√$t" else "√($t)"
    }

    // --- LaTeX ---

    private val FUNCTIONS = listOf("sin", "cos", "tan", "ln", "log").associateWith { "\\$it" } +
        listOf("sin", "cos", "tan").associate { "a$it" to "\\arc$it" }

    /** The degree sign has a base of its own, because x² has something up there already. */
    private val SIGNS = mapOf("π" to "\\pi ", "°" to "{}^{\\circ}")

    fun tex(v: Value): String = when (v) {
        is Num -> tex(v)
        is Form -> tex(v.e)
    }

    fun tex(n: Num): String {
        val s = Format.plain(n)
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
        is Expr.Lit -> tex(e.n)
        is Expr.Sym -> SIGNS[e.name] ?: e.name
        is Expr.Neg ->
            "-" +
                if (level(e.a) == ADD || e.a is Expr.Neg || (e.a is Expr.Lit && e.a.n.isNegative)) bracketsTex(e.a) else tex(e.a)
        is Expr.Add -> joinTerms(e.terms.map { tex(it, MUL) })
        is Expr.Mul -> productTex(e.factors)
        is Expr.Div -> "\\frac{${tex(e.a)}}{${tex(e.b)}}"
        is Expr.Pow -> (if (e.a is Expr.Call) bracketsTex(e.a) else tex(e.a, ATOM)) + "^{${tex(e.b)}}"
        is Expr.Root -> (if (e.n == 2) "\\sqrt" else "\\sqrt[${e.n}]") + "{${tex(e.a)}}"
        is Expr.Call -> callTex(e)
        is Expr.Eq -> tex(e.a) + "=" + tex(e.b)
        is Expr.Items -> e.items.joinToString(", ") { tex(it) }
    }

    private fun tex(e: Expr, min: Int) = if (level(e) < min) bracketsTex(e) else tex(e)

    private fun bracketsTex(e: Expr) = "\\left(${tex(e)}\\right)"

    private fun productTex(factors: List<Expr>) = factors.withIndex().joinToString("") { (k, f) ->
        val t = if (k > 0 && level(f) == NEG) bracketsTex(f) else tex(f, MUL)
        // 2x and 2√3 need no sign, 2·3 does.
        if (k > 0 && (t[0].isDigit() || t.startsWith("\\frac"))) "\\cdot $t" else t
    }

    private fun callTex(e: Expr.Call): String {
        if (e.name == "Abs" && e.args.size == 1) return "\\left|${tex(e.args[0])}\\right|"
        val (name, args) = Functions.typed(e)
        return (FUNCTIONS[name] ?: "\\mathrm{$name}") + args.joinToString(", ", "\\left(", "\\right)") { tex(it) }
    }
}
