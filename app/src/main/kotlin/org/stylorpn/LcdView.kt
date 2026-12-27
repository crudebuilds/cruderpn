package org.stylorpn

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import org.stylorpn.core.Format
import org.stylorpn.core.Session

/** The display: a status line, as many stack levels as fit, and the command line. */
class LcdView(context: Context) : View(context) {
    var session = Session()
        set(v) { field = v; contentDescription = spoken(); invalidate() }

    private val d = resources.displayMetrics.density
    private val ink = context.getColor(R.color.lcd_ink)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = resources.getFont(R.font.vt323); color = ink }
    private val fill = Paint().apply { color = ink }

    init {
        setBackgroundColor(context.getColor(R.color.lcd))
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 12 * d
        val s = session
        val status = 26 * d
        // At least four levels, as on the HP, and more when there is room.
        val rows = maxOf(5, ((height - status) / (44 * d)).toInt())
        val rowH = (height - status) / rows
        val size = minOf(rowH * .86f, 44 * d)

        text.textSize = 20 * d
        val base = status - 7 * d
        canvas.drawText(if (s.now.stack.isEmpty()) context.getString(R.string.empty_stack) else context.getString(R.string.on_stack, s.now.stack.size), pad, base, text)
        val note = s.message.ifEmpty { s.now.memory.toSortedMap().entries.joinToString("  ") { (k, v) -> "$k=${Format.show(v)}" } }
        val room = width - 2 * pad - text.measureText("0000 on stack")
        right(canvas, TextUtils.ellipsize(note, text, room, TextUtils.TruncateAt.END).toString(), base)
        canvas.drawRect(0f, status - d, width.toFloat(), status + d, fill)

        for (row in 0 until rows - 1) {
            val level = rows - 1 - row
            val y = status + row * rowH + rowH / 2
            text.textSize = size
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
        val line = TextUtils.ellipsize(Format.formula(s.now.line), text, width - 3 * pad, TextUtils.TruncateAt.START).toString()
        canvas.drawText(line, pad, middle(y), text)
        val x = pad + text.measureText(line) + 2 * d
        canvas.drawRect(x, y - size * .34f, x + size * .36f, y + size * .34f, fill)
    }

    private fun right(c: Canvas, t: String, y: Float) = c.drawText(t, width - 12 * d - text.measureText(t), y, text)
    private fun middle(y: Float) = y - (text.ascent() + text.descent()) / 2

    private fun spoken(): String {
        val s = session
        val parts = ArrayList<String>()
        if (s.message.isNotEmpty()) parts += s.message
        if (s.now.line.isNotEmpty()) parts += context.getString(R.string.spoken_line, Format.formula(s.now.line))
        s.now.stack.takeLast(4).reversed().forEachIndexed { i, v -> parts += context.getString(R.string.spoken_level, i + 1, Format.show(v)) }
        return parts.joinToString(". ").ifEmpty { context.getString(R.string.empty_stack) }
    }
}
