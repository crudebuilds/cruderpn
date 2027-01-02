package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Expr
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.asCalculated
import io.github.crudebuilds.cruderpn.core.maths.toValue

/** What is shared: the stack, and, unless they are left out, the [steps] that led to it. */
data class Worksheet(val stack: List<Value>, val steps: List<Calculation> = emptyList()) {
    /** To go on with, here or elsewhere. With steps it has the [title] and the [date] on top, and only this app can read it. */
    fun text(title: String, date: String): String {
        val values = stack.map(Write::text)
        if (steps.isEmpty()) return values.joinToString("\n")
        val lines = steps.mapIndexed { k, step -> "${k + 1}. ${step.text}" }
        return (listOf(title, date).filter { it.isNotEmpty() } + "" + lines + "" + STACK + values).joinToString("\n")
    }

    /** To read, with LaTeX. */
    fun markdown(title: String, date: String, print: Print): String {
        val head = listOfNotNull(title.takeIf { it.isNotEmpty() }?.let { "# $it" }, date)
        val lines = steps.mapIndexed { k, step -> "${k + 1}. $${step.tex(print).joinToString(" ")}$" }.joinToString("\n")
        val values = stack.joinToString("\n") { "- $${print.tex(it)}$" }
        val parts = if (steps.isEmpty()) listOf(values) else listOf(lines, "**$STACK**", values)
        return (head + parts).joinToString("\n\n", postfix = "\n")
    }

    companion object {
        /** It is how the text is recognised, so it has to stay, in any language. */
        private const val STACK = "Stack:"
        private val STEP = Regex("\\d+\\. (.+ [=≈⇒] .+)")

        /** How much is accepted. A hundred steps take less than a tenth of that. */
        private const val MAX_LENGTH = 100_000

        /** Reads whatever stands for values: a worksheet, or numbers and formulas from anywhere, which have no steps. */
        fun from(text: String): Worksheet = read(text) ?: Worksheet(Entry.of(text).values())

        /** Whether [changed] can still be taken in for [text]. A letter too many would be a formula, so it isn't enough that it can be read. */
        fun isSame(text: String, changed: String): Boolean = try {
            from(changed) == from(text)
        } catch (_: CalcError) {
            false
        }

        /** Reads a worksheet with steps, or gives null if [text] is something else. Throws a [CalcError] if a line has been spoilt. */
        private fun read(text: String): Worksheet? {
            val lines = text.lines().map(String::trim)
            val at = lines.lastIndexOf(STACK)
            if (at < 0) return null
            if (text.length > MAX_LENGTH) throw CalcError(Problem.UNREADABLE)
            // The title is free to look like a step. The date keeps it apart from them.
            val steps = lines.take(at).filter { it.isNotEmpty() }.takeLastWhile(STEP::matches)
            return Worksheet(
                lines.drop(at + 1).filter { it.isNotEmpty() }.map { Expr.parse(it).asCalculated().toValue(open = true) },
                steps.map { Calculation.read(STEP.matchEntire(it)!!.groupValues[1]) },
            )
        }
    }
}
