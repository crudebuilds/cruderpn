package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R

/** After the app has failed: that nothing is lost, and the whole [report], so that everyone sees what they would send. */
@Composable
fun ReportPage(report: String, onCopy: () -> Unit, onMail: () -> Unit, onGoOn: () -> Unit) = Surface(Modifier.fillMaxSize()) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.safeDrawingPadding().padding(20.dp), Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.report_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.report_text), color = colors.onSurfaceVariant)
        val scroll = rememberScrollState()
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceContainer)
                .scrollbar(scroll.scrollIndicatorState)
                .verticalScroll(scroll)
                .padding(16.dp),
        ) {
            SelectionContainer {
                Text(report, Modifier.testTag("report"), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onCopy, Modifier.weight(1f)) { Text(stringResource(R.string.copy)) }
            OutlinedButton(onMail, Modifier.weight(1f)) { Text(stringResource(R.string.report_send)) }
            Button(onGoOn, Modifier.weight(1f)) { Text(stringResource(R.string.report_go_on)) }
        }
    }
}
