package io.github.crudebuilds.cruderpn.ui

import android.os.Vibrator
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.onNodeWithText
import io.github.crudebuilds.cruderpn.NEWEST
import io.github.crudebuilds.cruderpn.OLDEST
import io.github.crudebuilds.cruderpn.PHONE
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Page
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What the phone is asked for. Whether it can be felt is up to the phone. */
@Config(sdk = [OLDEST, NEWEST], qualifiers = PHONE)
class VibrationTest : UiTest() {
    private fun views(v: View): List<View> =
        listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else listOf()

    /** What was asked of the phone last. */
    private fun felt() = views(ui.activity.window.decorView).map { shadowOf(it).lastHapticFeedbackPerformed() }.filter { it != -1 }

    @Spec("KEY-7", "SET-1")
    @Test
    fun keysCanBeFelt() {
        assertEquals(emptyList<Int>(), felt())
        on(Action.Change(state.settings.copy(vibrate = false)))
        pen("key D5", 20, 20, tool = MotionEvent.TOOL_TYPE_FINGER)
        settle()
        assertEquals("5", line())
        assertEquals(emptyList<Int>(), felt())
        on(Action.Change(state.settings.copy(vibrate = true)))
        pen("key D5", 20, 20, tool = MotionEvent.TOOL_TYPE_FINGER)
        settle()
        assertEquals("55", line())
        assertEquals(listOf(HapticFeedbackConstants.VIRTUAL_KEY), felt())
    }

    @Suppress("DEPRECATION")
    @Spec("KEY-7")
    @Test
    fun theSettingSaysWhenThePhoneBlocksIt() {
        on(Action.Open(Page.SETTINGS))
        ui.onNodeWithText("Nothing to feel now", substring = true).assertDoesNotExist()
        on(Action.Open(Page.CALCULATOR))
        Settings.System.putInt(ui.activity.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)
        on(Action.Open(Page.SETTINGS))
        ui.onNodeWithText("Nothing to feel now", substring = true).assertExists()
    }

    /** As many tablets are, also some that come with a pen. */
    @Spec("KEY-7")
    @Test
    fun theSettingSaysWhenThereIsNoMotor() {
        shadowOf(ui.activity.getSystemService(Vibrator::class.java)).setHasVibrator(false)
        on(Action.Open(Page.SETTINGS))
        ui.onNodeWithText("This device can’t vibrate", substring = true).assertExists().assertIsNotEnabled().assertIsOff()
        draw("settingsnomotor")
    }
}
