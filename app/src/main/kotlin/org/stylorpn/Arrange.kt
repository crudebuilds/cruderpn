package org.stylorpn

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Takes the place of the stack while the keys are being arranged, and offers those that aren't on this board. */
@Composable
fun ArrangePanel(m: CalcModel, modifier: Modifier = Modifier) {
    val done = { m.arranging = false; m.picked = null }
    BackHandler(onBack = done)
    val spare = m.settings.layout[m.board].let { used -> KEYS.keys.filter { it !in used } }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Text(stringResource(R.string.key_layout), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton({ m.change(m.settings.copy(layout = m.settings.layout.reset(m.board))) }) { Text(stringResource(R.string.reset)) }
            Button(done) { Text(stringResource(R.string.done)) }
        }
        Text(stringResource(R.string.arrange_text), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        LazyVerticalGrid(GridCells.Adaptive(60.dp), Modifier.weight(1f).testTag("spare"), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(spare, { it }) { k ->
                KeyButton(KEYS.getValue(k), Modifier.height(46.dp).testTag("spare ${k}"), marked = m.picked == k) { press, name ->
                    tapOrDrag(m, Dragged.OfKey(k), name, press) { m.picked = k.takeIf { m.picked != it } }
                }
            }
        }
    }
}
