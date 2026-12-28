package io.github.crudebuilds.cruderpn.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.R
import io.github.crudebuilds.cruderpn.core.SIGNS
import io.github.crudebuilds.cruderpn.core.State
import io.github.crudebuilds.cruderpn.core.maths.Form
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.expr
import io.github.crudebuilds.cruderpn.core.together
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Aim
import io.github.crudebuilds.cruderpn.state.Dragged
import io.github.crudebuilds.cruderpn.state.Landing
import io.github.crudebuilds.cruderpn.state.Menu

/** The open [menu], if it belongs to this level. */
@Composable
fun StackMenu(menu: Menu?, level: Int, now: State, onAction: (Action) -> Unit, onCopy: (level: Int) -> Unit) = when (menu) {
    is Menu.OfLevel -> if (menu.level == level) LevelMenu(level, onAction, onCopy) else Unit
    is Menu.Combine -> if (menu.onto == level) CombineMenu(menu, now, onAction) else Unit
    null -> Unit
}

/** Beside the number of the level, so that this stays in sight. */
private val BESIDE = DpOffset(56.dp, 0.dp)

@Composable
private fun LevelMenu(level: Int, onAction: (Action) -> Unit, onCopy: (level: Int) -> Unit) {
    val close = { onAction(Action.Show(null)) }

    @Composable
    fun Item(
        @DrawableRes icon: Int,
        @StringRes name: Int,
        onClick: () -> Unit,
    ) = DropdownMenuItem(
        text = { Text(stringResource(name)) },
        onClick = {
            close()
            onClick()
        },
        leadingIcon = { Icon(painterResource(icon), null) },
    )
    DropdownMenu(true, close, Modifier.testTag("menu"), BESIDE) {
        val dragged = Dragged.Level(level)
        Item(R.drawable.ic_edit, R.string.edit) { onAction(Action.EditInPlace(level)) }
        Item(R.drawable.ic_content_copy, R.string.copy) { onCopy(level) }
        Item(R.drawable.ic_library_add, R.string.duplicate) { onAction(Action.Duplicate(level)) }
        if (level > 1) {
            Item(R.drawable.ic_swap_vert, R.string.move_to_1) { onAction(Action.Drop(Aim(dragged, Landing.Gap(1)))) }
            Item(R.drawable.ic_add, R.string.sum_to_here) { onAction(Action.SumTo(level)) }
        }
        Item(R.drawable.ic_delete, R.string.remove) { onAction(Action.Remove(dragged)) }
    }
}

/** Shows the whole calculation for each sign, so that nobody has to think about which value comes first. */
@Composable
private fun CombineMenu(menu: Menu.Combine, now: State, onAction: (Action) -> Unit) {
    val onto = now.level(menu.onto) ?: return
    val from = now.level(menu.from) ?: return
    DropdownMenu(true, { onAction(Action.Show(null)) }, Modifier.testTag("menu"), BESIDE) {
        for (sign in SIGNS) {
            val value = Form(together(sign, onto.expr, from.expr))
            val color = MaterialTheme.colorScheme.onSurface
            DropdownMenuItem(
                text = { MathText(Write.tex(value), Format.show(value), 22.sp, color, width = 220.dp, smallest = .3f) },
                onClick = { onAction(Action.Combine(menu.from, menu.onto, sign)) },
                modifier = Modifier.testTag("sign $sign"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            )
        }
    }
}
