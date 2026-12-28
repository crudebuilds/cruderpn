package org.stackmath.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import org.stackmath.R
import org.stackmath.core.maths.Format
import org.stackmath.core.maths.Value
import org.stackmath.core.maths.Write
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.sqrt

/** The whole stack on one sheet, as it will be sent. */
@Composable
fun WorksheetPage(stack: List<Value>, redNegatives: Boolean, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var title by rememberSaveable { mutableStateOf("") }
    val camera = remember { Camera() }
    val activity = LocalActivity.current
    LaunchedEffect(camera.picture) {
        val picture = camera.picture ?: return@LaunchedEffect
        activity?.share(picture, title.trim())
        camera.picture = null
    }
    Scaffold(
        topBar = { TopBar(onClose) },
        bottomBar = {
            Buttons(
                onText = { activity?.share(stack.joinToString("\n", transform = Write::text), title.trim()) },
                onPicture = { camera.wanted = true },
            )
        },
    ) { inner ->
        val scroll = rememberScrollState()
        Column(
            Modifier
                .padding(
                    inner,
                ).consumeWindowInsets(
                    inner,
                ).imePadding()
                .fillMaxSize()
                .scrollbar(scroll.scrollIndicatorState)
                .verticalScroll(scroll)
                .padding(16.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
        ) {
            OutlinedTextField(
                title,
                { title = it.take(MAX_TITLE) },
                Modifier.widthIn(max = SHEET).fillMaxWidth().testTag("title field"),
                label = { Text(stringResource(R.string.worksheet_title)) },
                singleLine = true,
            )
            // Paper is white, also at night.
            AppTheme(night = false, phoneColours = false) {
                Sheet(stack, title.trim(), redNegatives, Modifier.widthIn(max = SHEET).photographed(camera))
            }
        }
    }
}

private val SHEET = 480.dp
private const val MAX_TITLE = 60

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(onClose: () -> Unit) = TopAppBar(
    title = { Text(stringResource(R.string.worksheet)) },
    navigationIcon = { IconButton(onClose) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) } },
)

/** Down here because the thumb is. */
@Composable
private fun Buttons(onText: () -> Unit, onPicture: () -> Unit) = Row(
    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
    Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
) {
    val each = Modifier.weight(1f, fill = false).widthIn(max = SHEET / 2).fillMaxWidth().heightIn(min = 48.dp)
    OutlinedButton(onText, each) { Text(stringResource(R.string.share_text)) }
    Button(onPicture, each) { Text(stringResource(R.string.share_picture)) }
}

@Composable
private fun Sheet(stack: List<Value>, title: String, redNegatives: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val date = remember { LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) }
    Column(modifier.fillMaxWidth().background(Color.White).testTag("sheet").padding(horizontal = 24.dp, vertical = 20.dp)) {
        if (title.isNotEmpty()) Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
        Text(date, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        stack.forEachIndexed { i, value ->
            HorizontalDivider(Modifier.padding(top = if (i == 0) 12.dp else 0.dp), color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 5.dp),
                Arrangement.spacedBy(16.dp),
                Alignment.CenterVertically,
            ) {
                Text("${stack.size - i}", color = colors.onSurfaceVariant, fontSize = 13.sp)
                val color = colorOf(value, redNegatives)
                MathText(Write.tex(value), Format.show(value), 24.sp, color, Modifier.weight(1f).testTag("sheet$i"), smallest = .05f)
            }
        }
    }
}

/** Takes a picture of something when it is drawn the next time, also of the part that is scrolled out of sight. */
@Stable
private class Camera {
    var wanted by mutableStateOf(false)
    var picture by mutableStateOf<Bitmap?>(null)
}

/** More pixels than that serve nobody, and a very long stack would need too much memory. */
private const val MOST_PIXELS = 24_000_000f

private fun Modifier.photographed(camera: Camera) = drawWithContent {
    drawContent()
    if (!camera.wanted) return@drawWithContent
    val scale = sqrt(MOST_PIXELS / (size.width * size.height)).coerceAtMost(1f)
    val bitmap = createBitmap((size.width * scale).toInt(), (size.height * scale).toInt())
    draw(this, layoutDirection, Canvas(bitmap.asImageBitmap()), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        scale(scale, Offset.Zero) { this@drawWithContent.drawContent() }
    }
    camera.wanted = false
    camera.picture = bitmap
}
