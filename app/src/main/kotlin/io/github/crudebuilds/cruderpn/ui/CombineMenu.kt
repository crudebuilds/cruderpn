package io.github.crudebuilds.cruderpn.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.crudebuilds.cruderpn.core.SIGNS
import io.github.crudebuilds.cruderpn.core.State
import io.github.crudebuilds.cruderpn.core.maths.Form
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.expr
import io.github.crudebuilds.cruderpn.core.together
import io.github.crudebuilds.cruderpn.state.Action
import io.github.crudebuilds.cruderpn.state.Menu

/** Shows the whole calculation for each sign, so that nobody has to think about which value comes first. */
@Composable
fun CombineMenu(menu: Menu.Combine, now: State, onAction: (Action) -> Unit) {
    val onto = now.level(menu.onto) ?: return
    val from = now.level(menu.from) ?: return
    // Beside the number of the level, so that this stays in sight.
    DropdownMenu(true, { onAction(Action.Show(null)) }, Modifier.testTag("menu"), DpOffset(56.dp, 0.dp)) {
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
