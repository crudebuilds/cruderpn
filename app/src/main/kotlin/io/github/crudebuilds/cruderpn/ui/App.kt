package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.AppState
import io.github.crudebuilds.cruderpn.state.Page

/** The whole screen for a state. What happens on it goes to [onAction]. */
@Composable
fun App(state: AppState, onAction: (Action) -> Unit, drag: DragState) {
    val settings = state.settings
    AppTheme(settings.theme.isDark(), settings.phoneColours) {
        CompositionLocalProvider(
            LocalDrag provides drag,
            LocalHapticFeedback provides haptic(settings.vibrate),
            LocalPrint provides Print(settings.places),
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                when (state.page) {
                    Page.LOADING -> Unit
                    Page.SETTINGS -> SettingsPage(
                        settings,
                        state.session.regular,
                        onChange = { onAction(Action.Change(it)) },
                        onChoose = { onAction(Action.Choose(it)) },
                        onTips = { onAction(Action.Open(Page.TIPS)) },
                        onArrange = { onAction(Action.Open(Page.ARRANGE_KEYS)) },
                        onAbout = { onAction(Action.Open(Page.ABOUT)) },
                        onClose = { onAction(Action.Open(Page.CALCULATOR)) },
                    )
                    Page.TIPS -> TipsPage(state.session.regular) { onAction(Action.Open(Page.SETTINGS)) }
                    Page.ABOUT -> AboutPage(
                        onLicences = { onAction(Action.Open(Page.LICENCES)) },
                        onClose = { onAction(Action.Open(Page.SETTINGS)) },
                    )
                    Page.LICENCES -> LicencesPage { onAction(Action.Open(Page.ABOUT)) }
                    Page.WORKSHEET -> WorksheetPage(
                        remember(state.session.now) { state.session.now.worksheet },
                        settings.redNegatives,
                        onReuse = { onAction(Action.Reuse(it)) },
                        onClose = { onAction(Action.Open(Page.CALCULATOR)) },
                    )
                    Page.CALCULATOR, Page.ARRANGE_KEYS, Page.EDIT_MACRO -> CalculatorPage(state, onAction)
                }
            }
        }
    }
}

/** The setting is about key presses. That something has been picked up can always be felt. */
@Composable
private fun haptic(keys: Boolean): HapticFeedback {
    val phone = LocalHapticFeedback.current
    return remember(phone, keys) {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                if (keys || hapticFeedbackType != HapticFeedbackType.VirtualKey) phone.performHapticFeedback(hapticFeedbackType)
            }
        }
    }
}
