package io.github.crudebuilds.cruderpn.state

import io.github.crudebuilds.cruderpn.core.CONSTANTS
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import kotlinx.serialization.Serializable

/** So many functions are remembered. */
private const val MOST = 8

/** What was used last. [constant] is a name in [CONSTANTS] or of a memory, and [functions] has the newest first. It is saved. */
@Serializable
data class Used(val constant: Char? = null, val macro: Macro? = null, val functions: List<Key> = emptyList()) {
    /** After a key was used. Those [atHand] need no other way to get to them. */
    fun with(key: Key, atHand: List<Key>): Used {
        val name = CONSTANTS.entries.find { it.value == key }?.key
        return when {
            name != null -> copy(constant = name)
            key.usesStack && key !in atHand -> copy(functions = (listOf(key) + (functions - key)).take(MOST))
            else -> this
        }
    }
}
