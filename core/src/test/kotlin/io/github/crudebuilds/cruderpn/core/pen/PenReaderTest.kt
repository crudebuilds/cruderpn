package io.github.crudebuilds.cruderpn.core.pen

import io.github.crudebuilds.cruderpn.core.Spec
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PenReaderTest {
    private val hand = Handwriting()

    private val cases = mapOf(
        "12.5" to Ink("12.5"),
        "307" to Ink("307"),
        "4698" to Ink("4698"),
        "11" to Ink("11"),
        "1.75" to Ink("1.75"),
        "3+4" to Ink("3+4"),
        "12 *" to Ink("12", '*'),
        "2 * 3" to Ink("2*3"),
        "12 +" to Ink("12", '+'),
        "- 5" to Ink("-5"),
        "48/6" to Ink("48/6"),
        "1/3+1/4 =" to Ink("1/3+1/4", '='),
        "1_2" to Ink("1/2"),
        "2 1_2" to Ink("5/2"),
        "1_3 + 1_4 =" to Ink("1/3+1/4", '='),
        "12_35" to Ink("12/35"),
        "7_8 - 1_16 =" to Ink("7/8-1/16", '='),
        "5^2" to Ink("5^2"),
        "x" to Ink(null, '*'),
        "2x" to Ink("2x"),
        "x^2" to Ink("x^2"),
        "x^2 -5x +6" to Ink("x^2-5x+6"),
        "2x+3 = 7" to Ink("2x+3=7"),
        "√2" to Ink("√(2)"),
        "√16 =" to Ink("√(16)", '='),
        "3 √8 + 1" to Ink("3√(8)+1"),
        "(2+3)*4" to Ink("(2+3)*4"),
        "+" to Ink(null, '+'),
        "-" to Ink(null, '-'),
        "*" to Ink(null, '*'),
        "/" to Ink(null, '/'),
        "=" to Ink(null, '='),
    )

    @Spec("PEN-7", "PEN-8")
    @Test
    fun `it reads what people write`() {
        val tries = 40
        val rates = cases.mapValues { (text, want) -> (1..tries).count { PenReader.read(hand.write(text)) == want } * 100 / tries }
        println("Read correctly: " + rates.entries.joinToString { "${it.key}: ${it.value}%" })
        assertEquals(emptyMap(), rates.filterValues { it < 80 }, "Read right too rarely")
        assertTrue(rates.values.average() > 95)
    }

    @Spec("PEN-7")
    @Test
    fun `a line with two dots is a division sign`() {
        fun dot(y: Double) = listOf(InkPoint(50.0, y), InkPoint(51.0, y + 1))
        val line = listOf(InkPoint(20.0, 60.0), InkPoint(80.0, 60.0))
        assertEquals(Ink(null, '/'), PenReader.read(listOf(line, dot(40.0), dot(80.0))))
    }

    @Spec("PEN-8")
    @Test
    fun `it refuses what isn't writing`() {
        assertNull(PenReader.read(emptyList()))
        assertNull(PenReader.read(listOf(listOf(InkPoint(5.0, 5.0)))))
        assertNull(PenReader.read(listOf((0..60).map { InkPoint(50.0 + it, 50 + 40 * sin(it * .9)) })))
    }
}
