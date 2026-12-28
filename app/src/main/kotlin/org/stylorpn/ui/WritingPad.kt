package org.stylorpn.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.stylorpn.R
import org.stylorpn.core.pen.Stroke
import org.stylorpn.pen.InkState
import org.stylorpn.pen.handwriting
import androidx.compose.ui.graphics.drawscope.Stroke as Outline

/** Keys that a pen can write across. They fade while it does. */
@Composable
fun WritableKeys(ink: InkState, modifier: Modifier = Modifier, keys: @Composable (Modifier) -> Unit) = Box(modifier.testTag("pad")) {
    val visible by animateFloatAsState(if (ink.active) .13f else 1f, label = "keys")
    keys(Modifier.fillMaxSize().handwriting(ink, paper = false, finger = false).alpha(visible))
    InkView(ink)
}

/** A sheet of paper. */
@Composable
fun Paper(ink: InkState, finger: Boolean, modifier: Modifier = Modifier) = Box(
    modifier
        .padding(8.dp)
        .clip(RoundedCornerShape(24.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .testTag("paper")
        .handwriting(ink, paper = true, finger = finger),
) {
    if (!ink.active) PaperHelp(Modifier.align(Alignment.Center))
    InkView(ink)
}

@Composable
private fun InkView(ink: InkState) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val outline = Outline(4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (stroke in ink.strokes) drawPath(pathOf(stroke, density), color, style = outline)
    }
    val done = ink.done ?: return
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Text(stringResource(wordsFor(done)), color = color, fontSize = 40.sp, fontWeight = FontWeight.Medium)
    }
}

/** Curves through the midpoints look like ink rather than like corners. */
private fun pathOf(stroke: Stroke, density: Float) = Path().apply {
    val points = stroke.map { (it.x * density).toFloat() to (it.y * density).toFloat() }
    moveTo(points[0].first, points[0].second)
    for ((a, b) in points.zipWithNext()) quadraticTo(a.first, a.second, (a.first + b.first) / 2, (a.second + b.second) / 2)
    // A bit further, because a line without length isn't drawn.
    lineTo(points.last().first + .1f, points.last().second)
}

@Composable
private fun PaperHelp(modifier: Modifier) = Column(
    modifier.padding(16.dp),
    Arrangement.spacedBy(14.dp),
    Alignment.CenterHorizontally,
) {
    val colors = MaterialTheme.colorScheme
    Text(stringResource(R.string.paper), color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
    Row(Modifier.fillMaxWidth()) {
        GestureHelp(R.string.double_tap, R.string.enter)
        GestureHelp(R.string.scribble, R.string.key_drop)
    }
    Row(Modifier.fillMaxWidth()) {
        GestureHelp(R.string.swipe_left, R.string.undo)
        GestureHelp(R.string.swipe_up, R.string.key_swap)
    }
}

@Composable
private fun RowScope.GestureHelp(
    @StringRes how: Int,
    @StringRes what: Int,
) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
    val colors = MaterialTheme.colorScheme
    Text(stringResource(what), color = colors.onSurface, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    Text(stringResource(how), color = colors.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
}
