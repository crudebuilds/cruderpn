package org.stylorpn.core

/** Everything a key can do. [usesStack] is false for keys that only type or control, and so can't be aimed at one level. */
enum class Key(val usesStack: Boolean = true) {
    D0(false), D1(false), D2(false), D3(false), D4(false), D5(false), D6(false), D7(false), D8(false), D9(false),
    DOT(false), EEX(false), X(false), Y(false), PI(false), PAREN(false),
    ENTER(false), SPACE(false), BACK(false), CANCEL(false), LEFT(false), RIGHT(false), UNDO(false), REDO(false), CLEAR(false),
    ADD, SUB, MUL, DIV, POW, ROOT, SQRT, SQUARE, INV, NEG, EQUALS, APPROX,
    DUP, OVER, ROT, SWAP, DROP,
    PCT, PCT_ADD, PCT_SUB, PCT_CHANGE, PCT_TOTAL, ROUND2, ABS, WHOLE, FRACTION, MOD, MIN, MAX,
    SIMPLIFY, EXPAND, FACTOR, SOLVE, DIFF, INTEGRATE, EQUATION;

    /** The digit this key types, or null. */
    val digit: Int? get() = DIGITS.indexOf(this).takeIf { it >= 0 }

    companion object {
        private val DIGITS = listOf(D0, D1, D2, D3, D4, D5, D6, D7, D8, D9)
        fun digit(n: Int) = DIGITS[n]
    }
}
