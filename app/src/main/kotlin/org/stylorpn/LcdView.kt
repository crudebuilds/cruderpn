package org.stylorpn

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import org.stylorpn.core.Format
import org.stylorpn.core.Session

/**
 * The display: a status line, as many stack levels as fit, and the command line.
 * Striking out a line with the pen or a finger calls [onStrike] with its level, or 0 for the command line.
 */
@SuppressLint("ViewConstructor")
class LcdView(context: Context, private val onStrike: (Int) -> Unit, private val onPenTap: () -> Unit) : View(context) {
    var session = Session()
        set(v) { field = v; contentDescription = spoken(); invalidate() }
    /** The arrow of a waiting shift key. */
    var shift = ""
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val ink = context.getColor(R.color.lcd_ink)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = resources.getFont(R.font.vt323); color = ink }
    private val fill = Paint().apply { color = ink }
    private val back = context.getColor(R.color.lcd)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.pen); style = Paint.Style.STROKE; strokeWidth = 4 * d; strokeCap = Paint.Cap.ROUND }

    private val status = 26 * d
    // At least four levels, as on the HP, and more when there is room.
    private val rows get() = maxOf(5, ((height - status) / (44 * d)).toInt())
    private val rowH get() = (height - status) / rows
    /** The level just above the command line. More than 1 when the chosen level is further up. */
    private val lowest get() = maxOf(1, session.pointer - (rows - 1) + 1)

    private val strike = ArrayList<FloatArray>()
    private val path = Path()

    init {
        setBackgroundColor(context.getColor(R.color.lcd))
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 12 * d
        val s = session
        val rows = rows; val rowH = rowH; val lowest = lowest
        val size = minOf(rowH * .86f, 44 * d)

        text.textSize = 20 * d
        val base = status - 7 * d
        val left = shift + " ".repeat(shift.length) + if (s.now.stack.isEmpty()) context.getString(R.string.empty_stack) else context.getString(R.string.on_stack, s.now.stack.size)
        canvas.drawText(left, pad, base, text)
        val note = s.message.ifEmpty { s.now.memory.toSortedMap().entries.joinToString("  ") { (k, v) -> "$k=${Format.show(v)}" } }
        val room = width - 2 * pad - text.measureText("$left  ")
        right(canvas, TextUtils.ellipsize(note, text, room, TextUtils.TruncateAt.END).toString(), base)
        canvas.drawRect(0f, status - d, width.toFloat(), status + d, fill)

        for (row in 0 until rows - 1) {
            val level = rows - 2 - row + lowest
            val y = status + row * rowH + rowH / 2
            text.textSize = size
            if (level == s.pointer) { canvas.drawRect(pad / 2, y - rowH / 2, width - pad / 2, y + rowH / 2, fill); text.color = back } else text.color = ink
            canvas.drawText("$level:", pad, middle(y), text)
            val v = s.now.stack.getOrNull(s.now.stack.size - level) ?: continue
            val free = width - 3 * pad - text.measureText("$level:")
            val t = Format.show(v)
            // A long value gets smaller before it gets cut.
            text.textSize = maxOf(size * .55f, minOf(size, size * free / text.measureText(t)))
            right(canvas, TextUtils.ellipsize(t, text, free, TextUtils.TruncateAt.END).toString(), middle(y))
        }

        val y = status + (rows - 1) * rowH + rowH / 2
        text.textSize = size
        text.color = ink
        // Scroll a long line so that the cursor stays in view.
        val t = Format.formula(s.now.line)
        var from = 0
        val room2 = width - 3 * pad
        while (from < s.now.cursor && text.measureText(t, from, s.now.cursor) > room2) from++
        val to = from + text.breakText(t, from, t.length, true, room2, null)
        canvas.drawText(t, from, to, pad, middle(y), text)
        val x = pad + text.measureText(t, from, s.now.cursor)
        if (s.now.cursor == t.length) canvas.drawRect(x + 2 * d, y - size * .34f, x + 2 * d + size * .36f, y + size * .34f, fill)
        else canvas.drawRect(x - d, y - size * .42f, x + d, y + size * .42f, fill)

        path.rewind()
        strike.forEachIndexed { k, (px, py) -> if (k == 0) path.moveTo(px, py) else path.lineTo(px, py) }
        canvas.drawPath(path, pen)
    }

    // --- Striking out a line ---

    @SuppressLint("ClickableViewAccessibility") // The PEN key opens the writing area too, and DROP removes a level.
    override fun onTouchEvent(e: MotionEvent): Boolean {
        super.onTouchEvent(e) // Holding copies level 1.
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { strike.clear(); strike += floatArrayOf(e.x, e.y) }
            MotionEvent.ACTION_MOVE -> if (strike.isNotEmpty()) {
                strike += floatArrayOf(e.x, e.y)
                if (reach() > ViewConfiguration.get(context).scaledTouchSlop) cancelLongPress()
            }
            MotionEvent.ACTION_UP -> if (strike.isNotEmpty()) {
                strike += floatArrayOf(e.x, e.y)
                val quick = e.eventTime - e.downTime < ViewConfiguration.getLongPressTimeout()
                val level = struck()
                val moved = reach() > ViewConfiguration.get(context).scaledTouchSlop
                strike.clear()
                if (level != null) onStrike(level) else if (!moved && quick && e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) onPenTap()
            }
            MotionEvent.ACTION_CANCEL -> strike.clear()
        }
        invalidate()
        return true
    }

    private fun span(i: Int) = strike.maxOf { it[i] } - strike.minOf { it[i] }
    private fun reach() = maxOf(span(0), span(1))

    /** The level that was struck out, 0 for the command line, or null if the stroke wasn't along one line. */
    private fun struck(): Int? {
        if (span(0) < width * .25f || span(1) > rowH * 1.2f) return null
        val y = strike.map { it[1] }.average() - status
        if (y < 0) return null
        val row = (y / rowH).toInt().coerceAtMost(rows - 1)
        return if (row == rows - 1) 0 else rows - 2 - row + lowest
    }

    private fun right(c: Canvas, t: String, y: Float) = c.drawText(t, width - 12 * d - text.measureText(t), y, text)
    private fun middle(y: Float) = y - (text.ascent() + text.descent()) / 2

    private fun spoken(): String {
        val s = session
        val parts = ArrayList<String>()
        if (s.message.isNotEmpty()) parts += s.message
        if (s.pointer > 0) parts += context.getString(R.string.spoken_level, s.pointer, Format.show(s.now.stack[s.now.stack.size - s.pointer]))
        if (s.now.line.isNotEmpty()) parts += context.getString(R.string.spoken_line, Format.formula(s.now.line))
        s.now.stack.takeLast(4).reversed().forEachIndexed { i, v -> parts += context.getString(R.string.spoken_level, i + 1, Format.show(v)) }
        return parts.joinToString(". ").ifEmpty { context.getString(R.string.empty_stack) }
    }
}
