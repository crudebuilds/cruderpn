package io.github.crudebuilds.cruderpn.core.maths

/** What can go wrong. The app has the words for it. */
enum class Problem {
    NOTHING_TO_UNDO,
    NOTHING_TO_REDO,
    EMPTY_STACK,
    NEEDS_VALUES,
    NEEDS_NUMBER,
    NEEDS_WHOLE_NUMBER,
    NEEDS_LETTER,
    EMPTY_MEMORY,
    NOTHING_TO_STORE,
    UNREADABLE,
    UNREADABLE_MACROS,
    ALREADY_EQUATION,
    NO_FRACTION,
    DIVISION_BY_ZERO,
    NOT_REAL,
    OVERFLOW,
    NO_ANSWER,
    NO_SOLUTION,
    ALWAYS_TRUE,
    TOO_SLOW,

    /** A mistake in the program or in Symja. */
    FAILED,
}

/** [detail] fills the gap in the message: how many values, or which memory. */
class CalcError(val problem: Problem, val detail: String = "") : Exception("$problem $detail")
