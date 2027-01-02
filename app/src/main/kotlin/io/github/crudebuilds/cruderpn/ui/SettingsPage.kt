package io.github.crudebuilds.cruderpn.ui

import android.os.Build
import android.os.Vibrator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.maths.Num
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.state.Board
import io.github.crudebuilds.cruderpn.state.Settings
import io.github.crudebuilds.cruderpn.state.Theme
import android.provider.Settings.System as PhoneSettings

/** With more than about 15 settings, the groups should become pages of their own. */
@Composable
fun SettingsPage(
    settings: Settings,
    regular: Boolean,
    onChange: (Settings) -> Unit,
    onChoose: (regular: Boolean) -> Unit,
    onTips: () -> Unit,
    onArrange: () -> Unit,
    onAbout: () -> Unit,
    onClose: () -> Unit,
) = GroupedPage(R.string.settings, onClose) {
    Group { link(R.string.tips, R.string.tips_text, onTips) }

    Group(R.string.calculating) {
        choice(
            R.string.way,
            listOf(false, true),
            regular,
            { stringResource(if (it) R.string.way_regular else R.string.way_rpn) },
            onChoose,
        )
    }

    Group(R.string.numbers) {
        choice(R.string.decimals, listOf(null) + (0..MOST_PLACES), settings.places, { wordsFor(it) }) {
            onChange(settings.copy(places = it))
        }
        toggle(R.string.red_negatives, R.string.red_negatives_text, settings.redNegatives) {
            onChange(settings.copy(redNegatives = it))
        }
    }

    val haptic = LocalHapticFeedback.current
    val canVibrate = canVibrate()
    val problem = if (!canVibrate) R.string.vibrate_impossible else R.string.vibrate_blocked.takeIf { phoneStaysStill() }
    Group(R.string.keys) {
        choice(R.string.key_layout, Board.MAIN, settings.layout.main, { stringResource(wordsFor(it)) }) {
            onChange(settings.copy(layout = settings.layout.copy(main = it)))
        }
        link(R.string.arrange, R.string.arrange_summary, onArrange)
        toggle(R.string.vibrate, problem, settings.vibrate && canVibrate, enabled = canVibrate) {
            onChange(settings.copy(vibrate = it))
            // To try it at once.
            if (it) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Group(R.string.appearance) {
        choice(R.string.theme, Theme.entries, settings.theme, { stringResource(wordsFor(it)) }) { onChange(settings.copy(theme = it)) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val ownColours = settings.theme == Theme.OIL_FIELD
            toggle(R.string.phone_colours, R.string.phone_colours_text, settings.phoneColours && !ownColours, enabled = !ownColours) {
                onChange(settings.copy(phoneColours = it))
            }
        }
    }

    Group { link(R.string.about, { version() }, onAbout) }
}

private const val MOST_PLACES = 6

/** Shows what each choice does to a number. */
@Composable
private fun wordsFor(places: Int?): String {
    val example = remember(places) { Print(places).show(Num.parse("1.22444545")!!) }
    return if (places == null) stringResource(R.string.decimals_all, example) else stringResource(R.string.decimals_some, places, example)
}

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
