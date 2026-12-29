package io.github.crudebuilds.cruderpn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.util.strippedLicenseContent
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryDetailMode
import com.mikepenz.aboutlibraries.util.withJson
import io.github.crudebuilds.cruderpn.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything the app is built from. A tap shows the licence. The list is made by the build. */
@Composable
fun LicencesPage(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val libraries by produceState<Libs?>(null) {
        value = withContext(Dispatchers.IO) { Libs.Builder().withJson(context, R.raw.aboutlibraries).build() }
    }
    Scaffold(topBar = { TopBar(R.string.licences, onClose) }) { inner ->
        LibrariesContainer(
            libraries,
            Modifier.fillMaxSize().testTag("licences"),
            contentPadding = inner,
            detailMode = LibraryDetailMode.Dialog,
            // As it is written, because the library takes addresses in angle brackets for HTML.
            licenseDialogBody = { library, modifier ->
                Text(library.strippedLicenseContent, modifier, style = MaterialTheme.typography.bodySmall)
            },
        )
    }
}
