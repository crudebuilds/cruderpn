package org.stylorpn

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.stylorpn.state.Action
import org.stylorpn.state.CalcModel
import org.stylorpn.state.Page
import org.stylorpn.state.Theme
import org.stylorpn.ui.App
import org.stylorpn.ui.DragState
import org.stylorpn.ui.isDark

class MainActivity : ComponentActivity() {
    internal val model: CalcModel by viewModels {
        val app = application as StyloApp
        viewModelFactory { initializer { CalcModel(app.storage, createSavedStateHandle(), app.symja) } }
    }
    internal val drag = DragState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            if (state.page != Page.LOADING) {
                val theme = state.settings.theme
                val dark = theme.isDark()
                LaunchedEffect(dark) { keepBarsReadable(dark) }
                LaunchedEffect(theme) { startNextTimeIn(theme) }
            }
            App(state, model::on, drag)
        }
    }

    /** The clock and the battery, whatever the phone itself is set to. */
    private fun keepBarsReadable(dark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(style, style)
    }

    /** Android 12 and later can start the app in the right colours, without a flash. */
    private fun startNextTimeIn(theme: Theme) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val mode = when (theme) {
            Theme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            Theme.LIGHT -> UiModeManager.MODE_NIGHT_NO
            Theme.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
    }

    @SuppressLint("RestrictedApi") // Lint takes this public Android method for an internal one.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = keyFor(event)
        if (key == null || model.state.value.page != Page.CALCULATOR) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) model.on(Action.Press(key))
        return true
    }
}
