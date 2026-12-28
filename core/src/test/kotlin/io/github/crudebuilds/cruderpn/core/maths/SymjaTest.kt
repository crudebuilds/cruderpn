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
}
