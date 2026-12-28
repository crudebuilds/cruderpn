package io.github.crudebuilds.cruderpn.core.pen

import kotlin.math.hypot

/** A point of a stroke, in dp. */
data class InkPoint(val x: Double, val y: Double)

typealias Stroke = List<InkPoint>

/** What was written: a number or formula, a sign to carry out (= means work it out), or both. */
data class Ink(val text: String?, val sign: Char? = null)

internal class Bounds(points: List<InkPoint>) {
    val l = points.minOf { it.x }
    val t = points.minOf { it.y }
    val r = points.maxOf { it.x }
    val b = points.maxOf { it.y }
    val w = r - l
    val h = b - t
    val cx = (l + r) / 2
}

internal fun dist(a: InkPoint, b: InkPoint) = hypot(a.x - b.x, a.y - b.y)

internal fun length(s: Stroke) = s.zipWithNext(::dist).sum()
