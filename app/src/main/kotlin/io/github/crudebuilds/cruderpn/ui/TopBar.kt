package io.github.crudebuilds.cruderpn.ui

import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.crudebuilds.cruderpn.R

/** The name of a page and the way back from it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TopBar(
    @StringRes title: Int,
    onClose: () -> Unit,
) = TopAppBar(
    { Text(stringResource(title)) },
    navigationIcon = { IconButton(onClose) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) } },
)
