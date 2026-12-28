package io.github.crudebuilds.cruderpn.smoke

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import java.util.concurrent.ArrayBlockingQueue

/** Opens what is shared as any other app would, with no more rights than it was given. */
class Receiver : Activity() {
    class Received(val width: Int, val height: Int, val text: String?)

    @Suppress("DEPRECATION") // The replacement needs Android 13.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val picture = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uri ->
            contentResolver.openInputStream(uri)!!.use(BitmapFactory::decodeStream)
        }
        received.offer(Received(picture?.width ?: 0, picture?.height ?: 0, intent.getStringExtra(Intent.EXTRA_TEXT)))
        finish()
    }

    companion object {
        val received = ArrayBlockingQueue<Received>(1)
    }
}
