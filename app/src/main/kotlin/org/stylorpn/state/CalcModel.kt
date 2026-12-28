package org.stylorpn.state

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.stylorpn.core.Key
import org.stylorpn.core.Macro
import org.stylorpn.core.Session
import org.stylorpn.core.maths.Algebra

/**
 * The only place where the state changes: [on] takes what happened, [state] shows what came of it. Use it on the main thread.
 *
 * What is worth keeping goes to [storage] after every change, because an app may never get to say goodbye. What Android should bring back
 * after it ended the app in the background, but a fresh start shouldn't, goes to [handle].
 */
class CalcModel(
    private val storage: Storage,
    private val handle: SavedStateHandle,
    algebra: Algebra,
    background: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val current = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = current.asStateFlow()

    private val steps = StepRunner(
        viewModelScope,
        background,
        algebra,
        session = { state.value.session },
        onResult = ::show,
        onBusy = { busy -> change { copy(busy = busy) } },
    )

    init {
        viewModelScope.launch {
            val saved = storage.load()
            val loaded = AppState(saved.session, saved.settings, saved.macros, saved.paper, Page.CALCULATOR, handle[FUNCTIONS] ?: false)
            val page = Page.entries.find { it.name == handle.get<String>(PAGE) }
            current.value = loaded
            val macro = handle.get<Int>(MACRO).takeIf { page == Page.EDIT_MACRO }
            open(page.takeIf { it != Page.EDIT_MACRO } ?: Page.CALCULATOR)
            if (macro != null) editMacro(macro)
        }
    }

    fun on(action: Action) {
        // Nothing may be saved over what hasn't been loaded yet.
        if (state.value.page == Page.LOADING) return
        when (action) {
            is Action.Press -> step { press(it, action.key) }
            is Action.Tap -> tap(action.key)
            is Action.PressAt -> step { pressAt(it, action.level, action.key) }
            is Action.MoveCursor -> step { cursor(it, action.to) }
            is Action.ClearLine -> if (state.value.typing) step(Notice.Cleared) { press(it, Key.CANCEL) }
            is Action.Write -> step { write(it, action.ink) }
            is Action.Paste -> step { paste(it, action.text) }
            is Action.Receive -> {
                open(Page.CALCULATOR)
                step { paste(it, action.text) }
            }
            is Action.Edit -> step { open(it, action.level) }
            is Action.Duplicate -> step { s -> s.now.level(action.level)?.let { insert(s, it, 1) } ?: s }
            is Action.Store -> step { store(it, action.name, action.level) }
            is Action.Recall -> step { recall(it, action.name) }
            is Action.Remove -> remove(action.what)
            is Action.Drop -> drop(action.what, action.at)
            is Action.Hold -> hold(action.key)
            is Action.LetGo -> letGo(action.carryOut)
            is Action.RunMacro -> runMacro(action.index)
            is Action.NewMacro -> newMacro()
            is Action.EditMacro -> editMacro(action.index)
            is Action.Record -> record(action.key)
            is Action.MoveMacroCursor -> moveMacroCursor(action.to)
            is Action.NameMacro -> changeMacro { macro, _ -> macro.copy(name = action.name) }
            is Action.DeleteMacro -> deleteMacro()
            is Action.RestoreMacro -> restoreMacro()
            is Action.Say -> change { copy(notice = action.notice) }
            is Action.Open -> open(action.page)
            is Action.SwitchFunctions -> change { copy(functions = !functions) }
            is Action.SwitchPaper -> change { copy(paper = !paper) }
            is Action.Change -> change { copy(settings = action.settings) }
            is Action.Pick -> pick(action.key)
            is Action.Place -> place(action.key, action.at)
            is Action.TapPlace -> state.value.run { picked?.let { place(it, action.at) } ?: pick(settings.layout[board][action.at]) }
            is Action.ResetBoard -> arrange { reset(it) }
        }
    }

    private fun change(new: AppState.() -> AppState) {
        val before = state.value
        val after = before.new()
        current.value = after
        handle[PAGE] = after.page.name
        handle[FUNCTIONS] = after.functions
        handle[MACRO] = after.macroEdit?.index
        val worthKeeping = after.session !== before.session ||
            after.settings != before.settings ||
            after.paper != before.paper ||
            after.macros != before.macros
        if (worthKeeping) storage.save(after.saved)
    }

    private fun step(done: Notice? = null, step: Step) = steps.run(done, step)

    private fun show(session: Session, done: Notice?) = change {
        copy(session = session, notice = session.error?.let(Notice::Problem) ?: done)
    }

    private fun tap(key: Key) {
        step { press(it, key) }
        if (key !in REPEATED) change { copy(functions = false) }
    }

    private fun remove(what: Dragged) = when (what) {
        is Dragged.Level -> step(Notice.Removed) { remove(it, what.level) }
        is Dragged.Memory -> step(Notice.Removed) { forget(it, what.name) }
        is Dragged.OfKey -> Unit
    }

    private fun drop(what: Dragged, at: Landing) = when (what) {
        is Dragged.Level -> when (at) {
            // Taking the level out moves everything above it down.
            is Landing.Gap -> step { move(it, what.level, if (what.level < at.level) at.level - 1 else at.level) }
            is Landing.On -> step { combine(it, what.level, at.level, at.sign) }
        }
        is Dragged.OfKey -> step { pressAt(it, at.level, what.key) }
        is Dragged.Memory -> step { s -> s.now.memory[what.name]?.let { insert(s, it, at.level) } ?: s }
    }

    // --- Seeing what would happen ---

    private var previewing: Job? = null

    private fun preview(step: Step) {
        previewing?.cancel()
        change { copy(preview = null) }
        previewing = viewModelScope.launch {
            // What is still being worked out comes first.
            state.first { !it.busy }
            val result = steps.preview(step)
            change { copy(preview = result) }
        }
    }

    private fun stopPreview() {
        previewing?.cancel()
        change { copy(preview = null) }
    }

    private fun hold(key: Key) {
        change { copy(held = key) }
        preview { press(it, key) }
    }

    private fun letGo(carryOut: Boolean) {
        val key = state.value.held ?: return
        stopPreview()
        change { copy(held = null) }
        if (carryOut) step { press(it, key) }
    }

    // --- Macros ---

    private fun open(page: Page) {
        stopPreview()
        change {
            copy(
                page = page,
                // From the editor back to the row of macros.
                functions = functions || macroEdit != null,
                picked = null,
                macroEdit = null,
                // Empty ones go away by themselves.
                macros = macros.filter { it.keys.isNotEmpty() },
            )
        }
    }

    private fun runMacro(index: Int) {
        val macro = state.value.macros.getOrNull(index) ?: return
        step { run(it, macro) }
        change { copy(functions = false, deletedMacro = null) }
    }

    private fun newMacro() {
        change { copy(macros = macros + Macro()) }
        editMacro(state.value.macros.lastIndex)
    }

    private fun editMacro(index: Int) {
        val macro = state.value.macros.getOrNull(index) ?: return
        change { copy(page = Page.EDIT_MACRO, macroEdit = MacroEdit(index, macro.keys.size), deletedMacro = null, functions = false) }
        preview { run(it, macro) }
    }

    private fun record(key: Key) = changeMacro { macro, cursor ->
        val (before, after) = macro.keys.take(cursor) to macro.keys.drop(cursor)
        when (key) {
            Key.BACK -> macro.copy(keys = before.dropLast(1) + after)
            in Macro.KEYS -> macro.copy(keys = before + key + after)
            else -> macro
        }
    }

    private fun moveMacroCursor(to: Int) = change {
        val edit = macroEdit ?: return@change this
        copy(macroEdit = edit.copy(cursor = to.coerceIn(0, macros[edit.index].keys.size)))
    }

    /** The cursor moves along with what is before it. */
    private fun changeMacro(new: (Macro, cursor: Int) -> Macro) {
        val (index, cursor) = state.value.macroEdit ?: return
        val before = state.value.macros.getOrNull(index) ?: return
        val after = new(before, cursor)
        val moved = (cursor + after.keys.size - before.keys.size).coerceAtLeast(0)
        change { copy(macros = macros.toMutableList().also { it[index] = after }, macroEdit = MacroEdit(index, moved)) }
        if (after.keys != before.keys) preview { run(it, after) }
    }

    private fun deleteMacro() {
        val index = state.value.macroEdit?.index ?: return
        val macro = state.value.macros.getOrNull(index) ?: return
        open(Page.CALCULATOR)
        if (macro.keys.isEmpty()) return
        change { copy(macros = macros.filterIndexed { i, _ -> i != index }, deletedMacro = DeletedMacro(index, macro)) }
    }

    private fun restoreMacro() = change {
        val (index, macro) = deletedMacro ?: return@change this
        copy(macros = macros.toMutableList().apply { add(index.coerceAtMost(size), macro) }, deletedMacro = null)
    }

    // --- Arranging the keys ---

    private fun pick(key: Key) = change { copy(picked = key.takeIf { it != picked }) }

    private fun place(key: Key, at: Int) = arrange { put(it, key, at) }

    private fun arrange(new: KeyLayout.(Board) -> KeyLayout) = change {
        copy(settings = settings.copy(layout = settings.layout.new(board)), picked = null)
    }

    private companion object {
        const val PAGE = "page"
        const val FUNCTIONS = "functions"
        const val MACRO = "macro"

        /** Keys that are used several times in a row. */
        val REPEATED = setOf(Key.BACK, Key.ROT, Key.LEFT, Key.RIGHT, Key.UNDO, Key.REDO)
    }
}
