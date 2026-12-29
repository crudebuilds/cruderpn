package io.github.crudebuilds.cruderpn.state

/** A list that is open over the page, until something is chosen or the stack changes. */
sealed interface Menu {
    /** The signs that can go between two levels, after [from] was let go on [onto]. */
    data class Combine(val from: Int, val onto: Int) : Menu {
        operator fun contains(level: Int) = level == from || level == onto
    }

    /** All constants, and a place to keep one: [level], or, with null, what a key would work on. */
    data class Constants(val level: Int? = null) : Menu

    data object Macros : Menu

    /** The functions that were used last. */
    data object Functions : Menu
}
