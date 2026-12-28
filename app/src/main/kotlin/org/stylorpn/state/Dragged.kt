package org.stylorpn.state

import org.stylorpn.core.Key

/** What is being dragged. */
sealed interface Dragged {
    data class Level(val level: Int) : Dragged

    data class OfKey(val key: Key) : Dragged

    data class Memory(val name: Char) : Dragged
}

/** Where something would land: on a level, with the [On.sign] to use if two values meet, or in the gap that makes it [level]. */
sealed interface Landing {
    val level: Int

    data class On(override val level: Int, val sign: Key) : Landing

    data class Gap(override val level: Int) : Landing
}
