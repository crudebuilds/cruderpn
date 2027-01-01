package io.github.crudebuilds.cruderpn.state

import io.github.crudebuilds.cruderpn.core.CONSTANTS
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.core.maths.CalcError
import kotlinx.serialization.Serializable

enum class Page {
    /** Until what was saved is there, for a moment after the start. */
    LOADING,
    CALCULATOR,
    ARRANGE_KEYS,
    EDIT_MACRO,
    WORKSHEET,
    SETTINGS,
    TIPS,
    ABOUT,
    LICENCES,
}

/** A short note next to the line. The app has the words for it. */
sealed interface Notice {
    data object Removed : Notice

    data object Cleared : Notice

    data object Copied : Notice

    /** From a text that was shared. None, if all of them were there already. */
    data class MacrosAdded(val count: Int) : Notice

    data class Problem(val error: CalcError) : Notice
}

/**
 * Everything the screen shows, in one place. It never changes: [CalcModel] replaces it as a whole.
 * Only what a finger or a pen is doing at this moment is kept elsewhere, with what it is doing it to.
 */
data class AppState(
    val session: Session = Session(),
    val settings: Settings = Settings(),
    /** The one that was used last is the first. */
    val macros: List<Macro> = emptyList(),
    val used: Used = Used(),
    val page: Page = Page.LOADING,
    /** Whether the function keys are in front. */
    val functions: Boolean = false,
    /** Which group of them was in front last. */
    val group: Board = Board.SCIENCE,
    /** Whether the filter over all functions takes the place of the groups. What is typed there is up to the field. */
    val filtering: Boolean = false,
    /** While the keys are being arranged, the one that was tapped and waits for its new place. */
    val picked: Key? = null,
    /** While the first of the [macros] is being edited, after how many of its keys the cursor is. */
    val macroCursor: Int? = null,
    /** The one that has just been deleted. */
    val deletedMacro: Macro? = null,
    /** The key that is being held to see what it would do. */
    val held: Key? = null,
    /** What is being dragged over the stack, and where it would land. */
    val aim: Aim? = null,
    val menu: Menu? = null,
    /** What the held key, a drop or the edited macro would make of [session]. Null while that is being worked out. */
    val preview: Session? = null,
    val notice: Notice? = null,
    /** Whether something is being worked out in the background. */
    val busy: Boolean = false,
) {
    val board get() = if (functions) group else settings.layout.main

    /** Whether there is something on the line. */
    val typing get() = session.now.entry.isOpen
    val saved get() = Saved(session, settings, macros, used)

    /** What is in the lists of C and L, the last one on top. */
    val lastConstants get() = (used.constants + CONSTANTS.keys + session.now.memory.keys.sorted()).distinct().filter(::isThere)
    val lastFunctions get() = (used.functions - atHand).take(FUNCTIONS_SHOWN)

    /** What C, M and L would use. */
    val lastConstant get() = used.constants.find(::isThere)
    val lastMacro get() = macros.firstOrNull()
    val lastFunction get() = lastFunctions.firstOrNull()

    private fun isThere(constant: Char) = constant in CONSTANTS || constant in session.now.memory

    /** What the layout has, with a tap or by holding a key. */
    private val atHand get() = settings.layout[settings.layout.main].let { keys -> keys + keys.mapNotNull { it.held } }.toSet()
}

/** The part of [AppState] that is still there the next time. New parts need a default, and the names have to stay. */
@Serializable
data class Saved(
    val session: Session = Session(),
    val settings: Settings = Settings(),
    val macros: List<Macro> = emptyList(),
    val used: Used = Used(),
)

private const val FUNCTIONS_SHOWN = 8
