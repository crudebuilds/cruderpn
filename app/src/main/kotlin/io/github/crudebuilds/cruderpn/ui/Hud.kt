package io.github.crudebuilds.cruderpn.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.Entry
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.core.State
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.state.Aim
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Held
import io.github.crudebuilds.cruderpn.state.Landing
import io.github.crudebuilds.cruderpn.state.Notice

/** Shows what is about to happen, in the place of the line, before it does. */
@Composable
private fun Hud(modifier: Modifier, tag: String, content: @Composable RowScope.() -> Unit) = Row(
    modifier
        .fillMaxWidth()
        .heightIn(min = 54.dp)
        .background(MaterialTheme.colorScheme.primary)
        .padding(horizontal = 20.dp, vertical = 5.dp)
        .testTag(tag)
        .semantics { liveRegion = LiveRegionMode.Polite },
    Arrangement.spacedBy(14.dp),
    Alignment.CenterVertically,
    content,
)

/** While [held] is held: what it would make of the stack and what is typed. */
@Composable
fun ResultLine(held: Held, entry: Entry, result: Session?, modifier: Modifier = Modifier) = Hud(modifier, "result") {
    val color = MaterialTheme.colorScheme.onPrimary
    SmallFace(held.key.look.face, color, 26.sp)
    if (held.upTo != null) Text("1 – ${held.upTo}", color = color, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    // A field shows its own text.
    val typed = if (entry.level == null) Format.pretty(entry.text) else ""
    Text(typed, color = color.copy(alpha = .7f), fontSize = 20.sp, maxLines = 1)
    AnimatedContent(result, Modifier.weight(1f), contentAlignment = Alignment.CenterEnd, label = "result") { Result(it, level = 1) }
}

/** While something is held over the stack: where it would go, or what would come out. */
@Composable
fun AimLine(aim: Aim, now: State, result: Session?, modifier: Modifier = Modifier) = Hud(modifier, "aim") {
    val color = MaterialTheme.colorScheme.onPrimary
    val (what, at) = aim
    val onto = (at as? Landing.On)?.let { now.level(it.level) }
    if (onto != null && what is Dragged.OfKey) {
        SmallFace(what.key.look.face, color, 22.sp)
        Maths(onto, Modifier.weight(1f, fill = false))
        Text("→", color = color, fontSize = 22.sp)
        Box(Modifier.weight(1f)) { Result(result, aim.level) }
    } else if (onto != null) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Maths(onto, Modifier.weight(1f, fill = false))
            Text("&", color = color.copy(alpha = .7f), fontSize = 18.sp)
            (what as? Dragged.Level)?.let { now.level(it.level) }?.let { Maths(it, Modifier.weight(1f, fill = false)) }
        }
        Text(stringResource(R.string.combine), color = color, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    } else {
        Box(Modifier.weight(1f)) {
            when (what) {
                is Dragged.Level -> now.level(what.level)?.let { Maths(it) }
                is Dragged.Memory -> now.memory[what.name]?.let { Maths(it) }
                is Dragged.Line -> Text(Format.pretty(now.entry.text), color = color, fontSize = 22.sp, maxLines = 1)
                is Dragged.OfKey -> Unit
            }
        }
        val words = if (what is Dragged.Level) R.string.to_level else R.string.as_level
        Text(stringResource(words, aim.level), color = color, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Maths(value: Value, modifier: Modifier = Modifier) = MathText(
    Write.tex(value),
    Format.show(value),
    22.sp,
    MaterialTheme.colorScheme.onPrimary,
    modifier,
    Alignment.CenterStart,
    smallest = .3f,
)

/** What ends up on this level, or why nothing does. */
@Composable
private fun Result(result: Session?, level: Int) {
    val color = MaterialTheme.colorScheme.onPrimary
    Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
        val error = result?.error
        val value = result?.now?.level(level)
        when {
            error != null -> Text(wordsFor(Notice.Problem(error)), color = color, fontSize = 15.sp, maxLines = 2)
            value != null -> MathText(Write.tex(value), Format.show(value), 28.sp, color, Modifier.weight(1f), smallest = .3f)
            else -> CircularProgressIndicator(Modifier.size(24.dp), color, strokeWidth = 3.dp)
        }
    }
}
