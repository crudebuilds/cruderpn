package org.stylorpn.core

enum class Key {
    D0, D1, D2, D3, D4, D5, D6, D7, D8, D9, DOT, EEX, SPC, FORMULA, ENTER, BACK, ON, UNDO,
    ADD, SUB, MUL, DIV, POW, SQRT, INV, NEG, EVAL, AB,
    DUP, OVER, ROT, SWAP, DROP, CLEAR,
    PCT, PCT_ADD, PCT_SUB, PCT_CHANGE, PCT_TOTAL, ROUND2,
    STO_A, STO_B, STO_C, RCL_A, RCL_B, RCL_C;

    companion object { fun digit(n: Int) = entries[n] }
}

/** Everything the calculator remembers. [stack] has level 1 last. A [line] starting with ' is a formula. */
data class State(val stack: List<Value> = emptyList(), val line: String = "", val memory: Map<Char, Num> = emptyMap())

data class Session(val now: State = State(), val past: List<State> = emptyList(), val message: String = "") {
    /** One line per item, for saving between runs. [decode] reads it back. */
    fun encode(): String = (listOf(VERSION, now.line) + now.memory.map { (k, v) -> "$k${encode(v)}" } + now.stack.map(::encode)).joinToString("\n")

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
                Session(State(stack, l[1], memory))
            } catch (e: RuntimeException) { Session() }
        }
    }
}

object Calculator {
    private const val MAX_UNDO = 100
    private const val MAX_LINE = 80

    /** Applies one key. A key that fails changes nothing but the message. */
    fun press(s: Session, key: Key): Session {
        if (key == Key.UNDO) {
            val last = s.past.lastOrNull() ?: return s.copy(message = "Nothing to undo")
            return Session(last, s.past.dropLast(1))
        }
        return try {
            val next = Op(s.now).run(key)
            // Typing alone isn't a step: UNDO takes back whole operations.
            val typed = next.stack == s.now.stack && next.memory == s.now.memory
            Session(next, if (typed) s.past else (s.past + s.now).takeLast(MAX_UNDO))
        } catch (e: CalcError) {
            s.copy(message = e.message!!)
        }
    }

    private class Op(state: State) {
        private val st = state.stack.toMutableList()
        private var line = state.line
        private val memory = state.memory.toMutableMap()
        private val inFormula get() = line.startsWith("'")

        fun run(k: Key): State {
            if (k <= Key.D9) type("${k.ordinal}") else if (!inFormula || !writeFormula(k)) act(k)
            return State(st.toList(), line, memory.toMap())
        }

        private fun type(t: String) { if (line.length < MAX_LINE) line += t }
        private val lastNumber get() = line.takeLastWhile { it.isDigit() || it == '.' || it == 'E' }

        /** Inside a formula the signs are written instead of carried out. Returns false for keys that end it. */
        private fun writeFormula(k: Key): Boolean {
            val sign = when (k) { Key.ADD -> "+"; Key.SUB, Key.NEG -> "-"; Key.MUL -> "*"; Key.DIV -> "/"; Key.POW -> "^"
                Key.SQRT -> "√"; Key.RCL_A -> "A"; Key.RCL_B -> "B"; Key.RCL_C -> "C"; else -> null }
            if (sign != null) type(sign) else if (k == Key.FORMULA) {
                val open = line.count { it == '(' } - line.count { it == ')' }
                type(if (open > 0 && (line.last().isDigit() || line.last() in ".)ABC")) ")" else "(")
            } else return k == Key.SPC
            return true
        }

        private fun act(k: Key) {
            when (k) {
                Key.DOT -> if ('.' !in lastNumber && 'E' !in lastNumber) type(".")
                Key.EEX -> if ('E' !in lastNumber) type(if (lastNumber.any { it.isDigit() }) "E" else "1E")
                Key.SPC -> if (line.isNotEmpty() && !line.endsWith(' ')) type(" ")
                Key.FORMULA -> { enter(); line = "'" }
                Key.ON -> line = ""
                Key.BACK -> if (line.isNotEmpty()) line = line.dropLast(1) else raw(1)
                Key.ENTER -> if (line.isBlank()) dup() else enter()
                Key.NEG -> if (line.isEmpty() || line.endsWith(' ')) one { -it } else flipSign()
                Key.CLEAR -> { st.clear(); line = "" }
                Key.DUP -> dup()
                Key.OVER -> raw(2).let { (a, b) -> st += listOf(a, b, a) }
                Key.ROT -> raw(3).let { (a, b, c) -> st += listOf(b, c, a) }
                Key.SWAP -> raw(2).let { (a, b) -> st += listOf(b, a) }
                Key.DROP -> raw(1)
                Key.ADD -> two { a, b -> a + b }
                Key.SUB -> two { a, b -> a - b }
                Key.MUL -> two { a, b -> a * b }
                Key.DIV -> two { a, b -> a / b }
                Key.POW -> two { a, b -> a.pow(b) }
                Key.SQRT -> one { it.sqrt() }
                Key.INV -> one { Num(Rational.ONE) / it }
                Key.EVAL -> one { it }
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
                Key.STO_A -> store('A'); Key.STO_B -> store('B'); Key.STO_C -> store('C')
                Key.RCL_A -> recall('A'); Key.RCL_B -> recall('B'); Key.RCL_C -> recall('C')
                else -> Unit
            }
        }

        private fun enter() {
            if (inFormula) {
                var t = line.drop(1)
                t += ")".repeat(maxOf(0, t.count { it == '(' } - t.count { it == ')' }))
                if (t.isNotEmpty()) {
                    Evaluator(t, memory, dryRun = true).run()
                    st += Num.parse(t) ?: Formula(t)
                }
            } else for (t in line.split(' ').filter { it.isNotEmpty() })
                st += Num.parse(t.removeSuffix("-").removeSuffix("E")) ?: throw CalcError("Syntax error")
            line = ""
        }

        private fun raw(n: Int): List<Value> {
            enter()
            if (st.size < n) throw CalcError("Too few arguments")
            return st.takeLast(n).also { repeat(n) { st.removeAt(st.size - 1) } }
        }

        private fun number(v: Value) = when (v) { is Num -> v; is Formula -> Evaluator(v.text, memory).run() }
        private fun one(f: (Num) -> Num) { val (a) = raw(1); st += f(number(a)) }
        private fun two(f: (Num, Num) -> Num) { val (a, b) = raw(2); st += f(number(a), number(b)) }
        private fun dup() { val (a) = raw(1); st += a; st += a }

        private fun flipSign() {
            val at = maxOf(line.lastIndexOf(' '), line.lastIndexOf('E')) + 1
            line = line.take(at) + if (line.getOrNull(at) == '-') line.drop(at + 1) else "-" + line.drop(at)
        }

        /** Stores a copy, as on the HP the number leaves the stack. */
        private fun store(name: Char) { val (a) = raw(1); memory[name] = number(a) }
        private fun recall(name: Char) { enter(); st += memory[name] ?: throw CalcError("$name is empty") }
    }
}
