package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.crudebuilds.cruderpn.UiTest
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Theme
import org.junit.Test

class ScrollbarTest : UiTest() {
    /** Material's has a shortest and a longest bar, and fails where the one is longer than the other. */
    @Spec("SHOW-5")
    @Test
    fun barsFitEverywhere() {
        var room by mutableIntStateOf(0)
        ui.runOnUiThread {
            ui.activity.setContent {
                AppTheme(Theme.LIGHT, phoneColours = false) {
                    val scroll = rememberScrollState()
                    Box(Modifier.fillMaxWidth().height(room.dp).scrollbar(scroll.scrollIndicatorState).verticalScroll(scroll)) {
                        Box(Modifier.height(500.dp))
                    }
                }
            }
        }
        for (height in 0..100) {
            ui.runOnUiThread { room = height }
            ui.waitForIdle()
        }
    }
}
