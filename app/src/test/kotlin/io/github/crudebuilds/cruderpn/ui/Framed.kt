package io.github.crudebuilds.cruderpn.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation

/** What is behind the phone in the film and in the pictures for the store. */
internal val BEHIND = "#1C2A6B".toColorInt()

/** The space beside the phone and under it, in dp. */
internal const val SIDE = 16f

/** What is written, how large in dp, and how much of it has faded in yet. */
internal class Words(val text: String, val size: Float = 20f, val seen: Float = 1f)

/**
 * The screen of a phone at the bottom of a picture, with words in the space above it.
 * [inside] draws on the glass, [over] also beyond it, both from the corner of the screen.
 */
internal fun framed(
    screen: Bitmap,
    words: Words,
    width: Int,
    height: Int,
    d: Float,
    inside: Canvas.() -> Unit = {},
    over: Canvas.() -> Unit = {},
): Bitmap {
    val picture = createBitmap(width, height)
    val top = height - screen.height - SIDE * d
    Canvas(picture).apply {
        drawColor(BEHIND)
        val lines = lines(words.text, words.size * d, width, Layout.Alignment.ALIGN_CENTER, words.seen)
        withTranslation(0f, (top - lines.height) / 2) { lines.draw(this) }
        withTranslation((width - screen.width) / 2f, top) {
            val glass = Path().apply {
                addRoundRect(0f, 0f, screen.width.toFloat(), screen.height.toFloat(), 26 * d, 26 * d, Path.Direction.CW)
            }
            withClip(glass) {
                drawBitmap(screen, 0f, 0f, null)
                inside()
            }
            over()
        }
    }
    return picture
}

/** White words in one or more lines, [size] pixels high. */
internal fun lines(text: String, size: Float, width: Int, align: Layout.Alignment, seen: Float = 1f): StaticLayout {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = size
        typeface = Typeface.DEFAULT_BOLD
        alpha = (255 * seen).toInt()
    }
    return StaticLayout.Builder
        .obtain(text, 0, text.length, paint, width)
        .setAlignment(align)
        .setLineSpacing(size / 5, 1f)
        .build()
}
