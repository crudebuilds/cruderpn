package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Value
import kotlinx.serialization.Serializable

/** The names of the memories. */
const val MEMORIES = "ABC"

/** The constants that are always there, by the name they have in a formula. */
val CONSTANTS = mapOf('π' to Key.PI, 'e' to Key.EULER)

/**
 * Everything that undo can bring back. [stack] has level 1 last. [selected] is the level where keys work in the place of level 1.
 * [steps] are the calculations that led to what is on the stack and in the memories.
 */
data class State(
    val stack: List<Value> = emptyList(),
    val entry: Entry = Entry(),
    val memory: Map<Char, Value> = emptyMap(),
    val selected: Int? = null,
    val steps: List<Calculation> = emptyList(),
) {
    fun level(n: Int): Value? = stack.getOrNull(stack.size - n)

    /** The stack with the steps that led to it. */
    val worksheet get() = Worksheet(stack, Calculation.leadingTo(stack, steps))

    /** As it was before a level became a field, which undo shouldn't open again. */
    fun withoutField() = if (entry.level == null) this else copy(entry = Entry())
}

/**
 * The calculator at one moment, with the way back and forth. [error] says why the last step did nothing, and is not saved.
 * [degrees] is how angles are meant, radians otherwise. With [regular], it is 2 + 3 = instead of RPN.
 * Neither is a part of [State], because undo mustn't change it unnoticed.
 */
@Serializable(with = SessionSerializer::class)
data class Session(
    val now: State = State(),
    val past: List<State> = emptyList(),
    val future: List<State> = emptyList(),
    val error: CalcError? = null,
    val degrees: Boolean = true,
    val regular: Boolean = false,
)
