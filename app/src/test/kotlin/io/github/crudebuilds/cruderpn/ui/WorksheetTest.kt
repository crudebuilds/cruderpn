package io.github.crudebuilds.cruderpn.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.crudebuilds.cruderpn.NEWEST
import io.github.crudebuilds.cruderpn.OLDEST
import io.github.crudebuilds.cruderpn.PHONE_AT_NIGHT
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers
import java.io.File

/** Sharing the stack, up to what the other app gets. */
class WorksheetTest : UiTest() {
    /** It remembers its folders for as long as the process lives, but here each test has its own. */
    @Before
    fun forgetFolders() = ReflectionHelpers.getStaticField<MutableMap<*, *>>(FileProvider::class.java, "sCache").clear()

    /** What the app that was picked gets. */
    @Suppress("DEPRECATION") // The replacement needs Android 13.
    private fun sent(button: String): Intent {
        tapText(button)
        // The sheet is photographed when it is drawn, which simulated old phones don't do by themselves.
        picture()
        var chooser: Intent? = null
        ui.waitUntil(10_000) { shadowOf(ui.activity).nextStartedActivity?.also { chooser = it } != null }
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        assertEquals(listOf(ui.activity.componentName), chooser.getParcelableArrayExtra(Intent.EXTRA_EXCLUDE_COMPONENTS)!!.toList())
        return chooser.getParcelableExtra(Intent.EXTRA_INTENT)!!
    }

    @Suppress("DEPRECATION")
    private fun sharedPicture(name: String): Bitmap {
        val send = sent("As a picture")
        assertEquals("image/png", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val bytes = ui.activity.contentResolver
            .openInputStream(
                send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!,
            )!!
            .use { it.readBytes() }
        File("build/screens").apply { mkdirs() }.resolve("$name.png").writeBytes(bytes)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private fun receive(text: String) {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        ui.runOnUiThread { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(ui.activity, intent) }
        settle()
    }

    private fun Bitmap.part(top: Float, bottom: Float) =
        ((height * top).toInt() until (height * bottom).toInt()).flatMap { y -> (0 until width).map { x -> getPixel(x, y) } }

    private fun assertOnPaper(p: Bitmap) {
        // White at the edge, and something dark in the upper and in the lower half.
        assertEquals(Color.WHITE, p.getPixel(2, 2))
        assertEquals(Color.WHITE, p.getPixel(p.width - 3, p.height - 3))
        for (half in listOf(p.part(0f, .5f), p.part(.5f, 1f))) assertTrue(half.any { Color.luminance(it) < .1f })
    }

    @Spec("SHARE-1", "SHARE-2", "GEN-3")
    @Test
    fun sharesAPicture() {
        example()
        on(Action.Paste("-5/2"))
        tapNamed("Share")
        ui.onNodeWithTag("title field").performTextInput("Shelf for the kitchen ")
        settle()
        draw("worksheet")
        assertOnPaper(sharedPicture("shared"))
        // The stack is as it was, and it can be shared again.
        assertEquals(8, state.session.now.stack.size)
        assertEquals("Shelf for the kitchen", sent("As a picture").getStringExtra(Intent.EXTRA_SUBJECT))
        tapNamed("Back")
        assertEquals(Page.CALCULATOR, state.page)
    }

    @Spec("SHARE-4", "SHARE-5")
    @Test
    fun workGoesOnFromSharedText() {
        example()
        for (text in listOf("-5/2", "x=(-b+√(b^2-4a*c))/(2a)", "1.5E30", "-0.1")) on(Action.Paste(text))
        val before = stack()
        tapNamed("Share")
        val send = sent("As text")
        assertEquals("text/plain", send.type)
        val text = send.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(text, text.startsWith("1/3\n√(x+1)\n1/27\n19.99\n2√2\n(1+√5)/2\n42\n-5/2\n"))
        tapNamed("Back")
        on(Action.Press(Key.CLEAR))
        assertEquals("", stack())

        // It comes in from any page, below what is there, and goes away in one step.
        type(Key.D7, Key.ENTER)
        on(Action.Open(Page.SETTINGS))
        receive(text)
        assertEquals(Page.CALCULATOR, state.page)
        assertEquals("7 | $before", stack())
        on(Action.Press(Key.UNDO))
        assertEquals("7", stack())
        receive("hello, world!")
        assertEquals("7", stack())
        assertNotNull(state.session.error)
    }

    @Spec("SHARE-1", "SHARE-2")
    @Test
    @Config(sdk = [OLDEST, NEWEST], qualifiers = PHONE_AT_NIGHT)
    fun aLongStackIsAllOnTheSheet() {
        for (i in 1..60) on(Action.Paste("$i/7"))
        tapNamed("Share")
        val p = sharedPicture("sharedlong")
        assertOnPaper(p)
        assertTrue("${p.width} × ${p.height}", p.height > 6 * p.width && p.width * p.height <= 24_000_000)
    }

    @Spec("SHARE-3")
    @Test
    fun wideValuesBecomeSmaller() {
        on(Action.Paste((1..14).joinToString("+") { "$it*x^$it" }), Action.Paste("7"))
        tapNamed("Share")
        val p = sharedPicture("sharedwide")
        val right = p.width - (20 * d).toInt()
        for (y in 0 until p.height) for (x in right until p.width) assertEquals(Color.WHITE, p.getPixel(x, y))
    }

    @Spec("SHARE-1")
    @Test
    fun aFullPhoneIsNoFault() {
        on(Action.Paste("1/3"))
        tapNamed("Share")
        // Where the folder should be, there is no place for one.
        ui.activity.cacheDir.apply { mkdirs() }.resolve("shared").writeText("")
        tapText("As a picture")
        picture()
        ui.waitUntil(10_000) { ShadowToast.getTextOfLatestToast() != null }
        assertTrue("no space" in ShadowToast.getTextOfLatestToast())
        assertNull(shadowOf(ui.activity).nextStartedActivity)
    }

    @Spec("SHARE-1")
    @Test
    fun thereHasToBeSomethingToShare() {
        ui.onNodeWithContentDescription("Share").assertIsNotEnabled()
    }
}
