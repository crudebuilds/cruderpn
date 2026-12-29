package io.github.crudebuilds.cruderpn

import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.temporal.ChronoUnit

/** What went wrong when the app failed, in a file on the phone until the person has seen it. The app itself never sends it anywhere. */
class CrashReport(private val context: Context) {
    private val file = File(context.filesDir, "crash.txt")

    /** The report, or null if nothing went wrong. */
    fun read(): String? = try {
        file.takeIf { it.exists() }?.readText()
    } catch (_: IOException) {
        null
    }

    fun delete() {
        file.delete()
    }

    /** From here on, a fault that ends the app leads to [ReportActivity]. */
    fun catchFaults() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(Catcher(this, if (before is Catcher) before.next else before))
    }

    /** Android still gets the fault from here, as the [next] one. It ends the process, and it may count how often apps fail. */
    private class Catcher(private val report: CrashReport, val next: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, fault: Throwable) = try {
            report.write(fault)
        } finally {
            next?.uncaughtException(thread, fault)
        }
    }

    private fun write(fault: Throwable) {
        file.writeText(describe(fault))
        // Not possible while the app is in the background. Then MainActivity does it the next time.
        context.startActivity(Intent(context, ReportActivity::class.java).addFlags(ALONE))
    }

    private fun describe(fault: Throwable): String {
        val app = context.packageManager.getPackageInfo(context.packageName, 0)
        return """
            |CrudeRPN ${app.versionName} (${app.longVersionCode})
            |Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}
            |${Instant.now().truncatedTo(ChronoUnit.SECONDS)}
            |
            |${fault.stackTraceToString().take(LONGEST)}
            """.trimMargin()
    }

    companion object {
        /** In place of whatever the app had open before. */
        const val ALONE = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK

        /** An endless recursion repeats itself, and other apps only take so much text. */
        private const val LONGEST = 50_000
    }
}
