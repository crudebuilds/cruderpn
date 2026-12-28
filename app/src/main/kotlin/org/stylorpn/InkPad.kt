package org.stylorpn

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as Outline
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.stylorpn.core.Gesture
import org.stylorpn.core.Ink
import org.stylorpn.core.Key
import org.stylorpn.core.PenReader
import org.stylorpn.core.Pt
import org.stylorpn.core.Stroke

/** The ink on the pad, in dp. It is read once the pen rests; gestures act at once. */
class InkState(private val m: CalcModel, private val scope: CoroutineScope) {
    var strokes by mutableStateOf(listOf<Stroke>()); private set
    /** The name of a gesture that was just carried out. */
    var flash by mutableStateOf<Int?>(null); private set
    /** True while the pen is in use, and for a moment after, so that a double-tap isn't taken for a key. */
    var active by mutableStateOf(false); private set
    var width = 0.0; var height = 0.0
    private var timer: Job? = null
    private var calm: Job? = null
    private var downAt = 0L
    private var tap: Pair<Long, Stroke>? = null

    fun begin(p: Pt, time: Long) { timer?.cancel(); calm?.cancel(); active = true; downAt = time; strokes = strokes + listOf(listOf(p)) }

    fun add(p: Pt) {
        val s = strokes.last(); val q = s.last()
        if (hypot(p.x - q.x, p.y - q.y) > 1) strokes = strokes.dropLast(1) + listOf(s + p)
    }

    fun cancel() { strokes = strokes.dropLast(1); rest() }

    fun end(time: Long) {
        val s = strokes.last()
        if (Gesture.isTap(s) && time - downAt < 260) {
            val before = tap
            if (before != null && time - before.first < 420 && Gesture.near(before.second, s)) { strokes = strokes.dropLast(2); tap = null; return act(Gesture.ENTER) }
            tap = time to s
        } else {
            tap = null
            Gesture.read(s, width, height)?.let { strokes = strokes.dropLast(1); return act(it) }
        }
        rest()
    }

    /** A lone + acts quickly. Anything that could still grow, such as 12.5 or −5, gets more time. */
    private fun rest() {
        timer?.cancel()
        if (strokes.isEmpty()) return relax()
        val r = PenReader.read(strokes)
        val wait = when { r?.sign == '=' || r?.text == null && r?.sign == '+' -> 550L; r != null && r.text == null -> 900L; else -> 1200L }
        timer = scope.launch { delay(wait); read(); relax() }
    }

    private fun relax() { calm?.cancel(); calm = scope.launch { delay(1800); active = false } }

    /** Takes the ink off the pad and hands over what it says. */
    private fun read(): Ink? {
        timer?.cancel()
        val s = strokes
        strokes = emptyList(); tap = null
        if (s.isEmpty() || s.all(Gesture::isTap)) return null
        val r = PenReader.read(s)
        if (r == null) m.notice = Notice(R.string.pen_unread, isError = true) else m.act { write(it, r) }
        return r
    }

    private fun act(g: Gesture) {
        val erase = strokes.isNotEmpty() && (g == Gesture.DROP || g == Gesture.UNDO)
        if (erase) { strokes = emptyList(); timer?.cancel(); show(R.string.erased); return relax() }
        val hadInk = strokes.isNotEmpty()
        val ink = read()
        relax()
        if (hadInk && ink == null) return
        val typing = m.session.now.entry.text.isNotEmpty()
        when (g) {
            // A sign was carried out already, and needs no Enter.
            Gesture.ENTER -> if (ink?.sign == null) use(Key.ENTER, if (typing) R.string.enter else R.string.copy)
            Gesture.SWAP -> use(Key.SWAP, R.string.key_swap)
            Gesture.UNDO -> use(Key.UNDO, R.string.undo)
            Gesture.DROP -> if (typing) use(Key.CANCEL, R.string.cleared) else use(Key.DROP, R.string.key_drop)
        }
    }

    private fun use(k: Key, name: Int) { m.press(k); show(name) }
    private fun show(name: Int) { flash = name; scope.launch { delay(500); if (flash == name) flash = null } }
}

/** The lower half: keys that can be written over with a pen, or a sheet of paper. */
@Composable
fun Pad(m: CalcModel, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val ink = remember(m) { InkState(m, scope) }
    if (m.arranging) KeyPad(m, modifier)
    else if (!m.paper) Box(modifier.testTag("pad")) {
        val faded by animateFloatAsState(if (ink.active) .13f else 1f, label = "keys")
        KeyPad(m, Modifier.fillMaxSize().ink(ink, paper = false, finger = false).alpha(faded))
        InkView(ink)
    } else Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(24.dp)).background(c.surfaceContainerHigh).testTag("paper").ink(ink, paper = true, finger = m.settings.fingerWrites)) {
            if (!ink.active) PaperHelp(Modifier.align(Alignment.Center))
            InkView(ink)
        }
        PaperKeys(m, Modifier.height(74.dp))
    }
}

@Composable
private fun InkView(ink: InkState) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val d = density
        for (s in ink.strokes) {
            val p = Path().apply {
                moveTo(s[0].x.toFloat() * d, s[0].y.toFloat() * d)
                // Curves through the midpoints look like ink rather than like corners.
                for ((a, b) in s.zipWithNext()) quadraticTo(a.x.toFloat() * d, a.y.toFloat() * d, (a.x + b.x).toFloat() / 2 * d, (a.y + b.y).toFloat() / 2 * d)
                lineTo(s.last().x.toFloat() * d + .1f, s.last().y.toFloat() * d)
            }
            drawPath(p, color, style = Outline(4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    ink.flash?.let { Box(Modifier.fillMaxSize(), Alignment.Center) { Text(stringResource(it), color = color, fontSize = 40.sp, fontWeight = FontWeight.Medium) } }
}

@Composable
private fun PaperHelp(modifier: Modifier) = Column(modifier.padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
    val c = MaterialTheme.colorScheme
    Text(stringResource(R.string.paper), style = MaterialTheme.typography.titleLarge, color = c.onSurfaceVariant)
    for (r in listOf(listOf(R.string.double_tap to R.string.enter, R.string.scribble to R.string.key_drop), listOf(R.string.swipe_left to R.string.undo, R.string.swipe_up to R.string.key_swap))) Row(Modifier.fillMaxWidth()) {
        for ((how, what) in r) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(what), color = c.onSurface, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Text(stringResource(how), color = c.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Lets a pen write on top of whatever is here. A pen that only taps still presses the key below, unless there is ink already.
 * On [paper] everything is writing. A [finger] may write too until a pen comes near. Then the resting hand is ignored.
 */
private fun Modifier.ink(ink: InkState, paper: Boolean, finger: Boolean) = pointerInput(ink, paper, finger) {
    ink.width = (size.width / density).toDouble(); ink.height = (size.height / density).toDouble()
    fun pt(o: Offset) = Pt((o.x / density).toDouble(), (o.y / density).toDouble())
    var id: PointerId? = null
    var start = Pt(.0, .0); var startTime = 0L
    var writing = false
    var penAt = Long.MIN_VALUE / 2
    awaitPointerEventScope {
        while (true) {
            for (p in awaitPointerEvent(PointerEventPass.Initial).changes) {
                val pen = p.type == PointerType.Stylus || p.type == PointerType.Eraser
                if (pen) penAt = p.uptimeMillis
                val palm = p.type == PointerType.Touch && p.uptimeMillis - penAt < (if (paper) 60_000 else 700)
                if (palm) {
                    // The hand may have come down just before the pen.
                    if (p.id == id) { if (writing) ink.cancel(); id = null; writing = false }
                    p.consume(); continue
                }
                if (p.changedToDownIgnoreConsumed()) {
                    if (id != null || !pen && !finger) continue
                    id = p.id; start = pt(p.position); startTime = p.uptimeMillis
                    writing = paper || ink.active
                    if (writing) { ink.begin(start, startTime); p.consume() }
                } else if (p.id == id && p.changedToUpIgnoreConsumed()) {
                    if (writing) { if (p.isConsumed) ink.cancel() else { ink.add(pt(p.position)); ink.end(p.uptimeMillis) }; p.consume() }
                    id = null; writing = false
                } else if (p.id == id) {
                    val at = pt(p.position)
                    if (!writing && hypot(at.x - start.x, at.y - start.y) > 7) { writing = true; ink.begin(start, startTime) }
                    if (writing) { p.historical.forEach { ink.add(pt(it.position)) }; ink.add(at); p.consume() }
                }
            }
        }
    }
}
