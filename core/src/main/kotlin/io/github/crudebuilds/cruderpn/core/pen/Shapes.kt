package io.github.crudebuilds.cruderpn.core.pen

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Compares strokes with stored shapes by the $P point-cloud method (Vatavu, Anthony and Wobbrock, 2012), which doesn't care about stroke
 * order or direction. To teach it another way of writing a symbol, add a shape.
 */
internal object Shapes {
    /** How many points a cloud has. */
    private const val N = 40

    /** At this distance a stroke looks like nothing. */
    private const val UNSURE = 5.2

    /** An 8 is about 3 times as long as it is high. Anything much longer is a scribble. */
    private const val MOST_INK = 5.0

    private fun line(vararg v: Double): Stroke = v.toList().chunked(2) { (x, y) -> InkPoint(x, y) }

    private fun arc(cx: Double, cy: Double, rx: Double, ry: Double, from: Int, to: Int): Stroke = (0..16).map {
        val a = Math.toRadians(from + (to - from) * it / 16.0)
        InkPoint(cx + rx * cos(a), cy + ry * sin(a))
    }

    val shapes: List<Pair<Char, List<Stroke>>> = listOf(
        '0' to listOf(arc(.33, .5, .33, .5, -90, 270)),
        '0' to listOf(arc(.42, .5, .42, .5, -90, 270)),
        '1' to listOf(line(.0, .0, .0, 1.0)),
        '1' to listOf(line(.12, .0, .0, 1.0)),
        '1' to listOf(line(.2, .0, .0, 1.0)),
        '1' to listOf(line(.0, .25, .28, .0, .28, 1.0)),
        '1' to listOf(line(.0, .4, .4, .0, .4, 1.0)),
        '1' to listOf(line(.0, .22, .25, .0, .25, 1.0), line(.0, 1.0, .5, 1.0)),
        '2' to listOf(arc(.3, .28, .3, .28, -170, 35) + line(.0, 1.0, .65, 1.0)),
        '2' to listOf(arc(.34, .3, .32, .3, -150, 45) + line(.2, .85, .0, 1.0, .2, .93, .7, 1.0)),
        '3' to listOf(arc(.28, .25, .3, .25, -150, 90) + arc(.28, .75, .34, .25, -90, 150)),
        '3' to listOf(line(.0, .0, .55, .0, .25, .38) + arc(.25, .69, .35, .31, -80, 150)),
        '4' to listOf(line(.4, .0, .0, .62, .75, .62), line(.52, .35, .52, 1.0)),
        '4' to listOf(line(.05, .0, .0, .5, .6, .5), line(.6, .0, .6, 1.0)),
        '4' to listOf(line(.55, 1.0, .55, .0, .0, .65, .75, .65)),
        '4' to listOf(line(.3, .0, .0, .55, .7, .55), line(.6, .1, .45, 1.0)),
        '5' to listOf(line(.1, .0, .06, .42) + arc(.28, .69, .34, .31, -120, 140), line(.1, .0, .6, .0)),
        '5' to listOf(line(.6, .0, .1, .0, .05, .45) + arc(.25, .7, .38, .3, -110, 130)),
        '6' to listOf(line(.5, .0, .25, .18, .07, .42) + arc(.3, .7, .3, .3, 180, 540)),
        '6' to listOf(line(.25, .0, .08, .3) + arc(.3, .72, .3, .28, 190, 520)),
        '7' to listOf(line(.0, .0, .6, .0, .2, 1.0)),
        '7' to listOf(line(.0, .0, .6, .0, .25, 1.0), line(.12, .5, .62, .5)),
        '7' to listOf(line(.0, .12, .02, .0, .6, .0, .45, .4, .3, 1.0)),
        '8' to listOf(arc(.3, .25, .24, .25, 90, 450) + arc(.3, .75, .3, .25, -90, 270)),
        '8' to listOf(line(.52, .12, .3, .0, .07, .18, .3, .45, .58, .72, .3, 1.0, .02, .76, .3, .48, .55, .2)),
        '9' to listOf(arc(.29, .28, .28, .28, 0, 360) + line(.57, .28, .55, 1.0)),
        '9' to listOf(arc(.3, .28, .28, .28, -20, 340) + line(.55, .6, .4, .88, .1, 1.0)),
        '+' to listOf(line(.0, .5, 1.0, .5), line(.5, .0, .5, 1.0)),
        '-' to listOf(line(.0, .0, 1.0, .0)),
        '*' to listOf(line(.0, .0, .8, 1.0), line(.8, .0, .0, 1.0)),
        '*' to listOf(line(.0, .0, 1.0, .85), line(1.0, .0, .0, .85)),
        '(' to listOf(arc(.3, .5, .3, .5, -110, -250)),
        '(' to listOf(arc(.22, .5, .22, .5, -100, -260)),
        ')' to listOf(arc(.0, .5, .3, .5, -70, 70)),
        ')' to listOf(arc(.0, .5, .22, .5, -80, 80)),
        '/' to listOf(line(.45, .0, .0, 1.0)),
        '/' to listOf(line(.65, .0, .0, 1.0)),
        '/' to listOf(line(.9, .0, .0, 1.0)),
    )

    private val clouds by lazy { shapes.map { (c, s) -> c to cloud(s) } }

    // --- Matching ---

    /** The strokes as N evenly spaced points, scaled to size 1 around their centre. */
    private fun cloud(strokes: List<Stroke>): List<InkPoint> {
        val points = spread(strokes)
        val b = Bounds(points)
        val size = max(b.w, b.h).takeIf { it > 0 } ?: 1.0
        val cx = points.sumOf { it.x } / N
        val cy = points.sumOf { it.y } / N
        return points.map { InkPoint((it.x - cx) / size, (it.y - cy) / size) }
    }

    private fun spread(strokes: List<Stroke>): List<InkPoint> {
        val step = strokes.sumOf(::length) / (N - 1)
        val out = arrayListOf(strokes[0][0])
        // How far the pen has moved since the last point.
        var gone = 0.0
        for (s in strokes) {
            var q = s[0]
            for (p in s.drop(1)) {
                var d = dist(q, p)
                while (d > 0 && gone + d >= step && out.size < N) {
                    val t = (step - gone) / d
                    q = InkPoint(q.x + t * (p.x - q.x), q.y + t * (p.y - q.y))
                    out += q
                    d = dist(q, p)
                    gone = 0.0
                }
                gone += d
                q = p
            }
        }
        while (out.size < N) out += strokes.last().last()
        return out
    }

    /** How far apart two clouds are, going through [a] from [start]. The first points count most. Gives up at [best]. */
    private fun match(a: List<InkPoint>, b: List<InkPoint>, start: Int, best: Double): Double {
        val used = BooleanArray(N)
        var sum = 0.0
        for (k in 0..<N) {
            val p = a[(start + k) % N]
            var nearest = Double.MAX_VALUE
            var at = 0
            for (j in 0..<N) {
                if (used[j]) continue
                val d = dist(p, b[j])
                if (d < nearest) {
                    nearest = d
                    at = j
                }
            }
            used[at] = true
            sum += (1 - k / N.toDouble()) * nearest
            if (sum >= best) return best
        }
        return sum
    }

    /** Drops points that hardly move on. A shaking hand would otherwise make curves count for more than lines. */
    private fun steady(s: Stroke, step: Double): Stroke {
        val out = arrayListOf(s[0])
        for (p in s) if (dist(p, out.last()) >= step) out += p
        if (out.size > 1) out.removeAt(out.lastIndex)
        return out + s.last()
    }

    /** The symbol that these strokes look most like, or null. */
    fun classify(strokes: List<Stroke>): Char? {
        val size = Bounds(strokes.flatten()).let { max(it.w, it.h) }
        val steady = strokes.map { steady(it, size * .08) }
        if (steady.sumOf(::length) > size * MOST_INK) return null
        val written = cloud(steady)
        var best = UNSURE
        var found: Char? = null
        for ((symbol, shape) in clouds) {
            for (start in 0..<N step 6) {
                val d = min(match(written, shape, start, best), match(shape, written, start, best))
                if (d < best) {
                    best = d
                    found = symbol
                }
            }
        }
        return found
    }
}
