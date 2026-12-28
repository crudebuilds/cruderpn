package io.github.crudebuilds.cruderpn.state

import io.github.crudebuilds.cruderpn.core.Key

/** A key that is held to see what it would do. With [upTo], it is the number of that level, and does it to those from 1 to there. */
data class Held(val key: Key, val upTo: Int? = null)

/** What is being dragged. */
sealed interface Dragged {
    data class Level(val level: Int) : Dragged

    data class OfKey(val key: Key) : Dragged

    data class Memory(val name: Char) : Dragged

    /** What is being typed. */
    data object Line : Dragged
}

/** Something held over the place where it would land. */
data class Aim(val what: Dragged, val at: Landing) {
    /** The level that comes of it. Taking a level out moves everything above it down. */
    val level get() = if (what is Dragged.Level && what.level < at.level) at.level - 1 else at.level
}

/** Where something would land: on a level, or in the gap that makes it [level]. */
sealed interface Landing {
    val level: Int

    data class On(override val level: Int) : Landing

    data class Gap(override val level: Int) : Landing
}
