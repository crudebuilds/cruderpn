package io.github.crudebuilds.cruderpn.state

/** A menu that is open on the stack. */
sealed interface Menu {
    /** What can be done with one level. */
    data class OfLevel(val level: Int) : Menu

    /** The signs that can go between two levels, after [from] was let go on [onto]. */
    data class Combine(val from: Int, val onto: Int) : Menu
}
