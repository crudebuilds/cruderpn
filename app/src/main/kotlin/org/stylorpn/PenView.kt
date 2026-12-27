package org.stylorpn

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Build
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import org.stylorpn.core.Gesture
import org.stylorpn.core.Ink
import org.stylorpn.core.PenReader
import org.stylorpn.core.Pt
import org.stylorpn.core.Stroke

/** The writing area. It reports what was written once the pen rests, and gestures at once. */
@SuppressLint("ViewConstructor")
class PenView(context: Context, private val onInk: (Ink) -> String, private val onGesture: (Gesture) -> String) : View(context) {
    private val d = resources.displayMetrics.density
    private val strokes = ArrayList<ArrayList<Pt>>()
    private var pointer = -1
    private var downAt = 0L
    private var tap: Pair<Long, Stroke>? = null
    /** Once a pen has been near, fingers and the palm are ignored. */
    private var penSeen = false
    private var flash = ""
    private var hint = context.getString(R.string.pen_hint)

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.pen); style = Paint.Style.STROKE; strokeWidth = 5 * d; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val thin = Paint(ink).apply { color = context.getColor(R.color.lcd_faint); strokeWidth = 2.5f * d }
    private val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.lcd_faint); textSize = 14 * d; textAlign = Paint.Align.CENTER }
    private val big = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.color; textSize = 44 * d; textAlign = Paint.Align.CENTER; typeface = resources.getFont(R.font.vt323) }

    private val finish = Runnable { finish() }
    private val unflash = Runnable { flash = ""; invalidate() }

    init {
        setBackgroundColor(context.getColor(R.color.lcd))
        contentDescription = context.getString(R.string.pen_area)
    }

    fun clear() { removeCallbacks(finish); strokes.clear(); pointer = -1; tap = null; penSeen = false; invalidate() }

    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(finish); removeCallbacks(unflash) }

    // --- Touch ---

    override fun onHoverEvent(e: MotionEvent): Boolean {
        if (isPen(e, 0)) penSeen = true
        return super.onHoverEvent(e)
    }

    private fun isPen(e: MotionEvent, i: Int) = e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS
    private fun lifted(e: MotionEvent) = Build.VERSION.SDK_INT < 33 || e.flags and MotionEvent.FLAG_CANCELED == 0

    @SuppressLint("ClickableViewAccessibility") // Writing has no click. Every gesture is also a key.
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (isPen(e, i)) {
                    // The palm may have come down first.
                    if (!penSeen && pointer >= 0) { strokes.removeLastOrNull(); pointer = -1 }
                    penSeen = true
                }
                if (pointer >= 0 || penSeen && !isPen(e, i)) return true
                removeCallbacks(finish)
                parent.requestDisallowInterceptTouchEvent(true)
                if (e.actionMasked == MotionEvent.ACTION_DOWN) requestUnbufferedDispatch(e)
                pointer = e.getPointerId(i); downAt = e.eventTime
                strokes += arrayListOf(Pt((e.getX(i) / d).toDouble(), (e.getY(i) / d).toDouble()))
            }
            MotionEvent.ACTION_MOVE -> {
                val p = e.findPointerIndex(pointer)
                if (p < 0) return true
                for (h in 0 until e.historySize) add(e.getHistoricalX(p, h), e.getHistoricalY(p, h))
                add(e.getX(p), e.getY(p))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> if (pointer >= 0 && e.getPointerId(i) == pointer) {
                pointer = -1
                if (lifted(e)) { add(e.getX(i), e.getY(i)); lift(e.eventTime) } else { strokes.removeLastOrNull(); rest() }
            }
            MotionEvent.ACTION_CANCEL -> if (pointer >= 0) { pointer = -1; strokes.removeLastOrNull(); rest() }
        }
        invalidate()
        return true
    }

    private fun add(x: Float, y: Float) {
        val p = Pt((x / d).toDouble(), (y / d).toDouble())
        val last = strokes.last().last()
        if (kotlin.math.hypot(p.x - last.x, p.y - last.y) > 1) strokes.last() += p
    }

    private fun lift(now: Long) {
        val s = strokes.last()
        if (PenReader.isTap(s) && now - downAt < 260) {
            val before = tap
            if (before != null && now - before.first < 420 && PenReader.near(before.second, s)) {
                repeat(2) { strokes.removeLastOrNull() }
                tap = null
                return act(Gesture.ENTER)
            }
            tap = now to s
        } else {
            tap = null
            PenReader.gesture(s, (width / d).toDouble(), (height / d).toDouble())?.let { strokes.removeAt(strokes.size - 1); return act(it) }
        }
        rest()
    }

    /** A lone + acts quickly. Anything that could still grow, such as 12.5 or −5, gets more time. */
    private fun rest() {
        removeCallbacks(finish)
        if (strokes.isEmpty()) return
        val r = PenReader.read(strokes)
        postDelayed(finish, if (r?.sign == '=' || r?.text == null && r?.sign == '+') 550 else if (r != null && r.text == null) 900 else 1200)
    }

    private fun finish() { read(); invalidate() }

    /** Hands over what was written. Returns it, or null if there was nothing that could be read. */
    private fun read(): Ink? {
        removeCallbacks(finish)
        val s = strokes.toList()
        strokes.clear(); tap = null
        if (s.all(PenReader::isTap)) return null
        val r = PenReader.read(s)
        hint = if (r == null) context.getString(R.string.pen_unread) else onInk(r)
        return r
    }

    private fun act(g: Gesture) {
        removeCallbacks(finish)
        if (strokes.isEmpty()) return show(onGesture(g))
        if (g == Gesture.DROP || g == Gesture.UNDO) { strokes.clear(); return show(context.getString(R.string.pen_erased)) }
        val r = read() ?: return
        if (g == Gesture.SWAP || r.sign == null) show(onGesture(g))
    }

    private fun show(name: String) {
        flash = name; hint = ""
        removeCallbacks(unflash); postDelayed(unflash, 450)
        invalidate()
    }

    // --- Drawing ---

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (strokes.isEmpty()) drawHelp(canvas)
        for (s in strokes) canvas.drawPath(path(s, d), ink)
        if (flash.isNotEmpty()) canvas.drawText(flash, width / 2f, height / 2f, big)
    }

    private fun path(s: Stroke, k: Float, x: Float = 0f, y: Float = 0f) = Path().apply {
        moveTo(x + s[0].x.toFloat() * k, y + s[0].y.toFloat() * k)
        for (p in s) lineTo(x + p.x.toFloat() * k + .1f, y + p.y.toFloat() * k)
    }

    private fun drawHelp(c: Canvas) {
        val col = width / 4f
        HELP.forEachIndexed { i, (what, does, lines) ->
            val x = col * i + col / 2
            for (l in lines) c.drawPath(path(l, d, x - 22 * d, 10 * d), thin)
            small.isFakeBoldText = true; c.drawText(does, x, 74 * d, small)
            small.isFakeBoldText = false; c.drawText(what, x, 92 * d, small)
        }
        c.drawText(hint, width / 2f, height - 14 * d, small)
    }

    private companion object {
        fun l(vararg v: Int): Stroke = v.toList().chunked(2) { (x, y) -> Pt(x.toDouble(), y.toDouble()) }
        val HELP = listOf(
            Triple("Double-tap", "ENTER", listOf(l(15, 24), l(16, 24), l(28, 24), l(29, 24))),
            Triple("Scribble", "DROP", listOf(l(6, 12, 36, 16, 8, 23, 38, 28, 10, 34, 38, 37))),
            Triple("Swipe left", "UNDO", listOf(l(39, 24, 6, 24), l(15, 15, 6, 24, 15, 33))),
            Triple("Swipe up", "SWAP", listOf(l(22, 40, 22, 7), l(13, 16, 22, 7, 31, 16))),
        )
    }
}
