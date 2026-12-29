package io.github.crudebuilds.cruderpn

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.state.Page
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Starting the app with something to take in. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [OLDEST, NEWEST], qualifiers = PHONE)
class ReceiveTest {
    private fun shared(flags: Int = 0) = Intent(ApplicationProvider.getApplicationContext<Context>(), MainActivity::class.java)
        .setAction(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "1/3\n2")
        .addFlags(flags)

    private fun ActivityScenario<MainActivity>.levels(): Int {
        var levels = -1
        for (i in 1..500) {
            shadowOf(Looper.getMainLooper()).idle()
            onActivity { a ->
                a.model.state.value.let {
                    levels = if (it.page == Page.LOADING ||
                        it.busy
                    ) {
                        -1
                    } else {
                        it.session.now.stack.size
                    }
                }
            }
            // Some more rounds, in case something comes that shouldn't.
            if (i > 60 && levels >= 0) break
            Thread.sleep(10)
        }
        return levels
    }

    @Spec("SHARE-5")
    @Test
    fun theAppStartsWithTheTextOnlyOnce() {
        ActivityScenario.launch<MainActivity>(shared()).use {
            assertEquals(2, it.levels())
            it.recreate()
            assertEquals(2, it.levels())
        }
    }

    @Spec("SHARE-5")
    @Test
    fun openedAgainFromTheRecentAppsItIsNotTakenAgain() {
        ActivityScenario.launch<MainActivity>(shared(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).use { assertEquals(0, it.levels()) }
    }
}
