package org.stylorpn.core

/** Writes expressions: as typed text, and as LaTeX for the display. */
object Write {
    private const val ADD = 1; private const val MUL = 2; internal const val NEG = 2; private const val POW = 3; private const val ATOM = 4

    /** How tightly an expression holds together, which decides where it needs brackets. */
    internal fun level(e: Expr): Int = when (e) {
        is Expr.Eq -> 0
        is Expr.Add -> ADD
        is Expr.Neg -> NEG
        is Expr.Mul, is Expr.Div -> MUL
        is Expr.Pow -> POW
        is Expr.Lit -> if (e.n.r.sign < 0) NEG else if (Format.plain(e.n).any { it == '/' || it == 'E' }) MUL else ATOM
        else -> ATOM
    }

    // --- As typed ---

    fun text(v: Value): String = text(v.expr)

    fun text(e: Expr): String {
        fun at(x: Expr, min: Int) = if (level(x) < min) "(${text(x)})" else text(x)
        return when (e) {
            is Expr.Lit -> Format.edit(e.n)
            is Expr.Sym -> e.name
            is Expr.Neg -> "-" + at(e.a, MUL).let { if (it.startsWith("-")) "($it)" else it }
            is Expr.Add -> e.terms.withIndex().joinToString("") { (k, t) -> at(t, MUL).let { if (k == 0 || it.startsWith("-")) it else "+$it" } }
            is Expr.Mul -> {
                val b = StringBuilder()
                e.factors.forEachIndexed { k, f ->
                    val t = if (f is Expr.Div || k > 0 && level(f) == NEG) "(${text(f)})" else at(f, MUL)
                    if (k > 0 && !(b.last().let { it.isDigit() || it == ')' } && (t[0] == '√' || t[0] == '(' || t[0].isLetter()))) b.append('*')
                    b.append(t)
                }
                "$b"
            }
            is Expr.Div -> at(e.a, MUL) + "/" + at(e.b, POW)
            is Expr.Pow -> at(e.a, ATOM) + "^" + at(e.b, ATOM)
            is Expr.Root -> if (e.n != 2) "root(${e.n},${text(e.a)})" else at(e.a, ATOM).let { if (it.length == 1 || it.all(Char::isDigit) || it.startsWith("(")) "√$it" else "√($it)" }
            is Expr.Call -> e.name + e.args.joinToString(",", "(", ")") { text(it) }
            is Expr.Eq -> text(e.a) + "=" + text(e.b)
            is Expr.Items -> e.items.joinToString(",", "{", "}") { text(it) }
        }
    }

    // --- LaTeX ---

    fun tex(v: Value): String = when (v) { is Num -> tex(v); is Form -> tex(v.e) }

    fun tex(n: Num): String {
        val s = Format.plain(n)
        val t = s.removePrefix("-")
        val body = when {
            '/' in t -> t.split('/').let { (a, b) -> "\\frac{$a}{$b}" }
            'E' in t -> t.split('E').let { (m, p) -> if (m == "1") "10^{$p}" else "$m\\times 10^{$p}" }
            else -> t
        }
        return if (s.startsWith("-")) "-$body" else body
    }

    private val FUNCTIONS = mapOf("Sin" to "\\sin", "Cos" to "\\cos", "Tan" to "\\tan", "Log" to "\\ln", "ArcSin" to "\\arcsin", "ArcCos" to "\\arccos", "ArcTan" to "\\arctan")

    fun tex(e: Expr): String {
        fun paren(x: Expr) = "\\left(${tex(x)}\\right)"
        fun at(x: Expr, min: Int) = if (level(x) < min) paren(x) else tex(x)
        return when (e) {
            is Expr.Lit -> tex(e.n)
            is Expr.Sym -> if (e.name == "π") "\\pi " else e.name
            is Expr.Neg -> "-" + if (level(e.a) == ADD || e.a is Expr.Neg) paren(e.a) else tex(e.a)
            is Expr.Add -> e.terms.withIndex().joinToString("") { (k, t) -> at(t, MUL).let { if (k == 0 || it.startsWith("-")) it else "+$it" } }
            is Expr.Mul -> e.factors.withIndex().joinToString("") { (k, f) ->
                val t = if (k > 0 && level(f) == NEG) paren(f) else at(f, MUL)
                // 2x and 2√3 need no sign, 2·3 does.
                if (k > 0 && (t[0].isDigit() || t.startsWith("\\frac"))) "\\cdot $t" else t
            }
            is Expr.Div -> "\\frac{${tex(e.a)}}{${tex(e.b)}}"
            is Expr.Pow -> if (e.a is Expr.Call) paren(e.a) + "^{${tex(e.b)}}" else at(e.a, ATOM) + "^{${tex(e.b)}}"
            is Expr.Root -> if (e.n == 2) "\\sqrt{${tex(e.a)}}" else "\\sqrt[${e.n}]{${tex(e.a)}}"
            is Expr.Call -> if (e.name == "Abs" && e.args.size == 1) "\\left|${tex(e.args[0])}\\right|"
                else (FUNCTIONS[e.name] ?: "\\mathrm{${e.name}}") + "\\left(${e.args.joinToString(", ") { tex(it) }}\\right)"
            is Expr.Eq -> tex(e.a) + "=" + tex(e.b)
            is Expr.Items -> e.items.joinToString(", ") { tex(it) }
        }
    }
}
