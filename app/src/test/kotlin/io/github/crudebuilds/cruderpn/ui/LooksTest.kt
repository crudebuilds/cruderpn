package io.github.crudebuilds.cruderpn.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.graphics.ColorUtils
import io.github.crudebuilds.cruderpn.NEWEST
import io.github.crudebuilds.cruderpn.OLDEST
import io.github.crudebuilds.cruderpn.PHONE
import io.github.crudebuilds.cruderpn.PHONE_AT_NIGHT
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.KeyLayout
import io.github.crudebuilds.cruderpn.state.Menu
import io.github.crudebuilds.cruderpn.state.Page
import io.github.crudebuilds.cruderpn.state.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** What it looks like on all kinds of screens. */
class LooksTest : UiTest() {
    @Spec("SHOW-1", "SHOW-3")
    @Test
    fun phone() {
        example()
        shoot("phone")
        on(Action.SwitchFunctions)
        shoot("functions")
    }

    @Spec("SHOW-2")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [NEWEST])
    fun night() {
        example()
        shoot("night")
    }

    @Spec("SHOW-2", "GEN-6")
    @Test
    @Config(qualifiers = PHONE, sdk = [OLDEST])
    fun ownColours() {
        example()
        shoot("own")
        drop(Dragged.Level(1), level(3)) { shoot("move") }
    }

    @Spec("SHOW-2")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [OLDEST])
    fun ownColoursAtNight() {
        example()
        shoot("ownnight")
    }

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi", sdk = [NEWEST])
    fun smallPhone() {
        example()
        shoot("small")
        modern()
        shoot("smallmodern")
    }

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi", sdk = [NEWEST])
    fun landscape() {
        example()
        shoot("landscape")
        modern()
        shoot("landscapemodern")
    }

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi", sdk = [NEWEST])
    fun tablet() {
        example()
        shoot("tablet")
    }

    @Spec("SHOW-3")
    @Test
    fun empty() {
        shoot("empty")
    }

    @Spec("GEN-1")
    @Test
    fun stackAboveKeys() {
        fill()
        for (k in state.settings.layout[state.board]) {
            assertTrue(box("stack").bottom <= box("key $k").top)
        }
    }

    private fun modern() = on(Action.Change(state.settings.copy(layout = KeyLayout(Board.MODERN))))

    @Spec("SHOW-4")
    @Test
    fun negativesAreSlightlyRed() = checkNegatives("negatives")

    @Spec("SHOW-4")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [NEWEST])
    fun negativesAreSlightlyRedAtNight() = checkNegatives("negativesnight")

    @Spec("SHOW-4")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [OLDEST])
    fun negativesAreSlightlyRedInOwnColours() = checkNegatives("negativesown")

    private fun checkNegatives(name: String) {
        for (text in listOf("-1/3", "42", "1-√5", "x=-3", "-19.99")) on(Action.Paste(text))
        settle()
        draw(name)
        assertEquals(listOf(true, false, true, false, true), (5 downTo 1).map(::isTinted))
        on(Action.Change(state.settings.copy(redNegatives = false)))
        assertEquals(List(5) { false }, (5 downTo 1).map(::isTinted))
    }

    /** Whether any point of a level's value is clearly more red than green and blue. */
    private fun isTinted(level: Int): Boolean {
        return points("level$level").any { Color.red(it) - maxOf(Color.green(it), Color.blue(it)) > 30 }
    }

    @Spec("SEL-1", "SHOW-2")
    @Test
    fun aChosenLevelStandsOut() = checkChosen("chosen")

    @Spec("SEL-1", "SHOW-2")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [NEWEST])
    fun aChosenLevelStandsOutAtNight() = checkChosen("chosennight")

    @Spec("SEL-1", "SHOW-2")
    @Test
    @Config(qualifiers = PHONE, sdk = [OLDEST])
    fun aChosenLevelStandsOutInOwnColours() = checkChosen("chosenown")

    @Spec("SEL-1", "SHOW-2")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [OLDEST])
    fun aChosenLevelStandsOutInOwnColoursAtNight() = checkChosen("chosenownnight")

    @Spec("SEL-1", "SHOW-2", "SHOW-4")
    @Test
    fun theOilFieldHasItsOwnColoursAndIsAsEasyToRead() {
        val phone = picture().getPixel(5, 5)
        on(Action.Change(state.settings.copy(theme = Theme.OIL_FIELD)))
        rest(400)
        assertNotEquals(phone, picture().getPixel(5, 5))
        checkChosen("oil")
        // −19.99 is red, 1/3 isn't.
        assertEquals(listOf(true, false), listOf(2, 3).map(::isTinted))
        // Its keys, and what they say while one is held.
        type(Key.D5)
        for (key in listOf(Key.ENTER, Key.ADD, Key.D7, Key.CLEAR, Key.SQRT)) {
            val face = points("key $key")
            val back = box("key $key").run { picture().getPixel(center.x.toInt(), (bottom - 6 * d).toInt()) }
            val best = face.maxOf { ColorUtils.calculateContrast(it, back) }
            assertTrue("$key: $best", best > READABLE)
        }
        on(Action.Hold(Key.SUM))
        draw("oilsum")
        on(Action.LetGo(carryOut = false), Action.Open(Page.SETTINGS))
        draw("oilsettings")
    }

    private fun checkChosen(name: String) {
        for (text in listOf("42", "1/3", "-19.99", "7")) on(Action.Paste(text))
        // One that is black or white, and a red one.
        for (level in 2..3) {
            on(Action.Select(null))
            rest(400)
            val plain = back(level)
            on(Action.Select(level))
            rest(400)
            draw("$name$level")
            val chosen = back(level)
            assertEquals(listOf(plain, plain), listOf(1, 4).map(::back))
            assertTrue("mark", ColorUtils.calculateContrast(chosen, plain) > 1.1)
            for (part in listOf("number", "level")) {
                val best = points("$part$level").maxOf { ColorUtils.calculateContrast(it, chosen) }
                assertTrue("$part$level: $best", best > READABLE)
            }
        }
    }

    /** The colour behind a level. */
    private fun back(level: Int): Int = box("row$level").run { picture().getPixel(right.toInt() - 40, top.toInt() + 8) }

    private fun points(tag: String): Set<Int> {
        val r = box(tag)
        val part = Bitmap.createBitmap(picture(), r.left.toInt(), r.top.toInt(), r.width.toInt(), r.height.toInt())
        return IntArray(part.width * part.height).also { part.getPixels(it, 0, part.width, 0, 0, part.width, part.height) }.toSet()
    }

    @Spec("SHOW-5")
    @Test
    fun aBarShowsThatThereIsMore() {
        fill()
        assertEquals(null, stackBar())
        for (i in 5..12) on(Action.Paste("$i"))
        draw("bar")
        val stack = box("stack")
        // At the bottom, where level 1 is.
        val bar = stackBar()!!
        assertTrue("$bar $stack", bar.last > stack.bottom - 12 * d && bar.first > stack.top + stack.height / 4)
        for (i in 1..12) on(Action.NewMacro, *Array(3) { Action.Record(Key.DUP) }, Action.Open(Page.CALCULATOR))
        on(Action.Show(Menu.Macros))
        drawMenu("manymacros")
    }

    /** From where to where something is drawn along the right edge of the stack. */
    private fun stackBar(): IntRange? {
        val r = box("stack")
        val b = picture()
        val x = (r.left.toInt() until r.right.toInt()).toList().takeLast((8 * d).toInt())
        val back = b.getPixel(r.right.toInt() - 1, r.bottom.toInt() - 1)
        val rows = (r.top.toInt() until r.bottom.toInt()).filter { y -> x.any { b.getPixel(it, y) != back } }
        return if (rows.isEmpty()) null else rows.first()..rows.last()
    }
}

/** The contrast that text needs, by the common rule for accessibility (WCAG AA). */
private const val READABLE = 4.5
