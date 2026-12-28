package io.github.crudebuilds.cruderpn.pen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.pen.Gesture
import io.github.crudebuilds.cruderpn.core.pen.Ink
import io.github.crudebuilds.cruderpn.core.pen.InkPoint
import io.github.crudebuilds.cruderpn.core.pen.PenReader
import io.github.crudebuilds.cruderpn.core.pen.Stroke
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** What writing leads to. */
interface PenActions {
    /** Whether there is something on the line, which some gestures work on first. */
    val typing: Boolean

    fun write(ink: Ink)

    fun press(key: Key)

    fun unreadable()
}

/** What a gesture has just done, shown large for a moment. */
enum class Done { ENTERED, COPIED, SWAPPED, UNDONE, DROPPED, CLEARED, ERASED }

/** The ink on the paper, in dp. It is read once the pen rests; gestures act at once. */
class InkState(private val actions: PenActions, private val scope: CoroutineScope) {
    var strokes by mutableStateOf(emptyList<Stroke>())
        private set
    var done by mutableStateOf<Done?>(null)
        private set

    /** True while the pen is in use, and for a moment after, so that the help doesn't flash between two numbers. */
    var active by mutableStateOf(false)
        private set

    /** The size of the paper, which decides what a long stroke is. */
    var width = 0.0
    var height = 0.0

    private class Tap(val at: Long, val stroke: Stroke)

    /** Waits for the pen to rest. */
    private var reading: Job? = null

    /** Waits for the pen to be put away. */
    private var leaving: Job? = null
    private var downAt = 0L
    private var lastTap: Tap? = null

    // --- The pen's movements. All times are in milliseconds. ---

    fun begin(p: InkPoint, time: Long) {
        reading?.cancel()
        leaving?.cancel()
        active = true
        downAt = time
        strokes = strokes + listOf(listOf(p))
    }

    fun add(p: InkPoint) {
        val stroke = strokes.last()
        val last = stroke.last()
        if (hypot(p.x - last.x, p.y - last.y) > 1) strokes = strokes.dropLast(1) + listOf(stroke + p)
    }

    fun end(time: Long) {
        val stroke = strokes.last()
        if (Gesture.isTap(stroke) && time - downAt < TAP) {
            val before = lastTap
            if (before != null && time - before.at < DOUBLE_TAP && Gesture.near(before.stroke, stroke)) {
                strokes = strokes.dropLast(2)
                return act(Gesture.ENTER)
            }
            lastTap = Tap(time, stroke)
        } else {
            lastTap = null
            val gesture = Gesture.read(stroke, width, height)
            if (gesture != null) {
                strokes = strokes.dropLast(1)
                return act(gesture)
            }
        }
        waitToRead()
    }

    /** Takes the stroke back, because it was the resting hand. */
    fun cancel() {
        strokes = strokes.dropLast(1)
        waitToRead()
    }

    // --- Reading ---

    private fun waitToRead() {
        reading?.cancel()
        if (strokes.isEmpty()) return leaveSoon()
        val wait = restAfter(PenReader.read(strokes))
        reading = scope.launch {
            delay(wait)
            read()
            leaveSoon()
        }
    }

    /** A lone + acts quickly. Anything that could still grow, such as 12.5 or −5, gets more time. */
    private fun restAfter(ink: Ink?): Long = when {
        ink == null -> REST
        ink.sign == '=' || (ink.text == null && ink.sign == '+') -> SHORT_REST
        ink.text == null -> SIGN_REST
        else -> REST
    }

    private fun leaveSoon() {
        leaving?.cancel()
        leaving = scope.launch {
            delay(LEAVE)
            active = false
        }
    }

    /** Takes the ink off the paper and hands over what it says. */
    private fun read(): Ink? {
        reading?.cancel()
        val written = strokes
        strokes = emptyList()
        lastTap = null
        if (written.all(Gesture::isTap)) return null
        val ink = PenReader.read(written)
        if (ink == null) actions.unreadable() else actions.write(ink)
        return ink
    }

    // --- Gestures ---

    private fun act(gesture: Gesture) {
        leaveSoon()
        val hadInk = strokes.isNotEmpty()
        // With ink on the paper, these two only take that away.
        if (hadInk && (gesture == Gesture.DROP || gesture == Gesture.UNDO)) {
            reading?.cancel()
            strokes = emptyList()
            return show(Done.ERASED)
        }
        val ink = read()
        if (hadInk && ink == null) return
        // What was just written is on the line by now.
        val typing = ink != null || actions.typing
        when (gesture) {
            // A sign was carried out already, and needs no Enter.
            Gesture.ENTER -> if (ink?.sign == null) press(Key.ENTER, if (typing) Done.ENTERED else Done.COPIED)
            Gesture.SWAP -> press(Key.SWAP, Done.SWAPPED)
            Gesture.UNDO -> press(Key.UNDO, Done.UNDONE)
            Gesture.DROP -> if (typing) press(Key.CANCEL, Done.CLEARED) else press(Key.DROP, Done.DROPPED)
        }
    }

    private fun press(key: Key, what: Done) {
        actions.press(key)
        show(what)
    }

    private fun show(what: Done) {
        done = what
        scope.launch {
            delay(SHOWN)
            if (done == what) done = null
        }
    }

    internal companion object {
        const val TAP = 260L
        const val DOUBLE_TAP = 420L
        const val SHORT_REST = 550L
        const val SIGN_REST = 900L
        const val REST = 1200L
        const val LEAVE = 1800L
        const val SHOWN = 500L
    }
}
