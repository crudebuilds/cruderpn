package io.github.crudebuilds.cruderpn.ui

import android.content.ClipData
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.DragEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withClip
import androidx.core.graphics.withRotation
import androidx.core.graphics.withTranslation
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Theme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/**
 * Plays the film at the top of the README, so that it always shows what the app really does. docs/film.sh makes the file, with the
 * pictures that are kept on the way.
 */
@Config(qualifiers = "w360dp-h720dp-xhdpi")
class FilmTest : UiTest() {
    private val keep = System.getProperty("film").toBoolean()
    private var pictures = 0

    /** What is written above the phone, and for how long. */
    private var words = ""
    private var since = 0L

    // The finger or the pen, on the screen of the phone.
    private var at = Offset.Zero
    private var down = 0L
    private var tool = MotionEvent.TOOL_TYPE_FINGER

    /** What Android draws at the finger during a drag. */
    private var carried: Bitmap? = null

    @Before
    fun time() {
        on(Action.Change(state.settings.copy(theme = Theme.LIGHT, phoneColours = false)))
        ui.mainClock.autoAdvance = false
        at = Offset(ui.activity.window.decorView.width / 2f, ui.activity.window.decorView.height * .9f)
    }

    @Test
    fun film() {
        say("CrudeRPN\nThe stack on top, the keys below")
        play(1600)

        say("1 Enter 3 ÷\nA third stays a third")
        press(Key.D1, Key.ENTER, Key.D3, Key.DIV)
        play(900)

        say("Roots stay exact, too")
        press(Key.D8, Key.SQRT)
        play(900)
        say("… and one key shows the decimal")
        press(Key.APPROX)
        play(900)
        press(Key.APPROX)
        play(500)

        say("Hold + to see the sum of the stack")
        press(Key.D5, Key.ENTER)
        go(middle("key ${Key.ADD}"))
        touch(MotionEvent.ACTION_DOWN)
        play(2200)
        touch(MotionEvent.ACTION_UP)
        play(1100)
        press(ui.onNodeWithContentDescription("Undo").fetchSemanticsNode().boundsInRoot.center)
        play(400)

        say("Tap a level, and the keys work there")
        press("row2")
        play(400)
        press(Key.NEG)
        play(900)
        press("row2")
        assertEquals("1/3 | -2√2 | 5", stack())

        say("Move it with a finger or a pen")
        tool = MotionEvent.TOOL_TYPE_STYLUS
        drag(1, above = 3)
        play(900)
        assertEquals("5 | 1/3 | -2√2", stack())

        say("The pen also crosses out")
        crossOut(2)
        play(900)
        assertEquals("5 | -2√2", stack())

        say("30 sin is ½")
        tool = MotionEvent.TOOL_TYPE_FINGER
        press(Key.D3, Key.D0)
        press("functions")
        press(Key.SIN)
        play(900)
        assertEquals("5 | -2√2 | 1/2", stack())

        say("And algebra, when you need it")
        press(Key.CLEAR, Key.X, Key.ENTER, Key.D2, Key.POW, Key.D9, Key.SUB)
        play(300)
        press("functions")
        press("group ALGEBRA")
        press(Key.FACTOR)
        play(1200)
        assertEquals("(x-3)(x+3)", stack())

        say("Light or dark\nFree, without ads or internet access")
        ui.runOnUiThread { model.on(Action.Change(state.settings.copy(theme = Theme.DARK))) }
        play(2600)
    }

    // --- What happens ---

    private fun say(what: String) {
        words = what
        since = SystemClock.uptimeMillis()
    }

    private fun play(milliseconds: Int) = repeat(milliseconds / STEP) {
        SystemClock.sleep(STEP.toLong())
        shadowOf(Looper.getMainLooper()).idle()
        ui.mainClock.advanceTimeBy(STEP.toLong())
        // What takes the computer time takes none in the film.
        ui.waitUntil(30_000) {
            shadowOf(Looper.getMainLooper()).idle()
            !state.busy
        }
        if (keep) keepPicture()
    }

    /** Gets there quickly, and slows down at the end. */
    private fun go(to: Offset, milliseconds: Int = 280, each: () -> Unit = {}) {
        val from = at
        val steps = milliseconds / STEP
        for (i in 1..steps) {
            val left = 1 - i / steps.toFloat()
            at = to + (from - to) * (left * left)
            each()
            play(STEP)
        }
    }

    private fun touch(action: Int) {
        if (action == MotionEvent.ACTION_DOWN) down = SystemClock.uptimeMillis()
        val event = touch(down, action, at, tool)
        ui.runOnUiThread { ui.activity.window.decorView.dispatchTouchEvent(event) }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) down = 0
    }

    private fun middle(tag: String) = box(tag).center

    private fun press(vararg keys: Key) = keys.forEach { press("key $it") }

    private fun press(tag: String) = press(middle(tag))

    private fun press(place: Offset) {
        go(place)
        touch(MotionEvent.ACTION_DOWN)
        play(120)
        touch(MotionEvent.ACTION_UP)
        play(120)
    }

    /** Takes a level to the place above another one, as Android's own drag. */
    private fun drag(level: Int, above: Int) {
        go(middle("row$level"), 400)
        val row = box("row$level")
        val picture = picture()
        val clip = ClipData.newPlainText("", "")
        touch(MotionEvent.ACTION_DOWN)
        go(at - Offset(0f, 24 * d), 240) { touch(MotionEvent.ACTION_MOVE) }
        assertEquals(Dragged.Level(level), drag.dragged)
        touch(MotionEvent.ACTION_CANCEL)
        carried = Bitmap.createBitmap(picture, row.left.toInt(), row.top.toInt(), row.width.toInt(), row.height.toInt())
        send(DragEvent.ACTION_DRAG_STARTED, at, clip)
        go(Offset(at.x, box("row$above").top - 8 * d), 1100) { send(DragEvent.ACTION_DRAG_LOCATION, at, clip) }
        // Resting for half a second on another level would combine the two.
        play(360)
        carried = null
        send(DragEvent.ACTION_DROP, at, clip)
        send(DragEvent.ACTION_DRAG_ENDED, at, clip)
    }

    private fun crossOut(level: Int) {
        val row = box("row$level")
        go(Offset(row.right - 130 * d, row.center.y + 6 * d), 400)
        touch(MotionEvent.ACTION_DOWN)
        go(Offset(row.right - 14 * d, row.center.y - 6 * d), 500) { touch(MotionEvent.ACTION_MOVE) }
        play(160)
        touch(MotionEvent.ACTION_UP)
    }

    // --- Pictures ---

    private fun keepPicture() {
        val screen = picture()
        val picture = createBitmap(screen.width + (2 * SIDE * d).toInt(), screen.height + ((TOP + SIDE) * d).toInt())
        Canvas(picture).apply {
            drawColor(BEHIND)
            val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20 * d
                typeface = Typeface.DEFAULT_BOLD
                alpha = (255 * ((SystemClock.uptimeMillis() - since) / 300f).coerceAtMost(1f)).toInt()
            }
            val lines = StaticLayout.Builder
                .obtain(words, 0, words.length, text, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(4 * d, 1f)
                .build()
            withTranslation(0f, (TOP * d - lines.height) / 2) { lines.draw(this) }
            withTranslation(SIDE * d, TOP * d) {
                val glass = Path().apply {
                    addRoundRect(0f, 0f, screen.width.toFloat(), screen.height.toFloat(), 26 * d, 26 * d, Path.Direction.CW)
                }
                withClip(glass) {
                    drawBitmap(screen, 0f, 0f, null)
                    carried?.let { drawBitmap(it, at.x - it.width / 2, at.y - it.height / 2, CARRIED) }
                }
                if (tool == MotionEvent.TOOL_TYPE_STYLUS) drawPen() else drawFinger()
            }
        }
        val folder = File("build/film").apply { mkdirs() }
        folder.resolve("%05d.png".format(pictures++)).outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun Canvas.drawFinger() {
        val touches = down != 0L
        val size = (if (touches) 15 else 18) * d
        drawCircle(at.x, at.y, size, fill(if (touches) "#99182040" else "#55182040"))
        drawCircle(at.x, at.y, size, line("#CCFFFFFF", 1.5f))
    }

    /** Its tip is where it writes. */
    private fun Canvas.drawPen() = withRotation(140f, at.x, at.y) {
        val lift = if (down != 0L || carried != null) 0f else 7 * d
        withTranslation(at.x, at.y - lift) {
            val tip = Path().apply {
                lineTo(-5 * d, -15 * d)
                lineTo(5 * d, -15 * d)
                close()
            }
            drawPath(tip, fill("#FFE8EAF4"))
            drawRoundRect(-5 * d, -120 * d, 5 * d, -14 * d, 3 * d, 3 * d, fill("#FF182040"))
            drawRoundRect(-5 * d, -120 * d, 5 * d, -14 * d, 3 * d, 3 * d, line("#CCFFFFFF", 1f))
        }
    }

    private fun fill(colour: String) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour.toColorInt() }

    private fun line(colour: String, width: Float) = fill(colour).apply {
        style = Paint.Style.STROKE
        strokeWidth = width * d
    }

    private companion object {
        /** Milliseconds from one picture to the next. */
        const val STEP = 40

        // Around the phone, in dp.
        const val TOP = 84f
        const val SIDE = 16f
        val BEHIND = "#1C2A6B".toColorInt()

        /** As Android does, a little see-through, and without the light background of the item. */
        val CARRIED = Paint().apply {
            blendMode = BlendMode.DARKEN
            alpha = 180
        }
    }
}
