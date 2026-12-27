package org.stylorpn.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class Pt(val x: Double, val y: Double)
typealias Stroke = List<Pt>

/** What was written: a number or formula, a sign to carry out (= means EVAL), or both. */
data class Ink(val text: String?, val sign: Char? = null)

enum class Gesture { ENTER, DROP, UNDO, SWAP }

/**
 * Reads handwritten digits and signs. Strokes are grouped into symbols, and each symbol is compared with stored shapes
 * by the $P point-cloud method (Vatavu, Anthony and Wobbrock, 2012), which doesn't care about stroke order or direction.
 * Coordinates are in dp.
 */
object PenReader {
    private const val N = 40
    private const val UNSURE = 5.2
    /** An 8 is about 3 times as long as it is high. Anything much longer is a scribble. */
    private const val MOST_INK = 5.0

    internal class Box(ps: List<Pt>) {
        val l = ps.minOf { it.x }; val t = ps.minOf { it.y }; val r = ps.maxOf { it.x }; val b = ps.maxOf { it.y }
        val w = r - l; val h = b - t; val cx = (l + r) / 2
    }

    private class Item(val s: List<Stroke>, val dot: Boolean = false, val frac: String? = null, val divide: Boolean = false, val equal: Boolean = false) {
        val box = Box(s.flatten())
        /** A minus, a fraction bar, or half of an equals sign. */
        val flat = !dot && frac == null && box.w > 3 * box.h
        var c = ""
        var raised = false
    }

    // --- Shapes ---

    private fun line(vararg v: Double): Stroke = v.toList().chunked(2) { (x, y) -> Pt(x, y) }
    private fun arc(cx: Double, cy: Double, rx: Double, ry: Double, from: Int, to: Int): Stroke =
        (0..16).map { val a = Math.toRadians(from + (to - from) * it / 16.0); Pt(cx + rx * cos(a), cy + ry * sin(a)) }

    internal val shapes: List<Pair<Char, List<Stroke>>> = listOf(
        '0' to listOf(arc(.33, .5, .33, .5, -90, 270)), '0' to listOf(arc(.42, .5, .42, .5, -90, 270)),
        '1' to listOf(line(.0, .0, .0, 1.0)), '1' to listOf(line(.12, .0, .0, 1.0)), '1' to listOf(line(.2, .0, .0, 1.0)),
        '1' to listOf(line(.0, .25, .28, .0, .28, 1.0)), '1' to listOf(line(.0, .4, .4, .0, .4, 1.0)),
        '1' to listOf(line(.0, .22, .25, .0, .25, 1.0), line(.0, 1.0, .5, 1.0)),
        '2' to listOf(arc(.3, .28, .3, .28, -170, 35) + line(.0, 1.0, .65, 1.0)),
        '2' to listOf(arc(.34, .3, .32, .3, -150, 45) + line(.2, .85, .0, 1.0, .2, .93, .7, 1.0)),
        '3' to listOf(arc(.28, .25, .3, .25, -150, 90) + arc(.28, .75, .34, .25, -90, 150)),
        '3' to listOf(line(.0, .0, .55, .0, .25, .38) + arc(.25, .69, .35, .31, -80, 150)),
        '4' to listOf(line(.4, .0, .0, .62, .75, .62), line(.52, .35, .52, 1.0)), '4' to listOf(line(.05, .0, .0, .5, .6, .5), line(.6, .0, .6, 1.0)),
        '4' to listOf(line(.55, 1.0, .55, .0, .0, .65, .75, .65)), '4' to listOf(line(.3, .0, .0, .55, .7, .55), line(.6, .1, .45, 1.0)),
        '5' to listOf(line(.1, .0, .06, .42) + arc(.28, .69, .34, .31, -120, 140), line(.1, .0, .6, .0)),
        '5' to listOf(line(.6, .0, .1, .0, .05, .45) + arc(.25, .7, .38, .3, -110, 130)),
        '6' to listOf(line(.5, .0, .25, .18, .07, .42) + arc(.3, .7, .3, .3, 180, 540)), '6' to listOf(line(.25, .0, .08, .3) + arc(.3, .72, .3, .28, 190, 520)),
        '7' to listOf(line(.0, .0, .6, .0, .2, 1.0)), '7' to listOf(line(.0, .0, .6, .0, .25, 1.0), line(.12, .5, .62, .5)),
        '7' to listOf(line(.0, .12, .02, .0, .6, .0, .45, .4, .3, 1.0)),
        '8' to listOf(arc(.3, .25, .24, .25, 90, 450) + arc(.3, .75, .3, .25, -90, 270)),
        '8' to listOf(line(.52, .12, .3, .0, .07, .18, .3, .45, .58, .72, .3, 1.0, .02, .76, .3, .48, .55, .2)),
        '9' to listOf(arc(.29, .28, .28, .28, 0, 360) + line(.57, .28, .55, 1.0)), '9' to listOf(arc(.3, .28, .28, .28, -20, 340) + line(.55, .6, .4, .88, .1, 1.0)),
        '+' to listOf(line(.0, .5, 1.0, .5), line(.5, .0, .5, 1.0)), '-' to listOf(line(.0, .0, 1.0, .0)),
        '*' to listOf(line(.0, .0, .8, 1.0), line(.8, .0, .0, 1.0)), '*' to listOf(line(.0, .0, 1.0, .85), line(1.0, .0, .0, .85)),
        '/' to listOf(line(.45, .0, .0, 1.0)), '/' to listOf(line(.65, .0, .0, 1.0)), '/' to listOf(line(.9, .0, .0, 1.0)),
    )
    private val clouds by lazy { shapes.map { (c, s) -> c to cloud(s) } }

    // --- Matching ---

    private fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

    /** The strokes as N evenly spaced points, scaled to size 1 around their centre. */
    private fun cloud(strokes: List<Stroke>): List<Pt> {
        val step = strokes.sumOf { s -> s.zipWithNext(::dist).sum() } / (N - 1)
        val out = arrayListOf(strokes[0][0])
        var gone = 0.0
        for (s in strokes) {
            var q = s[0]
            for (p in s.drop(1)) {
                var d = dist(q, p)
                while (d > 0 && gone + d >= step && out.size < N) {
                    val t = (step - gone) / d
                    q = Pt(q.x + t * (p.x - q.x), q.y + t * (p.y - q.y))
                    out += q
                    d = dist(q, p); gone = 0.0
                }
                gone += d; q = p
            }
        }
        while (out.size < N) out += strokes.last().last()
        val b = Box(out); val k = max(b.w, b.h).takeIf { it > 0 } ?: 1.0
        val cx = out.sumOf { it.x } / N; val cy = out.sumOf { it.y } / N
        return out.map { Pt((it.x - cx) / k, (it.y - cy) / k) }
    }

    private fun match(a: List<Pt>, b: List<Pt>, start: Int, best: Double): Double {
        val used = BooleanArray(N)
        var sum = 0.0
        for (k in 0 until N) {
            val p = a[(start + k) % N]
            var near = Double.MAX_VALUE; var at = 0
            for (j in 0 until N) if (!used[j]) { val d = dist(p, b[j]); if (d < near) { near = d; at = j } }
            used[at] = true
            sum += (1 - k / N.toDouble()) * near
            if (sum >= best) return best
        }
        return sum
    }

    /** Drops points that hardly move on. A shaking hand would otherwise make curves count for more than lines. */
    private fun steady(s: Stroke, step: Double): Stroke {
        val out = arrayListOf(s[0])
        for (p in s) if (dist(p, out.last()) >= step) out += p
        if (out.size > 1) out[out.size - 1] = s.last() else out += s.last()
        return out
    }

    private fun classify(strokes: List<Stroke>): Char? {
        val size = Box(strokes.flatten()).let { max(it.w, it.h) }
        val s = strokes.map { steady(it, size * .08) }
        if (s.sumOf { it.zipWithNext(::dist).sum() } > size * MOST_INK) return null
        val p = cloud(s)
        var best = UNSURE; var found: Char? = null
        for ((c, t) in clouds) for (i in 0 until N step 6) {
            val d = min(match(p, t, i, best), match(t, p, i, best))
            if (d < best) { best = d; found = c }
        }
        return found
    }

    // --- Reading ---

    private val FORMULA = Regex("-?\\d+(\\.\\d+)?([-+*/^]\\d+(\\.\\d+)?)*")

    /** Null if it can't be read. */
    fun read(strokes: List<Stroke>): Ink? {
        if (strokes.isEmpty()) return null
        val size = strokes.map(::Box).maxOf { max(it.h, it.w * .7) }
        if (size < 14) return null
        val items = strokes.mapTo(ArrayList()) { s -> Box(s).let { Item(listOf(s), dot = max(it.w, it.h) < max(9.0, size * .17)) } }
        if (!findFractions(items)) return null
        join(items, size)
        items.sortBy { it.box.l }
        for ((k, i) in items.withIndex()) {
            i.c = i.frac ?: if (i.dot) "." else if (i.divide) "/" else if (i.equal) "=" else if (i.flat) "-" else classify(i.s)?.toString() ?: return null
            val p = items.take(k).lastOrNull { !it.raised } ?: continue
            i.raised = isDigit(i) && isDigit(p) && i.box.h < p.box.h * .8 && i.box.b < p.box.t + p.box.h * .6
        }
        return assemble(items)
    }

    private fun isDigit(i: Item) = i.frac == null && i.c.singleOrNull()?.isDigit() == true

    /** Turns a bar with digits above and below it into one fraction. False if what's there can't be read. */
    private fun findFractions(items: MutableList<Item>): Boolean {
        for (bar in items.filter { it.flat }.sortedByDescending { it.box.w }) {
            if (bar !in items) continue
            val near = items.filter { it !== bar && !it.dot && it.box.cx > bar.box.l - 6 && it.box.cx < bar.box.r + 6 }
            val top = near.filter { it.box.b < bar.box.t + 7 }; val bottom = near.filter { it.box.t > bar.box.b - 7 }
            if (top.all { it.flat } || bottom.all { it.flat }) continue
            val (n, d) = listOf(top, bottom).map { part ->
                read(part.flatMap { it.s })?.takeIf { it.sign == null }?.text?.takeIf { t -> t.all(Char::isDigit) } ?: return false
            }
            val all = top + bottom + bar
            items -= all.toSet()
            items += Item(all.flatMap { it.s }, frac = "$n/$d")
        }
        return true
    }

    /** Joins the strokes that belong to one symbol, such as the two of a plus. */
    private fun join(items: MutableList<Item>, size: Double) {
        search@ while (true) {
            for (i in items.indices) for (j in i + 1 until items.size) {
                val a = items[i]; val b = items[j]
                if (a.frac != null || b.frac != null) continue
                val (small, large) = if (a.box.w < b.box.w) a to b else b to a
                val inside = small.box.cx > large.box.l && small.box.cx < large.box.r
                if (!inside && !openFour(a, b, size)) continue
                if ((small.dot || large.dot) && !large.flat && !large.divide) continue
                items.removeAt(j)
                items[i] = Item(a.s + b.s, divide = small.dot || a.divide || b.divide, equal = a.flat && b.flat)
                continue@search
            }
            return
        }
    }

    /** The short part of an open 4 just touches the tall stroke at its edge. */
    private fun openFour(a: Item, b: Item, size: Double): Boolean {
        val (low, tall) = if (a.box.h < b.box.h) a to b else b to a
        if (a.dot || b.dot || low.flat || low.box.h >= .75 * tall.box.h || low.box.t >= tall.box.b) return false
        return a.s.flatten().any { p -> b.s.flatten().any { dist(p, it) < size * .07 } }
    }

    private fun assemble(items: List<Item>): Ink? {
        if (items.size == 1 && items[0].c in listOf("+", "-", "*", "/", "=")) return Ink(null, items[0].c[0])
        val e = StringBuilder()
        for ((k, i) in items.withIndex()) {
            val p = items.getOrNull(k - 1)
            if (i.frac != null) {
                val whole = Regex("(^|[-+*])(\\d+)$").find(e)?.groupValues?.get(2)
                if (whole != null) { // 2 1/2 is 5/2
                    val (n, d) = i.frac.split('/').map { it.toBigInteger() }
                    e.setLength(e.length - whole.length)
                    e.append(whole.toBigInteger() * d + n).append('/').append(d)
                } else if (e.isEmpty() || e.last() in "-+*") e.append(i.frac) else return null
                continue
            }
            if (p?.frac != null && (isDigit(i) || i.dot)) return null
            if (i.raised && p?.raised == false) e.append('^') else if (!i.raised && p?.raised == true && isDigit(i)) return null
            e.append(i.c)
        }
        val sign = e.last().takeIf { it in "+-*/=" }
        if (sign != null) e.setLength(e.length - 1)
        val text = Regex("(^|\\D)\\.").replace(e, "$10.")
        return if (FORMULA.matches(text)) Ink(text, sign) else null
    }

    // --- Gestures: strokes that no digit or sign uses ---

    /** A long stroke left or up, or a wide zigzag, on a writing area of this size. */
    fun gesture(s: Stroke, width: Double, height: Double): Gesture? {
        val b = Box(s)
        val dx = s.last().x - s[0].x; val dy = s.last().y - s[0].y
        val length = s.zipWithNext(::dist).sum()
        if (-dx > min(width * .42, 180.0) && b.h < -dx * .3 && length < -dx * 1.25) return Gesture.UNDO
        if (-dy > min(height * .42, 150.0) && b.w < -dy * .4 && length < -dy * 1.25) return Gesture.SWAP
        return if (turns(s) >= 4 && b.w > b.h * .8 && b.w > 40) Gesture.DROP else null
    }

    /** How often the stroke swings back from left to right or right to left. */
    private fun turns(s: Stroke): Int {
        val swing = max(18.0, Box(s).w * .4)
        var n = 0; var far = s[0].x; var dir = 0
        for ((x, _) in s) {
            if (dir == 0) { if (abs(x - far) > 4) { dir = if (x > far) 1 else -1; far = x } }
            else if ((x - far) * dir > 0) far = x
            else if (abs(x - far) > swing) { n++; dir = -dir; far = x }
        }
        return n
    }

    fun isTap(s: Stroke) = Box(s).let { max(it.w, it.h) < 10 }
    fun near(a: Stroke, b: Stroke) = dist(a[0], b[0]) < 32
}
