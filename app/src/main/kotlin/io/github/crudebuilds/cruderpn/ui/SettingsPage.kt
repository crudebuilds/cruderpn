package io.github.crudebuilds.cruderpn.ui

import android.os.Build
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.maths.Num
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Settings
import io.github.crudebuilds.cruderpn.state.Theme
import android.provider.Settings.System as PhoneSettings

@Composable
fun SettingsPage(settings: Settings, onChange: (Settings) -> Unit, onArrange: () -> Unit, onLicences: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Scaffold(topBar = { TopBar(R.string.settings, onClose) }) { inner ->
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
            DecimalPlaces(settings.places) { onChange(settings.copy(places = it)) }

            Heading(R.string.input)
            val haptic = LocalHapticFeedback.current
            val canVibrate = canVibrate()
            val problem = if (!canVibrate) R.string.vibrate_impossible else R.string.vibrate_blocked.takeIf { phoneStaysStill() }
            Toggle(R.string.vibrate, problem, settings.vibrate && canVibrate, enabled = canVibrate) {
                onChange(settings.copy(vibrate = it))
                // To try it at once.
                if (it) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }

            Heading(R.string.key_layout)
            Choice(Board.MAIN, settings.layout.main, ::wordsFor) { onChange(settings.copy(layout = settings.layout.copy(main = it))) }
            Link(R.string.arrange, R.string.arrange_summary, onArrange)

            Heading(R.string.about)
            val context = LocalContext.current
            val app = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
            val version = stringResource(R.string.version, app.versionName.orEmpty(), app.longVersionCode)
            Paragraph(version)
            Paragraph(stringResource(R.string.free_software))
            Link(R.string.mail, R.string.mail_address) { context.mail(version) }
            Link(R.string.privacy, R.string.privacy_text) { context.browse(R.string.privacy_url) }
            Link(R.string.source, R.string.source_text) { context.browse(R.string.source_url) }
            Link(R.string.licences, R.string.licences_text, onLicences)
        }
    }
}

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

/** Each choice shows what it does to a number. */
@Composable
private fun DecimalPlaces(chosen: Int?, onChoose: (Int?) -> Unit) = Box {
    var open by rememberSaveable { mutableStateOf(false) }
    Labels(
        stringResource(R.string.decimals),
        wordsFor(chosen),
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.DropdownList) { open = true }
            .padding(horizontal = 20.dp, vertical = 12.dp),
    )
    val mark = MaterialTheme.colorScheme.secondaryContainer
    DropdownMenu(open, { open = false }, Modifier.testTag("menu"), DpOffset(20.dp, 0.dp)) {
        for (places in listOf(null) + (0..MOST_PLACES)) {
            DropdownMenuItem(
                { Text(wordsFor(places)) },
                {
                    onChoose(places)
                    open = false
                },
                Modifier.testTag("places $places").background(if (places == chosen) mark else Color.Unspecified),
            )
        }
    }
}

private const val MOST_PLACES = 6

@Composable
private fun wordsFor(places: Int?): String {
    val example = remember(places) { Print(places).show(Num.parse("1.22444545")!!) }
    return if (places == null) stringResource(R.string.decimals_all, example) else stringResource(R.string.decimals_some, places, example)
}

@Composable
private fun Toggle(
    @StringRes title: Int,
    @StringRes text: Int?,
    on: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) = Row(
    Modifier
        .fillMaxWidth()
        .toggleable(on, enabled, Role.Switch, onValueChange = onChange)
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Labels(stringResource(title), text?.let { stringResource(it) }, Modifier.weight(1f).padding(end = 16.dp))
    Switch(on, onCheckedChange = null, enabled = enabled)
}

@Composable
private fun Link(
    @StringRes title: Int,
    @StringRes text: Int,
    onOpen: () -> Unit,
) = Labels(
    stringResource(title),
    stringResource(text),
    Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onOpen)
        .padding(horizontal = 20.dp, vertical = 12.dp),
)

@Composable
private fun Labels(title: String, text: String?, modifier: Modifier) = Column(modifier) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    if (text != null) Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Paragraph(text: String) = Text(
    text,
    Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium,
)

/** Whether there is a motor for it. */
@Composable
private fun canVibrate(): Boolean {
    val context = LocalContext.current
    return remember { context.getSystemService(Vibrator::class.java)?.hasVibrator() == true }
}

/** Whether vibration on touch is off for all apps. Looks again when the person comes back from the phone's settings. */
@Suppress("DEPRECATION") // It is kept up to date all the same, and newer Android versions have no other way to ask.
@Composable
private fun phoneStaysStill(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val now by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return remember(now) { PhoneSettings.getInt(resolver, PhoneSettings.HAPTIC_FEEDBACK_ENABLED, 1) == 0 }
}
