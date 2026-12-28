package org.stylorpn

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.stylorpn.core.Key

private val GAP = 6.dp
/** Kept at hand below the paper. */
val PAPER_KEYS = listOf(Key.BACK, Key.APPROX, Key.ENTER, Key.EQUALS)
/** Keys that are used several times in a row leave the function page open. */
private val STAYING = setOf(Key.BACK, Key.ROT, Key.LEFT, Key.RIGHT, Key.UNDO, Key.REDO)

@Composable
fun KeyPad(m: CalcModel, modifier: Modifier = Modifier) {
    val board = m.board
    val keys = m.settings.layout[board]
    var place = 0
    Column(modifier.padding(GAP), Arrangement.spacedBy(GAP)) {
        board.places.forEachIndexed { row, widths ->
            KeyRow(Modifier.weight(1f)) {
                if (row == 0) FunctionsKey(m, Modifier.weight(1f))
                for (width in widths) {
                    val at = place++; val k = keys[at]
                    if (m.arranging) Place(m, k, at, Modifier.weight(width))
                    else WorkingKey(m, k, Modifier.weight(width)) { m.press(k); if (k !in STAYING) m.functions = false }
                }
            }
        }
    }
}

@Composable
fun PaperKeys(m: CalcModel, modifier: Modifier = Modifier) = KeyRow(modifier.padding(GAP)) {
    for (k in PAPER_KEYS) WorkingKey(m, k, Modifier.weight(if (k == Key.ENTER) 2f else 1f)) { m.press(k) }
}

@Composable
private fun KeyRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(GAP), content = content)

@Composable
private fun FunctionsKey(m: CalcModel, modifier: Modifier) {
    KeyButton(Look(Face.Maths("f(x)"), R.string.key_functions, if (m.functions) Tone.ENTER else Tone.FUNCTION), modifier.testTag("functions")) { press, _ ->
        tapOrDrag(m, null, "", press) { m.functions = !m.functions }
    }
}

/** A key that also accepts a stack level, and can be dropped on one itself. */
@Composable
private fun WorkingKey(m: CalcModel, k: Key, modifier: Modifier, onTap: () -> Unit) {
    var hover by remember { mutableStateOf(false) }
    KeyButton(KEYS.getValue(k), modifier.testTag("key $k"), hover) { press, name ->
        dropTarget(m, { d -> (d as? Dragged.Level)?.takeIf { k.usesStack } }, { hover = it }) { d -> m.act { pressAt(it, d.level, k) } }
            .tapOrDrag(m, Dragged.OfKey(k).takeIf { k.usesStack }, name, press, onTap = onTap)
    }
}

/** A place on the pad while the keys are being arranged. Drop a key here, or tap one key and then another. */
@Composable
private fun Place(m: CalcModel, k: Key, at: Int, modifier: Modifier) {
    var hover by remember { mutableStateOf(false) }
    KeyButton(KEYS.getValue(k), modifier.testTag("place $k"), marked = hover || m.picked == k) { press, name ->
        dropTarget(m, { it as? Dragged.OfKey }, { hover = it }) { d -> m.put(d.key, at) }
            .tapOrDrag(m, Dragged.OfKey(k), name, press) { m.picked.let { if (it == null) m.picked = k else m.put(it, at) } }
    }
}

@Composable
fun KeyButton(look: Look, modifier: Modifier, marked: Boolean = false, behaviour: @Composable Modifier.(press: MutableInteractionSource, name: String) -> Modifier) {
    val c = MaterialTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    val down by press.collectIsPressedAsState()
    val corner by animateDpAsState(if (down) 10.dp else 20.dp, label = "corner")
    val shape = RoundedCornerShape(corner)
    val name = look.name?.let { stringResource(it) } ?: when (look.face) { is Face.Sign -> look.face.text; is Face.Word -> stringResource(look.face.text); else -> "" }
    val (back, front) = when (look.tone) {
        Tone.ENTER -> c.primary to c.onPrimary
        Tone.SIGN -> c.primaryContainer to c.onPrimaryContainer
        Tone.DIGIT -> c.surfaceContainerHigh to c.onSurface
        Tone.FUNCTION -> c.surfaceContainer to c.onSurface
    }
    Box(
        modifier.fillMaxSize().clip(shape).background(back).indication(press, LocalIndication.current)
            .then(if (marked) Modifier.border(3.dp, if (look.tone == Tone.ENTER) c.onSurface else c.primary, shape) else Modifier)
            .semantics { contentDescription = name }.behaviour(press, name),
        Alignment.Center,
    ) { Box(Modifier.clearAndSetSemantics { }) { FaceOf(look.face, front) } }
}

@Composable
private fun FaceOf(face: Face, color: Color) = when (face) {
    is Face.Icon -> Icon(painterResource(face.id), null, tint = color)
    is Face.Maths -> MathText(face.tex, "", if ("frac" in face.tex) 15.sp else 21.sp, color, align = Alignment.Center)
    is Face.Sign -> Label(face.text, color)
    is Face.Word -> Label(stringResource(face.text), color)
}

@Composable
private fun Label(text: String, color: Color) = Text(
    text, color = color, maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium,
    fontSize = when (text.length) { 1 -> 26.sp; 2, 3 -> 18.sp; 4, 5 -> 16.sp; else -> 13.sp },
)
