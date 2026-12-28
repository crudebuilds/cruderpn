package org.stylorpn.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Turns values into what the display shows. */
object Format {
    private const val DIGITS = 12
    private const val MAX_FRACTION = 24

    /** With printed signs, for reading. */
    fun show(v: Value): String = pretty(plain(v))

    /** With typed signs, for copying. */
    fun plain(v: Value): String = when (v) {
        is Form -> Write.text(v.e)
        is Num -> if (v.decimal || !fitsAsFraction(v)) number(v.r.toDecimal()) else "${v.r}"
    }

    fun fitsAsFraction(v: Num) = v.r.bits < 200 && "${v.r}".length <= MAX_FRACTION

    /** The number as it could have been typed. */
    fun edit(v: Num): String = when {
        v.r.isInteger && v.r.bits < 200 -> "${v.r.num}"
        !v.decimal && fitsAsFraction(v) -> "${v.r}"
        else -> v.r.toDecimal(25).let { d -> if (Rational.of(d) == v.r && d.toPlainString().length <= 26) d.toPlainString() else number(d) }
    }

    /** The line as it is shown. It keeps its length, so that the cursor fits. */
    fun pretty(t: String) = t.replace('*', '×').replace('-', '−').replace(' ', '\u2003')

    fun number(v: BigDecimal): String {
        if (v.signum() == 0) return "0"
        val r = v.round(MathContext(DIGITS, RoundingMode.HALF_UP)).stripTrailingZeros()
        val exp = r.precision() - r.scale() - 1
        if (exp >= DIGITS || exp < -6) return r.movePointLeft(exp).toPlainString() + "E" + exp
        return r.toPlainString()
    }
}
