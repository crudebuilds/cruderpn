package org.stylorpn.core

/** What is being typed: one value, or several with spaces between them. [origin] is the value that was opened for editing, if any. */
data class Entry(val text: String = "", val cursor: Int = text.length, val origin: Value? = null) {
    private val before get() = text.take(cursor)
    private val digitsBefore get() = before.takeLastWhile(::inNumber)
    private val number get() = digitsBefore + text.drop(cursor).takeWhile(::inNumber)
    val inBrackets get() = before.count { it == '(' } > before.count { it == ')' }

    /** The entry after this key, or null if the key isn't for typing here. Between brackets signs are written; elsewhere they act on the stack. */
    fun press(k: Key): Entry? {
        k.digit?.let { return type("$it") }
        return when (k) {
            Key.SPACE -> if (inBrackets || text.getOrElse(cursor - 1) { ' ' } == ' ' || text.getOrNull(cursor) == ' ') this else type(" ")
            Key.DOT -> if ('.' in number || 'E' in number) this else type(".")
            Key.EEX -> if ('E' in number) this else type(if (digitsBefore.any(Char::isDigit)) "E" else "1E")
            Key.X -> type("x")
            Key.Y -> type("y")
            Key.PAREN -> if (canLeaveBrackets) at(cursor + 1) else type("()", back = 1)
            Key.LEFT -> at(cursor - 1)
            Key.RIGHT -> at(cursor + 1)
            Key.BACK -> if (text.isEmpty()) null else erase()
            Key.NEG -> if (text.isEmpty()) null else flipSign()
            else -> if (inBrackets) sign(k) else null
        }
    }

    private fun sign(k: Key): Entry? = when (k) {
        Key.ADD -> type("+"); Key.SUB -> type("-"); Key.MUL -> type("*"); Key.DIV -> type("/")
        Key.POW -> type("^"); Key.SQUARE -> type("^2"); Key.PCT -> type("/100"); Key.EQUATION -> type("="); Key.PI -> type("π")
        Key.SQRT -> type("√()", back = 1)
        Key.INV -> type("1/()", back = 1)
        else -> null
    }

    /** Puts [t] in at the cursor, which ends up [back] characters before its end. */
    fun type(t: String, back: Int = 0) = if (text.length + t.length > MAX) this else copy(text = before + t + text.drop(cursor), cursor = cursor + t.length - back)

    fun at(position: Int) = copy(cursor = position.coerceIn(0, text.length))

    private val canLeaveBrackets get() = inBrackets && text.getOrNull(cursor) == ')' && text[cursor - 1] !in "(+-*/^="

    private fun erase(): Entry = when {
        cursor == 0 -> this
        // Empty brackets go together.
        text[cursor - 1] == '(' && text.getOrNull(cursor) == ')' -> copy(text = text.removeRange(cursor - 1, cursor + 1), cursor = cursor - 1)
        else -> copy(text = text.removeRange(cursor - 1, cursor), cursor = cursor - 1)
    }

    /** Changes the sign of the number at the cursor, or of its exponent. */
    private fun flipSign(): Entry {
        val start = before.indexOfLast { !it.isDigit() && it != '.' } + 1
        // The minus of 5-3 is not a sign.
        val negative = text.getOrNull(start - 1) == '-' && (text.getOrNull(start - 2)?.let { it == 'E' || !it.isLetterOrDigit() && it != ')' } ?: true)
        return if (negative) copy(text = text.removeRange(start - 1, start), cursor = cursor - 1)
        else copy(text = text.take(start) + "-" + text.drop(start), cursor = cursor + 1)
    }

    /** What was typed, in order. */
    fun values(): List<Value> = text.split(' ').mapNotNull(::value)

    /** One value, or null if there is nothing yet. Open brackets are closed, and an exponent without its number is left out. */
    private fun value(typed: String): Value? {
        val t = typed.trimEnd('E').removeSuffix("E-").let { it + ")".repeat(maxOf(0, it.count { c -> c == '(' } - it.count { c -> c == ')' })) }
        if (t.replace("()", "").isEmpty()) return null
        val e = Expr.parse(t)
        if (e.parts.any { p -> p.any { it is Expr.Eq } }) throw CalcError(Problem.UNREADABLE)
        return (if (e is Expr.Neg && e.a is Expr.Lit) Expr.Lit(-e.a.n) else e).toValue()
    }

    companion object {
        private const val MAX = 200
        private fun inNumber(c: Char) = c.isDigit() || c == '.' || c == 'E'

        /** Text from the pen or another app, which may use printed signs. */
        fun of(t: String) = Entry(t.filterNot { it.isWhitespace() }.replace('×', '*').replace('·', '*').replace('÷', '/').replace('−', '-').replace(',', '.').take(MAX))
    }
}
