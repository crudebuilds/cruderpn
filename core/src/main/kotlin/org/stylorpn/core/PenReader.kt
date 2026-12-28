package org.stylorpn.core

import kotlin.math.abs
import kotlin.math.max

/**
 * Reads handwritten digits, signs, x, brackets, fractions and roots: groups the strokes into symbols, reads each one, and puts them together by where they stand.
 * Coordinates are in dp.
 */
object PenReader {
    private class Item(val s: List<Stroke>, val dot: Boolean = false, val expr: String? = null, val divide: Boolean = false, val equal: Boolean = false) {
        val box = Box(s.flatten())
        /** A minus, a fraction bar, or half of an equals sign. */
        val flat = !dot && expr == null && box.w > 3 * box.h
        /** Two numbers with a bar between them, which a whole number may stand in front of. */
        val plainFraction get() = expr?.matches(PLAIN) == true
        var c = ""
        var raised = false
    }

    private val PLAIN = Regex("\\d+/\\d+")

    /** Null if it can't be read. */
    fun read(strokes: List<Stroke>): Ink? {
        if (strokes.isEmpty()) return null
        val size = strokes.map(::Box).maxOf { max(it.h, it.w * .7) }
        if (size < 14) return null
        val items = strokes.mapTo(ArrayList()) { s -> Box(s).let { Item(listOf(s), dot = max(it.w, it.h) < max(9.0, size * .17)) } }
        if (!findStructures(items)) return null
        join(items, size)
        items.sortBy { it.box.l }
        for (i in items) i.c = i.expr ?: if (i.dot) "." else if (i.divide) "/" else if (i.equal) "=" else if (i.flat) "-" else Shapes.classify(i.s)?.toString() ?: return null
        // A straight 1 can look like a bracket, but brackets come in pairs.
        if (items.count { it.c == "(" } != items.count { it.c == ")" }) for (i in items) if (i.c == "(" || i.c == ")") i.c = "1"
        for ((k, i) in items.withIndex()) {
            val p = items.take(k).lastOrNull { !it.raised }
            if (i.c == "*" && items.size > 1) {
                // A letter x stands on the line; a times sign floats and has something on its left.
                val digit = items.filter(::isDigit).minByOrNull { abs(it.box.cx - i.box.cx) }
                val floats = digit != null && digit.box.b - i.box.b > digit.box.h * .13 && i.box.t - digit.box.t > digit.box.h * .1
                if (k == 0 || !floats) i.c = "x"
            }
            if (p != null) i.raised = (isDigit(i) || i.c == "x") && (isDigit(p) || p.c == "x" || p.c == ")") && i.box.h < p.box.h * .8 + (if (p.c == "x") p.box.h * .3 else 0.0) && i.box.b < p.box.t + p.box.h * .6
        }
        return assemble(items)
    }

    private fun isDigit(i: Item) = i.expr == null && i.c.singleOrNull()?.isDigit() == true

    /** Finds fraction bars and roots, the widest first, and reads what belongs to them. False if that can't be read. */
    private fun findStructures(items: MutableList<Item>): Boolean {
        for (i in items.sortedByDescending { it.box.w }) if (i in items && !(if (i.flat) fraction(i, items) else root(i, items))) return false
        return true
    }

    private fun inner(part: List<Item>) = read(part.flatMap { it.s })?.takeIf { it.sign == null }?.text

    private fun fraction(bar: Item, items: MutableList<Item>): Boolean {
        val near = items.filter { it !== bar && it.box.cx > bar.box.l - 6 && it.box.cx < bar.box.r + 6 }
        val top = near.filter { it.box.b < bar.box.t + 7 }; val bottom = near.filter { it.box.t > bar.box.b - 7 }
        // Two dots make a division sign, a second line an equals sign.
        if (top.all { it.flat || it.dot } || bottom.all { it.flat || it.dot }) return true
        val (n, d) = listOf(top, bottom).map { part -> (inner(part) ?: return false).let { if (it.all(Char::isDigit) || it == "x") it else "($it)" } }
        val all = top + bottom + bar
        items -= all.toSet()
        items += Item(all.flatMap { it.s }, expr = "$n/$d")
        return true
    }

    /** A tick that runs on into a roof, with something under it. */
    private fun root(i: Item, items: MutableList<Item>): Boolean {
        val s = i.s.singleOrNull() ?: return true
        val b = i.box
        if (i.dot || b.h < 14) return true
        val low = s.indices.maxByOrNull { s[it].y }!!
        val peak = (low until s.size).firstOrNull { s[it].y < b.t + b.h * .25 } ?: return true
        val end = s.last()
        if (s[low].x > b.l + b.w * .6 || end.x < b.r - b.w * .08 || end.y > b.t + b.h * .4 || end.x - s[peak].x < b.w * .35) return true
        val under = items.filter { it !== i && it.box.cx > s[low].x && it.box.l > s[low].x - 4 && it.box.cx < b.r + 10 && it.box.t > b.t - 8 && it.box.t < b.b + 8 }
        if (under.isEmpty() || under.all { it.dot }) return true
        val text = inner(under) ?: return false
        items -= (under + i).toSet()
        items += Item((under + i).flatMap { it.s }, expr = "√($text)")
        return true
    }

    /** Joins the strokes that belong to one symbol, such as the two of a plus. */
    private fun join(items: MutableList<Item>, size: Double) {
        search@ while (true) {
            for (i in items.indices) for (j in i + 1 until items.size) {
                val a = items[i]; val b = items[j]
                if (a.expr != null || b.expr != null) continue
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
            if (i.plainFraction) {
                val whole = Regex("(^|[-+*=(])(\\d+)$").find(e)?.groupValues?.get(2)
                if (whole != null) { // 2 1/2 is 5/2
                    val (n, d) = i.expr!!.split('/').map { it.toBigInteger() }
                    e.setLength(e.length - whole.length)
                    e.append(whole.toBigInteger() * d + n).append('/').append(d)
                } else if (e.isEmpty() || e.last() in "-+*=(") e.append(i.expr) else return null
                continue
            }
            if (p?.plainFraction == true && (isDigit(i) || i.dot)) return null
            if (i.raised && p?.raised == false) e.append("^") else if (!i.raised && p?.raised == true && isDigit(i)) return null
            // Brackets keep a fraction together: (x+1)/2 times what follows.
            e.append(if (i.expr != null && '/' in i.expr) "(${i.expr})" else i.c)
        }
        val sign = e.last().takeIf { it in "+-*/=" }
        if (sign != null) e.setLength(e.length - 1)
        val text = Regex("(^|[^\\d])\\.").replace(e, "$10.")
        return if (text.isNotEmpty() && readable(text)) Ink(text, sign) else null
    }

    private fun readable(t: String) = "()" !in t && try { Expr.parse(t); true } catch (_: CalcError) { false }
}
