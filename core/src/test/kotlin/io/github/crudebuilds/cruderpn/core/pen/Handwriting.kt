package io.github.crudebuilds.cruderpn.core.pen

import java.util.Random

/** Writes with the reader's own shapes, bent and shaken so that no two look alike. */
class Handwriting(seed: Long = 48) {
    private val random = Random(seed)

    fun jitter(by: Double) = (random.nextDouble() - .5) * by

    /** Strokes, and where the next one can start. */
    private class Written(val strokes: List<Stroke>, val end: Double)

    fun draw(s: Stroke, x: Double, y: Double, w: Double, h: Double, slant: Double = 0.0, shake: Double = 2.5): Stroke {
        val points = listOf(s[0]) + s.zipWithNext().flatMap { (a, b) ->
            (1..6).map { InkPoint(a.x + (b.x - a.x) * it / 6, a.y + (b.y - a.y) * it / 6) }
        }
        return points.map { InkPoint(x + it.x * w - it.y * h * slant + jitter(shake), y + it.y * h + jitter(shake)) }
    }

    private fun line(x: Double, y: Double, width: Double, shake: Double = 2.5) =
        draw(listOf(InkPoint(.0, .0), InkPoint(1.0, .0)), x, y, width, 1.0, shake = shake)

    private fun symbol(c: Char, x: Double, y: Double, h: Double): Written {
        val shapes = Shapes.shapes.filter { it.first == if (c == 'x') '*' else c }.map { it.second }
        val size = if (c in "+-*x") .55 else 1.0
        // A letter x stands on the line, a sign floats.
        val top = y + h * (1 - size) / if (c == 'x') 1 else 2
        val strokes = shapes[random.nextInt(shapes.size)].map { draw(it, x, top, h * size, h * size) }
        return Written(strokes, strokes.flatten().maxOf { it.x } + h * .22)
    }

    private fun word(text: String, x: Double, y: Double, h: Double): Written {
        var at = x
        val out = ArrayList<Stroke>()
        for (c in text) {
            if (c == '.') {
                out += listOf(InkPoint(at, y + h), InkPoint(at + 2, y + h + 1))
                at += h * .2
            } else {
                val written = symbol(c, at, y, h)
                out += written.strokes
                at = written.end
            }
        }
        return Written(out, at)
    }

    private fun equals(x: Double) = Written(listOf(90.0, 106.0).map { line(x, it, 34.0) }, x + 50)

    private fun fraction(top: String, bottom: String, x: Double): Written {
        val a = word(top, x + 6, 40.0, 50.0)
        val b = word(bottom, x + 6, 105.0, 50.0)
        val right = maxOf(a.end, b.end)
        return Written(a.strokes + b.strokes + listOf(line(x, 98.0, right - x, shake = 1.0)), right + 16)
    }

    private fun power(base: String, exponent: String, x: Double): Written {
        val a = word(base, x, 60.0, 80.0)
        val b = word(exponent, a.end, 45.0, 36.0)
        return Written(a.strokes + b.strokes, b.end)
    }

    private fun root(text: String, x: Double): Written {
        val under = word(text, x + 40, 62.0, 74.0)
        val sign = listOf(x to 105.0, x + 8 to 98.0, x + 20 to 140.0, x + 36 to 50.0, under.end - 4 to 50.0).map { (px, py) ->
            InkPoint(px, py)
        }
        return Written(under.strokes + listOf(draw(sign, .0, .0, 1.0, 1.0, shake = 1.5)), under.end + 14)
    }

    /** "2 1_2 =" is two, a half with a bar, and an equals sign. 5^2 has a raised 2. */
    fun write(text: String): List<Stroke> {
        var x = 20.0
        return text.split(' ').flatMap { w ->
            val written = when {
                w == "=" -> equals(x)
                '_' in w -> fraction(w.substringBefore('_'), w.substringAfter('_'), x)
                '^' in w -> power(w.substringBefore('^'), w.substringAfter('^'), x)
                w[0] == '√' -> root(w.drop(1), x)
                else -> word(w, x, 58.0, 80.0)
            }
            x = written.end
            written.strokes
        }
    }
}
