package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Problem
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SavingTest {
    private val quick = Calculator()

    private fun save(s: Session) = Json.encodeToString(s)

    private fun load(s: String) = Json.decodeFromString<Session>(s)

    @Spec("GEN-5")
    @Test
    fun `work goes on where it stopped`() {
        val typed = quick.type("1 ENTER 3 ÷ 2 √ 1.5 ENTER () x + 1 ENTER 7 STO:B 4 ENTER 5 + UNDO 42 LEFT")
        val loaded = load(save(typed))
        assertEquals(typed, loaded)
        assertEquals("1/3 | √2 | 1.5 | x+1 | 7 | 4", loaded.shown())
        assertEquals("542" to 2, loaded.now.entry.run { text to cursor })
        // The way back is still there, and so is the root that a decimal came from.
        assertEquals("1/3 | √2 | 1.5 | x+1 | 7", quick.type("UNDO", loaded).shown())
        val decimal = load(save(quick.type("2 √ ½.5")))
        assertEquals("√2", quick.type("½.5", decimal).shown())
        assertEquals(false, load(save(quick.type("ANGLE_UNIT"))).degrees)
        assertEquals(true, load(save(quick.type("REGULAR"))).regular)
        // A level that was being edited can still go back.
        val open = load(save(quick.type("9", quick.open(typed, 5))))
        assertEquals(typed.now.level(5), quick.type("CANCEL", open).now.level(1))
    }

    /** An example of what is on people's phones. If this fails, they lose their stack with the next update. */
    @Spec("GEN-5")
    @Test
    fun `the saved format never changes`() {
        val saved = """
            {"values":[
                {"type":"num","r":"1/3"},
                {"type":"num","r":"141/100","decimal":true,"exact":{"e":{"type":"root","a":{"type":"lit","n":{"r":"2"}}}}},
                {"type":"form","e":{"type":"eq",
                    "a":{"type":"add","terms":[{"type":"mul","factors":[{"type":"lit","n":{"r":"2"}},{"type":"sym","name":"x"}]},{"type":"neg","a":{"type":"sym","name":"y"}}]},
                    "b":{"type":"div","a":{"type":"pow","a":{"type":"sym","name":"x"},"b":{"type":"lit","n":{"r":"2"}}},"b":{"type":"call","name":"Sin","args":[{"type":"sym","name":"x"}]}}}}
            ],
            "now":{"stack":[0,1,2],"line":"12","cursor":1,"origin":0,"memory":{"A":0}},
            "past":[{"stack":[0]},{}],
            "future":[{"line":"5","level":1,"stack":[2]}]}
        """
        val s = load(saved)
        assertEquals("1/3 | 1.41 | 2x-y=x^2/sin(x)", s.shown())
        assertEquals(Entry("12", 1, s.now.stack[0]), s.now.entry)
        assertEquals(mapOf('A' to s.now.stack[0]), s.now.memory)
        assertEquals(listOf(1, 0), s.past.map { it.stack.size })
        assertEquals(Entry("5", level = 1), s.future.single().entry)
        assertEquals(Json.parseToJsonElement(saved), Json.parseToJsonElement(save(s)))
    }

    /** The same for the steps, which files from the first test versions don't have. */
    @Spec("GEN-5")
    @Test
    fun `the saved format of the steps never changes`() {
        val saved = """
            {"values":[{"type":"num","r":"3"},{"type":"num","r":"4"},{"type":"num","r":"7"}],
            "now":{"stack":[2],"steps":[0]},
            "past":[{"stack":[0,1]}],
            "steps":[{"task":{"type":"add","terms":[{"type":"lit","n":{"r":"3"}},{"type":"lit","n":{"r":"4"}}]},"results":[2]}]}
        """
        val s = load(saved)
        assertEquals(listOf("3 + 4 = 7"), s.now.worksheet.steps.map { it.text })
        assertEquals(s, load(save(s)))
        assertEquals(Json.parseToJsonElement(save(s)), Json.parseToJsonElement(save(load(save(s)))))
        assertEquals(s.now, quick.type("3 ENTER 4 +").now)
    }

    @Spec("GEN-5")
    @Test
    fun `each value is saved once`() {
        val s = (1..60).fold(quick.type("1 ENTER 7 ÷")) { s, _ -> quick.type("ENTER", s) }
        assertEquals(1, Regex("1/7").findAll(save(s)).count())
    }

    @Spec("GEN-5")
    @Test
    fun `damaged data is noticed`() {
        for (bad in listOf(
            """{"values":[],"now":{"stack":[3]}}""",
            """{"values":[],"now":{"steps":[0]}}""",
            """{"values":[{"type":"num","r":"1/0"}],"now":{}}""",
            "{}",
        )) {
            assertFailsWith<SerializationException>(bad) { load(bad) }
        }
    }

    @Spec("GEN-5")
    @Test
    fun `whatever was calculated can be saved`() {
        val random = Random(11)
        val keys = Key.entries.filter { it !in Key.SIMPLIFY..Key.INTEGRATE }
        var s = Session()
        var full = 0
        repeat(1500) { n ->
            val key = if (random.nextInt(3) == 0) Key.digit(random.nextInt(10)) else keys[random.nextInt(keys.size)]
            s = try {
                quick.press(s, key)
            } catch (_: NeedsAlgebra) {
                s
            }
            if (n % 10 == 0) {
                assertEquals(s.copy(error = null), load(save(s)))
                if (s.now.stack.isNotEmpty()) full++
            }
        }
        assertTrue(full > 50, "The stack was nearly always empty")
    }

    /** Android gives the thread that saves about a megabyte for its calls. Half of that has to do. */
    private fun withLittleMemory(work: () -> Unit) {
        var fault: Throwable? = null
        Thread(null, { fault = runCatching(work).exceptionOrNull() }, "saving", 512L shl 10).run {
            start()
            join()
        }
        fault?.let { throw it }
    }

    @Spec("GEN-8")
    @Test
    fun `whatever is on the stack can be read again, however deep it is`() {
        val deepest = "1/(1+".repeat(49) + "x" + ")".repeat(49)
        val s = quick.paste(quick.paste(Session(), deepest), List(4999) { "x" }.joinToString("+"))
        assertEquals(2, s.now.stack.size)
        withLittleMemory { assertEquals(s, load(save(s))) }
        // One more is too much, and nothing changes.
        for (more in listOf("1/(1+$deepest)", "x".repeat(10_000))) {
            val after = quick.paste(s, more)
            assertEquals(Problem.OVERFLOW to s.now, after.error?.problem to after.now, more.take(20))
        }
    }

    @Spec("GEN-8", "GEN-4")
    @Test
    fun `a key pressed again and again stops before the value is too large`() {
        // The other way goes through a decimal, which remembers what it was.
        for ((start, keys) in listOf("x ENTER" to listOf("SIN"), "2 √" to listOf("SIN", "½.5"))) {
            val steps = (0..<200).runningFold(quick.type(start)) { s, n -> quick.type(keys[n % keys.size], s) }
            val stopped = steps.first { it.error != null }
            assertEquals(Problem.OVERFLOW, stopped.error?.problem)
            withLittleMemory { assertEquals(stopped.copy(error = null), load(save(stopped))) }
            // What is there already is no obstacle.
            assertEquals("", quick.type("DROP", stopped).shown())
        }
    }
}
