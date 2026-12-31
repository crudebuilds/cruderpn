package io.github.crudebuilds.cruderpn.state

import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.maths.Value

/**
 * Everything that can happen on the screen. Actions go up to [CalcModel], a new [AppState] comes down.
 * Levels count from 1 at the bottom of the stack.
 */
sealed interface Action {
    // --- Calculating ---

    /** A key was pressed that isn't on a board, such as undo in the tools or one on a real keyboard. */
    data class Press(val key: Key) : Action

    /** A key on the pad was tapped. That puts the functions away again. */
    data class Tap(val key: Key) : Action

    data class PressAt(val level: Int, val key: Key) : Action

    /** Switches between RPN and the regular way, 2 + 3 =. */
    data class Choose(val regular: Boolean) : Action

    data class MoveCursor(val to: Int) : Action

    data object ClearLine : Action

    data class Paste(val text: String) : Action

    /** Another app has shared this, whatever page is open. */
    data class Receive(val text: String) : Action

    /** The results of a step in the worksheet are wanted on the stack. */
    data class Reuse(val results: List<Value>) : Action

    /** Brings a level down to the line. */
    data class Edit(val level: Int) : Action

    data class EditInPlace(val level: Int) : Action

    /** A tap on a level, or, with null, beside them. What that does depends on what is typed and selected. */
    data class Select(val level: Int?) : Action

    /** Keeps a level, or without one the line or level 1. */
    data class Store(val name: Char, val level: Int? = null) : Action

    /** Uses a constant, or what is kept under this name. */
    data class Recall(val name: Char) : Action

    data class Remove(val what: Dragged) : Action

    /** Something is held over a place, or, with null, not any more. */
    data class Hover(val aim: Aim?) : Action

    /** Something was let go over the stack. */
    data class Drop(val aim: Aim) : Action

    /** Opens a list, or, with null, closes it. */
    data class Show(val menu: Menu?) : Action

    data class Combine(val from: Int, val onto: Int, val sign: Key) : Action

    /** A key is being held to see what it would do. */
    data class Hold(val key: Key) : Action

    /** The held key was let go, or left. */
    data class LetGo(val carryOut: Boolean) : Action

    // --- Macros, by their place in the list ---

    data class RunMacro(val index: Int) : Action

    data object NewMacro : Action

    data class EditMacro(val index: Int) : Action

    /** A key was pressed while a macro is being edited. Backspace takes the one before the cursor away. */
    data class Record(val key: Key) : Action

    data class MoveMacroCursor(val to: Int) : Action

    data class NameMacro(val name: String) : Action

    data object DeleteMacro : Action

    data object RestoreMacro : Action

    // --- The screen ---

    data class Say(val notice: Notice) : Action

    data class Open(val page: Page) : Action

    data object SwitchFunctions : Action

    /** Brings a group of functions to the front. */
    data class ShowGroup(val group: Board) : Action

    /** Opens or closes the filter over all functions. */
    data class Filter(val on: Boolean) : Action

    data class Change(val settings: Settings) : Action

    // --- Arranging the keys ---

    /** Marks a key as the next one to be placed, or takes the mark away. */
    data class Pick(val key: Key) : Action

    data class Place(val key: Key, val at: Int) : Action

    /** A place was tapped: the picked key goes there, or the one that is there gets picked. */
    data class TapPlace(val at: Int) : Action

    data object ResetBoard : Action
}
