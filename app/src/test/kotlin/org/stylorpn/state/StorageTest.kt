package org.stylorpn.state

import android.app.Application
import android.content.Context
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.stylorpn.core.Calculator
import org.stylorpn.core.Key
import org.stylorpn.core.Macro
import org.stylorpn.core.Session
import org.stylorpn.core.Spec
import org.stylorpn.core.maths.Format
import java.io.ByteArrayOutputStream

/** The real file. The plain application stands in for ours, which would open the same one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class StorageTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val file = context.dataStoreFile(FileStorage.FILE)

    /** One run of the app, which ends as abruptly as when the phone kills it. */
    private fun <T> run(use: suspend (Storage) -> T): T = runBlocking {
        val job = Job()
        try {
            use(FileStorage(context, CoroutineScope(job + Dispatchers.IO)))
        } finally {
            job.cancelAndJoin()
        }
    }

    private fun Session.press(vararg keys: Key) = keys.fold(this) { s, k -> Calculator().press(s, k) }

    private fun Session.shown() = now.stack.map(Format::show)

    private suspend fun untilWritten(saved: Saved) = withTimeout(10_000) {
        while (!file.exists() || runCatching { SavedSerializer.decode(file.readText()) }.getOrNull() != saved) delay(5)
    }

    private val example = Saved(
        Session().press(Key.D1, Key.ENTER, Key.D3, Key.DIV, Key.D2, Key.SQRT, Key.D4, Key.D2, Key.LEFT),
        Settings(Theme.DARK, redNegatives = false, vibrate = false, layout = KeyLayout(Board.MODERN).put(Board.CLASSIC, Key.SQUARE, 0)),
        paper = true,
        macros = listOf(Macro("Triple", listOf(Key.DUP, Key.DUP, Key.SUM)), Macro(keys = listOf(Key.MAX, Key.NEG))),
    )

    @Spec("GEN-5")
    @Test
    fun `everything is there the next time, with every step to undo`() {
        assertEquals(Saved(), run { it.load() })
        run {
            it.save(example)
            untilWritten(example)
        }
        val loaded = run { it.load() }
        assertEquals(example, loaded)
        // Back to before the root was taken, and then before the division.
        assertEquals(listOf("1/3"), loaded.session.press(Key.UNDO).shown())
        assertEquals(listOf("1"), loaded.session.press(Key.UNDO, Key.UNDO).shown())
    }

    @Spec("GEN-5")
    @Test
    fun `the newest of many states wins`() = run { storage ->
        val states = (0..9).runningFold(example.session) { s, i -> s.press(Key.digit(i)) }.map { example.copy(session = it) }
        states.forEach(storage::save)
        untilWritten(states.last())
    }

    @Spec("GEN-5")
    @Test
    fun `a file that can't be read doesn't stop the app`() {
        for (damaged in listOf("", "{", "[]", "null", "\u0000\u0001", "[".repeat(100_000))) {
            file.parentFile!!.mkdirs()
            file.writeText(damaged)
            assertEquals(Saved(), run { it.load() })
        }
    }

    @Spec("GEN-5")
    @Test
    fun `one damaged part doesn't cost the others`() {
        val bytes = ByteArrayOutputStream()
        runBlocking { SavedSerializer.writeTo(example, bytes) }
        val saved = Json.parseToJsonElement(bytes.toString()).jsonObject

        fun with(part: String, damaged: String) = SavedSerializer.decode(JsonObject(saved + (part to JsonPrimitive(damaged))).toString())
        assertEquals(example.copy(session = Session()), with("session", "?"))
        // Every number in it divided by nothing.
        val zeros = bytes.toString().replace("1/3", "1/0")
        assertNotEquals(bytes.toString(), zeros)
        assertEquals(example.copy(session = Session()), SavedSerializer.decode(zeros))
        assertEquals(example.copy(settings = Settings()), with("settings", "?"))
        // A macro with a key that this version doesn't know.
        assertEquals(
            example.copy(macros = example.macros.take(1)),
            SavedSerializer.decode(bytes.toString().replace("\"MAX\"", "\"LATER\"")),
        )
        assertEquals(example.copy(paper = false), with("paper", "?"))
    }

    @Spec("GEN-5")
    @Test
    fun `settings from another version`() {
        val decoded = SavedSerializer.decode("""{"settings":{"theme":"purple","vibrate":false,"sound":true},"weather":"fine"}""")
        assertEquals(Saved(settings = Settings(vibrate = false)), decoded)
    }

    @Spec("GEN-5", "KEY-5")
    @Test
    fun `what version 0_3_2 saved comes along, once`() {
        val old = context.getSharedPreferences("calculator", Context.MODE_PRIVATE)
        old
            .edit()
            .putString("session", "stylo2\n'42\nAf1/3\nf7\n'x^2")
            .putBoolean("pen", true)
            .putString("theme", "DARK")
            .putBoolean("vibrate", false)
            .putString("keys", "MODERN")
            .commit()
        val loaded = run { it.load() }
        assertEquals(listOf("7", "x^2"), loaded.session.shown())
        assertEquals("42", loaded.session.now.entry.text)
        assertEquals(setOf('A'), loaded.session.now.memory.keys)
        assertEquals(Settings(Theme.DARK, vibrate = false, layout = KeyLayout(Board.MODERN)), loaded.settings)
        assertTrue(loaded.paper)
        assertFalse(old.contains("session"))
        assertEquals(loaded, run { it.load() })
    }
}
