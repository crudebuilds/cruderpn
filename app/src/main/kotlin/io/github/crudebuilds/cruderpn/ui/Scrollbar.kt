package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.ScrollIndicatorState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shows that there is more, and where. It stays as long as there is, because a bar that fades out tells nobody.
 * It may fill its whole track: if not, Material fails where the longest bar it allows is shorter than the shortest.
 */
@Composable
fun Modifier.scrollbar(state: ScrollIndicatorState?, orientation: Orientation = Orientation.Vertical): Modifier =
    if (state == null) this else nonInteractiveScrollbar(state, orientation, thumbMaxLengthFraction = 1f, isFadeEnabled = false)
