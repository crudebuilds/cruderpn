package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Format

private val NAMES = mapOf(
    "+" to Key.ADD,
    "−" to Key.SUB,
    "×" to Key.MUL,
    "÷" to Key.DIV,
    "xʸ" to Key.POW,
    "=" to Key.EQUALS,
    "½.5" to Key.APPROX,
    "EVAL" to Key.WORK_OUT,
    "½" to Key.EXACT,
    "()" to Key.PAREN,
    "⌫" to Key.BACK,
    "x" to Key.X,
    "y" to Key.Y,
    "π" to Key.PI,
    "e" to Key.EULER,
    "%" to Key.PCT,
    "+%" to Key.PCT_ADD,
    "−%" to Key.PCT_SUB,
    "Δ%" to Key.PCT_CHANGE,
    "%of" to Key.PCT_TOTAL,
    ".00" to Key.ROUND2,
    "√" to Key.SQRT,
    "ʸ√x" to Key.ROOT,
    "x²" to Key.SQUARE,
    "1/x" to Key.INV,
    "+/−" to Key.NEG,
    "10ⁿ" to Key.EEX,
    "d/dx" to Key.DIFF,
    "∫dx" to Key.INTEGRATE,
    "a=b" to Key.EQUATION,
    "[=]" to Key.EQUALS_SIGN,
)

private val DIGITS = mapOf('.' to Key.DOT, 'E' to Key.EEX) + (0..9).associate { '0' + it to Key.digit(it) }

/** Types keys as SPEC.md writes them: numbers digit by digit, everything else by name. */
fun Calculator.type(keys: String, start: Session = Session()): Session = keys.split(' ').filter { it.isNotEmpty() }.fold(start) { s, word ->
    val key = NAMES[word]
    when {
        key != null -> press(s, key)
        word[0].isDigit() -> word.fold(s) { t, c -> press(t, DIGITS.getValue(c)) }
        word.startsWith("STO:") -> store(s, word.last())
        word.startsWith("RCL:") -> recall(s, word.last())
        word.startsWith("TAP:") -> select(s, word.last().digitToInt())
        word == "REGULAR" -> choose(s, regular = true)
        word == "RPN" -> choose(s, regular = false)
        else -> press(s, Key.valueOf(word))
    }
}

/** The stack from the highest level to level 1, with signs that are easy to type. */
fun Session.shown() = now.stack.joinToString(" | ") { Format.show(it).replace('−', '-').replace('×', '*') }
