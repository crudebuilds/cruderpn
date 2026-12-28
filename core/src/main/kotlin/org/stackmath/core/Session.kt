package org.stackmath.core

import kotlinx.serialization.Serializable
import org.stackmath.core.maths.CalcError
import org.stackmath.core.maths.Value

/** The names of the memories. */
const val MEMORIES = "ABC"

/** Everything that undo can bring back. [stack] has level 1 last. */
data class State(val stack: List<Value> = emptyList(), val entry: Entry = Entry(), val memory: Map<Char, Value> = emptyMap()) {
    fun level(n: Int): Value? = stack.getOrNull(stack.size - n)

    /** As it was before a level became a field, which undo shouldn't open again. */
    fun withoutField() = if (entry.level == null) this else copy(entry = Entry())
}

/** The calculator at one moment, with the way back and forth. [error] says why the last step did nothing, and is not saved. */
@Serializable(with = SessionSerializer::class)
data class Session(
    val now: State = State(),
    val past: List<State> = emptyList(),
    val future: List<State> = emptyList(),
    val error: CalcError? = null,
)
