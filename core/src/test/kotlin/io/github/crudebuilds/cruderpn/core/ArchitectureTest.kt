package io.github.crudebuilds.cruderpn.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which package may know which. The reasons are in docs/ARCHITECTURE.md. */
class ArchitectureTest {
    /** A package, and the packages of the project that it may import from besides itself. */
    private val allowed = mapOf(
        "io.github.crudebuilds.cruderpn.core.maths" to emptySet(),
        "io.github.crudebuilds.cruderpn.core.pen" to setOf("io.github.crudebuilds.cruderpn.core.maths"),
        "io.github.crudebuilds.cruderpn.core" to
            setOf("io.github.crudebuilds.cruderpn.core.maths", "io.github.crudebuilds.cruderpn.core.pen"),
        "io.github.crudebuilds.cruderpn.state" to CORE,
        "io.github.crudebuilds.cruderpn.pen" to CORE,
        "io.github.crudebuilds.cruderpn.ui" to CORE + setOf(
            "io.github.crudebuilds.cruderpn.state",
            "io.github.crudebuilds.cruderpn.pen",
        ),
        "io.github.crudebuilds.cruderpn" to
            CORE +
            setOf("io.github.crudebuilds.cruderpn.state", "io.github.crudebuilds.cruderpn.pen", "io.github.crudebuilds.cruderpn.ui"),
    )

    @Test
    fun `packages only know those below them`() {
        val wrong = sources().flatMap { file ->
            val text = file.readText()
            val from = Regex("^package (\\S+)").find(text)!!.groupValues[1]
            val known = allowed[from] ?: error("$file is in a package that isn't listed here")
            Regex("^import (org\\.cruderpn\\S*)", RegexOption.MULTILINE)
                .findAll(text)
                .map { it.groupValues[1] }
                // The names of texts and pictures.
                .filter { it != "io.github.crudebuilds.cruderpn.R" }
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
        val CORE =
            setOf(
                "io.github.crudebuilds.cruderpn.core",
                "io.github.crudebuilds.cruderpn.core.maths",
                "io.github.crudebuilds.cruderpn.core.pen",
            )
    }
}
