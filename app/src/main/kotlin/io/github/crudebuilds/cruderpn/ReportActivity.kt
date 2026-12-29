package io.github.crudebuilds.cruderpn

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.net.toUri
import io.github.crudebuilds.cruderpn.ui.AppTheme
import io.github.crudebuilds.cruderpn.ui.ReportPage

/** Shows the [CrashReport]. It has a process of its own, because the one with the fault is about to end, and touches nothing that is saved. */
class ReportActivity : ComponentActivity() {
    private val report by lazy { CrashReport(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val text = report.read() ?: return goOn()
        setContent {
            AppTheme(isSystemInDarkTheme(), phoneColours = true) {
                ReportPage(text, onCopy = { copy(text) }, onMail = { mail(text) }, onGoOn = ::goOn)
            }
        }
    }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(getString(R.string.report_subject), text))
        // Android 13 and later show their own confirmation.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say(R.string.copied)
    }

    /** Opens a mail app with everything filled in. Sending it is up to the person. */
    private fun mail(text: String) {
        val mail = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(getString(R.string.report_address)))
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.report_subject))
            .putExtra(Intent.EXTRA_TEXT, getString(R.string.report_mail, text))
        try {
            startActivity(mail)
        } catch (_: ActivityNotFoundException) {
            say(R.string.report_no_mail)
        }
    }

    private fun say(
        @StringRes words: Int,
    ) = Toast.makeText(this, words, Toast.LENGTH_LONG).show()

    private fun goOn() {
        report.delete()
        startActivity(Intent(this, MainActivity::class.java).addFlags(CrashReport.ALONE))
        finish()
    }
}
