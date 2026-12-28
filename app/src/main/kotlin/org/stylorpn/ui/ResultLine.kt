package org.stylorpn.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.stylorpn.core.Entry
import org.stylorpn.core.Key
import org.stylorpn.core.Session
import org.stylorpn.core.maths.Format
import org.stylorpn.core.maths.Write
import org.stylorpn.state.Notice

/** Takes the place of the line while [held] is held, and shows what it would make of the stack and what is typed. */
@Composable
fun ResultLine(held: Key, entry: Entry, result: Session?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .background(colors.primary)
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .testTag("result")
            .semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        SmallFace(held.look.face, colors.onPrimary, 26.sp)
        Text(Format.pretty(entry.text), color = colors.onPrimary.copy(alpha = .7f), fontSize = 20.sp, maxLines = 1)
        AnimatedContent(result, Modifier.weight(1f), contentAlignment = Alignment.CenterEnd, label = "result") { Result(it) }
    }
}

@Composable
private fun Result(result: Session?) {
    val color = MaterialTheme.colorScheme.onPrimary
    Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
        val error = result?.error
        val value = result?.now?.level(1)
        when {
            error != null -> Text(wordsFor(Notice.Problem(error)), color = color, fontSize = 15.sp, maxLines = 2)
            value != null -> MathText(Write.tex(value), Format.show(value), 28.sp, color, Modifier.weight(1f))
            else -> CircularProgressIndicator(Modifier.size(24.dp), color, strokeWidth = 3.dp)
        }
    }
}
