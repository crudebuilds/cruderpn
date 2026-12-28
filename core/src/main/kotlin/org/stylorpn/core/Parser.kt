package org.stylorpn.core

/** Reads what people type and what Symja prints: + - * / ^ √ ( ) = with 2(3+4), 2x and √2 as usual. */
internal class Parser(text: String) {
    private val s = text.filterNot { it.isWhitespace() }
    private var i = 0
    private var depth = 0

    fun all() = equation().also { if (i != s.length) bad() }

    private fun bad(): Nothing = throw CalcError(Problem.UNREADABLE)
    private fun peek() = s.getOrNull(i)
    private fun eat(c: String) = s.startsWith(c, i).also { if (it) i += c.length }

    private fun equation(): Expr { val a = sum(); return if (eat("==") || eat("->") || eat("=")) Expr.Eq(a, sum()) else a }

    private fun sum(): Expr {
        val t = arrayListOf(product())
        while (true) if (eat("+")) t += product() else if (peek() == '-' && !s.startsWith("->", i)) { i++; t += Expr.Neg(product()) } else break
        return t.singleOrNull() ?: Expr.Add(t)
    }

    private fun product(): Expr {
        var a = signed()
        while (true) a = when {
            eat("*") -> times(a, signed())
            eat("/") -> Expr.Div(a, signed())
            peek().let { it != null && (it == '(' || it == '√' || it.isLetterOrDigit() || it == '.') } -> times(a, power())
            else -> return a
        }
    }

    private fun times(a: Expr, b: Expr) = Expr.Mul((if (a is Expr.Mul) a.factors else listOf(a)) + b)

    private fun signed(): Expr {
        if (++depth > 200) bad()
        return (if (eat("-")) Expr.Neg(signed()) else power()).also { depth-- }
    }

    private fun power(): Expr { val a = atom(); return if (eat("^")) Expr.Pow(a, signed()) else a }

    private fun list(end: String): List<Expr> {
        val l = ArrayList<Expr>()
        if (eat(end)) return l
        do l += equation() while (eat(","))
        if (!eat(end)) bad()
        return l
    }

    private fun atom(): Expr {
        if (++depth > 200) bad()
        val c = peek() ?: bad()
        return when {
            eat("(") -> equation().also { if (!eat(")")) bad() }
            eat("{") -> Expr.Items(list("}"))
            eat("√") -> Expr.Root(atom())
            c.isLetter() -> name(s.drop(i).takeWhile { it.isLetterOrDigit() })
            else -> {
                val m = NUMBER.find(s, i)?.takeIf { it.range.first == i } ?: bad()
                i = m.range.last + 1
                if (eat("`")) while (peek()?.isDigit() == true || peek() == '.') i++ // Symja's note on precision.
                Expr.Lit(Num.parse(m.value) ?: bad())
            }
        }.also { depth-- }
    }

    private fun name(word: String): Expr {
        val known = when (word) { "Pi" -> "π"; "E" -> "e"; "I" -> "i"; else -> null }
        if (word[0] == 'E' && s.getOrNull(i - 1)?.isDigit() == true) bad() // An exponent without its number.
        if (known != null) { i += word.length; return Expr.Sym(known) }
        if (word.length > 1 && word.all { it.isLetter() } && (s.getOrNull(i + word.length) == '(' || word[0].isUpperCase() && word[1].isLowerCase())) {
            i += word.length
            val a = if (eat("(")) list(")") else emptyList()
            return if (word == "Sqrt" && a.size == 1) Expr.Root(a[0]) else if (word == "root" && a.size == 2) Expr.Root(a[1], (a[0] as? Expr.Lit)?.n?.r?.num?.toInt() ?: bad()) else Expr.Call(word, a)
        }
        i++
        return Expr.Sym(word.take(1))
    }

    private companion object { val NUMBER = Regex("(\\d+\\.?\\d*|\\.\\d+)(E-?\\d+)?") }
}
