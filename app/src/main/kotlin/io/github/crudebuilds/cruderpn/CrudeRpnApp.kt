package io.github.crudebuilds.cruderpn

import android.app.Application
import io.github.crudebuilds.cruderpn.core.maths.Symja
import io.github.crudebuilds.cruderpn.state.FileStorage
import io.github.crudebuilds.cruderpn.state.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** What there is one of, however often the screen is opened and closed. */
class CrudeRpnApp : Application() {
    /** Goes on when the screen is gone, so that the last step still gets saved. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val storage: Storage by lazy { FileStorage(this, scope) }
    val symja by lazy { Symja().apply { warmUp() } }

    override fun onCreate() {
        super.onCreate()
        // A fault on the page that shows them is left to Android, or it would go round in circles.
        if (getProcessName() == packageName) CrashReport(this).catchFaults()
    }
}
