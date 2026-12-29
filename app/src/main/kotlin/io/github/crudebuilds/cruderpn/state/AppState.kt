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
    LICENCES,
}

/** A short note next to the line. The app has the words for it. */
sealed interface Notice {
    data object Removed : Notice

    data object Cleared : Notice

    data object Copied : Notice

    data object UnreadablePen : Notice

    data class Problem(val error: CalcError) : Notice
}

/** Which macro is being edited, and after how many of its keys the cursor is. */
data class MacroEdit(val index: Int, val cursor: Int)

/** A macro that has just been deleted, and where it was. */
data class DeletedMacro(val index: Int, val macro: Macro)

/**
 * Everything the screen shows, in one place. It never changes: [CalcModel] replaces it as a whole.
 * Only what a finger or a pen is doing at this moment is kept elsewhere, with what it is doing it to.
 */
data class AppState(
    val session: Session = Session(),
    val settings: Settings = Settings(),
    val macros: List<Macro> = emptyList(),
    val used: Used = Used(),
    /** Whether there is paper in place of the keys. */
    val paper: Boolean = false,
    val page: Page = Page.LOADING,
    /** Whether the function keys are in front. */
    val functions: Boolean = false,
    /** Which group of them was in front last. */
    val group: Board = Board.SCIENCE,
    /** Whether the filter over all functions takes the place of the groups. What is typed there is up to the field. */
    val filtering: Boolean = false,
    /** While the keys are being arranged, the one that was tapped and waits for its new place. */
    val picked: Key? = null,
    /** On its page, the macro that is being edited. */
    val macroEdit: MacroEdit? = null,
    val deletedMacro: DeletedMacro? = null,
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
    val saved get() = Saved(session, settings, paper, macros, used)

    /** What C, M and L would use: the last one, if it is still there. The macro is its place in the list. */
    val lastConstant get() = used.constant?.takeIf { it in CONSTANTS || it in session.now.memory }
    val lastMacro get() = macros.indexOf(used.macro).takeIf { it >= 0 }
    val lastFunction get() = used.functions.firstOrNull()
}

/** The part of [AppState] that is still there the next time. New parts need a default, and the names have to stay. */
@Serializable
data class Saved(
    val session: Session = Session(),
    val settings: Settings = Settings(),
    val paper: Boolean = false,
    val macros: List<Macro> = emptyList(),
    val used: Used = Used(),
)
