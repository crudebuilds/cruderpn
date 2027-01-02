package io.github.crudebuilds.cruderpn.state

import android.app.Application
import android.content.Context
import androidx.datastore.dataStoreFile
import io.github.crudebuilds.cruderpn.core.Calculator
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.core.maths.Format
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
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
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
        macros = listOf(Macro("Triple", listOf(Key.DUP, Key.DUP, Key.SUM)), Macro(keys = listOf(Key.MAX, Key.NEG))),
        used = Used(listOf('A', 'e'), listOf(Key.SIN, Key.LN)),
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
    fun `what was just saved is there at once, written or not`() = run { storage ->
        assertEquals(Saved(), storage.load())
        storage.save(example)
        assertEquals(example, storage.load())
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
        assertEquals(example.copy(used = Used()), with("used", "?"))
    }

    /** What 0.8-rc1 wrote, with every key it had in a macro. If this fails, people lose their macros or settings with the next update. */
    @Spec("MAC-6", "KEY-5", "GEN-5")
    @Test
    fun `an update keeps the macros, the settings and the keys`() {
        val keys = """
                ["D0", "D1", "D2", "D3", "D4", "D5", "D6", "D7", "D8", "D9", "DOT", "EEX", "X", "Y", "PI", "EULER", "PAREN", "SPACE",
                "ENTER", "CLEAR", "DUP", "OVER", "ROT", "SWAP", "DROP", "SOLVE", "SUM", "PRODUCT", "ADD", "SUB", "MUL", "DIV", "POW",
                "ROOT", "EQUATION", "MOD", "MIN", "MAX", "PCT", "PCT_ADD", "PCT_SUB", "PCT_CHANGE", "PCT_TOTAL", "SQRT", "SQUARE",
                "INV", "NEG", "EQUALS", "APPROX", "ROUND2", "ABS", "WHOLE", "FRACTION", "SIN", "COS", "TAN", "ASIN", "ACOS", "ATAN",
                "LN", "EXP", "LOG", "TEN_POW", "SIMPLIFY", "EXPAND", "FACTOR", "DIFF", "INTEGRATE"]
        """
        // It has Eval, which no board has by itself any more.
        val board = """
                ["SQUARE", "PAREN", "POW", "SQRT", "ENTER", "NEG", "CLEAR", "BACK", "SWAP", "D7", "D8", "D9", "DIV", "APPROX", "D4",
                "D5", "D6", "MUL", "PCT", "D1", "D2", "D3", "SUB", "EQUALS", "D0", "DOT", "SPACE", "ADD"]
        """
        val saved = """
            {"session":{"values":[{"type":"num","r":"1/3"},{"type":"form","e":{"type":"root","a":{"type":"lit","n":{"r":"2"}}}},{"type":"num","r":"1"}],
                "now":{"stack":[0,1],"line":"42","cursor":1},
                "past":[{"line":"1"},{"stack":[2],"line":"3"},{"stack":[0],"line":"2"}]},
            "settings":{"theme":"dark","redNegatives":false,"vibrate":false,"layout":{"main":"MODERN","arranged":{"CLASSIC":$board}}},
            "macros":[{"name":"Triple","keys":["DUP","DUP","SUM"]},{"keys":$keys}],
            "used":{"constants":["A","e"],"functions":["SIN","LN"]}}
        """
        file.parentFile!!.mkdirs()
        file.writeText(saved)
        val loaded = run { it.load() }
        val layout = loaded.settings.layout
        assertEquals(example.copy(macros = loaded.macros, settings = example.settings.copy(layout = layout)), loaded)
        assertEquals(Board.MODERN, layout.main)
        assertEquals(Json.decodeFromString<List<String>>(board), layout[Board.CLASSIC].map { it.name })
        assertEquals(listOf("Triple", ""), loaded.macros.map { it.name })
        assertEquals(example.macros[0], loaded.macros[0])
        assertEquals(Json.decodeFromString<List<String>>(keys), loaded.macros[1].keys.map { it.name })
        // And it is still there after this version has written it.
        run {
            it.save(loaded)
            untilWritten(loaded)
        }
        assertEquals(loaded, run { it.load() })
    }

    @Spec("GEN-5")
    @Test
    fun `settings from another version`() {
        // What an older one had, such as handwriting, and what a newer one may have.
        val decoded = SavedSerializer.decode(
            """{"settings":{"theme":"purple","fingerWrites":false,"vibrate":false,"sound":true},"paper":true,"weather":"fine"}""",
        )
        assertEquals(Saved(settings = Settings(vibrate = false)), decoded)
    }
}
