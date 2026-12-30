package io.github.crudebuilds.cruderpn.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * How a key looks, with a small [hint] of what holding it does. What it does is up to [behaviour], which gets its name and has to report
 * touches to `press`.
 */
@Composable
fun KeyButton(
    look: Look,
    modifier: Modifier,
    marked: Boolean = false,
    hint: Face? = null,
    behaviour: @Composable Modifier.(press: MutableInteractionSource, name: String) -> Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    val down by press.collectIsPressedAsState()
    val corner by animateDpAsState(if (down) 10.dp else 20.dp, label = "corner")
    val shape = RoundedCornerShape(corner)
    val name = nameOf(look)
    val (back, front) = when (look.tone) {
        Tone.ENTER -> colors.primary to colors.onPrimary
        Tone.SIGN -> colors.primaryContainer to colors.onPrimaryContainer
        Tone.DIGIT -> colors.surfaceContainerHigh to colors.onSurface
        Tone.FUNCTION -> colors.surfaceContainer to colors.onSurface
    }
    val frame = if (look.tone == Tone.ENTER) colors.onSurface else colors.primary
    Box(
        modifier
            .fillMaxSize()
            .clip(shape)
            .background(back)
            .indication(press, LocalIndication.current)
            .then(if (marked) Modifier.border(3.dp, frame, shape) else Modifier)
            .semantics { contentDescription = name }
            .behaviour(press, name),
        Alignment.Center,
    ) {
        Box(Modifier.clearAndSetSemantics { }) { FaceOf(look.face, front) }
        if (hint != null) {
            val place = Modifier.align(Alignment.TopEnd).padding(end = 9.dp, top = 4.dp).clearAndSetSemantics { }
            // A small letter, such as π, gets as tall as the capitals of the others.
            Box(place) { SmallFace(hint, front.copy(alpha = .65f), if (hint is Face.Maths) 16.sp else 11.sp) }
        }
    }
}

@Composable
fun nameOf(look: Look): String {
    if (look.name != null) return stringResource(look.name)
    return when (look.face) {
        is Face.Sign -> look.face.text
        is Face.Word -> stringResource(look.face.text)
        is Face.Maths, is Face.Icon -> error("A key that isn't readable needs a name")
    }
}

@Composable
private fun FaceOf(face: Face, color: Color) = when (face) {
    is Face.Icon -> Icon(painterResource(face.id), null, tint = color)
    is Face.Maths -> MathText(face.tex, "", if ("frac" in face.tex) 15.sp else 21.sp, color, align = Alignment.Center)
    is Face.Sign -> Label(face.text, color)
    is Face.Word -> Label(stringResource(face.text), color)
}

/** What reaches over the line. */
private val TALL = listOf("frac", "int")

/** A key's face in a line of text. */
@Composable
fun SmallFace(face: Face, color: Color, size: TextUnit = 15.sp) = when (face) {
    is Face.Icon -> Icon(painterResource(face.id), null, Modifier.size(18.dp), color)
    is Face.Maths -> MathText(face.tex, "", if (TALL.any { it in face.tex }) size * .75f else size, color, align = Alignment.Center)
    is Face.Sign -> SmallText(face.text, color, size)
    is Face.Word -> SmallText(stringResource(face.text), color, size)
}

/** It gets smaller where it doesn't fit. */
@Composable
private fun SmallText(text: String, color: Color, size: TextUnit) = BasicText(
    text,
    style = LocalTextStyle.current.merge(color = color, fontWeight = FontWeight.Medium),
    overflow = TextOverflow.Ellipsis,
    maxLines = 1,
    autoSize = TextAutoSize.StepBased(8.sp, size, 1.sp),
)

@Composable
private fun Label(text: String, color: Color) {
    val size = when (text.length) {
        1 -> 26.sp
        2, 3 -> 18.sp
        4, 5 -> 16.sp
        else -> 13.sp
    }
    Text(text, color = color, fontSize = size, fontWeight = FontWeight.Medium, softWrap = false, maxLines = 1)
}
