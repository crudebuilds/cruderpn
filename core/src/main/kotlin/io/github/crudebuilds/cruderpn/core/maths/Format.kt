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

    /** Longer whole numbers and fractions aren't even written out to see how long they are. */
    private const val MAX_BITS = 200
    private const val EM_SPACE = '\u2003'

    /** With printed signs, for reading. */
    fun show(v: Value): String = pretty(plain(v))

    /** With typed signs, for copying. */
    fun plain(v: Value): String = when (v) {
        is Form -> Write.text(v.e)
        is Num -> if (v.decimal || !fitsAsFraction(v)) number(v.r.toDecimal()) else "${v.r}"
    }

    fun fitsAsFraction(v: Num) = v.r.bits < MAX_BITS && "${v.r}".length <= MAX_FRACTION

    /** The number as it could have been typed: exactly, if that isn't too long. */
    fun edit(v: Num): String {
        if (v.r.isInteger && v.r.bits < MAX_BITS) return "${v.r.num}"
        if (!v.decimal && fitsAsFraction(v)) return "${v.r}"
        val d = v.r.toDecimal(25)
        val text = d.toPlainString()
        return if (Rational.of(d) == v.r && text.length <= 26) text else number(d, DIGITS_TO_GO_ON)
    }

    /** The line as it is shown. It keeps its length, so that the cursor fits. */
    fun pretty(t: String) = t.replace('*', '×').replace('-', '−').replace(' ', EM_SPACE)

    fun number(v: BigDecimal, digits: Int = DIGITS): String {
        if (v.signum() == 0) return "0"
        val r = v.round(MathContext(digits, RoundingMode.HALF_UP)).stripTrailingZeros()
        val exp = r.precision() - r.scale() - 1
        return if (exp in -6..<digits) r.toPlainString() else r.movePointLeft(exp).toPlainString() + "E" + exp
    }
}
