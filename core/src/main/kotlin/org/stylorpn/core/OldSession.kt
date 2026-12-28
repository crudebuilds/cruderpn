package org.stylorpn.core

import org.stylorpn.core.maths.Expr
import org.stylorpn.core.maths.Form
import org.stylorpn.core.maths.Num
import org.stylorpn.core.maths.Rational
import org.stylorpn.core.maths.Value

/**
 * Reads what versions 0.2 to 0.3.2 of the app saved: a version, what was being typed, then a memory or a stack level on each line.
 * It can go when nobody updates from those any more.
 */
object OldSession {
    private val VERSIONS = setOf("stylo1", "stylo2")

    fun decode(saved: String?): Session {
        val lines = saved?.lines().orEmpty()
        if (lines.size < 2 || lines[0] !in VERSIONS) return Session()
        val (memories, levels) = lines.drop(2).partition { it.firstOrNull()?.isUpperCase() == true }
        val memory = memories.filter { it[0] in MEMORIES }.mapNotNull { l -> value(l.drop(1))?.let { l[0] to it } }.toMap()
        return Session(State(levels.mapNotNull(::value), Entry(lines[1].removePrefix("'")), memory))
    }

    /** d is a decimal, f a fraction or whole number, ' a formula. One damaged line shouldn't cost the whole stack. */
    private fun value(s: String): Value? = runCatching {
        if (s[0] == '\'') Form(Expr.parse(s.drop(1))) else Num(Rational.parse(s.drop(1)), decimal = s[0] == 'd')
    }.getOrNull()
}
