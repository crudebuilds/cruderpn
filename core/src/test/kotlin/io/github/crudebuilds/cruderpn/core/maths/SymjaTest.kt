package io.github.crudebuilds.cruderpn.core.maths

import io.github.crudebuilds.cruderpn.core.Spec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SymjaTest {
    @Spec("ALG-3")
    @Test
    fun `it works again after a calculation that takes too long`() {
        Symja(seconds = 60).run("Integrate(x^2,x)")
        val symja = Symja(seconds = 3)
        symja.run("1")
        val e = assertFailsWith<CalcError> { symja.run("Integrate(Log(10,180*ArcSin(Log(10)/Log(x^(1/x^(1/2))))/Pi),x)") }
        assertEquals(Problem.TOO_SLOW, e.problem)
        assertEquals("3", symja.run("1+2"))
        assertEquals("x+x^2/2", symja.run("Integrate(x+1,x)"))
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
