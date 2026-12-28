package org.stylorpn.state

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.stylorpn.core.Key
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
            val page = Page.entries.find { it.name == handle.get<String>(PAGE) } ?: Page.CALCULATOR
            current.value = AppState(saved.session, saved.settings, saved.paper, page, functions = handle[FUNCTIONS] ?: false)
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
            is Action.Edit -> step { open(it, action.level) }
            is Action.Duplicate -> step { s -> s.now.level(action.level)?.let { insert(s, it, 1) } ?: s }
            is Action.Store -> step { store(it, action.name, action.level) }
            is Action.Recall -> step { recall(it, action.name) }
            is Action.Remove -> remove(action.what)
            is Action.Drop -> drop(action.what, action.at)
            is Action.Say -> change { copy(notice = action.notice) }
            is Action.Open -> change { copy(page = action.page, picked = null) }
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
        if (after.session !== before.session || after.settings != before.settings || after.paper != before.paper) storage.save(after.saved)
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

    private fun pick(key: Key) = change { copy(picked = key.takeIf { it != picked }) }

    private fun place(key: Key, at: Int) = arrange { put(it, key, at) }

    private fun arrange(new: KeyLayout.(Board) -> KeyLayout) = change {
        copy(settings = settings.copy(layout = settings.layout.new(board)), picked = null)
    }

    private companion object {
        const val PAGE = "page"
        const val FUNCTIONS = "functions"

        /** Keys that are used several times in a row. */
        val REPEATED = setOf(Key.BACK, Key.ROT, Key.LEFT, Key.RIGHT, Key.UNDO, Key.REDO)
    }
}
