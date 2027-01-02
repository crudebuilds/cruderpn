package io.github.crudebuilds.cruderpn.core

/** What a key works on. */
enum class KeyKind {
    /** Types, or controls the calculator. It can't be aimed at a level. */
    TYPING,

    /** Rearranges the stack, or puts several values on it. */
    STACK,

    /** Replaces one value, see [Arithmetic.change]. */
    ONE_VALUE,

    /** Makes one value out of two, see [Arithmetic.combine]. */
    TWO_VALUES,
}

/**
 * Everything a key can do. The names are saved in key layouts on people's phones, so an existing one must never be renamed.
 *
 * To add a key: name it here with its kind, say what it does in the place its kind points to, and give it a face in the app's `KeyLooks`.
 * The compiler or a test complains about whatever is missing.
 */
enum class Key(val kind: KeyKind) {
    D0(KeyKind.TYPING),
    D1(KeyKind.TYPING),
    D2(KeyKind.TYPING),
    D3(KeyKind.TYPING),
    D4(KeyKind.TYPING),
    D5(KeyKind.TYPING),
    D6(KeyKind.TYPING),
    D7(KeyKind.TYPING),
    D8(KeyKind.TYPING),
    D9(KeyKind.TYPING),
    DOT(KeyKind.TYPING),
    EEX(KeyKind.TYPING),
    X(KeyKind.TYPING),
    Y(KeyKind.TYPING),

    /** Writes the = of an equation. */
    EQUALS_SIGN(KeyKind.TYPING),
    PI(KeyKind.TYPING),

    /** The constant e. */
    EULER(KeyKind.TYPING),
    PAREN(KeyKind.TYPING),
    SPACE(KeyKind.TYPING),
    ENTER(KeyKind.TYPING),
    BACK(KeyKind.TYPING),
    CANCEL(KeyKind.TYPING),
    LEFT(KeyKind.TYPING),
    RIGHT(KeyKind.TYPING),
    UNDO(KeyKind.TYPING),
    REDO(KeyKind.TYPING),
    CLEAR(KeyKind.TYPING),

    /** Whether angles are in degrees or in radians. */
    ANGLE_UNIT(KeyKind.TYPING),

    DUP(KeyKind.STACK),
    OVER(KeyKind.STACK),
    ROT(KeyKind.STACK),
    SWAP(KeyKind.STACK),
    DROP(KeyKind.STACK),
    SOLVE(KeyKind.STACK),

    /** These two make one value out of the whole stack. */
    SUM(KeyKind.STACK),
    PRODUCT(KeyKind.STACK),

    ADD(KeyKind.TWO_VALUES),
    SUB(KeyKind.TWO_VALUES),
    MUL(KeyKind.TWO_VALUES),
    DIV(KeyKind.TWO_VALUES),
    POW(KeyKind.TWO_VALUES),
    ROOT(KeyKind.TWO_VALUES),
    EQUATION(KeyKind.TWO_VALUES),
    MOD(KeyKind.TWO_VALUES),
    MIN(KeyKind.TWO_VALUES),
    MAX(KeyKind.TWO_VALUES),
    PCT(KeyKind.TWO_VALUES),
    PCT_ADD(KeyKind.TWO_VALUES),
    PCT_SUB(KeyKind.TWO_VALUES),
    PCT_CHANGE(KeyKind.TWO_VALUES),
    PCT_TOTAL(KeyKind.TWO_VALUES),

    SQRT(KeyKind.ONE_VALUE),
    SQUARE(KeyKind.ONE_VALUE),
    INV(KeyKind.ONE_VALUE),
    NEG(KeyKind.ONE_VALUE),

    /** Works out what is left to work out, or else makes a decimal of it. */
    WORK_OUT(KeyKind.ONE_VALUE),

    /** The way back from a decimal. */
    EXACT(KeyKind.ONE_VALUE),

    /** Only works out. Like [APPROX], it is only there for macros and layouts that have it. */
    EQUALS(KeyKind.ONE_VALUE),

    /** Switches between exact and decimal. */
    APPROX(KeyKind.ONE_VALUE),
    ROUND2(KeyKind.ONE_VALUE),
    ABS(KeyKind.ONE_VALUE),
    WHOLE(KeyKind.ONE_VALUE),
    FRACTION(KeyKind.ONE_VALUE),
    SIN(KeyKind.ONE_VALUE),
    COS(KeyKind.ONE_VALUE),
    TAN(KeyKind.ONE_VALUE),
    ASIN(KeyKind.ONE_VALUE),
    ACOS(KeyKind.ONE_VALUE),
    ATAN(KeyKind.ONE_VALUE),
    LN(KeyKind.ONE_VALUE),
    EXP(KeyKind.ONE_VALUE),
    LOG(KeyKind.ONE_VALUE),
    TEN_POW(KeyKind.ONE_VALUE),
    SIMPLIFY(KeyKind.ONE_VALUE),
    EXPAND(KeyKind.ONE_VALUE),
    FACTOR(KeyKind.ONE_VALUE),
    DIFF(KeyKind.ONE_VALUE),
    INTEGRATE(KeyKind.ONE_VALUE),
    ;

    /** Whether it can be used on one level of the stack, by dropping one on the other. */
    val usesStack get() = kind != KeyKind.TYPING

    /** Whether earlier versions had it, and this one doesn't offer it any more. It goes on working where it is. */
    val isRetired get() = this == EQUALS || this == APPROX

    /** The digit this key types, or null. */
    val digit: Int? get() = DIGITS.indexOf(this).takeIf { it >= 0 }

    /** The key this one is while it is held, or null. For the whole stack only where the order of the values doesn't matter. */
    val held: Key?
        get() = when (this) {
            ADD -> SUM
            MUL -> PRODUCT
            DIV -> EXACT
            D3 -> PI
            X -> EQUALS_SIGN
            WORK_OUT -> EXACT
            else -> null
        }

    companion object {
        private val DIGITS = listOf(D0, D1, D2, D3, D4, D5, D6, D7, D8, D9)

        fun digit(n: Int) = DIGITS[n]
    }
}
