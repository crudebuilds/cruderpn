package io.github.crudebuilds.cruderpn.ui

import io.github.crudebuilds.cruderpn.core.maths.Value

/** A stack level with an identity that stays with it when it moves, so that the list can animate it. */
class StackItem(val id: Long, val value: Value)

/** Finds the values of the last stack again in the next one. Two values can be equal, so only the very same object counts. */
class StackItems {
    private var last = emptyList<StackItem>()
    private var nextId = 0L

    fun match(stack: List<Value>): List<StackItem> {
        val free = last.toMutableList()
        last = stack.map { v -> free.firstOrNull { it.value === v }?.also(free::remove) ?: StackItem(nextId++, v) }
        return last
    }
}
