package io.github.crudebuilds.cruderpn.core.maths

import io.github.crudebuilds.cruderpn.core.Spec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SymjaTest {
    @Spec("ALG-3")
    @Test
    fun `it works again after a calculation that never ends`() {
        val symja = Symja(seconds = 2)
        symja.run("1")
        val e = assertFailsWith<CalcError> { symja.run("While(True,1)") }
        assertEquals(Problem.TOO_SLOW, e.problem)
        assertEquals("3", symja.run("1+2"))
    }

    @Test
    fun `it starts no threads of its own`() {
        val before = Thread.getAllStackTraces().keys
        val symja = Symja(seconds = 60)
        assertEquals("x^2/2", symja.run("Integrate(x,x)"))
        assertEquals("(-1+x)*(1+x)", symja.run("Factor(x^2-1)"))
        assertEquals(listOf("symja"), (Thread.getAllStackTraces().keys - before).map { it.name })
    }
}
