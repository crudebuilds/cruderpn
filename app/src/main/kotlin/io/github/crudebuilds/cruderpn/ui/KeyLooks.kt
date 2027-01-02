package io.github.crudebuilds.cruderpn.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Key

enum class Tone { DIGIT, SIGN, FUNCTION, ENTER }

sealed interface Face {
    data class Sign(val text: String) : Face

    data class Word(
        @param:StringRes val text: Int,
    ) : Face

    data class Maths(val tex: String) : Face

    data class Icon(
        @param:DrawableRes val id: Int,
    ) : Face
}

/** What is on a key, and how it is read aloud if not by its face. */
class Look(
    val face: Face,
    @param:StringRes val name: Int? = null,
    val tone: Tone = Tone.FUNCTION,
)

/** How others write a function, for the filter. What a face or a name says is found anyway. */
val Key.otherNames: String
    get() = when (this) {
        Key.ASIN -> "asin arcsin"
        Key.ACOS -> "acos arccos"
        Key.ATAN -> "atan arctan"
        Key.EXP -> "exp e^x"
        Key.TEN_POW -> "10^x"
        Key.EEX -> "e10"
        Key.SQRT -> "sqrt √"
        Key.ROOT -> "√"
        Key.SQUARE -> "x^2 x²"
        Key.POW -> "x^y"
        Key.INV -> "1/x reciprocal"
        Key.ABS -> "abs |x|"
        Key.EQUATION -> "a=b"
        Key.DIFF -> "d/dx"
        Key.INTEGRATE -> "∫"
        Key.PI -> "π"
        Key.PAREN -> "()"
        Key.SUM -> "total"
        Key.ANGLE_UNIT -> "degrees radians"
        Key.WORK_OUT -> "decimal"
        Key.EXACT -> "fraction"
        Key.WHOLE -> "integer"
        Key.MIN -> "minimum"
        Key.MAX -> "maximum"
        else -> ""
    }

val FUNCTIONS_LOOK = Look(Face.Maths("f(x)"), R.string.key_functions)
val FUNCTIONS_OPEN_LOOK = Look(Face.Sign("123"), R.string.key_numbers, Tone.ENTER)

val FILTER_LOOK = Look(Face.Icon(R.drawable.ic_search), R.string.filter)

/** The key for the angle unit when it isn't in degrees. */
val RADIANS_LOOK = Look(Face.Sign("RAD"), R.string.key_radians, Tone.SIGN)

/** What two keys are called in the regular way, 2 + 3 =. */
val RESULT_LOOK = Look(Face.Sign("="), R.string.key_result, Tone.ENTER)
val ANSWER_LOOK = Look(Face.Word(R.string.answer), R.string.key_answer)

private val LOOKS = Key.entries.associateWith(::lookOf)

val Key.look: Look get() = LOOKS.getValue(this)

private fun sign(
    text: String,
    @StringRes name: Int,
    tone: Tone = Tone.FUNCTION,
) = Look(Face.Sign(text), name, tone)

private fun maths(
    tex: String,
    @StringRes name: Int,
) = Look(Face.Maths(tex), name)

private fun word(
    @StringRes text: Int,
    @StringRes name: Int = text,
    tone: Tone = Tone.FUNCTION,
) = Look(Face.Word(text), name, tone)

private fun icon(
    @DrawableRes id: Int,
    @StringRes name: Int,
) = Look(Face.Icon(id), name)

/** Without an else, so that the compiler asks for the look of a new key. */
private fun lookOf(key: Key): Look = when (key) {
    Key.D0, Key.D1, Key.D2, Key.D3, Key.D4, Key.D5, Key.D6, Key.D7, Key.D8, Key.D9 -> Look(Face.Sign("${key.digit}"), tone = Tone.DIGIT)
    Key.DOT -> sign(".", R.string.key_point, Tone.DIGIT)
    Key.EEX -> sign("×10ⁿ", R.string.key_exponent)
    Key.X -> maths("x", R.string.key_x)
    Key.Y -> maths("y", R.string.key_y)
    Key.EQUALS_SIGN -> sign("=", R.string.key_equals_sign)
    Key.PI -> maths("\\pi", R.string.key_pi)
    Key.EULER -> maths("e", R.string.key_euler)
    Key.ANGLE_UNIT -> sign("DEG", R.string.key_degrees)
    Key.PAREN -> maths("(\\;)", R.string.key_brackets)
    Key.SPACE -> word(R.string.space)
    Key.ENTER -> word(R.string.enter, tone = Tone.ENTER)
    Key.BACK -> icon(R.drawable.ic_backspace, R.string.key_delete)
    Key.CANCEL, Key.CLEAR -> word(R.string.clear)
    Key.LEFT -> sign("‹", R.string.key_left)
    Key.RIGHT -> sign("›", R.string.key_right)
    Key.UNDO -> icon(R.drawable.ic_undo, R.string.undo)
    Key.REDO -> icon(R.drawable.ic_redo, R.string.redo)
    // The stack
    Key.DUP -> word(R.string.dup, R.string.duplicate)
    Key.OVER -> word(R.string.over)
    Key.ROT -> word(R.string.rotate)
    Key.SWAP -> icon(R.drawable.ic_swap_vert, R.string.key_swap)
    Key.DROP -> word(R.string.key_drop)
    Key.SOLVE -> word(R.string.solve)
    Key.SUM -> sign("Σ", R.string.key_sum)
    Key.PRODUCT -> sign("Π", R.string.key_product)
    // Two values
    Key.ADD -> sign("+", R.string.key_plus, Tone.SIGN)
    Key.SUB -> sign("−", R.string.key_minus, Tone.SIGN)
    Key.MUL -> sign("×", R.string.key_times, Tone.SIGN)
    Key.DIV -> sign("÷", R.string.key_divide, Tone.SIGN)
    Key.POW -> maths("x^{y}", R.string.key_power)
    Key.ROOT -> maths("\\sqrt[y]{x}", R.string.key_root)
    Key.EQUATION -> maths("a=b", R.string.key_equation)
    Key.MOD -> word(R.string.mod, R.string.key_remainder)
    Key.MIN -> word(R.string.min, R.string.key_smaller)
    Key.MAX -> word(R.string.max, R.string.key_larger)
    Key.PCT -> sign("%", R.string.key_percent)
    Key.PCT_ADD -> sign("+%", R.string.key_add_percent)
    Key.PCT_SUB -> sign("−%", R.string.key_take_percent)
    Key.PCT_CHANGE -> sign("Δ%", R.string.key_percent_change)
    Key.PCT_TOTAL -> word(R.string.percent_of, R.string.key_percent_total)
    // One value
    Key.SQRT -> maths("\\sqrt{x}", R.string.key_square_root)
    Key.SQUARE -> maths("x^{2}", R.string.key_square)
    Key.INV -> maths("\\frac{1}{x}", R.string.key_inverse)
    Key.NEG -> sign("+/−", R.string.key_change_sign)
    Key.WORK_OUT -> word(R.string.eval, R.string.key_evaluate)
    Key.EXACT -> sign("½", R.string.key_exact)
    Key.EQUALS -> word(R.string.eval, R.string.key_evaluate_only, Tone.SIGN)
    Key.APPROX -> maths("\\frac{1}{2}\\,.5", R.string.key_switch)
    Key.ROUND2 -> sign(".00", R.string.key_round)
    Key.ABS -> maths("|x|", R.string.key_absolute)
    Key.WHOLE -> word(R.string.whole, R.string.key_whole)
    Key.FRACTION -> word(R.string.fraction, R.string.key_fraction)
    Key.SIN -> sign("sin", R.string.key_sine)
    Key.COS -> sign("cos", R.string.key_cosine)
    Key.TAN -> sign("tan", R.string.key_tangent)
    Key.ASIN -> sign("sin⁻¹", R.string.key_arc_sine)
    Key.ACOS -> sign("cos⁻¹", R.string.key_arc_cosine)
    Key.ATAN -> sign("tan⁻¹", R.string.key_arc_tangent)
    Key.LN -> sign("ln", R.string.key_ln)
    Key.EXP -> maths("e^{x}", R.string.key_exp)
    Key.LOG -> sign("log", R.string.key_log)
    Key.TEN_POW -> maths("10^{x}", R.string.key_ten_power)
    Key.SIMPLIFY -> word(R.string.simplify)
    Key.EXPAND -> word(R.string.expand)
    Key.FACTOR -> word(R.string.factor)
    Key.DIFF -> maths("\\frac{d}{dx}", R.string.key_derivative)
    Key.INTEGRATE -> maths("\\int dx", R.string.key_integral)
}
