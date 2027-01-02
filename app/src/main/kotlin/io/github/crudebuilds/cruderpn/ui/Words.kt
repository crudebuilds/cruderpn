package io.github.crudebuilds.cruderpn.ui

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Notice
import io.github.crudebuilds.cruderpn.state.Theme

/** A short message over whatever is open. */
fun Context.say(
    @StringRes words: Int,
    vararg details: Any,
) = Toast.makeText(this, getString(words, *details), Toast.LENGTH_LONG).show()

@Composable
fun wordsFor(notice: Notice): String = when (notice) {
    Notice.Removed -> stringResource(R.string.removed)
    Notice.Cleared -> stringResource(R.string.cleared)
    Notice.Copied -> stringResource(R.string.copied)
    is Notice.MacrosAdded -> when (notice.count) {
        0 -> stringResource(R.string.macros_known)
        else -> pluralStringResource(R.plurals.macros_added, notice.count, notice.count)
    }
    is Notice.Problem -> stringResource(wordsFor(notice.error.problem), notice.error.detail)
}

val Notice.isError get() = this is Notice.Problem

@StringRes
private fun wordsFor(problem: Problem): Int = when (problem) {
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
    Problem.UNREADABLE_MACROS -> R.string.unreadable_macros
    Problem.ALREADY_EQUATION -> R.string.already_equation
    Problem.NO_FRACTION -> R.string.no_fraction
    Problem.DIVISION_BY_ZERO -> R.string.division_by_zero
    Problem.NOT_REAL -> R.string.not_real
    Problem.OVERFLOW -> R.string.overflow
    Problem.NO_ANSWER -> R.string.no_answer
    Problem.NO_SOLUTION -> R.string.no_solution
    Problem.ALWAYS_TRUE -> R.string.always_true
    Problem.TOO_SLOW -> R.string.too_slow
    Problem.FAILED -> R.string.failed
}

@StringRes
fun wordsFor(theme: Theme): Int = when (theme) {
    Theme.SYSTEM -> R.string.theme_system
    Theme.LIGHT -> R.string.theme_light
    Theme.DARK -> R.string.theme_dark
    Theme.OIL_FIELD -> R.string.theme_oil_field
}

@StringRes
fun wordsFor(board: Board): Int = when (board) {
    Board.CLASSIC -> R.string.layout_classic
    Board.MODERN -> R.string.layout_modern
    Board.SCIENCE -> R.string.group_science
    Board.ALGEBRA -> R.string.group_algebra
    Board.NUMBERS -> R.string.group_numbers
}

/** What a screen reader says for a group of functions whose label only gives examples. */
@StringRes
fun spokenWordsFor(group: Board): Int = when (group) {
    Board.SCIENCE -> R.string.group_science_name
    Board.NUMBERS -> R.string.group_numbers_name
    else -> wordsFor(group)
}
