package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Worksheet

/** How a worksheet is written. */
enum class TextForm { PLAIN, MARKDOWN }

/** The [text] of a worksheet as it will be sent, to look at and to change. */
@Composable
fun DraftPage(form: TextForm, text: String, title: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    // From the top, so that nothing is scrolled away at first.
    val field = rememberTextFieldState(text, TextRange.Zero)
    val draft = field.text.toString()
    // Markdown is never taken back in.
    val same = remember(draft) { form == TextForm.MARKDOWN || Worksheet.isSame(text, draft) }
    val activity = LocalActivity.current
    Scaffold(
        // The buttons stay above the phone's keyboard.
        Modifier.imePadding(),
        topBar = { TopBar(if (form == TextForm.PLAIN) R.string.share_text else R.string.share_markdown, onClose) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                val each = Modifier.weight(1f).heightIn(min = 48.dp)
                val any = draft.isNotBlank()
                OutlinedButton({ activity?.toClipboard(draft, title) }, each, any) { Text(stringResource(R.string.copy)) }
                Button({ activity?.share(draft, title) }, each, any) { Text(stringResource(R.string.share)) }
            }
        },
    ) { inner ->
        val scroll = rememberScrollState()
        OutlinedTextField(
            field,
            Modifier.padding(inner).padding(horizontal = 16.dp).fillMaxSize().scrollbar(scroll.scrollIndicatorState).testTag("draft"),
            textStyle = LocalTextStyle.current.copy(fontFamily = if (form == TextForm.MARKDOWN) FontFamily.Monospace else null),
            supportingText = if (same) {
                null
            } else {
                { Text(stringResource(R.string.draft_differs), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            },
            // It would mend what isn't a word.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            scrollState = scroll,
        )
    }
}
