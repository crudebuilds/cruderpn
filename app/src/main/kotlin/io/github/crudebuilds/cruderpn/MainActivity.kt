package io.github.crudebuilds.cruderpn

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.Intent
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
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.CalcModel
import io.github.crudebuilds.cruderpn.state.Page
import io.github.crudebuilds.cruderpn.state.Theme
import io.github.crudebuilds.cruderpn.ui.App
import io.github.crudebuilds.cruderpn.ui.DragState
import io.github.crudebuilds.cruderpn.ui.isDark
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    internal val model: CalcModel by viewModels {
        val app = application as CrudeRpnApp
        viewModelFactory { initializer { CalcModel(app.storage, createSavedStateHandle(), app.symja) } }
    }
    internal val drag = DragState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (CrashReport(this).read() != null) {
            startActivity(Intent(this, ReportActivity::class.java).addFlags(CrashReport.ALONE))
            return finish()
        }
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
        // Not when Android brings the app back: it had this one already.
        val again = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!again) receive(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    /** Text that was shared goes on the stack as soon as that is loaded. */
    private fun receive(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() ?: return
        lifecycleScope.launch {
            model.state.first { it.page != Page.LOADING }
            model.on(Action.Receive(text))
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
        val action = key?.let { actionFor(it, model.state.value) } ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) model.on(action)
        return true
    }
}
