package io.github.crudebuilds.cruderpn.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Calculation
import io.github.crudebuilds.cruderpn.core.Worksheet
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.state.Theme
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.sqrt

/** The stack on one sheet, with the steps that led to it, as it will be sent. */
@Composable
fun WorksheetPage(worksheet: Worksheet, redNegatives: Boolean, onReuse: (List<Value>) -> Unit, onClose: () -> Unit) {
    var withSteps by rememberSaveable { mutableStateOf(true) }
    val sheet = if (withSteps) worksheet else worksheet.copy(steps = emptyList())
    val date = remember { LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) }
    val print = LocalPrint.current
    val titleField = rememberTextFieldState()
    val title = titleField.text.trim().toString()
    val camera = remember { Camera() }
    val activity = LocalActivity.current
    LaunchedEffect(camera.picture) {
        val picture = camera.picture ?: return@LaunchedEffect
        try {
            activity?.share(picture, title)
        } catch (_: IOException) {
            activity?.say(R.string.no_space)
        }
        camera.picture = null
    }

    var form by rememberSaveable { mutableStateOf<TextForm?>(null) }
    val drafts = rememberSaveableStateHolder()
    form?.let {
        val text = when (it) {
            TextForm.PLAIN -> sheet.text(title, date)
            TextForm.MARKDOWN -> sheet.markdown(title, date, print)
        }
        // Keeps what was changed for as long as it belongs to the same text.
        return drafts.SaveableStateProvider("$it ${text.hashCode()}") { DraftPage(it, text, title) { form = null } }
    }

    BackHandler(onBack = onClose)
    Scaffold(
        topBar = { TopBar(R.string.worksheet, onClose) },
        bottomBar = {
            Buttons(
                onMarkdown = { form = TextForm.MARKDOWN },
                onText = { form = TextForm.PLAIN },
                onPicture = { camera.wanted = true },
            )
        },
    ) { inner ->
        val scroll = rememberScrollState()
        Column(
            Modifier
                .padding(inner)
                .consumeWindowInsets(inner)
                .imePadding()
                .fillMaxSize()
                .scrollbar(scroll.scrollIndicatorState)
                .verticalScroll(scroll)
                .padding(16.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
        ) {
            OutlinedTextField(
                titleField,
                Modifier.widthIn(max = SHEET).fillMaxWidth().testTag("title field"),
                label = { Text(stringResource(R.string.worksheet_title)) },
                inputTransformation = atMost(MAX_TITLE),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            if (worksheet.steps.isNotEmpty()) StepsSwitch(withSteps) { withSteps = it }
            // Paper is white, also at night.
            AppTheme(Theme.LIGHT, phoneColours = false) {
                Sheet(sheet, title, date, redNegatives, onReuse, Modifier.widthIn(max = SHEET).photographed(camera))
            }
        }
    }
}

private val SHEET = 480.dp
private const val MAX_TITLE = 60

@Composable
private fun StepsSwitch(on: Boolean, onChange: (Boolean) -> Unit) =
    SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = SHEET).fillMaxWidth()) {
        listOf(false to R.string.without_steps, true to R.string.with_steps).forEachIndexed { i, (steps, words) ->
            SegmentedButton(steps == on, { onChange(steps) }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(stringResource(words)) }
        }
    }

/** Down here because the thumb is. */
@Composable
private fun Buttons(onMarkdown: () -> Unit, onText: () -> Unit, onPicture: () -> Unit) = Row(
    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
) {
    val each = Modifier.weight(1f, fill = false).widthIn(max = SHEET / 3).fillMaxWidth().heightIn(min = 48.dp)
    val padding = PaddingValues(horizontal = 8.dp)
    OutlinedButton(onMarkdown, each, contentPadding = padding) { Text(stringResource(R.string.share_markdown)) }
    OutlinedButton(onText, each, contentPadding = padding) { Text(stringResource(R.string.share_text)) }
    Button(onPicture, each, contentPadding = padding) { Text(stringResource(R.string.share_picture)) }
}

@Composable
private fun Sheet(
    sheet: Worksheet,
    title: String,
    date: String,
    redNegatives: Boolean,
    onReuse: (List<Value>) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val (stack, steps) = sheet
    Column(modifier.fillMaxWidth().background(Color.White).testTag("sheet").padding(horizontal = 24.dp, vertical = 20.dp)) {
        if (title.isNotEmpty()) Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
        Text(date, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        steps.forEachIndexed { i, step -> Step(i + 1, step) { onReuse(step.results) } }
        if (steps.isNotEmpty()) {
            val words = stringResource(R.string.worksheet_stack)
            Text(words, Modifier.padding(top = 16.dp, bottom = 4.dp), colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        stack.forEachIndexed { i, value ->
            HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 5.dp),
                Arrangement.spacedBy(16.dp),
                Alignment.CenterVertically,
            ) {
                Text("${stack.size - i}", color = colors.onSurfaceVariant, fontSize = 13.sp)
                val color = colorOf(value, redNegatives)
                ValueText(value, 24.sp, color, Modifier.weight(1f).testTag("sheet$i"), smallest = .05f)
            }
        }
    }
}

/** One calculation. A long one goes on in the next row. */
@Composable
private fun Step(number: Int, step: Calculation, onReuse: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val print = LocalPrint.current
    // After nothing at all, a sign has as much room on its left as on its right, and isn't taken for the sign of a number.
    val pieces = remember(step, print) { step.tex(print).mapIndexed { i, piece -> if (i == 0) piece else "{}$piece" } }
    val reuse = stringResource(R.string.reuse)
    Row(
        Modifier
            .fillMaxWidth()
            .testTag("step$number")
            .clickable(onClick = onReuse)
            .clearAndSetSemantics {
                contentDescription = step.text
                onClick(reuse) {
                    onReuse()
                    true
                }
            }.heightIn(min = 48.dp)
            .padding(vertical = 6.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text("$number.", color = colors.onSurfaceVariant, fontSize = 13.sp)
        FlowRow(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            for (piece in pieces) MathText(piece, "", 20.sp, colors.onSurface, align = Alignment.CenterStart, smallest = .05f)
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
