package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Symja
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ties SPEC.md to the tests: every requirement has one, and the examples in it are run. */
class SpecTest {
    /** [steps] says that the right side is the worksheet instead of the stack. */
    private class Example(val keys: String, val right: String, val steps: Boolean)

    private class Requirement(val id: String) {
        val examples = mutableListOf<Example>()
    }

    private val spec = readSpec()

    private fun readSpec(): List<Requirement> {
        val requirement = Regex("""^- \*\*([A-Z]+-\d+)\*\*""")
        val example = Regex("""^\| `(.+?)` \| (?:`(.+)`)? ?\|$""")
        val found = mutableListOf<Requirement>()
        var steps = false
        for (line in File("../SPEC.md").readLines()) {
            requirement.find(line)?.let { found += Requirement(it.groupValues[1]) }
            if (line.startsWith("| Keys |")) steps = line == "| Keys | Steps |"
            example.find(line)?.let { found.last().examples += Example(it.groupValues[1], it.groupValues[2], steps) }
        }
        return found
    }

    private fun idsInTests(): Set<String> {
        val files = listOf("src/test", "../app/src/test").flatMap { File(it).walk().filter { f -> f.extension == "kt" } }
        val marks = files.flatMap { Regex("""@Spec\(([^)]*)\)""").findAll(it.readText()) }
        return marks.flatMap { Regex("[A-Z]+-\\d+").findAll(it.groupValues[1]) }.map { it.value }.toSet()
    }

    @Test
    fun `every requirement has a test`() {
        val ids = spec.map { it.id }
        assertEquals(ids.toSet().size, ids.size, "A number is used twice")
        val inTests = idsInTests()
        val inTables = spec.filter { it.examples.isNotEmpty() }.map { it.id }.toSet()
        assertEquals(emptySet(), ids.toSet() - inTests - inTables, "Requirements without a test")
        assertEquals(emptySet(), inTests - ids.toSet(), "Tests for requirements that aren't in SPEC.md")
    }

    @Test
    fun `the examples in the specification work`() {
        val symja = Calculator(Symja())
        val quick = Calculator()
        val wrong = spec.flatMap { r ->
            r.examples.mapNotNull { e ->
                // Only what the specification calls algebra may need Symja.
                val calculator = if (r.id.startsWith("CALC-") && !e.right.startsWith("!")) quick else symja
                val got = run(calculator, e)
                if (got == e.right) null else "${r.id}: ${e.keys} gave $got, not ${e.right}"
            }
        }
        assertEquals("", wrong.joinToString("\n"))
        val count = spec.sumOf { it.examples.size }
        assertTrue(count > 90, "Only $count examples were found")
    }

    private fun run(calculator: Calculator, e: Example): String {
        val s = try {
            calculator.type(e.keys)
        } catch (_: NeedsAlgebra) {
            return "needs Symja"
        }
        if (e.steps) {
            val sheet = s.now.worksheet
            val sent = Calculator().paste(Session(), sheet.text("", "today")).now.worksheet
            if (sheet.steps.isNotEmpty() &&
                sent.steps.map { it.text } != sheet.steps.map { it.text }
            ) {
                return "something else after it was sent: $sent"
            }
            return sheet.steps.joinToString(" ; ") { it.text }
        }
        val stack = s.now.stack.joinToString(" ; ") { Format.show(it) }
        val error = s.error?.message?.trim() ?: return stack
        return if (" ; " in e.right) "! $error ; $stack" else "! $error"
    }
}
