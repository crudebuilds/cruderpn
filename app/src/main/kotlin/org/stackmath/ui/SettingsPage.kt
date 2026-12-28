package org.stackmath.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import org.stackmath.R
import org.stackmath.state.Board
import org.stackmath.state.Settings
import org.stackmath.state.Theme
import android.provider.Settings.System as PhoneSettings

@Composable
fun SettingsPage(settings: Settings, onChange: (Settings) -> Unit, onArrange: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Scaffold(topBar = { TopBar(onClose) }) { inner ->
        val scroll = rememberScrollState()
        Column(Modifier.padding(inner).fillMaxSize().scrollbar(scroll.scrollIndicatorState).verticalScroll(scroll)) {
            Heading(R.string.appearance)
            Choice(Theme.entries, settings.theme, ::wordsFor) { onChange(settings.copy(theme = it)) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Toggle(R.string.phone_colours, R.string.phone_colours_text, settings.phoneColours) {
                    onChange(settings.copy(phoneColours = it))
                }
            }
            Toggle(R.string.red_negatives, R.string.red_negatives_text, settings.redNegatives) {
                onChange(settings.copy(redNegatives = it))
            }

            Heading(R.string.input)
            Toggle(R.string.finger_writes, R.string.finger_writes_text, settings.fingerWrites) {
                onChange(settings.copy(fingerWrites = it))
            }
            val haptic = LocalHapticFeedback.current
            Toggle(R.string.vibrate, R.string.vibrate_blocked.takeIf { phoneStaysStill() }, settings.vibrate) {
                onChange(settings.copy(vibrate = it))
                // To try it at once.
                if (it) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }

            Heading(R.string.key_layout)
            Choice(Board.MAIN, settings.layout.main, ::wordsFor) { onChange(settings.copy(layout = settings.layout.copy(main = it))) }
            Labels(
                R.string.arrange,
                R.string.arrange_summary,
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onArrange)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )

            Heading(R.string.about)
            Paragraph(stringResource(R.string.version, versionName()))
            Paragraph(stringResource(R.string.privacy))
            Paragraph(stringResource(R.string.licences))
        }
    }
}

@Composable
private fun versionName(): String = LocalContext.current.run { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(onClose: () -> Unit) = TopAppBar(
    { Text(stringResource(R.string.settings)) },
    navigationIcon = { IconButton(onClose) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) } },
)

@Composable
private fun Heading(
    @StringRes text: Int,
) = Text(
    stringResource(text),
    Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
    MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.titleSmall,
)

@Composable
private fun <T> Choice(options: List<T>, chosen: T, words: (T) -> Int, onChoose: (T) -> Unit) =
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                option == chosen,
                { onChoose(option) },
                SegmentedButtonDefaults.itemShape(i, options.size),
                Modifier.testTag("choose $option"),
            ) { Text(stringResource(words(option))) }
        }
    }

@Composable
private fun Toggle(
    @StringRes title: Int,
    @StringRes text: Int?,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) = Row(
    Modifier
        .fillMaxWidth()
        .toggleable(on, role = Role.Switch, onValueChange = onChange)
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Labels(title, text, Modifier.weight(1f).padding(end = 16.dp))
    Switch(on, onCheckedChange = null)
}

@Composable
private fun Labels(
    @StringRes title: Int,
    @StringRes text: Int?,
    modifier: Modifier,
) = Column(modifier) {
    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
    if (text != null) {
        Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Paragraph(text: String) = Text(
    text,
    Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium,
)

/** Whether vibration on touch is off for all apps. Looks again when the person comes back from the phone's settings. */
@Suppress("DEPRECATION") // It is kept up to date all the same, and newer Android versions have no other way to ask.
@Composable
private fun phoneStaysStill(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val now by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return remember(now) { PhoneSettings.getInt(resolver, PhoneSettings.HAPTIC_FEEDBACK_ENABLED, 1) == 0 }
}
