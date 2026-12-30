package io.github.crudebuilds.cruderpn.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.text.Layout
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.save
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Page
import io.github.crudebuilds.cruderpn.state.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** Makes the pictures for Google Play in build/screens, so that they show what the app really does. docs/store.sh puts them in place. */
@Config(qualifiers = "w360dp-h720dp-350dpi")
class StoreTest : UiTest() {
    @Before
    fun light() = on(Action.Change(state.settings.copy(theme = Theme.LIGHT, phoneColours = false)))

    private fun shot(number: Int, words: String) = save("store-$number", framed(picture(), Words(words, size = 26f), 1080, 1920, d).solid())

    private fun stackOf(vararg values: String) = on(*Array(values.size) { Action.Paste(values[it]) })

    @Test
    fun screenshots() {
        stackOf("3/4", "1/3")
        type(Key.D8, Key.SQRT, Key.D4, Key.D2)
        shot(1, "Fractions and roots\nstay exact")

        type(Key.CANCEL, Key.CLEAR)
        stackOf("19.99", "4.50", "12.80", "7.25")
        on(Action.Hold(Key.SUM))
        assertEquals("44.54", state.preview?.now?.stack?.last()?.let { Format.show(it) })
        shot(2, "Hold + to see\nthe sum of the stack")
        on(Action.LetGo(carryOut = false))

        type(Key.CLEAR)
        stackOf("3/4", "2√3", "18")
        on(Action.Select(2))
        shot(3, "Tap a level,\nand the keys work there")
        on(Action.Select(null))

        type(Key.CLEAR, Key.D4, Key.D5, Key.SIN, Key.D3, Key.D0, Key.SIN)
        assertEquals("√2/2 | 1/2", stack())
        on(Action.ShowGroup(Board.SCIENCE))
        shot(4, "sin 30° is ½,\nnot 0.5")

        type(Key.CLEAR, Key.X, Key.ENTER, Key.D2, Key.POW, Key.D9, Key.SUB, Key.ENTER, Key.FACTOR)
        on(Action.ShowGroup(Board.ALGEBRA))
        shot(5, "Algebra,\nwhen you need it")

        on(Action.SwitchFunctions)
        type(Key.CLEAR)
        stackOf("4.2", "3.5")
        type(Key.MUL, Key.D2, Key.DOT, Key.D2, Key.SUB, Key.D1, Key.D9, Key.PCT_ADD)
        stackOf("1/3", "1/4")
        type(Key.ADD, Key.D2, Key.D7, Key.SQRT)
        on(Action.Open(Page.WORKSHEET))
        shot(6, "See and share\nhow you got there")
        on(Action.Open(Page.CALCULATOR))
        type(Key.CLEAR)
        stackOf("4.5")
        on(Action.NewMacro, Action.NameMacro("Triple"))
        on(Action.Record(Key.DUP), Action.Record(Key.DUP), Action.Record(Key.SUM))
        shot(7, "Macros for what\nyou do every day")

        on(Action.Open(Page.CALCULATOR))
        type(Key.CLEAR)
        stackOf("1/3", "-2√2", "1.5")
        on(Action.Change(state.settings.copy(theme = Theme.DARK)))
        shot(8, "Light or dark,\nand no internet access")
    }

    @Test
    fun icon() {
        val icon = ui.activity.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        // Google Play rounds the corners itself. Of the 108 dp of each layer it should get the 72 in the middle.
        val picture = createBitmap(ICON, ICON)
        Canvas(picture).apply {
            icon.background.drawAcross(this, 0, 0, ICON)
            icon.foreground.drawAcross(this, 0, 0, ICON)
        }
        save("store-icon", picture)

        val banner = createBitmap(1024, 500)
        Canvas(banner).apply {
            drawColor(BEHIND)
            icon.foreground.drawAcross(this, 610, 50, 400)
            val name = lines("CrudeRPN", 88f, 600, Layout.Alignment.ALIGN_NORMAL)
            val what = lines("The RPN calculator that\nkeeps fractions exact", 38f, 600, Layout.Alignment.ALIGN_NORMAL)
            withTranslation(72f, (height - name.height - what.height - 16) / 2f) {
                name.draw(this)
                translate(0f, name.height + 16f)
                what.draw(this)
            }
        }
        save("store-banner", banner.solid())
    }

    @Test
    fun wordsFit() {
        val longest = mapOf("title" to 30, "short_description" to 80, "full_description" to 4000)
        for ((name, most) in longest) {
            val text = File("../fastlane/metadata/android/en-US/$name.txt").readText().trim()
            assertTrue("$name has ${text.length} characters", text.length in 1..most)
        }
    }

    /** The middle 72 of 108 dp fill a square of this [size]. */
    private fun Drawable.drawAcross(canvas: Canvas, x: Int, y: Int, size: Int) {
        val rim = size / 4
        setBounds(x - rim, y - rim, x + size + rim, y + size + rim)
        draw(canvas)
    }

    /** Google Play takes no see-through screenshots. */
    private fun Bitmap.solid() = apply { setHasAlpha(false) }

    private companion object {
        const val ICON = 512
    }
}
