package io.github.crudebuilds.cruderpn.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.core.content.FileProvider
import io.github.crudebuilds.cruderpn.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Lets the person pick an app and hands it the picture. */
suspend fun Activity.share(picture: Bitmap, title: String) {
    val file = withContext(Dispatchers.IO) {
        // The one from last time is overwritten, so nothing piles up. The system clears this folder too.
        val folder = File(cacheDir, "shared").apply { mkdirs() }
        File(folder, "worksheet.png").also { f -> f.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.shared", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The permission to read, and the small preview, go by the clip.
    send.clipData = ClipData.newUri(contentResolver, title, uri)
    letPick(send, title)
}

/** Lets the person pick an app and hands it the text. */
fun Activity.share(text: String, title: String) =
    letPick(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), title)

fun Context.toClipboard(text: String, label: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    // Android 13 and later show their own confirmation.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say(R.string.copied)
}

private fun Activity.letPick(send: Intent, title: String) {
    if (title.isNotEmpty()) send.putExtra(Intent.EXTRA_SUBJECT, title)
    // This app takes text as well, but here that would only double the stack.
    startActivity(Intent.createChooser(send, null).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(componentName)))
}
