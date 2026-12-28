package io.github.crudebuilds.cruderpn.ui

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
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.PLACEABLE_KEYS

/** Takes the place of the stack while the keys are being arranged, and offers those that aren't on this board. */
@Composable
fun ArrangePanel(
    onBoard: List<Key>,
    picked: Key?,
    onPick: (Key) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDone)
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp),
            Arrangement.spacedBy(4.dp),
            Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.key_layout), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onReset) { Text(stringResource(R.string.reset)) }
            Button(onDone) { Text(stringResource(R.string.done)) }
        }
        Text(
            stringResource(R.string.arrange_text),
            Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        LazyVerticalGrid(
            GridCells.Adaptive(60.dp),
            Modifier.weight(1f).testTag("spare"),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(PLACEABLE_KEYS - onBoard.toSet(), { it }) { key ->
                KeyButton(key.look, Modifier.height(46.dp).testTag("spare $key"), marked = picked == key) { press, name ->
                    tapOrDrag(Dragged.OfKey(key), name, press) { onPick(key) }
                }
            }
        }
    }
}
