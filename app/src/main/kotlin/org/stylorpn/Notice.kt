package org.stylorpn

import androidx.annotation.StringRes
import org.stylorpn.core.CalcError
import org.stylorpn.core.Problem

/** A short note next to the entry line. */
data class Notice(@param:StringRes val text: Int, val detail: String = "", val isError: Boolean = false)

fun CalcError.notice() = Notice(
    when (problem) {
        Problem.NOTHING_TO_UNDO -> R.string.nothing_to_undo
        Problem.NOTHING_TO_REDO -> R.string.nothing_to_redo
        Problem.EMPTY_STACK -> R.string.empty_stack
        Problem.NEEDS_VALUES -> R.string.needs_values
        Problem.NEEDS_NUMBER -> R.string.needs_number
        Problem.NEEDS_WHOLE_NUMBER -> R.string.needs_whole_number
        Problem.NEEDS_LETTER -> R.string.needs_letter
        Problem.EMPTY_MEMORY -> R.string.empty_memory
        Problem.NOTHING_TO_STORE -> R.string.nothing_to_store
        Problem.UNREADABLE -> R.string.unreadable
        Problem.ALREADY_EQUATION -> R.string.already_equation
        Problem.NO_FRACTION -> R.string.no_fraction
        Problem.DIVISION_BY_ZERO -> R.string.division_by_zero
        Problem.NOT_REAL -> R.string.not_real
        Problem.OVERFLOW -> R.string.overflow
        Problem.NO_ANSWER -> R.string.no_answer
        Problem.NO_SOLUTION -> R.string.no_solution
        Problem.TOO_SLOW -> R.string.too_slow
        Problem.FAILED -> R.string.failed
    },
    detail, isError = true,
)
