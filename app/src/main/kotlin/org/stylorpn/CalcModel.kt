package org.stylorpn

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.stylorpn.core.Calculator
import org.stylorpn.core.Key
import org.stylorpn.core.NeedsAlgebra
import org.stylorpn.core.Session
import org.stylorpn.core.Symja
import org.stylorpn.core.Value

/** A stack level with an identity that stays with it when it moves, so that the list can animate it. */
class StackItem(val id: Long, val value: Value)

class CalcModel(private val prefs: SharedPreferences) : ViewModel() {
    /** Works at once, but stops with [NeedsAlgebra] where Symja has to help. */
    private val quick = Calculator()
    private val full = Calculator(Symja().apply { warmUp() })
    private val waiting = ArrayDeque<Calculator.(Session) -> Session>()
    private var nextId = 0L

    var session by mutableStateOf(Session.decode(prefs.getString(SESSION, null))); private set
    var items by mutableStateOf(match(emptyList(), session.now.stack)); private set
    var notice by mutableStateOf<Notice?>(null)
    var busy by mutableStateOf(false); private set
    var paper by mutableStateOf(prefs.getBoolean(PAPER, false))
    var settings by mutableStateOf(Settings.load(prefs)); private set
    var settingsOpen by mutableStateOf(false)
    var functions by mutableStateOf(false)
    val board get() = if (functions) Board.FUNCTIONS else settings.layout.main
    /** While the keys are being arranged, [picked] is the one that was tapped and waits for its new place. */
    var arranging by mutableStateOf(false)
    var picked by mutableStateOf<Key?>(null)
    var dragged by mutableStateOf<Dragged?>(null)

    fun save() = prefs.edit { putString(SESSION, session.encode()); putBoolean(PAPER, paper) }

    fun change(s: Settings) { settings = s; s.save(prefs) }

    fun put(key: Key, place: Int) { picked = null; change(settings.copy(layout = settings.layout.put(board, key, place))) }

    fun press(key: Key) = act { press(it, key) }

    fun remove(level: Int) = act(Notice(R.string.removed)) { remove(it, level) }

    fun remove(d: Dragged) = when (d) {
        is Dragged.Level -> remove(d.level)
        is Dragged.Memory -> act(Notice(R.string.removed)) { forget(it, d.name) }
        is Dragged.OfKey -> Unit
    }

    /** Runs at once if it can. What takes algebra, and everything after it, waits its turn off the main thread. */
    fun act(done: Notice? = null, f: Calculator.(Session) -> Session) {
        if (!busy) try { return show(quick.f(session), done) } catch (_: NeedsAlgebra) { }
        waiting += f
        if (busy) return
        busy = true
        viewModelScope.launch {
            while (waiting.isNotEmpty()) {
                val next = waiting.removeFirst(); val from = session
                show(withContext(Dispatchers.Default) { full.next(from) }, null)
            }
            busy = false
        }
    }

    private fun show(s: Session, done: Notice?) {
        items = match(items, s.now.stack)
        session = s
        notice = s.error?.notice() ?: done
        // Not only when the app is left: it may never get to say goodbye.
        save()
    }

    private fun match(old: List<StackItem>, stack: List<Value>): List<StackItem> {
        val free = old.toMutableList()
        return stack.map { v -> free.firstOrNull { it.value === v }?.also(free::remove) ?: StackItem(nextId++, v) }
    }

    fun drop(what: Dragged, at: Landing) = when (what) {
        is Dragged.Level -> when (at) {
            is Landing.Gap -> act { move(it, what.level, if (what.level < at.level) at.level - 1 else at.level) }
            is Landing.On -> act { combine(it, what.level, at.level, at.sign) }
        }
        is Dragged.OfKey -> act { pressAt(it, at.level, what.key) }
        is Dragged.Memory -> session.now.memory[what.name]?.let { v -> act { insert(it, v, at.level) } }
    }

    private companion object { const val SESSION = "session"; const val PAPER = "pen" }
}
