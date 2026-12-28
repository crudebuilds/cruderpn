package org.stylorpn.core

import java.util.Random
import kotlin.test.*

/** Writes with the reader's own shapes, bent and shaken so that no two look alike. */
class PenReaderTest {
    private val rnd = Random(48)
    private fun jitter(by: Double) = (rnd.nextDouble() - .5) * by

    private fun draw(s: Stroke, x: Double, y: Double, w: Double, h: Double, slant: Double = 0.0, shake: Double = 2.5): Stroke =
        (listOf(s[0]) + s.zipWithNext().flatMap { (a, b) -> (1..6).map { Pt(a.x + (b.x - a.x) * it / 6, a.y + (b.y - a.y) * it / 6) } })
            .map { Pt(x + it.x * w - it.y * h * slant + jitter(shake), y + it.y * h + jitter(shake)) }

    private fun symbol(c: Char, x: Double, y: Double, h: Double): Pair<List<Stroke>, Double> {
        val shapes = Shapes.shapes.filter { it.first == if (c == 'x') '*' else c }.map { it.second }
        val k = if (c in "+-*x") .55 else 1.0
        val s = shapes[rnd.nextInt(shapes.size)].map { draw(it, x, y + h * (1 - k) / if (c == 'x') 1 else 2, h * k, h * k) }
        return s to s.flatten().maxOf { it.x } + h * .22
    }

    private fun word(t: String, x: Double, y: Double, h: Double): Pair<List<Stroke>, Double> {
        var at = x; val out = ArrayList<Stroke>()
        for (c in t) if (c == '.') { out += listOf(Pt(at, y + h), Pt(at + 2, y + h + 1)); at += h * .2 } else symbol(c, at, y, h).let { (s, e) -> out += s; at = e }
        return out to at
    }

    /** "2 1_2 =" is two, a half with a bar, and an equals sign. 5^2 has a raised 2. */
    private fun write(t: String): List<Stroke> {
        var x = 20.0; val out = ArrayList<Stroke>()
        for (w in t.split(' ')) when {
            w == "=" -> { for (y in listOf(90.0, 106.0)) out += draw(listOf(Pt(.0, .0), Pt(1.0, .0)), x, y, 34.0, 1.0); x += 50 }
            '_' in w -> {
                val (n, d) = w.split('_'); val (a, e1) = word(n, x + 6, 40.0, 50.0); val (b, e2) = word(d, x + 6, 105.0, 50.0); val r = maxOf(e1, e2)
                out += a; out += b; out += draw(listOf(Pt(.0, .0), Pt(1.0, .0)), x, 98.0, r - x, 1.0, shake = 1.0); x = r + 16
            }
            '^' in w -> { val (b, p) = w.split('^'); word(b, x, 60.0, 80.0).let { out += it.first; x = it.second }; word(p, x, 45.0, 36.0).let { out += it.first; x = it.second } }
            w[0] == '√' -> {
                val (a, e) = word(w.drop(1), x + 40, 62.0, 74.0); out += a
                out += draw(listOf(Pt(x, 105.0), Pt(x + 8, 98.0), Pt(x + 20, 140.0), Pt(x + 36, 50.0), Pt(e - 4, 50.0)), .0, .0, 1.0, 1.0, shake = 1.5); x = e + 14
            }
            else -> word(w, x, 58.0, 80.0).let { out += it.first; x = it.second }
        }
        return out
    }

    private fun rate(t: String, want: Ink, tries: Int = 40): Double = (1..tries).count { PenReader.read(write(t)) == want } / tries.toDouble()

    @Spec("PEN-7", "PEN-8") @Test fun readsWhatPeopleWrite() {
        val cases = mapOf("12.5" to Ink("12.5"), "307" to Ink("307"), "4698" to Ink("4698"), "3+4" to Ink("3+4"), "12 *" to Ink("12", '*'), "2 * 3" to Ink("2*3"), "12 +" to Ink("12", '+'),
            "- 5" to Ink("-5"), "48/6" to Ink("48/6"), "1/3+1/4 =" to Ink("1/3+1/4", '='), "1_2" to Ink("1/2"), "2 1_2" to Ink("5/2"), "1_3 + 1_4 =" to Ink("1/3+1/4", '='),
            "12_35" to Ink("12/35"), "7_8 - 1_16 =" to Ink("7/8-1/16", '='), "5^2" to Ink("5^2"), "x" to Ink(null, '*'), "2x" to Ink("2x"), "x^2" to Ink("x^2"), "x^2 -5x +6" to Ink("x^2-5x+6"), "2x+3 = 7" to Ink("2x+3=7"), "√2" to Ink("√(2)"), "√16 =" to Ink("√(16)", '='), "3 √8 + 1" to Ink("3√(8)+1"), "(2+3)*4" to Ink("(2+3)*4"), "11" to Ink("11"), "1.75" to Ink("1.75"), "+" to Ink(null, '+'), "-" to Ink(null, '-'), "*" to Ink(null, '*'), "/" to Ink(null, '/'), "=" to Ink(null, '='))
        val rates = cases.mapValues { (t, want) -> rate(t, want) }
        println("PEN " + rates.entries.joinToString { "${it.key}: ${(it.value * 100).toInt()}%" })
        for ((t, r) in rates) assertTrue(r >= .8, "$t was read right only ${(r * 100).toInt()}% of the time")
        assertTrue(rates.values.average() > .95)
    }

    @Spec("PEN-7") @Test fun signOfDivision() {
        val dots = listOf(listOf(Pt(50.0, 40.0), Pt(51.0, 41.0)), listOf(Pt(50.0, 80.0), Pt(51.0, 81.0)))
        assertEquals(Ink(null, '/'), PenReader.read(listOf(listOf(Pt(20.0, 60.0), Pt(80.0, 60.0))) + dots))
    }

    @Spec("PEN-8") @Test fun rejectsNonsense() {
        assertNull(PenReader.read(emptyList())); assertNull(PenReader.read(listOf(listOf(Pt(5.0, 5.0)))))
        assertNull(PenReader.read(listOf((0..60).map { Pt(50 + it * 1.0, 50 + 40 * Math.sin(it * .9)) })))
    }

    @Spec("PEN-9") @Test fun gestures() {
        fun g(vararg p: Pair<Int, Int>) = Gesture.read(draw(p.map { Pt(it.first.toDouble(), it.second.toDouble()) }, .0, .0, 1.0, 1.0, shake = 1.0), 380.0, 340.0)
        assertEquals(Gesture.UNDO, g(300 to 120, 80 to 125)); assertEquals(Gesture.SWAP, g(180 to 300, 185 to 60)); assertNull(g(80 to 120, 300 to 125)); assertNull(g(180 to 60, 185 to 300))
        assertEquals(Gesture.DROP, g(60 to 90, 200 to 100, 70 to 110, 205 to 120, 75 to 130, 210 to 140))
    }

    @Spec("PEN-9") @Test fun writingIsNeverAGesture() {
        for (h in listOf(50.0, 90.0, 130.0, 180.0)) repeat(20) {
            for ((c, strokes) in Shapes.shapes) for (s in strokes)
                assertNull(Gesture.read(draw(s, 60.0, 40.0, h * (1 + jitter(.5)), h, jitter(.3)), 380.0, 340.0), "$c at $h")
        }
    }
}
