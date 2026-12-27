package org.stylorpn.core

enum class Key {
    D0, D1, D2, D3, D4, D5, D6, D7, D8, D9, DOT, EEX, SPC, PI, FORMULA, PAREN,
    ENTER, BACK, DEL, ON, UNDO, LEFT, RIGHT, UP, DOWN, EDIT,
    ADD, SUB, MUL, DIV, POW, ROOT, SQRT, SQUARE, INV, NEG, EVAL, TO_NUM, AB,
    DUP, OVER, ROT, SWAP, DROP, CLEAR, DUP2, DROP2, DEPTH,
    PICK, ROLL, ROLLD, DROPN, KEEP,
    PCT, PCT_ADD, PCT_SUB, PCT_CHANGE, PCT_TOTAL, ROUND2, ABS, IP, FP, MOD, MIN, MAX,
    STO, RCL, PURGE,
    VAR1, VAR2, VAR3, VAR4, VAR5, VAR6, STO1, STO2, STO3, STO4, STO5, STO6;

    companion object {
        fun digit(n: Int) = entries[n]
        fun recall(n: Int) = entries[VAR1.ordinal + n]
        fun store(n: Int) = entries[STO1.ordinal + n]
    }
}

/**
 * Everything the calculator remembers. [stack] has level 1 last. A [line] starting with ' is a formula.
 * [editing] is the value that was on level 1 before it was brought into the line, so ON can put it back.
 */
data class State(
    val stack: List<Value> = emptyList(), val line: String = "", val cursor: Int = line.length,
    val memory: Map<Char, Num> = emptyMap(), val editing: Value? = null,
)

/** [pointer] is the level chosen in the interactive stack, or 0 when it is closed. */
data class Session(val now: State = State(), val past: List<State> = emptyList(), val message: String = "", val pointer: Int = 0) {
    /** One line per item, for saving between runs. [decode] reads it back. */
    fun encode(): String {
        val stack = if (now.editing == null) now.stack else now.stack + now.editing
        val line = if (now.editing == null) now.line else ""
        return (listOf(VERSION, line) + now.memory.map { (k, v) -> "$k${encode(v)}" } + stack.map(::encode)).joinToString("\n")
    }

    companion object {
        private const val VERSION = "stylo1"

        private fun encode(v: Value) = when (v) {
            is Num -> (if (v.decimal) "d" else "f") + v.r
            is Formula -> "'" + v.text
        }

        private fun num(s: String): Num {
            val (n, d) = (s.drop(1) + "/1").split('/')
            return Num(Rational.of(n.toBigInteger(), d.toBigInteger()), s[0] == 'd')
        }

        fun decode(s: String?): Session {
            val l = s?.split('\n').orEmpty()
            if (l.size < 2 || l[0] != VERSION) return Session()
            val memory = LinkedHashMap<Char, Num>()
            val stack = ArrayList<Value>()
            return try {
                for (t in l.drop(2)) when (t[0]) {
                    '\'' -> stack += Formula(t.drop(1))
                    in Evaluator.MEMORIES -> memory[t[0]] = num(t.drop(1))
                    else -> stack += num(t)
                }
                Session(State(stack, l[1], memory = memory))
            } catch (e: RuntimeException) { Session() }
        }
    }
}

object Calculator {
    private const val MAX_UNDO = 100
    private const val MAX_LINE = 80
    private val onLevel = setOf(Key.PICK, Key.ROLL, Key.ROLLD, Key.DROPN, Key.KEEP)

    /** Applies one key. A key that fails changes nothing but the message. */
    fun press(s: Session, key: Key): Session {
        val idle = s.now.line.isEmpty()
        return when {
            key == Key.UNDO || key == Key.LEFT && idle && s.pointer == 0 -> undo(s)
            key == Key.UP && idle ->
                if (s.now.stack.isEmpty()) s.copy(message = "Stack is empty") else s.copy(pointer = minOf(s.pointer + 1, s.now.stack.size), message = "")
            s.pointer == 0 -> apply(s) { run(key) }
            key == Key.DOWN -> s.copy(pointer = s.pointer - 1, message = "")
            key == Key.ENTER || key == Key.ON || key == Key.LEFT || key == Key.RIGHT -> s.copy(pointer = 0, message = "")
            key == Key.BACK || key == Key.DROP -> remove(s, s.pointer)
            key in onLevel -> apply(s) { moveLevel(key, s.pointer) }.let { it.copy(pointer = minOf(s.pointer, it.now.stack.size)) }
            else -> apply(s) { run(key) }
        }
    }

    /** Takes one level out of the stack, whatever is above or below it. */
    fun remove(s: Session, level: Int): Session =
        if (level !in 1..s.now.stack.size) s
        else apply(s) { st.removeAt(st.size - level) }.let { it.copy(pointer = minOf(s.pointer, it.now.stack.size)) }

    /** Puts something written with the pen on the command line, then carries out [sign] if there is one. */
    fun write(s: Session, ink: Ink): Session = apply(s) {
        if (ink.text != null) {
            enter()
            setLine(if (Num.parse(ink.text) != null) ink.text else "'${ink.text}")
        }
        if (ink.sign != null) act(when (ink.sign) { '+' -> Key.ADD; '-' -> Key.SUB; '*' -> Key.MUL; '/' -> Key.DIV; else -> Key.EVAL })
    }

    private fun undo(s: Session): Session {
        val last = s.past.lastOrNull() ?: return s.copy(message = "Nothing to undo", pointer = 0)
        return Session(last, s.past.dropLast(1))
    }

    private fun apply(s: Session, f: Op.() -> Unit): Session = try {
        val next = Op(s.now).apply(f).result()
        // Typing alone isn't a step: UNDO takes back whole operations.
        val typed = next.stack == s.now.stack && next.memory == s.now.memory
        Session(next, if (typed) s.past else (s.past + s.now).takeLast(MAX_UNDO))
    } catch (e: CalcError) {
        s.copy(message = e.message!!)
    }

    private class Op(state: State) {
        val st = state.stack.toMutableList()
        private var line = state.line
        private var cursor = state.cursor
        private val memory = state.memory.toMutableMap()
        private var editing = state.editing
        private val inFormula get() = line.startsWith("'")

        fun result() = State(st.toList(), line, cursor, memory.toMap(), editing)

        fun run(k: Key) {
            if (k <= Key.D9) type("${k.ordinal}") else if (!inFormula || !writeFormula(k)) act(k)
        }

        // --- Command line ---

        fun setLine(t: String) { line = t; cursor = t.length }

        private fun type(t: String) {
            if (line.length + t.length > MAX_LINE) return
            line = line.take(cursor) + t + line.drop(cursor)
            cursor += t.length
        }

        private fun inNumber(c: Char) = c.isDigit() || c == '.' || c == 'E'
        private val before get() = line.take(cursor).takeLastWhile(::inNumber)
        private val number get() = before + line.drop(cursor).takeWhile(::inNumber)

        /** Inside a formula the signs are written instead of carried out. Returns false for keys that end it. */
        private fun writeFormula(k: Key): Boolean {
            val sign = when (k) {
                Key.ADD -> "+"; Key.SUB, Key.NEG -> "-"; Key.MUL -> "*"; Key.DIV -> "/"; Key.POW -> "^"; Key.SQRT -> "√"
                Key.SQUARE -> "^2"; Key.INV -> "1/"; Key.PI -> "π"; Key.PCT -> "/100"
                Key.PAREN -> "()"
                in Key.VAR1..Key.VAR6 -> "${Evaluator.MEMORIES[k.ordinal - Key.VAR1.ordinal]}"
                else -> return k == Key.SPC || k == Key.FORMULA
            }
            type(sign)
            if (k == Key.PAREN) cursor--
            return true
        }

        fun act(k: Key) {
            when (k) {
                Key.DOT -> if ('.' !in number && 'E' !in number) type(".")
                Key.EEX -> if ('E' !in number) type(if (before.any { it.isDigit() }) "E" else "1E")
                Key.SPC -> if (line.isNotEmpty() && line.getOrNull(cursor - 1) != ' ') type(" ")
                Key.FORMULA -> { enter(); setLine("'") }
                Key.PAREN -> { enter(); setLine("'()"); cursor-- }
                Key.ON -> { setLine(""); editing?.let { st += it }; editing = null }
                Key.BACK -> when {
                    line.isEmpty() -> raw(1)
                    cursor > (if (inFormula && line.length > 1) 1 else 0) -> { line = line.removeRange(cursor - 1, cursor); cursor-- }
                }
                Key.DEL -> if (line.isEmpty()) st.clear() else if (cursor < line.length) line = line.removeRange(cursor, cursor + 1)
                Key.LEFT -> cursor = maxOf(cursor - 1, if (inFormula) 1 else 0)
                Key.RIGHT -> if (line.isEmpty()) act(Key.SWAP) else cursor = minOf(cursor + 1, line.length)
                Key.UP -> cursor = if (inFormula) 1 else 0
                Key.DOWN -> if (line.isEmpty()) act(Key.EDIT) else cursor = line.length
                Key.EDIT -> { val (v) = raw(1); editing = v; setLine(Format.edit(v)) }
                Key.ENTER -> if (line.isBlank()) act(Key.DUP) else enter()
                Key.NEG -> if (line.isEmpty() || line.endsWith(' ')) one { -it } else flipSign()
                Key.CLEAR -> { st.clear(); setLine(""); editing = null }
                Key.DUP -> { val (a) = raw(1); st += listOf(a, a) }
                Key.DUP2 -> { val (a, b) = raw(2); st += listOf(a, b, a, b) }
                Key.OVER -> { val (a, b) = raw(2); st += listOf(a, b, a) }
                Key.ROT -> { val (a, b, c) = raw(3); st += listOf(b, c, a) }
                Key.SWAP -> { val (a, b) = raw(2); st += listOf(b, a) }
                Key.DROP -> raw(1)
                Key.DROP2 -> raw(2)
                Key.DEPTH -> { enter(); st += Num(Rational.of(st.size.toLong())) }
                Key.PI -> { enter(); st += Num.PI }
                Key.ADD -> two { a, b -> a + b }
                Key.SUB -> two { a, b -> a - b }
                Key.MUL -> two { a, b -> a * b }
                Key.DIV -> two { a, b -> a / b }
                Key.POW -> two { a, b -> a.pow(b) }
                Key.ROOT -> two { a, b -> a.pow(Num(Rational.ONE) / b) }
                Key.SQRT -> one { it.sqrt() }
                Key.SQUARE -> one { it * it }
                Key.INV -> one { Num(Rational.ONE) / it }
                Key.EVAL -> one { it }
                Key.TO_NUM -> one { it.copy(decimal = true) }
                Key.AB -> one {
                    if (it.decimal && !Format.fitsAsFraction(it)) throw CalcError("No simple fraction")
                    it.copy(decimal = !it.decimal)
                }
                Key.PCT -> two { a, b -> a * b / Num.HUNDRED }
                Key.PCT_ADD -> two { a, b -> a + a * b / Num.HUNDRED }
                Key.PCT_SUB -> two { a, b -> a - a * b / Num.HUNDRED }
                Key.PCT_CHANGE -> two { a, b -> (b - a) * Num.HUNDRED / a }
                Key.PCT_TOTAL -> two { a, b -> b * Num.HUNDRED / a }
                Key.ROUND2 -> one { it.round(2) }
                Key.ABS -> one { if (it.r.sign < 0) -it else it }
                Key.IP -> one { it.whole() }
                Key.FP -> one { it - it.whole() }
                Key.MOD -> two { a, b -> a.mod(b) }
                Key.MIN -> two { a, b -> if (b < a) b else a }
                Key.MAX -> two { a, b -> if (b > a) b else a }
                Key.STO -> { val (v, n) = raw(2); memory[name(n)] = number(v) }
                Key.RCL -> { val (n) = raw(1); recall(name(n)) }
                Key.PURGE -> { val (n) = raw(1); memory.remove(name(n)) }
                in Key.VAR1..Key.VAR6 -> { enter(); recall(Evaluator.MEMORIES[k.ordinal - Key.VAR1.ordinal]) }
                in Key.STO1..Key.STO6 -> { val (v) = raw(1); memory[Evaluator.MEMORIES[k.ordinal - Key.STO1.ordinal]] = number(v) }
                else -> Unit
            }
        }

        fun moveLevel(k: Key, n: Int) {
            val at = st.size - n
            when (k) {
                Key.PICK -> st += st[at]
                Key.ROLL -> st += st.removeAt(at)
                Key.ROLLD -> st.add(at, st.removeAt(st.size - 1))
                Key.DROPN -> repeat(n) { st.removeAt(st.size - 1) }
                else -> repeat(at) { st.removeAt(0) }
            }
        }

        fun enter() {
            if (inFormula) {
                var t = line.drop(1)
                t += ")".repeat(maxOf(0, t.count { it == '(' } - t.count { it == ')' }))
                if (t.isNotEmpty()) {
                    Evaluator(t, memory, dryRun = true).run()
                    st += Num.parse(t) ?: Formula(t)
                }
            } else for (t in line.split(' ').filter { it.isNotEmpty() })
                st += Num.parse(t.removeSuffix("-").removeSuffix("E")) ?: throw CalcError("Syntax error")
            setLine("")
            editing = null
        }

        // --- Stack ---

        private fun raw(n: Int): List<Value> {
            enter()
            if (st.size < n) throw CalcError("Too few arguments")
            return st.takeLast(n).also { repeat(n) { st.removeAt(st.size - 1) } }
        }

        private fun number(v: Value) = when (v) { is Num -> v; is Formula -> Evaluator(v.text, memory).run() }
        private fun one(f: (Num) -> Num) { val (a) = raw(1); st += f(number(a)) }
        private fun two(f: (Num, Num) -> Num) { val (a, b) = raw(2); st += f(number(a), number(b)) }

        private fun flipSign() {
            val at = line.take(cursor).indexOfLast { it == ' ' || it == 'E' } + 1
            val minus = line.getOrNull(at) == '-'
            line = line.take(at) + if (minus) line.drop(at + 1) else "-" + line.drop(at)
            cursor = maxOf(at, cursor + if (minus) -1 else 1)
        }

        /** 'A, as in 19 ENTER 'A STO. */
        private fun name(v: Value) = (v as? Formula)?.text?.singleOrNull()?.takeIf { it in Evaluator.MEMORIES } ?: throw CalcError("Needs a name like 'A")
        private fun recall(name: Char) { st += memory[name] ?: throw CalcError("$name is empty") }
    }
}
