package io.github.crudebuilds.cruderpn.core.maths

import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * The functions that have a name. In an [Expr.Call] they are called as in Symja, and angles are in radians, where 30° is short for
 * 30·π/180.
 */
internal object Functions {
    // --- Names ---

    /** Symja's names and what people type, which is also what is shown. */
    private val TYPED = mapOf(
        "Sin" to "sin",
        "Cos" to "cos",
        "Tan" to "tan",
        "ArcSin" to "asin",
        "ArcCos" to "acos",
        "ArcTan" to "atan",
        "Log" to "ln",
        "Abs" to "abs",
        "Min" to "min",
        "Max" to "max",
        "Mod" to "mod",
        "Round" to "round",
        "IntegerPart" to "trunc",
        "FractionalPart" to "frac",
        "D" to "diff",
        "Integrate" to "int",
        // They have no keys, but Symja writes 1/cos(x) and the like with them.
        "Csc" to "csc",
        "Sec" to "sec",
        "Cot" to "cot",
    )
    private val CALLED = TYPED.entries.associate { (symja, typed) -> typed to symja } + TYPED.keys.associateBy { it.lowercase() } - "log"
    private val TEN = Expr.int(10)

    /** The beginning of a function at the end of a text, such as sin( or sin°(. */
    val OPENED = Regex((TYPED.values + "log" + "root").joinToString("|", "(", ")°?\\($"))

    /** Whether people know it by name. Symja also answers with ProductLog and the like. */
    fun isCommon(e: Expr.Call) = e.name in TYPED

    /** The name in Symja of what someone has typed. */
    fun called(typed: String) = CALLED[typed] ?: typed

    /** The logarithm to the base ten, which people call log. Symja's Log is the natural one unless it is told the base. */
    fun log(x: Expr) = Expr.Call("Log", listOf(TEN, x))

    private fun isLog(e: Expr.Call) = e.name == "Log" && e.args.size == 2 && e.args[0] == TEN

    /** The name and the arguments as people write them. */
    fun typed(e: Expr.Call) = if (isLog(e)) "log" to e.args.drop(1) else (TYPED[e.name] ?: e.name) to e.args

    // --- Values ---

    /** The value if it is a whole number, a fraction or a simple root: the sine of 45° is √2/2. */
    fun exact(e: Expr.Call): Value? {
        val x = Evaluator.decimal(e.args.last())?.r ?: return null
        return when {
            isLog(e) -> powerOfTen(x)?.let(::Num)
            e.name == "Log" -> Num(Rational.of(0)).takeIf { e.args.size == 1 && x == Rational.ONE }
            else -> known(e.name, degrees(x))
        }
    }

    private fun powerOfTen(x: Rational): Rational? {
        if (x.sign <= 0) return null
        val power = (ln(x) / ln(10.0)).roundToLong()
        return Rational.of(power).takeIf { Rational.of(10).pow(power.toInt()) == x }
    }

    /** The value as a decimal, or null if there is no real one. */
    fun decimal(name: String, args: List<Num>): Num? {
        val x = args.lastOrNull() ?: return null
        if (name == "Log" && args.size == 2) return quotient(ln(x.r), ln(args[0].r))
        if (args.size != 1) return null
        return when (name) {
            "Abs" -> if (x.r.sign < 0) -x else x
            "Sin" -> approx(sine(degrees(x.r)))
            "Cos" -> approx(sine(degrees(x.r) + QUARTER))
            "Tan" -> quotient(sine(degrees(x.r)), sine(degrees(x.r) + QUARTER))
            "Csc" -> quotient(1.0, sine(degrees(x.r)))
            "Sec" -> quotient(1.0, sine(degrees(x.r) + QUARTER))
            "Cot" -> quotient(sine(degrees(x.r) + QUARTER), sine(degrees(x.r)))
            "ArcSin" -> approx(asin(x.r.toDouble()))
            "ArcCos" -> approx(acos(x.r.toDouble()))
            "ArcTan" -> approx(atan(x.r.toDouble()))
            "Log" -> approx(ln(x.r))
            else -> null
        }
    }

    /** Where a number is too large or too small for a Double, its power of ten is taken out first. */
    private fun ln(x: Rational): Double {
        val near = x.toDouble()
        if (x.sign <= 0 || (near.isFinite() && near > 0)) return ln(near)
        val d = x.toDecimal()
        val power = d.precision() - d.scale() - 1
        return ln(d.movePointLeft(power).toDouble()) + power * ln(10.0)
    }

    private fun approx(d: Double) = if (d.isFinite()) Num.approx(d) else null

    private fun quotient(a: Double, b: Double) = if (b == 0.0) throw CalcError(Problem.DIVISION_BY_ZERO) else approx(a / b)

    // --- Units ---

    private val DEGREE = Expr.Sym("°")
    private val PI = Expr.Sym("π")
    private val ANGLES_TAKEN = setOf("Sin", "Cos", "Tan")
    private val ANGLES_GIVEN = setOf("ArcSin", "ArcCos", "ArcTan")

    /** [x] in degrees, if it doesn't say so already. */
    fun angle(x: Expr) = if (hasUnit(x)) x else Expr.Mul(listOf(x, DEGREE))

    /** Whether it has a degree sign of its own. One inside a function doesn't count: sin(10°) is a plain number. */
    private fun hasUnit(x: Expr): Boolean = x == DEGREE || (x !is Expr.Call && x.parts.any(::hasUnit))

    /** What [e] is if the angle that it takes or gives is meant in degrees, or null if it has nothing to do with angles. */
    fun inDegrees(e: Expr.Call): Expr? = when (e.name) {
        in ANGLES_TAKEN -> e.copy(args = e.args.map(::angle))
        in ANGLES_GIVEN -> Expr.Div(Expr.Mul(listOf(Expr.Lit(Num(HALF)), e)), PI)
        else -> null
    }

    /** Whether it is what a key for a function makes, such as sin x, ln x or e^x, and no other name that someone typed. */
    fun hasKey(e: Expr) = (e is Expr.Call && (e.name in ANGLES_TAKEN || e.name in ANGLES_GIVEN || e.name == "Log")) ||
        (e is Expr.Pow && e.a == Expr.Sym("e"))

    fun givesAngle(e: Expr) = e is Expr.Call && e.name in ANGLES_GIVEN

    /** The function whose angle [e] is in degrees, as [inDegrees] writes it, or null. */
    fun givenInDegrees(e: Expr): Expr.Call? {
        val function = ((e as? Expr.Div)?.a as? Expr.Mul)?.factors?.lastOrNull() as? Expr.Call ?: return null
        return function.takeIf { givesAngle(it) && inDegrees(it) == e }
    }

    // --- Angles ---

    private val TURN = Rational.of(360)
    private val HALF = Rational.of(180)
    private val QUARTER = Rational.of(90)

    /** The squares of the sines that are easy to write. */
    private val SQUARES = mapOf(0L to "0", 30L to "1/4", 45L to "1/2", 60L to "3/4", 90L to "1")
        .entries
        .associate { (angle, square) -> Rational.of(angle) to Rational.parse(square) }

    /** From radians. This is exact for parts of [Num.PI], although that is rounded itself. */
    private fun degrees(radians: Rational) = radians / Num.PI.r * HALF

    /** What [f] makes of the angle between 0° and 90° that has the same sine as this one, but for the sign. */
    private inline fun <T> quarter(angle: Rational, f: (Rational, negative: Boolean) -> T): T {
        val turned = Num(angle).mod(Num(TURN)).r
        val negative = (turned - HALF).sign > 0
        val half = if (negative) turned - HALF else turned
        return f(if ((half - QUARTER).sign > 0) HALF - half else half, negative)
    }

    /** Bringing the angle down exactly first is what makes the sine of 180° zero, and not nearly so. */
    private fun sine(angle: Rational): Double = quarter(angle) { a, negative ->
        val s = sin(Math.toRadians(a.toDouble()))
        if (negative) -s else s
    }

    /** The square of the sine if that is a well-known one, with the sign of the sine. */
    private fun square(angle: Rational): Rational? = quarter(angle) { a, negative -> SQUARES[a]?.let { if (negative) -it else it } }

    private fun known(name: String, angle: Rational): Value? {
        val sine = square(angle) ?: return null
        val cosine = square(angle + QUARTER) ?: return null
        val square = when (name) {
            "Sin" -> sine
            "Cos" -> cosine
            "Tan" -> if (cosine.sign == 0) return null else sine / cosine
            else -> return null
        }
        if (square.sign >= 0) return rootOf(Num(square))
        return when (val root = rootOf(Num(-square))) {
            is Num -> -root
            is Form -> Form(Expr.Neg(root.e))
        }
    }

    /** The angle in degrees that an inverse function such as ArcSin gives, if it is a well-known one. */
    fun knownAngle(e: Expr.Call): Rational? {
        val x = e.args.single()
        val near = Evaluator.decimal(e)?.r?.toDouble() ?: return null
        val angle = Rational.of((Math.toDegrees(near) / STEP).roundToLong() * STEP)
        // Whether it was typed as 1/2 or as 0.5 doesn't matter here.
        val value = if (x is Expr.Lit) Num(x.n.r) else x.toValue()
        return angle.takeIf { known(e.name.removePrefix("Arc"), it) == value }
    }

    /** All well-known angles are multiples of this many degrees. */
    private const val STEP = 15
}
