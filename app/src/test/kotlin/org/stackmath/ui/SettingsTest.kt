package org.stackmath.ui

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.stackmath.UiTest
import org.stackmath.core.Spec
import org.stackmath.state.Action
import org.stackmath.state.Page
import org.stackmath.state.Settings
import org.stackmath.state.Theme

/** The settings page. */
class SettingsTest : UiTest() {
    @Spec("SET-1", "SHOW-2")
    @Test
    fun settingsAreKept() {
        tapNamed("Settings")
        draw("settings")
        tapTag("choose DARK")
        tapText("Negative numbers in red")
        tapText("Write with a finger")
        draw("settingsdark")
        assertEquals(Settings(theme = Theme.DARK, redNegatives = false, fingerWrites = false), state.settings)
        checkSaved()
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        assertEquals(Page.CALCULATOR, state.page)
    }

    @Spec("SET-1", "PEN-10")
    @Test
    fun fingersCanBeKeptFromWriting() {
        on(Action.Change(Settings(fingerWrites = false)), Action.SwitchPaper)
        pen("paper", 60, 120, 60, 200, tool = MotionEvent.TOOL_TYPE_FINGER)
        rest()
        assertEquals("", line())
        pen("paper", 60, 120, 60, 200)
        rest()
        assertEquals("1", line())
    }
}
