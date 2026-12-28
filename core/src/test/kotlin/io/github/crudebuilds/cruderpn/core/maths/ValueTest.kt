package io.github.crudebuilds.cruderpn.core.maths

import io.github.crudebuilds.cruderpn.core.Spec
import kotlin.test.Test
import kotlin.test.assertEquals

class ValueTest {
    @Spec("SHOW-4")
    @Test
    fun `negative is what is below zero, not what has a minus`() {
        fun negative(vararg typed: String) = typed.filter { Expr.parse(it).toValue().isNegative }
        val below = listOf("-5", "-1/3", "-0.5", "-√2", "1-√5", "(1-√5)/2", "-π", "2-3")
        assertEquals(below, negative(*below.toTypedArray()))
        assertEquals(emptyList(), negative("0", "5", "5-1", "√5-1", "(-2)^2", "2^(-1)", "-x", "x-1", "x=-3", "-1/0", "√(-2)", "-A"))
    }
}
