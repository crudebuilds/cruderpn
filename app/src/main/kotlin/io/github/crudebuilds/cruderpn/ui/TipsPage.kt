package io.github.crudebuilds.cruderpn.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.crudebuilds.cruderpn.R

/** What isn't to be seen at once, in the order of the page. TipsTest does what each of them says. */
enum class Tip(
    @StringRes val group: Int,
    @StringRes val title: Int,
    /** It can name the key that says Enter, or = in the regular way. */
    @StringRes val text: Int,
    val before: Example? = null,
    val after: Example? = null,
    val onlyRpn: Boolean = false,
) {
    INSERT(R.string.tips_stack, R.string.tip_insert, R.string.tip_insert_text, Example("1 [6] 9"), Example("1 6 [4] 9")),
    WORK_INSIDE(
        R.string.tips_stack,
        R.string.tip_inside,
        R.string.tip_inside_text,
        Example("1 [3] 5"),
        Example("[4] 5"),
        onlyRpn = true,
    ),
    CHANGE(R.string.tips_stack, R.string.tip_change, R.string.tip_change_text, Example("1 [6] 9"), Example("1 [7] 9")),
    USE_KEY_ON(R.string.tips_stack, R.string.tip_key_on, R.string.tip_key_on_text, Example("5 [16] 3"), Example("5 [4] 3")),
    SWIPE(R.string.tips_stack, R.string.tip_swipe, R.string.tip_swipe_text, Example("1 [6] 9"), Example("1 9")),
    CROSS_OUT(R.string.tips_stack, R.string.tip_pen, R.string.tip_pen_text, Example("1 [6] 9"), Example("1 9")),
    SUM(R.string.keys, R.string.tip_sum, R.string.tip_sum_text, Example("[1] [3] [5]"), Example("[9]")),
    FRACTION(R.string.keys, R.string.tip_exact, R.string.tip_exact_text, Example("[0.75]"), Example("[3/4]")),
    COPY(R.string.keys, R.string.tip_copy, R.string.tip_copy_text, Example("1 [6]"), Example("1 6 [6]"), onlyRpn = true),
    SPACE(R.string.keys, R.string.tip_space, R.string.tip_space_text, onlyRpn = true),
    HIDDEN_SIGNS(R.string.keys, R.string.tip_signs, R.string.tip_signs_text),
    LISTS(R.string.keys, R.string.tip_lists, R.string.tip_lists_text),
    ;

    companion object {
        fun all(regular: Boolean) = entries.filter { !regular || !it.onlyRpn }
    }
}

/** A stack, written with level 1 last. What is in brackets stands out. */
class Example(text: String) {
    private val levels = text.split(' ')
    val values = levels.map { it.trim('[', ']') }
    val marked = levels.map { it.startsWith('[') }
}

@Composable
fun TipsPage(regular: Boolean, onClose: () -> Unit) = GroupedPage(R.string.tips, onClose) {
    val enter = if (regular) "=" else stringResource(R.string.enter)
    for ((group, tips) in Tip.all(regular).groupBy { it.group }) {
        val words = tips.associateWith { stringResource(it.title) to stringResource(it.text, enter) }
        Group(group) {
            for ((tip, said) in words) {
                val (title, text) = said
                fact(title, text, if (tip.before == null || tip.after == null) null else ({ Change(tip.before, tip.after) }))
            }
        }
    }
}

@Composable
private fun Change(before: Example, after: Example) {
    val spoken = stringResource(R.string.tip_change_spoken, before.values.joinToString(), after.values.joinToString())
    Row(
        Modifier.clearAndSetSemantics { contentDescription = spoken },
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        Stack(before)
        Text("→", style = MaterialTheme.typography.bodyMedium)
        Stack(after)
    }
}

/** As on the calculator: the last one at the bottom, and a mark as on a level that is selected. */
@Composable
private fun Stack(example: Example) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.background(colors.surfaceContainer, RoundedCornerShape(8.dp)).padding(4.dp), horizontalAlignment = Alignment.End) {
        for ((value, marked) in example.values zip example.marked) {
            Text(
                value,
                Modifier
                    .background(if (marked) colors.secondaryContainer else Color.Transparent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp),
                if (marked) colors.onSecondaryContainer else colors.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
