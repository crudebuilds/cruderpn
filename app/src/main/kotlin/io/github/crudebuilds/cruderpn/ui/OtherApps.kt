package io.github.crudebuilds.cruderpn.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.net.toUri
import io.github.crudebuilds.cruderpn.R

/** Opens a page in the browser. */
fun Context.browse(
    @StringRes address: Int,
) = open(Intent(Intent.ACTION_VIEW, getString(address).toUri())) { say(R.string.no_browser, getString(address)) }

/** Opens a mail app with a mail to the project. Sending it is up to the person. */
fun Context.mail(subject: String, text: String = "", orElse: () -> Unit = { say(R.string.no_mail, getString(R.string.mail_address)) }) =
    open(
        Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(getString(R.string.mail_address)))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, text),
        orElse,
    )

private fun Context.open(what: Intent, orElse: () -> Unit) = try {
    startActivity(what)
} catch (_: ActivityNotFoundException) {
    orElse()
}
