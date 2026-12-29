package io.github.crudebuilds.cruderpn

import android.content.pm.PackageManager
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Action
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the app promises as a whole. */
class AppTest : UiTest() {
    @Spec("GEN-5")
    @Test
    fun nothingIsLostWithoutWarning() {
        fill()
        type(Key.D7, Key.D5)
        checkSaved()
        on(Action.Store('A'))
        type(Key.X, Key.ENTER, Key.D2, Key.POW, Key.D9, Key.SUB, Key.SOLVE)
        checkSaved()
    }

    /** Turning the phone builds the screen anew. Android may also have ended the app before, and then gives back what it kept. */
    @Spec("GEN-5")
    @Test
    fun theScreenCanBeRebuiltAnyTime() {
        fill()
        type(Key.D7, Key.D5, Key.LEFT)
        on(Action.SwitchFunctions)
        val before = state
        ui.activityRule.scenario.recreate()
        settle()
        assertEquals(before, state)
        tapTag("functions")
        tap(Key.D1)
        assertEquals("715", line())
    }

    @Spec("GEN-3")
    @Test
    fun noInternet() {
        val app = ui.activity.packageManager.getPackageInfo(ui.activity.packageName, PackageManager.GET_PERMISSIONS)
        val wanted = app.requestedPermissions.orEmpty()
        // The only one is a permission of its own that the support library adds.
        assertEquals(emptyList<String>(), wanted.filter { it.startsWith("android.permission") })
    }
}
