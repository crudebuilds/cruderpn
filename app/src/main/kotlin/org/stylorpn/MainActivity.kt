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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.stylorpn.core.Key

class MainActivity : ComponentActivity() {
    val model: CalcModel by viewModels { viewModelFactory { initializer { CalcModel(getSharedPreferences("calculator", MODE_PRIVATE)) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings = model.settings
            val dark = settings.theme.isDark()
            // The clock and the battery have to stay readable.
            LaunchedEffect(dark) { SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }.let { enableEdgeToEdge(it, it) } }
            LaunchedEffect(settings.theme) { showFromTheStart(settings.theme) }
            AppTheme(dark, settings.phoneColours) {
                if (model.settingsOpen) SettingsScreen(settings, model::change, onArrange = { model.settingsOpen = false; model.arranging = true }, onClose = { model.settingsOpen = false }) else Screen(model)
            }
        }
    }

    /** Android 12 and later can start the app in the right colours, without a flash. */
    private fun showFromTheStart(theme: Theme) {
        if (Build.VERSION.SDK_INT >= 31) getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (theme) { Theme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO; Theme.LIGHT -> UiModeManager.MODE_NIGHT_NO; Theme.DARK -> UiModeManager.MODE_NIGHT_YES },
        )
    }

    override fun onPause() { super.onPause(); model.save() }

    @SuppressLint("RestrictedApi") // Lint takes this public Android method for an internal one.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (model.settingsOpen || model.arranging) return super.dispatchKeyEvent(event)
        if (event.isCtrlPressed && event.keyCode == KeyEvent.KEYCODE_Z) { if (event.action == KeyEvent.ACTION_DOWN) model.press(if (event.isShiftPressed) Key.REDO else Key.UNDO); return true }
        if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return super.dispatchKeyEvent(event)
        val key = when (event.keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Key.ENTER
            KeyEvent.KEYCODE_DEL -> Key.BACK
            KeyEvent.KEYCODE_ESCAPE -> Key.CANCEL
            KeyEvent.KEYCODE_DPAD_LEFT -> Key.LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> Key.RIGHT
            else -> when (val c = event.unicodeChar.toChar()) {
                in '0'..'9' -> Key.digit(c - '0')
                ' ' -> Key.SPACE; '.', ',' -> Key.DOT; '+' -> Key.ADD; '-' -> Key.SUB; '*' -> Key.MUL; '/' -> Key.DIV; '^' -> Key.POW; '%' -> Key.PCT; '=' -> Key.EQUALS
                '(', ')' -> Key.PAREN; 'e', 'E' -> Key.EEX; 'x' -> Key.X; 'y' -> Key.Y; 'p' -> Key.PI; 'r' -> Key.SQRT; 's' -> Key.SWAP; 'u' -> Key.UNDO
                else -> null
            }
        } ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) model.press(key)
        return true
    }
}

@Composable
fun Screen(m: CalcModel) = BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).safeDrawingPadding(), Alignment.TopCenter) {
    if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
        Desk(m, Modifier.weight(1f).fillMaxHeight())
        Pad(m, Modifier.weight(1f).fillMaxHeight())
    } else {
        // On a small phone the keys keep their size and the stack gets less.
        val keys = if (maxHeight < 640.dp) .52f else .5f
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Desk(m, Modifier.weight(1 - keys).fillMaxWidth())
            Pad(m, Modifier.weight(keys).fillMaxWidth())
        }
    }
}

/** Everything but the keys. */
@Composable
private fun Desk(m: CalcModel, modifier: Modifier) = if (m.arranging) ArrangePanel(m, modifier) else Column(modifier) {
    StackPanel(m, Modifier.weight(1f).fillMaxWidth())
    EntryLine(m)
    ToolBar(m)
}
