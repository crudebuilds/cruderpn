package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Check
import io.github.crudebuilds.cruderpn.core.maths.Evaluator
import io.github.crudebuilds.cruderpn.core.maths.Expr
import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Print
import io.github.crudebuilds.cruderpn.core.maths.Symja
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.expr
import kotlinx.serialization.json.Json
import java.util.Random
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Does what nobody would think of: thousands of keys and gestures in no order, but the same ones every time. */
class RandomTest {
    private val quick = Calculator()
    private val texts = listOf("1/3", "-2", "√2", "x+1", "2x=78", "1.5", "π", "1 2 3", "1,5", "sin(30°)", "", ")(", "1e999", "🙂", "((((")

    /** Something to do, with words for it. */
    private fun Random.next(s: Session): Pair<String, () -> Session> {
        fun <T> oneOf(all: List<T>) = all[nextInt(all.size)]
        // Also levels that aren't there.
        val a = nextInt(s.now.stack.size + 2)
        val b = nextInt(s.now.stack.size + 2)
        val key = oneOf(Key.entries)
        val digit = Key.digit(nextInt(10))
        val letter = oneOf(MEMORIES.toList())
        val text = oneOf(texts)
        val macro = Macro(keys = List(3) { oneOf(Macro.KEYS.toList()) })
        return when (nextInt(26)) {
            0 -> "select $a" to { quick.select(s, a) }
            1 -> "remove $a" to { quick.remove(s, a) }
            2 -> "move $a to $b" to { quick.move(s, a, b) }
            3 -> "insert the line at $a" to { quick.insertLine(s, a) }
            4 -> "drop $a on $b" to { quick.combine(s, a, b, Key.SUB) }
            5 -> "edit $a" to { quick.edit(s, a) }
            6 -> "open $a" to { quick.open(s, a) }
            7 -> "store $letter" to { quick.store(s, letter) }
            8 -> "recall $letter" to { quick.recall(s, letter) }
            9 -> "paste $text" to { quick.paste(s, text) }
            10 -> "run ${macro.keys}" to { quick.run(s, macro) }
            in 11..16 -> "$digit" to { quick.press(s, digit) }
            17 -> "regular ${!s.regular}" to { quick.choose(s, !s.regular) }
            else -> "$key" to { quick.press(s, key) }
        }
    }

    /** Own arithmetic and Symja check each other: what was asked has to be worth as much as the answer. */
    @Spec("ALG-4")
    @Test
    fun `every step on the worksheet is true`() {
        val calculator = Calculator(Symja())
        val keys = Key.entries.filter { it.kind == KeyKind.ONE_VALUE || it.kind == KeyKind.TWO_VALUES } - Key.EQUATION - Key.ROUND2
        val numbers = listOf("2", "3", "-3", "30", "1/3", "-2/3", "0.5", "-1.25", "19.99", "√2", "1-√5", "π", "e", "x", "x+1", "√x")
        var checked = 0
        for (seed in 0..<250) {
            val random = Random(seed.toLong())
            var s = Session()
            repeat(12) {
                val used = s.now.stack
                s = if (used.size < 2 || random.nextInt(4) == 0) {
                    calculator.paste(s, numbers[random.nextInt(numbers.size)])
                } else {
                    calculator.press(s, keys[random.nextInt(keys.size)])
                }
                val (task, results) = s.now.steps.lastOrNull() ?: return@repeat
                // The cosine of an angle that large is too much for the plain numbers of the check, though not for the calculator.
                if (task.any { it is Expr.Lit && it.n.r.bits > 60 && it.n.r.toDouble() > 1e6 }) return@repeat
                assertTrue(
                    Check.same(task, results.single().expr, unsure = true),
                    "Seed $seed: ${Write.text(task)} = ${results.map(Write::text)}",
                )
                checked++
            }
        }
        assertTrue(checked > 1000, "Only $checked")
    }

    /** A formula with the keys that write it in the regular way, and what it is worth by plain numbers: NaN if it isn't real. */
    private class Typed(val keys: String, worth: Double, val level: Int) {
        val worth = if (worth.isFinite()) worth else Double.NaN
    }

    /** What is nothing but for the rounding of plain numbers has to be nothing. */
    private fun tidy(x: Double) = if (abs(x) < 1e-9) 0.0 else x

    private fun Random.formula(depth: Int): Typed {
        fun inside(e: Typed, level: Int) = if (e.level < level) "() ${e.keys} ()" else e.keys

        fun part() = formula(depth - 1)
        if (depth == 0 || nextInt(5) == 0) {
            val n = nextInt(40) / if (nextInt(3) == 0) 4.0 else 1.0
            val digits = if (n % 1 == 0.0) "${n.toInt()}" else "$n"
            return if (nextInt(5) == 0) Typed("$digits +/−", -n, 2) else Typed(digits, n, 5)
        }
        val a = part()
        val b = part()
        return when (nextInt(12)) {
            0, 1 -> Typed("${a.keys} + ${inside(b, 3)}", a.worth + b.worth, 1)
            2 -> Typed("${a.keys} − ${inside(b, 3)}", a.worth - b.worth, 1)
            3, 4 -> Typed("${inside(a, 3)} × ${inside(b, 4)}", a.worth * b.worth, 3)
            5 -> Typed("${inside(a, 3)} ÷ ${inside(b, 4)}", a.worth / tidy(b.worth), 3)
            6 -> Typed("${inside(a, 5)} x²", a.worth * a.worth, 4)
            7 -> Typed("${inside(a, 5)} 1/x", 1 / tidy(a.worth), 4)
            8 -> Typed("√ ${a.keys} ()", sqrt(tidy(a.worth)), 5)
            9 -> Typed("SIN ${a.keys} ()", tidy(sin(Math.toRadians(a.worth))), 5)
            10 -> Typed("LOG ${a.keys} ()", tidy(log10(tidy(a.worth))), 5)
            else -> nextInt(30).let { Typed("${a.keys} + $it %", a.worth * (1 + it / 100.0), 1) }
        }
    }

    @Spec("REG-1", "REG-2", "REG-4", "REG-5")
    @Test
    fun `the regular way agrees with plain numbers`() {
        val calculator = Calculator(Symja())
        val start = calculator.choose(Session(), regular = true)
        var checked = 0
        for (seed in 0..<500) {
            val random = Random(seed.toLong())
            val first = random.formula(3)
            val more = random.formula(1)
            // The second line goes on with the result of the first.
            val lines = listOf(first.keys to first.worth, "× () ${more.keys} ()" to first.worth * more.worth)
            var s = start
            for ((keys, worth) in lines) {
                val before = s.now.stack.size
                s = calculator.type("$keys ENTER", s)
                if (worth.isNaN()) break
                assertEquals(before + 1, s.now.stack.size, "Seed $seed: $lines gave ${s.error?.problem} for ${s.now.entry}")
                val got = Evaluator.decimal(s.now.stack.last().expr)?.r?.toDouble()
                assertEquals(worth, got ?: Double.NaN, 1e-6 * maxOf(1.0, abs(worth)), "Seed $seed: $lines gave ${s.shown()}")
                checked++
            }
        }
        assertTrue(checked > 500, "Only $checked")
    }

    @Spec("GEN-5", "CALC-5", "SHARE-7")
    @Test
    fun `no order of keys breaks anything`() {
        repeat(600) { seed ->
            val random = Random(seed.toLong())
            var s = Session()
            val done = ArrayList<String>()
            repeat(50) {
                val (name, act) = random.next(s)
                done += name
                try {
                    val next = act()
                    check(s, next)
                    s = next
                } catch (_: NeedsAlgebra) {
                    // Not here.
                } catch (e: Throwable) {
                    throw AssertionError("After $done", e)
                }
            }
            sendThereAndBack(s, done)
            assertEquals(s.copy(error = null), Json.decodeFromString<Session>(Json.encodeToString(s)), "$done")
        }
        assertTrue(sheets > 200, "Only $sheets had steps")
    }

    /** What someone gets who is sent the worksheet: the same stack, and the same way to it. */
    private fun sendThereAndBack(s: Session, done: List<String>) {
        val sheet = s.now.worksheet
        if (sheet.steps.isEmpty()) return
        sheets++
        val text = sheet.text("1. = 2", "30. Dezember 2026")
        val there = quick.paste(Session(), text)
        assertEquals(null, there.error, "$done $text")
        assertEquals(text, there.now.worksheet.text("1. = 2", "30. Dezember 2026"), "$done")
        for (unchanged in listOf(
            text,
            sheet.copy(steps = emptyList()).text("", ""),
        )) {
            assertTrue(Worksheet.isSame(unchanged, unchanged), unchanged)
        }
        sheet.markdown("", "today", Print(2))
        assertEquals(State(), quick.press(there, Key.UNDO).now)
    }

    private var sheets = 0

    private fun check(before: Session, after: Session) {
        // What can't be done changes nothing.
        if (after.error != null) assertEquals(before.now.stack to before.now.memory, after.now.stack to after.now.memory)
        val new = after.now.stack - before.now.stack.toSet()
        // What is shown can be edited, so it has to be readable.
        for (v in new) Expr.parse(Write.text(v))
        if (new.isEmpty() || after.future.isNotEmpty() || after.now.entry.level != null) return
        val undone = quick.press(after, Key.UNDO)
        assertEquals(before.now.stack to before.now.memory, undone.now.stack to undone.now.memory)
        assertEquals(after.now.stack, quick.press(undone, Key.REDO).now.stack)
    }
}
