package io.github.crudebuilds.cruderpn.ui

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.util.withJson
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Page
import io.github.crudebuilds.cruderpn.state.Settings
import io.github.crudebuilds.cruderpn.state.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

/** The settings page. */
class SettingsTest : UiTest() {
    @Spec("SET-1", "SET-3", "SHOW-2")
    @Test
    fun settingsAreKept() {
        tapNamed("Settings")
        draw("settings")
        for (name in listOf("Calculating", "Numbers", "Keys", "Appearance")) ui.onNodeWithText(name).assert(isHeading())
        for ((name, chosen) in listOf(
            "Way of calculating" to "RPN, 2 Enter 3 +",
            "Decimal places" to "All, as in 1.22444545",
            "Key layout" to "Classic RPN",
            "Theme" to "System default",
        )) {
            ui.onNodeWithText(name).assertTextEquals(name, chosen)
        }
        tapText("Theme")
        drawMenu("theme")
        tapTag("choose DARK")
        ui.onNodeWithText("Theme").assertTextEquals("Theme", "Dark")
        // This one has its own colours.
        ui.onNodeWithText("The phone’s colours").performScrollTo().assertIsOn().assertIsEnabled()
        tapText("Theme")
        tapTag("choose OIL_FIELD")
        ui.onNodeWithText("The phone’s colours").assertIsOff().assertIsNotEnabled()
        checkSaved()
        tapText("Theme")
        tapTag("choose DARK")
        tapText("Negative numbers in red")
        ui.onNodeWithText("Negative numbers in red").assertIsOff()
        draw("settingsdark")
        assertEquals(Settings(theme = Theme.DARK, redNegatives = false), state.settings)
        checkSaved()
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        assertEquals(Page.CALCULATOR, state.page)
    }

    @Spec("SET-1", "SHOW-7")
    @Test
    fun decimalsCanBeRounded() {
        on(Action.Paste("1.22444545"), Action.Paste("12.5"), Action.Paste("5"), Action.Paste("1/3"))

        fun shown() = (4 downTo 1).map {
            ui
                .onNodeWithTag(
                    "level$it",
                    useUnmergedTree = true,
                ).fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription]
                .single()
        }
        assertEquals(listOf("1.22444545", "12.5", "5", "1/3"), shown())
        tapNamed("Settings")
        tapText("Decimal places")
        drawMenu("decimals")
        tapTag("choose 2")
        ui.onNodeWithText("2, as in 1.22").assertIsDisplayed()
        checkSaved()
        tapNamed("Back")
        assertEquals(listOf("1.22", "12.50", "5", "1/3"), shown())
        // All digits are still there.
        on(Action.EditInPlace(4))
        assertEquals("1.22444545", line())
        on(Action.Press(Key.CANCEL), Action.Change(state.settings.copy(places = null)))
        assertEquals(listOf("1.22444545", "12.5", "5", "1/3"), shown())
    }

    @Spec("SET-2")
    @Test
    fun licencesCanBeRead() {
        tapNamed("Settings")
        ui.onNodeWithText("About").performScrollTo()
        tapText("About")
        draw("about")
        tapText("Licences")
        assertEquals(Page.LICENCES, state.page)
        ui.waitUntil(LOADING) { ui.onAllNodesWithText("Activity").fetchSemanticsNodes().isNotEmpty() }
        draw("licences")
        tapText("Activity")
        ui.onNodeWithText("TERMS AND CONDITIONS FOR USE", substring = true).assertExists()
        tapText("OK")
        ui.onNodeWithText("TERMS AND CONDITIONS FOR USE", substring = true).assertDoesNotExist()
        for (page in listOf(Page.ABOUT, Page.SETTINGS, Page.CALCULATOR)) {
            ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
            settle()
            assertEquals(page, state.page)
        }
    }

    @Spec("SET-2")
    @Test
    fun everyLinkOpensTheBrowserOrSaysTheAddress() {
        on(Action.Open(Page.ABOUT))
        val pages =
            mapOf(
                "Website" to "https://crudebuilds.github.io",
                "Source code" to "https://github.com/crudebuilds/cruderpn",
                "Privacy policy" to "https://github.com/crudebuilds/cruderpn/blob/main/PRIVACY.md",
            )
        for ((name, address) in pages) {
            ui.onNodeWithText(name).performScrollTo()
            tapText(name)
            assertEquals(address, shadowOf(ui.activity).nextStartedActivity.dataString)
        }
        // A phone without a browser.
        shadowOf(ui.activity.application).checkActivities(true)
        for ((name, address) in pages) {
            tapText(name)
            assertTrue(ShadowToast.getTextOfLatestToast(), address in ShadowToast.getTextOfLatestToast())
        }
    }

    @Spec("SET-2")
    @Test
    fun anEmailNamesTheVersion() {
        on(Action.Open(Page.ABOUT))
        val app = ui.activity.packageManager.getPackageInfo(ui.activity.packageName, 0)
        val version = "CrudeRPN ${app.versionName} (build ${app.longVersionCode})"
        ui.onNodeWithText(version).performScrollTo().assertIsDisplayed()
        val address = "cruderpn@crudebuilds.de"
        ui.onNodeWithText(address).performScrollTo()
        tapText("E-mail")
        val mail = shadowOf(ui.activity).nextStartedActivity
        assertEquals(Intent.ACTION_SENDTO to "mailto:", mail.action to mail.dataString)
        assertEquals(listOf(address), mail.getStringArrayExtra(Intent.EXTRA_EMAIL)!!.toList())
        assertEquals(version, mail.getStringExtra(Intent.EXTRA_SUBJECT))
        // A phone without a mail app.
        shadowOf(ui.activity.application).checkActivities(true)
        tapText("E-mail")
        assertTrue(ShadowToast.getTextOfLatestToast(), address in ShadowToast.getTextOfLatestToast())
    }

    /** MIT and BSD want the names of the authors passed on, so what is under them is named in the text, next to its authors. */
    @Spec("SET-2")
    @Test
    fun everythingHasItsLicence() {
        val libraries = Libs.Builder().withJson(ui.activity, R.raw.aboutlibraries).build().libraries
        val named = Regex("(MIT|BSD).*")
        libraries.forEach { library ->
            assertTrue(library.uniqueId, library.licenses.isNotEmpty())
            library.licenses.forEach { licence ->
                val text = licence.licenseContent.orEmpty()
                assertTrue("${library.uniqueId}: ${licence.name}", text.length > 1000)
                if (named.matches(
                        licence.name,
                    )
                ) {
                    assertTrue(library.uniqueId, text.contains(library.uniqueId.substringAfter(':'), ignoreCase = true))
                }
            }
        }
        // The Apache licence wants a notice that comes with a library passed on.
        val shown = libraries.flatMap { it.licenses }.joinToString { it.licenseContent.orEmpty() }.words()
        val files = libraries.map { "/${it.uniqueId.substringAfter(':')}-${it.artifactVersion}.jar!" }
        val notices =
            listOf("META-INF/NOTICE", "META-INF/NOTICE.txt")
                .flatMap { ClassLoader.getSystemResources(it).toList() }
                .filter { notice -> files.any { it in notice.path } }
        assertTrue("$notices", notices.size > 5)
        notices.forEach { assertTrue("$it", it.readText().words() in shown) }
        val expected = listOf("io.github.crudebuilds.cruderpn", "org.matheclipse:matheclipse-core", "bundled:katex-fonts")
        assertEquals(expected.toSet(), libraries.map { it.uniqueId }.intersect(expected.toSet()))
    }
}

private fun String.words() = trim().replace(Regex("\\s+"), " ")

private const val LOADING = 10_000L
