package org.stylorpn.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which package may know which. The reasons are in docs/ARCHITECTURE.md. */
class ArchitectureTest {
    /** A package, and the packages of the project that it may import from besides itself. */
    private val allowed = mapOf(
        "org.stylorpn.core.maths" to emptySet(),
        "org.stylorpn.core.pen" to setOf("org.stylorpn.core.maths"),
        "org.stylorpn.core" to setOf("org.stylorpn.core.maths", "org.stylorpn.core.pen"),
        "org.stylorpn.state" to CORE,
        "org.stylorpn.pen" to CORE,
        "org.stylorpn.ui" to CORE + setOf("org.stylorpn.state", "org.stylorpn.pen"),
        "org.stylorpn" to CORE + setOf("org.stylorpn.state", "org.stylorpn.pen", "org.stylorpn.ui"),
    )

    @Test
    fun `packages only know those below them`() {
        val wrong = sources().flatMap { file ->
            val text = file.readText()
            val from = Regex("^package (\\S+)").find(text)!!.groupValues[1]
            val known = allowed[from] ?: error("$file is in a package that isn't listed here")
            Regex("^import (org\\.stylorpn\\S*)", RegexOption.MULTILINE)
                .findAll(text)
                .map { it.groupValues[1] }
                // The names of texts and pictures.
                .filter { it != "org.stylorpn.R" }
                .map(::packageOf)
                .filter { it != from && it !in known }
                .map { "${file.name} imports from $it" }
        }
        assertEquals(emptyList(), wrong)
    }

    /** What screens show can be tested without a screen as long as the state knows nothing of Compose. */
    @Test
    fun `the state doesn't depend on the screen`() {
        val wrong = sources().filter { it.parentFile.name == "state" && "import androidx.compose" in it.readText() }
        assertEquals(emptyList(), wrong)
    }

    /** State goes down to the screens and actions come up. Handing the model around would let anyone change anything. */
    @Test
    fun `screens only get state and send actions`() {
        val wrong = sources().filter { it.parentFile.name == "ui" && ("CalcModel" in it.readText() || "Storage" in it.readText()) }
        assertEquals(emptyList(), wrong)
    }

    private fun sources() = listOf("src/main", "../app/src/main").flatMap { File(it).walk().filter { f -> f.extension == "kt" } }

    private fun packageOf(name: String) = name
        .split('.')
        .takeWhile { it[0].isLowerCase() }
        .joinToString(".")
        .let { path -> if (path in allowed) path else path.substringBeforeLast('.') }

    private companion object {
        val CORE = setOf("org.stylorpn.core", "org.stylorpn.core.maths", "org.stylorpn.core.pen")
    }
}
