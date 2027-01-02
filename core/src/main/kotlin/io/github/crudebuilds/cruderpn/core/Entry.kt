package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Expr
import io.github.crudebuilds.cruderpn.core.maths.Functions
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.toValue

/**
 * What is being typed: one value, or several with spaces between them. [cursor] is the number of characters before it.
 * [origin] is the value that was taken off the stack for editing, if any. With a [level], this is a field in the place of that level,
 * which keeps its value until the field is closed.
 */
data class Entry(val text: String = "", val cursor: Int = text.length, val origin: Value? = null, val level: Int? = null) {
    /** Whether there is something that Enter would put on the stack, or Clear take away. */
    val isOpen get() = text.isNotEmpty() || level != null

    private val takesSigns get() = inBrackets || level != null
    private val before get() = text.take(cursor)
    private val after get() = text.drop(cursor)
    private val numberBefore get() = before.takeLastWhile(::inNumber)

    /** The number that the cursor is in. */
    private val number get() = numberBefore + after.takeWhile(::inNumber)

    /** The value that the cursor is in. */
    private val value get() = before.substringAfterLast(' ') + after.substringBefore(' ')
    val inBrackets get() = open(before) > 0

    /**
     * The entry after this key, or null if the key isn't for typing here.
     * Between brackets and in a field signs are written; elsewhere they act on the stack.
     */
    fun press(k: Key): Entry? = press(k, takesSigns)

    private fun press(k: Key, takesSigns: Boolean): Entry? {
        k.digit?.let { return type("$it") }
        return when (k) {
            Key.SPACE -> if (takesSigns || before.isEmpty() || before.last() == ' ' || after.startsWith(" ")) this else type(" ")
            Key.DOT -> if ('.' in number || 'E' in number) this else type(".")
            Key.EEX -> if ('E' in number) this else type(if (numberBefore.any(Char::isDigit)) "E" else "1E")
            Key.X -> type("x")
            Key.Y -> type("y")
            // On an empty line it makes an equation of two levels.
            Key.EQUALS_SIGN -> if (!isOpen) {
                null
            } else if ('=' in value) {
                this
            } else {
                type("=")
            }
            Key.PAREN -> if (canLeaveBrackets) at(cursor + 1) else type("()", back = 1)
            Key.LEFT -> at(cursor - 1)
            Key.RIGHT -> at(cursor + 1)
            Key.BACK -> if (isOpen) erase() else null
            Key.NEG -> if (isOpen) flipSign() else null
            else -> if (takesSigns) sign(k) else null
        }
    }

    /** The same in the regular way, where signs are always written, and most functions too. */
    fun pressRegular(k: Key, degrees: Boolean): Entry? = when (k) {
        Key.SPACE -> this
        Key.EQUALS_SIGN -> if ('=' in text) this else type("=")
        Key.NEG -> flipSign()
        // It belongs to what is before it.
        Key.INV -> type("^-1")
        Key.SIN, Key.COS, Key.TAN -> function(k.name.lowercase() + if (degrees) "°" else "")
        Key.ASIN, Key.ACOS, Key.ATAN -> function(k.name.lowercase() + if (degrees) "°" else "")
        Key.LN, Key.LOG -> function(k.name.lowercase())
        Key.EXP -> function("e^")
        Key.TEN_POW -> function("10^")
        else -> press(k, takesSigns = true)
    }

    private fun function(name: String) = apart("$name()", back = 1)

    /** Writes a value at the cursor, in brackets if a sign beside it would reach into it. */
    fun write(v: Value): Entry {
        val t = Write.text(v)
        val new = apart(if (t.all { it.isLetterOrDigit() || it == '.' }) t else "($t)")
        return if (new.text == text) throw CalcError(Problem.OVERFLOW) else new
    }

    /** Puts [t] in with a sign where it would run into the number or the name beside it. */
    private fun apart(t: String, back: Int = 0): Entry {
        fun runsOn(c: Char?) = c != null && (c.isLetterOrDigit() || c == '.')
        val left = if (runsOn(before.lastOrNull()) && runsOn(t.first())) "*" else ""
        val right = if (runsOn(t.last()) && runsOn(after.firstOrNull())) "*" else ""
        return type(left + t + right, back + right.length)
    }

    private fun sign(k: Key): Entry? = when (k) {
        Key.ADD -> type("+")
        Key.SUB -> type("-")
        Key.MUL -> type("*")
        Key.DIV -> type("/")
        Key.POW -> type("^")
        Key.SQUARE -> type("^2")
        Key.PCT -> type("%")
        Key.EQUATION -> type("=")
        Key.PI -> type("π")
        Key.EULER -> type("e")
        Key.SQRT -> type("√()", back = 1)
        Key.INV -> type("1/()", back = 1)
        else -> null
    }

    /** Puts [t] in at the cursor, which ends up [back] characters before its end. */
    fun type(t: String, back: Int = 0) =
        if (text.length + t.length > MAX_TYPED) this else copy(text = before + t + after, cursor = cursor + t.length - back)

    fun at(position: Int) = copy(cursor = position.coerceIn(0, text.length))

    private val canLeaveBrackets get() = inBrackets && after.startsWith(")") && before.last() !in "(+-*/^="

    private fun erase(): Entry = when {
        cursor == 0 -> this
        else -> {
            // The bracket of a function goes with its name, of which nothing sensible would be left, and empty ones go together.
            val gone = Functions.OPENED.find(before)?.value?.length ?: 1
            val closing = if (before.endsWith("(") && after.startsWith(")")) 1 else 0
            copy(text = before.dropLast(gone) + after.drop(closing), cursor = cursor - gone)
        }
    }

    /** Changes the sign of the number at the cursor, or of its exponent. */
    private fun flipSign(): Entry {
        val digits = before.takeLastWhile { it.isDigit() || it == '.' }
        val head = before.dropLast(digits.length)
        return if (endsInSign(head)) {
            copy(text = head.dropLast(1) + digits + after, cursor = cursor - 1)
        } else {
            copy(text = head + "-" + digits + after, cursor = cursor + 1)
        }
    }

    /** The minus of -3, 2*-3 and 1E-3 is a sign, that of 5-3 is not. */
    private fun endsInSign(s: String): Boolean {
        if (!s.endsWith("-")) return false
        val c = s.dropLast(1).lastOrNull() ?: return true
        return c == 'E' || !(c.isLetterOrDigit() || c == ')')
    }

    /** What was typed, in order. */
    fun values(): List<Value> = text.split(' ').mapNotNull(::value)

    /** One value, or null if there is nothing yet. Open brackets are closed, and an exponent without its number is left out. */
    private fun value(typed: String): Value? {
        val started = typed.trimEnd('E').removeSuffix("E-")
        val t = started + ")".repeat(maxOf(0, open(started)))
        if (t.replace("()", "").isEmpty()) return null
        val e = Expr.parse(t)
        if (e.parts.any { p -> p.any { it is Expr.Eq } }) throw CalcError(Problem.UNREADABLE)
        return if (e is Expr.Neg && e.a is Expr.Lit) -e.a.n else e.toValue(open = true)
    }

    companion object {
        /** How long a line can get by typing. */
        private const val MAX_TYPED = 200

        /** How much text is accepted from elsewhere. More is no calculation. */
        private const val MAX_PASTED = 10_000

        /** Spaces within a number: 1 234 567 as it is often printed. The ordinary space separates numbers instead. */
        private const val GROUPING = "\u00A0\u2009\u202F"
        private val WHITE = Regex("\\s+")

        /** The functions that take two values, up to the comma between them. */
        private val SEVERAL = Regex("\\b(root|min|max|mod)\\(([^(),]|\\([^()]*\\))*,")
        private val PRINTED = mapOf('×' to '*', '·' to '*', '÷' to '/', '−' to '-', ',' to '.')

        /** The comma in root(3,2) isn't a decimal one. */
        private fun withTypedSigns(text: String): String {
            val apart = SEVERAL.findAll(text).flatMapTo(HashSet()) { it.range }
            return text.mapIndexed { i, c -> if (c == ',' && i in apart) c else PRINTED[c] ?: c }.joinToString("")
        }

        private fun inNumber(c: Char) = c.isDigit() || c == '.' || c == 'E'

        private fun open(s: String) = s.count { it == '(' } - s.count { it == ')' }

        /**
         * Text from another app, which may use printed signs. White space separates values as it does when typing, but means
         * nothing next to a sign or between brackets, so that x + 1 stays one value.
         */
        fun of(text: String): Entry {
            if (text.length > MAX_PASTED) throw CalcError(Problem.UNREADABLE)
            val typed = text.filterNot { it in GROUPING }.let(::withTypedSigns).trim()
            return Entry(
                WHITE.replace(typed) { gap ->
                    val left = typed.take(gap.range.first)
                    val right = typed[gap.range.last + 1]
                    if (open(left) <= 0 && separates(left.last(), gap.value, right)) " " else ""
                },
            )
        }

        private fun separates(left: Char, gap: String, right: Char): Boolean {
            val ends = left.isLetterOrDigit() || left in ").°"
            // 5 -3 is a sum, but a minus at the start of a line or a table cell is a sign.
            val starts = right.isLetterOrDigit() || right in "(√." || (right == '-' && gap.any { it in "\n\t" })
            return ends && starts
        }
    }
}
