package org.stylorpn

import android.content.SharedPreferences
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.edit

enum class Theme(@param:StringRes val text: Int) { SYSTEM(R.string.theme_system), LIGHT(R.string.theme_light), DARK(R.string.theme_dark) }

data class Settings(val theme: Theme = Theme.SYSTEM, val phoneColours: Boolean = true, val fingerWrites: Boolean = true, val vibrate: Boolean = true, val layout: KeyLayout = KeyLayout()) {
    fun save(prefs: SharedPreferences) = prefs.edit {
        putString(THEME, theme.name); putBoolean(COLOURS, phoneColours); putBoolean(FINGER, fingerWrites); putBoolean(VIBRATE, vibrate); putString(KEYS_ARRANGED, layout.encode())
    }

    companion object {
        private const val THEME = "theme"; private const val COLOURS = "phoneColours"; private const val FINGER = "fingerWrites"; private const val VIBRATE = "vibrate"; private const val KEYS_ARRANGED = "keys"; private const val OLD_LAYOUT = "layout"

        fun load(prefs: SharedPreferences) = Settings().let { d ->
            Settings(
                Theme.entries.find { it.name == prefs.getString(THEME, null) } ?: d.theme,
                prefs.getBoolean(COLOURS, d.phoneColours), prefs.getBoolean(FINGER, d.fingerWrites), prefs.getBoolean(VIBRATE, d.vibrate), 
                prefs.getString(KEYS_ARRANGED, null)?.let(KeyLayout::decode) ?: KeyLayout.decodeOld(prefs.getString(OLD_LAYOUT, null)),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class) // For the top bar.
@Composable
fun SettingsScreen(settings: Settings, onChange: (Settings) -> Unit, onArrange: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Scaffold(topBar = {
        TopAppBar({ Text(stringResource(R.string.settings)) }, navigationIcon = { IconButton(onClose) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) } })
    }) { inner ->
        Column(Modifier.padding(inner).fillMaxSize().verticalScroll(rememberScrollState())) {
            Heading(R.string.appearance)
            Choice(Theme.entries.map { it to it.text }, settings.theme) { onChange(settings.copy(theme = it)) }
            if (Build.VERSION.SDK_INT >= 31) Toggle(R.string.phone_colours, R.string.phone_colours_text, settings.phoneColours) { onChange(settings.copy(phoneColours = it)) }

            Heading(R.string.input)
            Toggle(R.string.finger_writes, R.string.finger_writes_text, settings.fingerWrites) { onChange(settings.copy(fingerWrites = it)) }
            Toggle(R.string.vibrate, null, settings.vibrate) { onChange(settings.copy(vibrate = it)) }

            Heading(R.string.key_layout)
            Choice(listOf(Board.CLASSIC to R.string.layout_classic, Board.MODERN to R.string.layout_modern), settings.layout.main) { onChange(settings.copy(layout = settings.layout.copy(main = it))) }
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onArrange).padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.arrange), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.arrange_summary), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }

            Heading(R.string.about)
            val context = LocalContext.current
            Paragraph(stringResource(R.string.version, context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()))
            Paragraph(stringResource(R.string.privacy))
            Paragraph(stringResource(R.string.licences))
        }
    }
}

@Composable
private fun Heading(@StringRes text: Int) = Text(
    stringResource(text), Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
)

@Composable
private fun <T> Choice(options: List<Pair<T, Int>>, chosen: T, onChoose: (T) -> Unit) = SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
    options.forEachIndexed { i, (option, name) ->
        SegmentedButton(option == chosen, { onChoose(option) }, SegmentedButtonDefaults.itemShape(i, options.size), Modifier.testTag("choose $option")) { Text(stringResource(name)) }
    }
}

@Composable
private fun Toggle(@StringRes title: Int, @StringRes text: Int?, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 16.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        if (text != null) Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
    Switch(on, onCheckedChange = null)
}

@Composable
private fun Paragraph(text: String) = Text(text, Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
