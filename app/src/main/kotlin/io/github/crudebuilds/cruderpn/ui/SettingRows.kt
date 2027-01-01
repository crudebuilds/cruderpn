package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** A page made of [Group]s. */
@Composable
internal fun GroupedPage(
    @StringRes title: Int,
    onClose: () -> Unit,
    groups: @Composable () -> Unit,
) {
    BackHandler(onBack = onClose)
    val behind = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(topBar = { TopBar(title, onClose, behind) }, containerColor = behind) { inner ->
        val scroll = rememberScrollState()
        Column(
            Modifier.padding(inner).fillMaxSize().scrollbar(scroll.scrollIndicatorState).verticalScroll(scroll).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { groups() }
    }
}

/** Rows that belong together, as one block. To add a setting, name it in the [rows] of its group. */
@Composable
internal fun Group(
    @StringRes title: Int? = null,
    rows: GroupScope.() -> Unit,
) = Column(
    // On a tablet, a switch at the far end would be a long way from its name.
    Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
    Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
) {
    if (title != null) {
        Text(
            stringResource(title),
            Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp).semantics { heading() },
            MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmall,
        )
    }
    val all = GroupScope().apply(rows).rows
    all.forEachIndexed { k, row -> row(ListItemDefaults.segmentedShapes(k, all.size)) }
}

/** Brighter than what is behind, also in the dark. Why something can't be switched on stays readable. */
@Composable
private fun rowColours() = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceBright,
    disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

internal class GroupScope {
    val rows = mutableListOf<@Composable (ListItemShapes) -> Unit>()

    /** Only to read. */
    fun fact(title: String, text: String, picture: (@Composable () -> Unit)? = null) {
        rows += { shapes ->
            SegmentedListItem(shapes, trailingContent = picture, supportingContent = { Text(text) }, colors = rowColours()) { Text(title) }
        }
    }

    fun toggle(
        @StringRes title: Int,
        @StringRes text: Int?,
        on: Boolean,
        enabled: Boolean = true,
        onChange: (Boolean) -> Unit,
    ) {
        rows += { shapes ->
            SegmentedListItem(
                { onChange(!on) },
                shapes,
                Modifier.semantics {
                    role = Role.Switch
                    toggleableState = ToggleableState(on)
                },
                enabled,
                trailingContent = { Switch(on, onCheckedChange = null, enabled = enabled) },
                supportingContent = text?.let { { Text(stringResource(it)) } },
                colors = rowColours(),
            ) { Text(stringResource(title)) }
        }
    }

    /** One of the [options], from a list that opens. */
    fun <T> choice(
        @StringRes title: Int,
        options: List<T>,
        chosen: T,
        words: @Composable (T) -> String,
        onChoose: (T) -> Unit,
    ) {
        rows += { shapes ->
            Box {
                var open by rememberSaveable { mutableStateOf(false) }
                SegmentedListItem(
                    { open = true },
                    shapes,
                    Modifier.semantics { role = Role.DropdownList },
                    supportingContent = { Text(words(chosen)) },
                    colors = rowColours(),
                ) { Text(stringResource(title)) }
                val mark = MaterialTheme.colorScheme.secondaryContainer
                DropdownMenu(open, { open = false }, Modifier.testTag("menu"), DpOffset(16.dp, 0.dp)) {
                    for (option in options) {
                        DropdownMenuItem(
                            { Text(words(option)) },
                            {
                                onChoose(option)
                                open = false
                            },
                            Modifier.testTag("choose $option").background(if (option == chosen) mark else Color.Unspecified),
                        )
                    }
                }
            }
        }
    }

    /** Leads to another page, or out of the app. */
    fun link(
        @StringRes title: Int,
        @StringRes text: Int,
        onOpen: () -> Unit,
    ) = link(title, { stringResource(text) }, onOpen)

    fun link(
        @StringRes title: Int,
        text: @Composable () -> String,
        onOpen: () -> Unit,
    ) {
        rows += { shapes ->
            SegmentedListItem(
                onOpen,
                shapes,
                Modifier.semantics { role = Role.Button },
                supportingContent = { Text(text()) },
                colors = rowColours(),
            ) { Text(stringResource(title)) }
        }
    }
}
