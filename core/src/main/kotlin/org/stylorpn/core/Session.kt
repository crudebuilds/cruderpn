package org.stylorpn.core

/** The names of the memories. */
const val MEMORIES = "ABC"

/** Everything that undo can bring back. [stack] has level 1 last. */
data class State(val stack: List<Value> = emptyList(), val entry: Entry = Entry(), val memory: Map<Char, Value> = emptyMap()) {
    fun level(n: Int): Value? = stack.getOrNull(stack.size - n)
}

/** The calculator at one moment. [error] says why the last step did nothing. */
data class Session(val now: State = State(), val past: List<State> = emptyList(), val future: List<State> = emptyList(), val error: CalcError? = null) {
    /** For saving between runs: the version, what is being typed, then a memory or a stack level on each line. */
    fun encode(): String {
        // A level that is being edited goes back on the stack.
        val (text, stack) = if (now.entry.origin == null) now.entry.text to now.stack else "" to now.stack + now.entry.origin
        return (listOf(VERSION, text) + now.memory.map { (name, v) -> "$name${encode(v)}" } + stack.map(::encode)).joinToString("\n")
    }

    companion object {
        private const val VERSION = "stylo2"
        /** Version 0.2 of the app, which had more memories. */
        private const val OLD_VERSION = "stylo1"

        fun decode(saved: String?): Session {
            val lines = saved?.split('\n').orEmpty()
            if (lines.size < 2 || lines[0] != VERSION && lines[0] != OLD_VERSION) return Session()
            val memory = LinkedHashMap<Char, Value>(); val stack = ArrayList<Value>()
            for (l in lines.drop(2)) {
                if (l.firstOrNull()?.isUpperCase() == true) { if (l[0] in MEMORIES) value(l.drop(1))?.let { memory[l[0]] = it } }
                else value(l)?.let { stack += it }
            }
            return Session(State(stack, Entry(lines[1].removePrefix("'")), memory))
        }

        /** d is a decimal, f a fraction or whole number, ' a formula. */
        private fun encode(v: Value) = when (v) { is Num -> (if (v.decimal) "d" else "f") + v.r; is Form -> "'" + Write.text(v.e) }

        private fun value(s: String): Value? = try {
            if (s[0] == '\'') Form(Expr.parse(s.drop(1)))
            else (s.drop(1) + "/1").split('/').let { (n, d) -> Num(Rational.of(n.toBigInteger(), d.toBigInteger()), s[0] == 'd') }
        } catch (_: Exception) { null } // One damaged line shouldn't cost the whole stack.
    }
}
