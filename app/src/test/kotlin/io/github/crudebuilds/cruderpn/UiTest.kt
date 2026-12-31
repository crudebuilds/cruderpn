package io.github.crudebuilds.cruderpn

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.DragEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.datastore.dataStoreFile
import androidx.test.platform.app.InstrumentationRegistry
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.FileStorage
import io.github.crudebuilds.cruderpn.state.Page
import io.github.crudebuilds.cruderpn.state.SavedSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import java.io.File

/** The Android versions that are tested: the newest one, and the oldest one that the app supports. */
const val NEWEST = 37
const val OLDEST = 29

const val PHONE = "w411dp-h891dp-xhdpi"
const val PHONE_AT_NIGHT = "w411dp-h891dp-night-xhdpi"

internal fun save(name: String, b: Bitmap) {
    File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

/** The whole app on a simulated phone, with fingers, a pen and drags. Pictures of it end up in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [NEWEST], qualifiers = PHONE)
abstract class UiTest {
    @get:Rule
    val ui = createAndroidComposeRule<MainActivity>()

    protected val model get() = ui.activity.model
    protected val state get() = model.state.value
    protected val drag get() = ui.activity.drag

    /** So many pixels are one dp. */
    protected val d get() = ui.activity.resources.displayMetrics.density

    @Before
    fun started() = settle()

    /** Waits until everything has been loaded, worked out and drawn. */
    protected fun settle() {
        ui.waitUntil(30_000) { state.page != Page.LOADING && !state.busy }
        ui.waitForIdle()
    }

    /** Waits for the file, and checks that it holds all there is to keep. */
    protected fun checkSaved() {
        val file = ui.activity.dataStoreFile(FileStorage.FILE)
        ui.waitUntil(10_000) { file.exists() && SavedSerializer.decode(file.readText()) == state.saved }
    }

    // --- What there is ---

    /** What the app that was picked gets. */
    @Suppress("DEPRECATION") // The replacement needs Android 13.
    protected fun handedOver(): Intent {
        var chooser: Intent? = null
        ui.waitUntil(10_000) { shadowOf(ui.activity).nextStartedActivity?.also { chooser = it } != null }
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        assertEquals(listOf(ui.activity.componentName), chooser.getParcelableArrayExtra(Intent.EXTRA_EXCLUDE_COMPONENTS)!!.toList())
        return chooser.getParcelableExtra(Intent.EXTRA_INTENT)!!
    }

    protected fun receive(text: String) {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        ui.runOnUiThread { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(ui.activity, intent) }
        settle()
    }

    protected fun stack() = state.session.now.stack.joinToString(" | ") { Format.show(it).replace('−', '-').replace('×', '*') }

    protected fun line() = state.session.now.entry.text

    protected fun box(tag: String): Rect = ui.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    // --- Fingers ---

    protected fun on(vararg actions: Action) {
        for (a in actions) {
            ui.runOnUiThread { model.on(a) }
            settle()
        }
    }

    /** Presses keys without looking for them on the screen. */
    protected fun type(vararg keys: Key) = on(*Array(keys.size) { Action.Press(keys[it]) })

    protected fun key(k: Key): SemanticsNodeInteraction = ui.onNodeWithTag("key $k")

    /** Taps keys on the screen. */
    protected fun tap(vararg keys: Key) {
        for (k in keys) {
            key(k).performClick()
            settle()
        }
    }

    protected fun tapTag(tag: String) = ui.onNodeWithTag(tag).tapIt()

    protected fun tapText(text: String) = ui.onNodeWithText(text).tapIt()

    protected fun tapNamed(description: String) = ui.onNodeWithContentDescription(description).tapIt()

    private fun SemanticsNodeInteraction.tapIt() {
        performClick()
        settle()
    }

    // --- Pen ---

    protected fun touch(start: Long, action: Int, at: Offset, tool: Int): MotionEvent {
        val pointer = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = tool
        }
        val place = MotionEvent.PointerCoords().apply {
            x = at.x
            y = at.y
            pressure = 1f
            size = 1f
        }
        val now = SystemClock.uptimeMillis()
        return MotionEvent.obtain(start, now, action, 1, arrayOf(pointer), arrayOf(place), 0, 0, 1f, 1f, 0, 0, 0, 0)
    }

    /** One stroke through these points, in dp from the corner of [tag]. Calls [halfway] while the pen is still down. */
    protected fun pen(tag: String, vararg at: Int, tool: Int = MotionEvent.TOOL_TYPE_STYLUS, halfway: (() -> Unit)? = null) {
        val corner = box(tag).topLeft
        val points = at.toList().chunked(2) { (x, y) -> Offset(corner.x + x * d, corner.y + y * d) }
        val path = listOf(points[0]) + points.zipWithNext().flatMap { (a, b) -> (1..10).map { a + (b - a) * (it / 10f) } }
        val start = SystemClock.uptimeMillis()

        fun send(action: Int, p: Offset) =
            ui.runOnUiThread { ui.activity.window.decorView.dispatchTouchEvent(touch(start, action, p, tool)) }
        send(MotionEvent.ACTION_DOWN, path[0])
        for (p in path.drop(1)) {
            SystemClock.sleep(4)
            send(MotionEvent.ACTION_MOVE, p)
        }
        halfway?.let {
            ui.waitForIdle()
            it()
        }
        send(MotionEvent.ACTION_UP, path.last())
        SystemClock.sleep(60)
    }

    /** A stroke on an item, in dp from its middle. */
    protected fun stroke(tag: String, vararg by: Int, tool: Int = MotionEvent.TOOL_TYPE_STYLUS, halfway: (() -> Unit)? = null) {
        val item = box(tag)
        val x = (item.width / 2 / d).toInt()
        val y = (item.height / 2 / d).toInt()
        pen(tag, *IntArray(by.size) { by[it] + if (it % 2 == 0) x else y }, tool = tool, halfway = halfway)
        settle()
    }

    /** The pen rests for so many milliseconds. */
    protected fun rest(ms: Long = 1300) {
        ui.mainClock.advanceTimeBy(ms)
        settle()
    }

    /** As if the phone's keyboard was open, so many dp high. */
    protected fun keyboard(height: Int) {
        val insets = WindowInsetsCompat
            .Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (height * d).toInt()))
            .setVisible(WindowInsetsCompat.Type.ime(), true)
            .build()
        ui.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(ui.activity.window.decorView, insets) }
        settle()
    }

    // --- Drag and drop ---

    protected fun send(action: Int, at: Offset, clip: ClipData) = ui.runOnUiThread {
        val e = ReflectionHelpers.callConstructor(DragEvent::class.java)
        val fields = mapOf(
            "mAction" to action,
            "mX" to at.x,
            "mY" to at.y,
            "mClipData" to clip,
            "mClipDescription" to clip.description,
        )
        for ((name, value) in fields) ReflectionHelpers.setField(e, name, value)
        ui.activity.window.decorView.dispatchDragEvent(e)
    }

    /** Lets go of something at a point. Null stands for text from another app. Calls [look] just before. */
    protected fun drop(what: Dragged?, at: Offset, text: String = "", look: (() -> Unit)? = null) {
        val clip = ClipData.newPlainText("", text)
        ui.runOnUiThread { drag.dragged = what }
        send(DragEvent.ACTION_DRAG_STARTED, at, clip)
        send(DragEvent.ACTION_DRAG_LOCATION, at, clip)
        ui.waitForIdle()
        look?.invoke()
        send(DragEvent.ACTION_DROP, at, clip)
        send(DragEvent.ACTION_DRAG_ENDED, at, clip)
        settle()
        assertEquals(null, drag.dragged)
    }

    /** The middle, or an edge, of a level; [x] says how far to the right. */
    protected fun level(n: Int, x: Float = .5f, y: Float = .5f): Offset {
        val stack = box("stack")
        val row = box("row$n")
        return Offset(stack.left + stack.width * x, row.top + row.height * y)
    }

    // --- Pictures ---

    protected fun picture(): Bitmap {
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        return Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { ui.runOnUiThread { v.draw(Canvas(it)) } }
    }

    protected fun draw(name: String) = save(name, picture())

    /** A picture of an open menu, which is a window of its own. */
    protected fun drawMenu(name: String) {
        ui.waitForIdle()
        val menu = (ui.onNodeWithTag("menu").fetchSemanticsNode().root as ViewRootForTest).view.rootView
        val b = Bitmap.createBitmap(menu.width, menu.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { menu.draw(Canvas(b)) }
        save(name, b)
    }

    /** Takes a picture and checks that every key is on the screen and large enough to hit. */
    protected fun shoot(name: String) {
        draw(name)
        val screen = ui.activity.window.decorView
        for (k in state.settings.layout[state.board]) {
            val r = ui.onAllNodesWithTag("key $k").fetchSemanticsNodes().first().boundsInRoot
            val inside = r.left >= 0 && r.top >= 0 && r.right <= screen.width && r.bottom <= screen.height
            assertTrue("$name $k $r", inside && r.width / d >= 44 && r.height / d >= 36)
        }
    }

    // --- Examples ---

    protected fun fill() {
        type(Key.CANCEL, Key.CLEAR, Key.D1, Key.ENTER, Key.D2, Key.ENTER, Key.D3, Key.ENTER, Key.D4, Key.ENTER)
        assertEquals("1 | 2 | 3 | 4", stack())
    }

    /** One of everything. */
    protected fun example() {
        for (text in listOf("1/3", "√(x+1)", "1/27", "19.99", "2√2", "(1+√5)/2")) on(Action.Paste(text))
        on(Action.Store('A', 3))
        type(Key.D4, Key.D2)
        assertEquals("1/3 | √(x+1) | 1/27 | 19.99 | 2√2 | (1+√5)/2", stack())
    }
}
