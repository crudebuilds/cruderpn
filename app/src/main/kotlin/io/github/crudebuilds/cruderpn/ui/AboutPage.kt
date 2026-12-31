package io.github.crudebuilds.cruderpn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.crudebuilds.cruderpn.R

@Composable
fun AboutPage(onLicences: () -> Unit, onClose: () -> Unit) = GroupedPage(R.string.about, onClose) {
    val context = LocalContext.current
    val version = version()
    val freeSoftware = stringResource(R.string.free_software)
    val useful = stringResource(R.string.useful)
    val support = stringResource(R.string.support)
    Group {
        fact(version, freeSoftware)
        link(R.string.licences, R.string.licences_text, onLicences)
    }
    Group {
        link(R.string.mail, R.string.mail_address) { context.mail(version) }
        link(R.string.website, R.string.website_address) { context.browse(R.string.website_url) }
        link(R.string.source, R.string.source_text) { context.browse(R.string.source_url) }
        link(R.string.privacy, R.string.privacy_text) { context.browse(R.string.privacy_url) }
    }
    Group { fact(useful, support) }
}

/** The app with its version, as it should be in a report. */
@Composable
internal fun version(): String {
    val context = LocalContext.current
    val app = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    return stringResource(R.string.version, app.versionName.orEmpty(), app.longVersionCode)
}
