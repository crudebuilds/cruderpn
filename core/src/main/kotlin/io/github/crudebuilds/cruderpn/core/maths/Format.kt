package io.github.crudebuilds.cruderpn.core.maths

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Turns values into what the display shows. */
object Format {
    /** How many digits of a decimal are shown. */
    private const val DIGITS = 12

    /** So that a third, three times, is one again. Tables calculate with as many. */
    private const val DIGITS_TO_GO_ON = 15

    /** Longer fractions are shown as decimals. */
    private const val MAX_FRACTION = 24

    /** Longer decimals are rounded, even if they end. */
    private const val MAX_TO_EDIT = 26

    /** Longer whole numbers and fractions aren't even written out to see how long they are. */
    private const val MAX_BITS = 200
    private const val EM_SPACE = '\u2003'

    /** With printed signs, for reading. */
    fun show(v: Value): String = pretty(plain(v))

    /** With typed signs, for copying. */
    fun plain(v: Value): String = when (v) {
        is Form -> Write.text(v.e)
        is Num -> plain(v, places = null)
    }

    /** See [number] for what [places] does to a decimal. */
    fun plain(n: Num, places: Int?): String = if (n.decimal || !fitsAsFraction(n)) number(n.r.toDecimal(), places) else "${n.r}"

    fun fitsAsFraction(v: Num) = v.r.bits < MAX_BITS && "${v.r}".length <= MAX_FRACTION

    /** The number as it could have been typed: exactly, if that isn't too long. */
    fun edit(v: Num): String {
        val d = v.r.toDecimal(25)
        val short = number(d, places = null, DIGITS_TO_GO_ON)
        return when {
            !v.decimal && fitsAsFraction(v) -> "${v.r}"
            !v.decimal && v.r.isInteger && v.r.bits < MAX_BITS -> "${v.r.num}"
            Rational.of(BigDecimal(short)) == v.r -> short
            v.r.isInteger && v.r.bits < MAX_BITS -> "${v.r.num}"
            else -> d.toPlainString().takeIf { Rational.of(d) == v.r && it.removePrefix("-").length <= MAX_TO_EDIT } ?: short
        }
    }

    /** The line as it is shown. It keeps its length, so that the cursor fits. */
    fun pretty(t: String) = t.replace('*', '×').replace('-', '−').replace(' ', EM_SPACE)

    /** With as many [places] behind the point, or, if that is null or they don't fit, as many as there are in so many [digits]. */
    private fun number(v: BigDecimal, places: Int?, digits: Int = DIGITS): String {
        val fits = v.precision() - v.scale() <= digits
        val fixed = places?.takeIf { fits }?.let { v.setScale(it, RoundingMode.HALF_UP) }
        val vanishes = fixed != null && fixed.signum() == 0 && v.signum() != 0
        if (fixed != null && !vanishes && fixed.precision() <= digits) return fixed.toPlainString()
        if (v.signum() == 0) return "0"
        val r = v.round(MathContext(digits, RoundingMode.HALF_UP)).stripTrailingZeros()
        val exp = r.precision() - r.scale() - 1
        if (exp in -6..<digits && !vanishes) return r.toPlainString()
        if (places == null) return power(r)
        // Rounding 9.99 makes it a digit longer.
        return power(v.round(MathContext(places + 1, RoundingMode.HALF_UP)), places)
    }

    /** As 1.5E30. */
    private fun power(r: BigDecimal, places: Int? = null): String {
        val exp = r.precision() - r.scale() - 1
        val front = r.movePointLeft(exp)
        return (if (places == null) front else front.setScale(places)).toPlainString() + "E" + exp
    }
}
