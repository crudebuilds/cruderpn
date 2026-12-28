package io.github.crudebuilds.cruderpn.state

/** A menu that is open on the stack. */
sealed interface Menu {
    /** The levels it is about. */
    val levels: Set<Int>

    /** What can be done with one level. */
    data class OfLevel(val level: Int) : Menu {
        override val levels get() = setOf(level)
    }

    /** The signs that can go between two levels, after [from] was let go on [onto]. */
    data class Combine(val from: Int, val onto: Int) : Menu {
        override val levels get() = setOf(from, onto)
    }
}
