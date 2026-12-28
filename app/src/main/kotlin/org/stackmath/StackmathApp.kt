package org.stackmath

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.stackmath.core.maths.Symja
import org.stackmath.state.FileStorage
import org.stackmath.state.Storage

/** What there is one of, however often the screen is opened and closed. */
class StackmathApp : Application() {
    /** Goes on when the screen is gone, so that the last step still gets saved. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val storage: Storage by lazy { FileStorage(this, scope) }
    val symja by lazy { Symja().apply { warmUp() } }
}
