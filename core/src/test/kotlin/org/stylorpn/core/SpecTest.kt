package org.stylorpn.core

import java.io.File
import kotlin.test.*

/** The requirements in SPEC.md that a test checks. */
annotation class Spec(vararg val ids: String)

private val NAMES = mapOf(
    "+" to Key.ADD, "−" to Key.SUB, "×" to Key.MUL, "÷" to Key.DIV, "xʸ" to Key.POW, "=" to Key.EQUALS, "½.5" to Key.APPROX, "()" to Key.PAREN, "⌫" to Key.BACK, "x" to Key.X, "y" to Key.Y, "π" to Key.PI,
    "%" to Key.PCT, "+%" to Key.PCT_ADD, "−%" to Key.PCT_SUB, "Δ%" to Key.PCT_CHANGE, "%of" to Key.PCT_TOTAL, ".00" to Key.ROUND2, "√" to Key.SQRT, "ʸ√x" to Key.ROOT, "x²" to Key.SQUARE, "1/x" to Key.INV,
    "+/−" to Key.NEG, "10ⁿ" to Key.EEX, "d/dx" to Key.DIFF, "∫dx" to Key.INTEGRATE, "a=b" to Key.EQUATION,
)

/** Types keys as SPEC.md writes them: numbers digit by digit, everything else by name. */
fun Calculator.type(keys: String, start: Session = Session()) = keys.split(' ').filter { it.isNotEmpty() }.fold(start) { s, w ->
    val key = NAMES[w]
    if (key != null) press(s, key)
    else if (w[0].isDigit()) w.fold(s) { t, c -> press(t, when (c) { '.' -> Key.DOT; 'E' -> Key.EEX; else -> Key.digit(c - '0') }) }
    else if (w.startsWith("STO:")) store(s, w.last())
    else if (w.startsWith("RCL:")) recall(s, w.last())
    else press(s, Key.valueOf(w))
}

class SpecTest {
    private class Requirement(val id: String) { val examples = mutableListOf<Pair<String, String>>() }

    private val spec = mutableListOf<Requirement>().also { found ->
        for (line in File("../SPEC.md").readLines()) {
            Regex("""^- \*\*([A-Z]+-\d+)\*\*""").find(line)?.let { found += Requirement(it.groupValues[1]) }
            Regex("""^\| `(.+?)` \| (?:`(.+)`)? ?\|$""").find(line)?.let { found.last().examples += it.groupValues[1] to it.groupValues[2] }
        }
    }

    @Test fun everyRequirementHasATest() {
        val tests = listOf(File("src/test"), File("../app/src/test")).flatMap { it.walk().filter { f -> f.extension == "kt" } }
        val named = tests.flatMap { f -> Regex("""@Spec\(([^)]*)\) @""").findAll(f.readText()).flatMap { Regex("[A-Z]+-\\d+").findAll(it.groupValues[1]).map { id -> id.value } } }.toSet()
        val ids = spec.map { it.id }
        assertEquals(ids.toSet().size, ids.size, "A number is used twice")
        assertEquals(emptySet(), ids.toSet() - named - spec.filter { it.examples.isNotEmpty() }.map { it.id }.toSet(), "Requirements without a test")
        assertEquals(emptySet(), named - ids.toSet(), "Tests for requirements that aren't in SPEC.md")
    }

    @Test fun examples() {
        val symja = Calculator(Symja()); val quick = Calculator()
        val wrong = mutableListOf<String>(); var n = 0
        for (r in spec) for ((keys, want) in r.examples) {
            n++
            // Only what the specification calls algebra may need Symja.
            val calc = if (r.id.startsWith("CALC-") && !want.startsWith("!")) quick else symja
            val got = try {
                val s = calc.type(keys)
                val stack = s.now.stack.joinToString(" ; ") { Format.show(it) }
                val error = s.error?.message?.trim()
                if (error == null) stack else if (want.contains(" ; ")) "! $error ; $stack" else "! $error"
            } catch (_: NeedsAlgebra) { "needs Symja" }
            if (got != want) wrong += "${r.id}: $keys gave $got, not $want"
        }
        assertEquals(emptyList(), wrong); assertTrue(n > 90, "Only $n examples were found")
    }
}
