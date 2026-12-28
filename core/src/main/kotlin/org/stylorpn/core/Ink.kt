package org.stylorpn.core

import kotlin.math.hypot

data class Pt(val x: Double, val y: Double)
typealias Stroke = List<Pt>

/** What was written: a number or formula, a sign to carry out (= means work it out), or both. */
data class Ink(val text: String?, val sign: Char? = null)

internal class Box(ps: List<Pt>) {
    val l = ps.minOf { it.x }; val t = ps.minOf { it.y }; val r = ps.maxOf { it.x }; val b = ps.maxOf { it.y }
    val w = r - l; val h = b - t; val cx = (l + r) / 2
}

internal fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)
internal fun length(s: Stroke) = s.zipWithNext(::dist).sum()
