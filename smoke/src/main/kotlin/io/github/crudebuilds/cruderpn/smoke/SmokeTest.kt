package io.github.crudebuilds.cruderpn.smoke

import android.content.Intent
import android.graphics.Point
import android.os.SystemClock
import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * The finished app on a real or emulated phone, used from outside like a person would. It only checks what the faster tests can't:
 * that nothing which is needed was left out of the small build, and that the state survives the end of the process.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    private val phone = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(phone)

    private fun start() {
        phone.context.startActivity(launch())
        see("Enter")
    }

    private fun launch(): Intent {
        val intent = phone.context.packageManager.getLaunchIntentForPackage(APP)
        assertNotNull("$APP isn't installed", intent)
        return intent!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** No goodbye, as when the battery is taken out. */
    private fun kill() = end("am force-stop $APP")

    /** As if it had just been installed. */
    private fun clear() = end("pm clear $APP")

    /** What is opened while Android is still closing the app goes away with it. */
    private fun end(command: String) {
        device.executeShellCommand(command)
        assertTrue("$APP is still there", device.wait(Until.gone(By.pkg(APP)), PATIENCE))
    }

    private fun see(name: String) {
        if (device.wait(Until.hasObject(By.pkg(APP).desc(name)), PATIENCE)) return
        val instead = device.findObjects(By.pkg(APP).desc(Pattern.compile(".+"))).map { it.contentDescription }
        throw AssertionError("$name isn't there. There is $instead")
    }

    /** What is written there, such as on a button. */
    private fun read(text: String): UiObject2 {
        val found = device.wait(Until.findObject(By.pkg(APP).text(text)), PATIENCE)
        assertNotNull("$text isn't there", found)
        return found
    }

    private fun field(): UiObject2 {
        val field = device.wait(Until.findObject(By.pkg(APP).clazz("android.widget.EditText")), PATIENCE)
        assertNotNull("There is no field", field)
        return field
    }

    private fun tap(vararg names: String) {
        for (name in names) middle(name).let { device.click(it.x, it.y) }
    }

    /** Where something is once it stands still. What is tapped while it moves may already be somewhere else. */
    private fun middle(name: String): Point {
        see(name)
        var last: Point? = null
        repeat(50) {
            val place = device.findObject(By.pkg(APP).desc(name))?.visibleCenter
            if (place != null && place == last) return place
            last = place
            SystemClock.sleep(STILL)
        }
        throw AssertionError("$name doesn't stand still")
    }

    /** It takes its time on a slow emulator, and moves the keys when it comes. */
    private fun waitForKeyboard() {
        val end = SystemClock.uptimeMillis() + PATIENCE
        while (phone.uiAutomation.windows.none { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }) {
            assertTrue("The phone's keyboard isn't there", SystemClock.uptimeMillis() < end)
            SystemClock.sleep(STILL)
        }
    }

    /** On an emulator without help from the processor, the first of a kind can hit the time limit that the app has for phones. */
    private fun algebra(key: String, result: String) {
        repeat(3) {
            tap("Functions", "Algebra", key)
            if (device.wait(Until.hasObject(By.pkg(APP).desc(result)), TIME_LIMIT)) return
        }
        see(result)
    }

    @Before
    fun fresh() {
        device.wakeUp()
        clear()
        start()
    }

    @Test
    fun workGoesOnAfterTheProcessWasKilled() {
        tap("3", "4", "2", "Space", "3", "Plus")
        see("345")
        tap("1", "2", "Enter", "Plus")
        see("357")
        kill()
        start()
        see("357")
        tap("Undo")
        see("345")
        kill()
        start()
        tap("Redo")
        see("357")
    }

    @Test
    fun algebraIsInTheSmallBuild() {
        tap("x", "Enter", "2", "Power", "9", "Minus", "Functions", "Algebra", "Solve")
        see("x=3")
        see("x=−3")
        // The others, each on what the one before has left.
        tap("Clear", "x", "Enter", "2", "Power")
        algebra("Integral", "x^3/3")
        algebra("Derivative", "x^2")
        tap("9", "Minus")
        algebra("Factor", "(x−3)(x+3)")
        algebra("Expand", "x^2−9")
        tap("x", "Enter", "3", "Minus", "Divide")
        algebra("Simplify", "x+3")
        tap("Clear", "3", "0", "Functions", "Angles and logarithms", "Sine")
        see("1/2")
    }

    @Test
    fun holdingPlusAddsEverythingUp() {
        tap("1", "Space", "2", "Space", "3", "Enter")
        see("3")
        device.findObject(By.pkg(APP).desc("Plus")).longClick()
        see("6")
        tap("Undo", "Plus")
        see("5")
    }

    /** Holds something, and takes it to another place in few steps, because one that ends slowly is resting there. */
    private fun move(from: Point, to: Point) = device.drag(from.x, from.y, to.x, to.y, 10)

    /** Holds something, takes it to another place and rests there. */
    private fun rest(from: Point, to: Point) = device.swipe(arrayOf(from, from, from, to, to, to), 100)

    @Test
    fun levelsCanBeDraggedAndSelected() {
        // Values that aren't on a key as well.
        tap("1", "1", "Space", "1", "2", "Space", "1", "3", "Enter")
        see("13")
        // Level 3 goes to the bottom, below the middle of level 1.
        move(middle("11"), middle("13").apply { y += device.displayHeight / 80 })
        device.waitForIdle()
        assertTrue("11 is still on top", middle("11").y > middle("13").y)
        // 13 rests over 12, above its middle, and still only goes there.
        rest(middle("13"), middle("12").apply { y -= device.displayHeight / 80 })
        device.waitForIdle()
        assertTrue("13 isn't above 12", middle("13").y < middle("12").y)
        // A tap selects 12 for the keys, although 11 is below.
        tap("12", "Times")
        see("156")
        tap("Delete")
        assertTrue(device.wait(Until.gone(By.pkg(APP).desc("156")), PATIENCE))
        see("11")
    }

    @Test
    fun theFilterFindsAFunction() {
        tap("1", "2", "Functions", "Filter functions")
        field().text = "x^2"
        // The key is above it.
        waitForKeyboard()
        tap("Square")
        see("144")
        tap("Last function: Square")
        see("20736")
    }

    @Test
    fun aMacroIsKept() {
        tap("4", "Macros")
        read("New macro").click()
        // Each only once, because a key that is in the macro has the same name as the one to tap.
        tap("Functions", "Square", "Digits and signs", "Functions", "One over x", "Percent and numbers", "Sum of the stack")
        see("1/16")
        kill()
        start()
        tap("Macros: $MACRO")
        see("1/16")
    }

    @Test
    fun aMacroGetsAName() {
        tap("Macros")
        read("New macro").click()
        tap("Enter")
        // It has none yet.
        read("Macro").click()
        field().text = "Twice"
        device.pressEnter()
        read("Twice")
        read("Done").click()
        see("Macros: Twice")
    }

    @Test
    fun aFaultLeadsToAReport() {
        tap("4", "2", "Enter")
        see("42")
        device.executeShellCommand("am crash $APP")
        read("Something went wrong")
        // It is still there when the app is opened again.
        kill()
        phone.context.startActivity(launch())
        read("Go on").click()
        see("42")
        kill()
        start()
    }

    /**
     * Shares the stack with [Receiver], through Android's own page. That one can open at half its height, with [Receiver] further down,
     * and a tap is lost if its list is just being refreshed.
     */
    private fun share(button: String): Receiver.Received {
        val start = device.wait(Until.findObject(By.text(button)), PATIENCE)
        assertNotNull("$button isn't there", start)
        start.click()
        repeat(12) {
            val target = device.wait(Until.findObject(By.text("Smoke receiver")), PATIENCE / 12)
            if (target != null) target.click() else scrollDown()
            Receiver.received.poll(PATIENCE / 12, TimeUnit.MILLISECONDS)?.let { return it }
        }
        throw AssertionError("Nothing came. There is " + device.findObjects(By.text(Pattern.compile(".+"))).map { it.text })
    }

    /** Slowly, because a fling could go too far. */
    private fun scrollDown() = with(device) { swipe(displayWidth / 2, displayHeight * 3 / 4, displayWidth / 2, displayHeight / 3, 100) }

    @Test
    fun workGoesOnFromWhatWasShared() {
        tap("1", "Space", "3", "Divide")
        see("1/3")
        tap("4", "2", "Enter", "2", "Times", "Share")
        val picture = share("Picture")
        assertTrue("${picture.width} × ${picture.height}", picture.width > 300 && picture.height > 100)
        // The text is shown first, on a page of its own.
        read("Text").click()
        read("Copy")
        val shown = field().text
        val text = share("Share").text!!
        assertEquals(shown, text)
        assertTrue(text, text.endsWith("\n1. 42 × 2 = 84\n\nStack:\n1/3\n84"))

        // As if it was a new day, or another phone.
        clear()
        send(text)
        see("1/3")
        see("84")
        tap("Share")
        see("42 × 2 = 84")
    }

    private fun send(text: String) {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).setPackage(APP)
        phone.context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Drawing, saving and reading it takes the most memory for calls, of which Android has less than a computer. */
    @Test
    fun theDeepestValueIsKept() {
        val deepest = "1/(1+".repeat(DEEPEST) + "x" + ")".repeat(DEEPEST)
        send(deepest)
        see(deepest)
        kill()
        start()
        see(deepest)
        tap("Undo")
        assertTrue(device.wait(Until.gone(By.pkg(APP).desc(deepest)), PATIENCE))
    }

    @Test
    fun licencesAreInTheSmallBuild() {
        tap("Settings")
        repeat(4) { if (!device.hasObject(By.text("About"))) scrollDown() }
        for (name in listOf("About", "Licences", "Activity")) {
            val entry = device.wait(Until.findObject(By.pkg(APP).text(name)), PATIENCE)
            assertNotNull("$name isn't there", entry)
            entry.click()
        }
        assertNotNull(device.wait(Until.findObject(By.pkg(APP).textContains("TERMS AND CONDITIONS FOR USE")), PATIENCE))
    }

    private companion object {
        const val APP = "io.github.crudebuilds.cruderpn.test"

        /** A little more than the app gives Symja. */
        const val TIME_LIMIT = 25_000L

        /** So many fractions inside each other fit into one value. */
        const val DEEPEST = 49

        /** Without a name it is called by its keys. */
        const val MACRO = "Square, One over x, Sum of the stack"

        /** Emulators in a data centre are slow, and Symja has to be loaded. */
        const val PATIENCE = 60_000L

        /** What is at the same place after this time stands still. */
        const val STILL = 200L
    }
}
