package io.github.crudebuilds.cruderpn.state

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.crudebuilds.cruderpn.core.CONSTANTS
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.core.maths.Algebra
import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Problem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
            val loaded = AppState(
                saved.session,
                saved.settings,
                saved.macros,
                saved.used,
                Page.CALCULATOR,
                functions = handle[FUNCTIONS] ?: false,
                filtering = handle[FILTERING] ?: false,
            )
            val page = Page.entries.find { it.name == handle.get<String>(PAGE) }
            val group = Board.FUNCTIONS.find { it.name == handle.get<String>(GROUP) } ?: loaded.group
            current.value = loaded.copy(group = group)
            if (page != Page.EDIT_MACRO) open(page ?: Page.CALCULATOR) else editMacro(0)
        }
    }

    fun on(action: Action) {
        // Nothing may be saved over what hasn't been loaded yet. Only what another app has shared waits for that.
        if (state.value.page == Page.LOADING) {
            if (action !is Action.Receive) return
            viewModelScope.launch {
                state.first { it.page != Page.LOADING }
                on(action)
            }
            return
        }
        when (action) {
            is Action.Press -> press(action.key)
            is Action.Tap -> tap(action.key)
            is Action.PressAt -> {
                step { pressAt(it, action.level, action.key) }
                noteUseOf(action.key)
            }
            is Action.Choose -> step { choose(it, action.regular) }
            is Action.MoveCursor -> step { cursor(it, action.to) }
            is Action.ClearLine -> state.value.run {
                if (typing) step(Notice.Cleared.takeIf { session.now.entry.level == null }) { press(it, Key.CANCEL) }
            }
            is Action.Paste -> paste(action.text)
            is Action.Receive -> {
                open(Page.CALCULATOR)
                paste(action.text)
            }
            is Action.Reuse -> {
                open(Page.CALCULATOR)
                step { reuse(it, action.results) }
            }
            is Action.Edit -> step { open(it, action.level) }
            is Action.EditInPlace -> step { edit(it, action.level) }
            is Action.Select -> step { select(it, action.level) }
            is Action.Store -> {
                step { store(it, action.name, action.level) }
                change { copy(used = used.with(action.name)) }
            }
            is Action.Recall -> recall(action.name)
            is Action.Remove -> remove(action.what)
            is Action.Hover -> hover(action.aim)
            is Action.Drop -> drop(action.aim)
            is Action.Show -> change { copy(menu = action.menu) }
            is Action.Combine -> step { combine(it, action.from, action.onto, action.sign) }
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
            is Action.SwitchFunctions -> change { copy(functions = !functions, filtering = false) }
            is Action.ShowGroup -> change { copy(functions = true, group = action.group, filtering = false) }
            is Action.Filter -> change { copy(functions = true, filtering = action.on) }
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
        handle[GROUP] = after.group.name
        handle[FILTERING] = after.filtering
        val worthKeeping = after.session !== before.session ||
            after.settings != before.settings ||
            after.macros != before.macros ||
            after.used != before.used
        if (worthKeeping) storage.save(after.saved)
    }

    private fun step(done: Notice? = null, step: Step) = steps.run(done, step)

    private fun show(session: Session, done: Notice?) = change {
        val notice = when (val error = session.error) {
            null -> done
            // Everyone can see that.
            else -> Notice.Problem(error).takeIf { error.problem != Problem.EMPTY_STACK }
        }
        // Its level may not be the same any more.
        copy(session = session, notice = notice, menu = null)
    }

    private fun press(key: Key) {
        step { press(it, key) }
        noteUseOf(key)
    }

    private fun tap(key: Key) {
        press(key)
        if (key !in REPEATED) change { copy(functions = false, filtering = false) }
    }

    private fun noteUseOf(key: Key) = change { copy(used = used.with(key)) }

    private fun recall(name: Char) {
        val key = CONSTANTS[name]
        if (key != null) return press(key)
        step { recall(it, name) }
        change { copy(used = used.with(name)) }
    }

    private fun remove(what: Dragged) = when (what) {
        is Dragged.Level -> step(Notice.Removed) { remove(it, what.level) }
        is Dragged.Line -> on(Action.ClearLine)
        is Dragged.OfKey -> Unit
    }

    private fun stepFor(aim: Aim): Step = {
        val (what, at) = aim
        when (what) {
            is Dragged.Level -> move(it, what.level, aim.level)
            is Dragged.OfKey -> pressAt(it, at.level, what.key)
            is Dragged.Line -> insertLine(it, at.level)
        }
    }

    private fun drop(aim: Aim) {
        hover(null)
        if (aim.what is Dragged.Level && aim.at is Landing.On) {
            change { copy(menu = Menu.Combine(aim.what.level, aim.at.level)) }
        } else {
            step(step = stepFor(aim))
        }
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

    private fun hover(aim: Aim?) {
        if (aim == state.value.aim) return
        stopPreview()
        change { copy(aim = aim) }
        // Only a key changes a value.
        if (aim?.what is Dragged.OfKey) preview(stepFor(aim))
    }

    private fun hold(key: Key) {
        change { copy(held = key) }
        preview { press(it, key) }
    }

    private fun letGo(carryOut: Boolean) {
        val key = state.value.held ?: return
        stopPreview()
        change { copy(held = null) }
        if (carryOut) press(key)
    }

    // --- Macros ---

    private fun open(page: Page) {
        stopPreview()
        change {
            copy(
                page = page,
                // From the editor back to the digits.
                functions = functions && macroCursor == null,
                filtering = filtering && page == Page.CALCULATOR,
                menu = null,
                picked = null,
                macroCursor = null,
                // Empty ones go away by themselves.
                macros = macros.filter { it.keys.isNotEmpty() },
            )
        }
    }

    /** Text from outside: macros go to the others, and everything else on the stack. */
    private fun paste(text: String) {
        val shared = try {
            Macro.read(text) ?: return step { paste(it, text) }
        } catch (e: CalcError) {
            return change { copy(notice = Notice.Problem(e)) }
        }
        change { (shared - macros.toSet()).distinct().let { copy(macros = macros + it, notice = Notice.MacrosAdded(it.size)) } }
    }

    private fun runMacro(index: Int) {
        val macro = state.value.macros.getOrNull(index) ?: return
        step { run(it, macro) }
        change { copy(functions = false, filtering = false, deletedMacro = null, macros = macros.withFirst(macro)) }
    }

    private fun newMacro() {
        change { copy(macros = listOf(Macro()) + macros) }
        editMacro(0)
    }

    private fun editMacro(index: Int) {
        val macro = state.value.macros.getOrNull(index) ?: return open(Page.CALCULATOR)
        change {
            copy(
                page = Page.EDIT_MACRO,
                macros = macros.withFirst(macro),
                macroCursor = macro.keys.size,
                deletedMacro = null,
                functions = false,
                filtering = false,
                menu = null,
            )
        }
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
        if (macroCursor == null) this else copy(macroCursor = to.coerceIn(0, macros.first().keys.size))
    }

    /** The cursor moves along with what is before it. */
    private fun changeMacro(new: (Macro, cursor: Int) -> Macro) {
        val cursor = state.value.macroCursor ?: return
        val before = state.value.macros.first()
        val after = new(before, cursor)
        val moved = (cursor + after.keys.size - before.keys.size).coerceAtLeast(0)
        change { copy(macros = listOf(after) + macros.drop(1), macroCursor = moved) }
        if (after.keys != before.keys) preview { run(it, after) }
    }

    private fun deleteMacro() {
        if (state.value.macroCursor == null) return
        val macro = state.value.macros.first()
        open(Page.CALCULATOR)
        if (macro.keys.isEmpty()) return
        // In the list it can be brought back.
        change { copy(macros = macros.drop(1), deletedMacro = macro, menu = Menu.Macros) }
    }

    private fun restoreMacro() = change {
        copy(macros = listOfNotNull(deletedMacro) + macros, deletedMacro = null, menu = null)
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
        const val GROUP = "group"
        const val FILTERING = "filtering"

        /** Keys that are used several times in a row, or to see what comes of them. */
        val REPEATED = setOf(Key.ANGLE_UNIT, Key.BACK, Key.ROT, Key.LEFT, Key.RIGHT, Key.UNDO, Key.REDO)
    }
}
