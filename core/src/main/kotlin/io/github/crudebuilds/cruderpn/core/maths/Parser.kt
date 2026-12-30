package io.github.crudebuilds.cruderpn.core.maths

/** Reads what people type and what Symja prints: + - * / ^ √ ( ) = with 2(3+4), 2x, 30°, sin(x) and √2 as usual. */
internal class Parser(text: String) {
    private val s = text.filterNot { it.isWhitespace() }
    private var i = 0
    private var depth = 0

    fun all() = equation().also { if (i != s.length) bad() }

    private fun bad(): Nothing = throw CalcError(Problem.UNREADABLE)

    private fun peek() = s.getOrNull(i)

    private fun eat(c: String) = s.startsWith(c, i).also { if (it) i += c.length }

    /** Keeps thousands of brackets from using up the memory for calls. */
    private fun deeper(read: () -> Expr): Expr {
        if (++depth > MAX_DEPTH) bad()
        return read().also { depth-- }
    }

    private fun equation(): Expr {
        val a = sum()
        return if (eat("==") || eat("->") || eat("=")) Expr.Eq(a, sum()) else a
    }

    private fun sum(): Expr {
        val terms = arrayListOf(product())
        while (true) {
            // The arrow is Symja's sign for a solution.
            val minus = peek() == '-' && !s.startsWith("->", i)
            when {
                eat("+") -> terms += product()
                minus && eat("-") -> terms += Expr.Neg(product())
                else -> return terms.singleOrNull() ?: Expr.Add(terms)
            }
        }
    }

    /** A product in brackets stays a factor of its own. */
    private fun product(): Expr {
        val factors = arrayListOf(signed())

        fun soFar() = factors.singleOrNull() ?: Expr.Mul(factors.toList())
        while (true) {
            when {
                eat("*") -> factors += signed()
                eat("/") -> Expr.Div(soFar(), signed()).let {
                    factors.clear()
                    factors += it
                }
                peek()?.let { it.isLetterOrDigit() || it in "(√.°" } == true -> factors += power()
                else -> return soFar()
            }
        }
    }

    private fun signed(): Expr = deeper { if (eat("-")) Expr.Neg(signed()) else power() }

    private fun power(): Expr {
        val a = atom()
        return if (eat("^")) Expr.Pow(a, signed()) else a
    }

    private fun list(end: String): List<Expr> {
        val items = ArrayList<Expr>()
        if (eat(end)) return items
        do items += equation() while (eat(","))
        if (!eat(end)) bad()
        return items
    }

    private fun atom(): Expr = deeper {
        val c = peek() ?: bad()
        when {
            eat("(") -> equation().also { if (!eat(")")) bad() }
            eat("{") -> Expr.Items(list("}"))
            eat("√") -> Expr.Root(atom())
            eat("°") -> Expr.Sym("°")
            c.isLetter() -> name(s.drop(i).takeWhile { it.isLetterOrDigit() })
            else -> number()
        }
    }

    private fun number(): Expr {
        val m = NUMBER.find(s, i)?.takeIf { it.range.first == i } ?: bad()
        i = m.range.last + 1
        // Symja's note on precision.
        if (eat("`")) while (peek()?.isDigit() == true || peek() == '.') i++
        return Expr.Lit(Num.parse(m.value) ?: bad())
    }

    /** A constant, a function, or the first letter of [word]: xy is x times y. */
    private fun name(word: String): Expr {
        // An exponent without its number.
        if (word[0] == 'E' && s.getOrNull(i - 1)?.isDigit() == true) bad()
        SYMJA_CONSTANTS[word]?.let {
            i += word.length
            return Expr.Sym(it)
        }
        val product = word.all { it in WITH_KEY }
        val capitalised = word[0].isUpperCase() && word.getOrNull(1)?.isLowerCase() == true
        if (!product && word.length > 1 && word.all { it.isLetter() } && (s.getOrNull(i + word.length) == '(' || capitalised)) {
            i += word.length
            return function(word, if (eat("(")) list(")") else emptyList())
        }
        i++
        // Also in front of another letter, because 4E would be the beginning of a number.
        return Expr.Sym(if (word[0] == 'E') "e" else word.take(1))
    }

    private fun function(name: String, args: List<Expr>): Expr = when {
        name.lowercase() == "sqrt" && args.size == 1 -> Expr.Root(args[0])
        name == "root" && args.size == 2 -> Expr.Root(args[1], (args[0] as? Expr.Lit)?.n?.r?.num?.toInt() ?: bad())
        name == "log" && args.size == 1 -> Functions.log(args[0])
        else -> Expr.Call(Functions.called(name), args)
    }

    private companion object {
        const val MAX_DEPTH = 200

        /** The letters that can be typed one after the other. Ax(x+1) is a product and no function called Ax. */
        const val WITH_KEY = "xyπeEABC"
        val NUMBER = Regex("(\\d+\\.?\\d*|\\.\\d+)(E-?\\d+)?")
        val SYMJA_CONSTANTS = mapOf("Pi" to "π", "E" to "e", "I" to "i")
    }
}
