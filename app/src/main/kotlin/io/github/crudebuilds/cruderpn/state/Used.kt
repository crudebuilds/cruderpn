package io.github.crudebuilds.cruderpn.state

import io.github.crudebuilds.cruderpn.core.CONSTANTS
import io.github.crudebuilds.cruderpn.core.Key
import kotlinx.serialization.Serializable

/** What was used, the newest first. The [constants] are names in [CONSTANTS] or of a memory. It is saved. */
@Serializable
data class Used(val constants: List<Char> = emptyList(), val functions: List<Key> = emptyList()) {
    fun with(constant: Char) = copy(constants = constants.withFirst(constant))

    fun with(key: Key): Used {
        val constant = CONSTANTS.entries.find { it.value == key }?.key
        return when {
            constant != null -> with(constant)
            key.usesStack -> copy(functions = functions.withFirst(key))
            else -> this
        }
    }
}

/** With [one] on top, wherever it was before. */
fun <T> List<T>.withFirst(one: T) = listOf(one) + (this - one)
