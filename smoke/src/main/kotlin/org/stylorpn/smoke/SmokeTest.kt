package org.stylorpn.smoke

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The finished app on a real or emulated phone, used from outside like a person would. It only checks what the faster tests can't:
 * that nothing which is needed was left out of the small build, and that the state survives the end of the process.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    private val phone = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(phone)

    private fun start() {
        val intent = phone.context.packageManager.getLaunchIntentForPackage(APP)
        assertNotNull("$APP isn't installed", intent)
        phone.context.startActivity(intent!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        see("Enter")
    }

    /** No goodbye, as when the battery is taken out. */
    private fun kill() {
        device.executeShellCommand("am force-stop $APP")
        assertNotNull(device.wait(Until.gone(By.pkg(APP)), PATIENCE))
    }

    private fun see(name: String) = assertNotNull("$name isn't there", device.wait(Until.findObject(By.pkg(APP).desc(name)), PATIENCE))

    private fun tap(vararg names: String) {
        for (name in names) {
            see(name)
            device.findObject(By.pkg(APP).desc(name)).click()
        }
    }

    @Before
    fun fresh() {
        device.wakeUp()
        device.executeShellCommand("pm clear $APP")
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
        tap("x", "Enter", "2", "Power", "9", "Minus", "Functions", "Solve")
        see("x=3")
        see("x=−3")
    }

    private companion object {
        const val APP = "org.stylorpn.test"

        /** Emulators in a data centre are slow, and Symja has to be loaded. */
        const val PATIENCE = 60_000L
    }
}
