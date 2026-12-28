package org.stylorpn.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.stylorpn.core.maths.Format
import org.stylorpn.core.maths.NeedsAlgebra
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
        // A level that was being edited can still go back.
        val open = load(save(quick.type("9", quick.open(typed, 5))))
        assertEquals(typed.now.level(5), quick.type("CANCEL", open).now.level(1))
    }

    /** What version 0.4 saved. If this fails, people lose their stack with the next update. */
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
        assertEquals("1/3 | 1.41 | 2x-y=x^2/Sin(x)", s.shown())
        assertEquals(Entry("12", 1, s.now.stack[0]), s.now.entry)
        assertEquals(mapOf('A' to s.now.stack[0]), s.now.memory)
        assertEquals(listOf(1, 0), s.past.map { it.stack.size })
        assertEquals(Entry("5", level = 1), s.future.single().entry)
        assertEquals(Json.parseToJsonElement(saved), Json.parseToJsonElement(save(s)))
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
        for (bad in listOf("""{"values":[],"now":{"stack":[3]}}""", """{"values":[{"type":"num","r":"1/0"}],"now":{}}""", "{}")) {
            assertFailsWith<SerializationException>(bad) { load(bad) }
        }
    }

    @Spec("GEN-5")
    @Test
    fun `the format of older versions can still be read`() {
        val saved = "stylo2\n42\nBf7\nf1/3\n'√2\nd3/2\n'x+1"
        assertEquals("1/3 | √2 | 1.5 | x+1", OldSession.decode(saved).shown())
        assertEquals("42", OldSession.decode(saved).now.entry.text)
        assertEquals("7", Format.show(OldSession.decode(saved).now.memory.getValue('B')))
        assertEquals("19.99 | 1/3+1/4", OldSession.decode("stylo1\n42\nAf5\nXf6\nd1999/100\nrubbish\n'1/3+1/4").shown())
        for (rubbish in listOf(null, "", "rubbish", "stylo9\n1\nf1")) assertEquals(Session(), OldSession.decode(rubbish))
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
}
