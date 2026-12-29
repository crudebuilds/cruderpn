package io.github.crudebuilds.cruderpn

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import io.github.crudebuilds.cruderpn.core.Spec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [NEWEST], qualifiers = PHONE)
class CrashReportTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val ui = createAndroidComposeRule<ReportActivity>()

    /** What Android would do with a fault that nobody catches. */
    private val fault = object : ExternalResource() {
        override fun before() {
            Thread.setDefaultUncaughtExceptionHandler { _, fault -> passedOn += fault }
            repeat(2) { CrashReport(app).catchFaults() }
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), onPurpose)
        }

        override fun after() = Thread.setDefaultUncaughtExceptionHandler(null)
    }
    private val onPurpose = IllegalStateException("on purpose", ArithmeticException("the cause"))
    private val passedOn = mutableListOf<Throwable>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(fault).around(ui)

    private fun started(): Intent? = shadowOf(app).nextStartedActivity

    @Spec("GEN-7")
    @Test
    fun `a fault leads to a page with a report to copy or to send`() {
        assertEquals(ReportActivity::class.java.name, started()?.component?.className)
        // Android gets it as well, once.
        assertEquals(listOf(onPurpose), passedOn)
        val report = CrashReport(app).read()!!
        for (part in listOf("CrudeRPN 0.", "Android 1", "on purpose", "the cause", "CrashReportTest.kt")) assertTrue(part, part in report)
        ui.onNodeWithTag("report").assertIsDisplayed()
        ui.onNodeWithText("Your stack is still there.", substring = true).assertIsDisplayed()

        ui.onNodeWithText("Copy").performClick()
        val copied = app.getSystemService(ClipboardManager::class.java).primaryClip!!
        assertEquals(report, copied.getItemAt(0).text)

        ui.onNodeWithText("E-mail").performClick()
        val mail = started()!!
        assertEquals(Intent.ACTION_SENDTO to "mailto:", mail.action to mail.dataString)
        assertEquals(listOf("cruderpn@crudebuilds.de"), mail.getStringArrayExtra(Intent.EXTRA_EMAIL)!!.toList())
        assertTrue(mail.getStringExtra(Intent.EXTRA_TEXT)!!.endsWith(report))
        // A phone without a mail app says so.
        shadowOf(app).checkActivities(true)
        ui.onNodeWithText("E-mail").performClick()
        assertEquals("There is no e-mail app here. Please copy the report instead.", ShadowToast.getTextOfLatestToast())
        shadowOf(app).checkActivities(false)

        ui.onNodeWithText("Go on").performClick()
        assertEquals(MainActivity::class.java.name, started()?.component?.className)
        assertNull(CrashReport(app).read())
    }

    @Spec("GEN-7", "SHOW-2")
    @Test
    fun `the page fits in portrait and in landscape`() {
        for ((name, screen) in listOf("report" to PHONE, "reportland" to "w891dp-h411dp-land-night-xhdpi")) {
            RuntimeEnvironment.setQualifiers(screen)
            ui.activityRule.scenario.recreate()
            ui.waitForIdle()
            for (text in listOf("Copy", "E-mail", "Go on")) ui.onNodeWithText(text).assertIsDisplayed()
            ui.onNodeWithTag("report").assertIsDisplayed()
            val page = ui.activity.window.decorView
            val b = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
            ui.runOnUiThread { page.draw(Canvas(b)) }
            save(name, b)
        }
    }

    @Spec("GEN-7")
    @Test
    fun `what went wrong in the background is shown the next time`() {
        started()
        Robolectric.buildActivity(MainActivity::class.java).create().use {
            assertTrue(it.get().isFinishing)
            assertEquals(ReportActivity::class.java.name, started()?.component?.className)
        }
        // Not twice.
        CrashReport(app).delete()
        Robolectric.buildActivity(MainActivity::class.java).setup().use {
            assertEquals(Lifecycle.State.RESUMED, it.get().lifecycle.currentState)
            assertNull(started())
        }
    }
}
