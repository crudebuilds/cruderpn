package io.github.crudebuilds.cruderpn.core.pen

import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Expr
import kotlin.math.abs
import kotlin.math.max

/**
 * Reads handwritten digits, signs, x, brackets, fractions and roots: groups the strokes into symbols, reads each one, and puts them
 * together by where they stand. Coordinates are in dp. The factors were found by trying them on the simulated handwriting in PenReaderTest.
 */
object PenReader {
    /** Smaller writing than this can't be read. */
    private const val MIN_SIZE = 14

    /** One or more strokes that belong together. [expr] is what they say if that is known already, as for a fraction. */
    private class Item(
        val strokes: List<Stroke>,
        val dot: Boolean = false,
        val expr: String? = null,
        val divide: Boolean = false,
        val equal: Boolean = false,
    ) {
        val box = Bounds(strokes.flatten())

        /** A minus, a fraction bar, or half of an equals sign. */
        val flat = !dot && expr == null && box.w > 3 * box.h

        /** Two numbers with a bar between them, which a whole number may stand in front of. */
        val plainFraction get() = expr?.matches(PLAIN) == true

        /** The symbol, once it has been read. */
        var symbol = ""

        /** Whether it is a power of what stands before it. */
        var raised = false
        val isDigit get() = expr == null && symbol.singleOrNull()?.isDigit() == true
        val isBracket get() = symbol == "(" || symbol == ")"
    }

    private val PLAIN = Regex("\\d+/\\d+")

    /** Null if it can't be read. */
    fun read(strokes: List<Stroke>): Ink? {
        if (strokes.isEmpty()) return null
        val size = strokes.map(::Bounds).maxOf { max(it.h, it.w * .7) }
        if (size < MIN_SIZE) return null
        val items = strokes.mapTo(ArrayList()) { s ->
            val b = Bounds(s)
            Item(listOf(s), dot = max(b.w, b.h) < max(9.0, size * .17))
        }
        if (!findStructures(items)) return null
        join(items, size)
        items.sortBy { it.box.l }
        for (i in items) i.symbol = symbol(i) ?: return null
        // A straight 1 can look like a bracket, but brackets come in pairs.
        if (items.count { it.symbol == "(" } != items.count { it.symbol == ")" }) items.filter { it.isBracket }.forEach { it.symbol = "1" }
        for ((k, i) in items.withIndex()) {
            if (i.symbol == "*" && items.size > 1 && !isTimes(i, k, items)) i.symbol = "x"
            val before = items.take(k).lastOrNull { !it.raised }
            if (before != null) i.raised = isPower(i, before)
        }
        return assemble(items)
    }

    // --- Structures of several symbols ---

    /** Finds fraction bars and roots, the widest first, and reads what belongs to them. False if that can't be read. */
    private fun findStructures(items: MutableList<Item>): Boolean = items.sortedByDescending { it.box.w }.all { i ->
        when {
            // It belongs to one that was found before.
            i !in items -> true
            i.flat -> fraction(i, items)
            else -> root(i, items)
        }
    }

    private fun inner(part: List<Item>) = read(part.flatMap { it.strokes })?.takeIf { it.sign == null }?.text

    private fun fraction(bar: Item, items: MutableList<Item>): Boolean {
        val near = items.filter { it !== bar && it.box.cx > bar.box.l - 6 && it.box.cx < bar.box.r + 6 }
        val top = near.filter { it.box.b < bar.box.t + 7 }
        val bottom = near.filter { it.box.t > bar.box.b - 7 }
        // Two dots make a division sign, a second line an equals sign.
        if (top.all { it.flat || it.dot } || bottom.all { it.flat || it.dot }) return true
        val above = inner(top) ?: return false
        val below = inner(bottom) ?: return false
        replace(items, top + bottom + bar, "${bracketed(above)}/${bracketed(below)}")
        return true
    }

    private fun bracketed(text: String) = if (text.all(Char::isDigit) || text == "x") text else "($text)"

    /** A tick that runs on into a roof, with something under it. */
    private fun root(sign: Item, items: MutableList<Item>): Boolean {
        val s = sign.strokes.singleOrNull() ?: return true
        val b = sign.box
        if (sign.dot || b.h < MIN_SIZE) return true
        val low = s.indices.maxBy { s[it].y }
        val peak = (low until s.size).firstOrNull { s[it].y < b.t + b.h * .25 } ?: return true
        val end = s.last()
        val tick = s[low].x <= b.l + b.w * .6
        val roof = end.x >= b.r - b.w * .08 && end.y <= b.t + b.h * .4 && end.x - s[peak].x >= b.w * .35
        if (!tick || !roof) return true
        val under = items.filter {
            it !== sign && it.box.cx > s[low].x && it.box.l > s[low].x - 4 && it.box.cx < b.r + 10 && it.box.t > b.t - 8 &&
                it.box.t < b.b + 8
        }
        if (under.all { it.dot }) return true
        val text = inner(under) ?: return false
        replace(items, under + sign, "√($text)")
        return true
    }

    private fun replace(items: MutableList<Item>, old: List<Item>, expr: String) {
        items -= old.toSet()
        items += Item(old.flatMap { it.strokes }, expr = expr)
    }

    // --- Single symbols ---

    /** Joins the strokes that belong to one symbol, such as the two of a plus. */
    private fun join(items: MutableList<Item>, size: Double) {
        while (true) {
            val (i, j) = items.indices.firstNotNullOfOrNull { i ->
                (i + 1..items.lastIndex).firstOrNull { j -> belong(items[i], items[j], size) }?.let { i to it }
            } ?: return
            val a = items[i]
            val b = items.removeAt(j)
            items[i] = Item(a.strokes + b.strokes, divide = narrower(a, b).dot || a.divide || b.divide, equal = a.flat && b.flat)
        }
    }

    private fun narrower(a: Item, b: Item) = if (a.box.w < b.box.w) a else b

    private fun belong(a: Item, b: Item, size: Double): Boolean {
        if (a.expr != null || b.expr != null) return false
        val small = narrower(a, b)
        val large = if (small === a) b else a
        val inside = small.box.cx > large.box.l && small.box.cx < large.box.r
        // A dot only belongs to the line of a division sign.
        val dotOnSymbol = (small.dot || large.dot) && !large.flat && !large.divide
        return (inside || openFour(a, b, size)) && !dotOnSymbol
    }

    /** The short part of an open 4 just touches the tall stroke at its edge. */
    private fun openFour(a: Item, b: Item, size: Double): Boolean {
        val (low, tall) = if (a.box.h < b.box.h) a to b else b to a
        if (a.dot || b.dot || low.flat || low.box.h >= .75 * tall.box.h || low.box.t >= tall.box.b) return false
        return a.strokes.flatten().any { p -> b.strokes.flatten().any { dist(p, it) < size * .07 } }
    }

    private fun symbol(i: Item): String? = when {
        i.expr != null -> i.expr
        i.dot -> "."
        i.divide -> "/"
        i.equal -> "="
        i.flat -> "-"
        else -> Shapes.classify(i.strokes)?.toString()
    }

    /** A letter x stands on the line; a times sign floats and has something on its left. */
    private fun isTimes(i: Item, index: Int, items: List<Item>): Boolean {
        val digit = items.filter { it.isDigit }.minByOrNull { abs(it.box.cx - i.box.cx) }?.box ?: return false
        return index > 0 && digit.b - i.box.b > digit.h * .13 && i.box.t - digit.t > digit.h * .1
    }

    private fun isPower(i: Item, before: Item): Boolean {
        if (!i.isDigit && i.symbol != "x") return false
        if (!before.isDigit && before.symbol != "x" && before.symbol != ")") return false
        val small = before.box.h * (if (before.symbol == "x") 1.1 else .8)
        return i.box.h < small && i.box.b < before.box.t + before.box.h * .6
    }

    // --- The whole line ---

    private fun assemble(items: List<Item>): Ink? {
        items.singleOrNull()?.symbol?.singleOrNull()?.let { if (it in "+-*/=") return Ink(null, it) }
        val e = StringBuilder()
        for ((k, i) in items.withIndex()) if (!append(e, i, items.getOrNull(k - 1))) return null
        val sign = e.last().takeIf { it in "+-*/=" }
        if (sign != null) e.setLength(e.length - 1)
        // .5 is 0.5.
        val text = Regex("(^|[^\\d])\\.").replace(e, "$10.")
        return if (text.isNotEmpty() && readable(text)) Ink(text, sign) else null
    }

    /** False if [i] can't stand there. */
    private fun append(e: StringBuilder, i: Item, before: Item?): Boolean {
        if (i.plainFraction) return appendFraction(e, i.symbol)
        if (before?.plainFraction == true && (i.isDigit || i.dot)) return false
        if (before != null && i.raised && !before.raised) e.append("^")
        // 2³5 makes no sense.
        if (before != null && !i.raised && before.raised && i.isDigit) return false
        // Brackets keep a fraction together: (x+1)/2 times what follows.
        e.append(if (i.expr != null && '/' in i.expr) "(${i.expr})" else i.symbol)
        return true
    }

    /** 2 1/2 is 5/2. */
    private fun appendFraction(e: StringBuilder, fraction: String): Boolean {
        val whole = Regex("(^|[-+*=(])(\\d+)$").find(e)?.groupValues?.get(2)
        if (whole == null) {
            if (e.isNotEmpty() && e.last() !in "-+*=(") return false
            e.append(fraction)
        } else {
            val (n, d) = fraction.split('/').map { it.toBigInteger() }
            e.setLength(e.length - whole.length)
            e.append(whole.toBigInteger() * d + n).append('/').append(d)
        }
        return true
    }

    private fun readable(t: String): Boolean {
        if ("()" in t) return false
        return try {
            Expr.parse(t)
            true
        } catch (_: CalcError) {
            false
        }
    }
}
