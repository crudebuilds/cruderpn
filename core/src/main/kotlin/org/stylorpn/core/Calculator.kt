package org.stylorpn.core

/** The rules of the stack. Every function takes a session and returns the next one; what fails changes nothing but the error. */
class Calculator(private val algebra: Algebra? = null) {
    fun press(s: Session, key: Key): Session = when (key) {
        Key.UNDO -> s.past.lastOrNull()?.let { Session(it, s.past.dropLast(1), s.future + s.now) } ?: s.copy(error = CalcError(Problem.NOTHING_TO_UNDO))
        Key.REDO -> s.future.lastOrNull()?.let { Session(it, s.past + s.now, s.future.dropLast(1)) } ?: s.copy(error = CalcError(Problem.NOTHING_TO_REDO))
        else -> step(s) { press(key) }
    }

    /** Uses a key as if [level] were level 1. The levels below it and the entry stay as they are. */
    fun pressAt(s: Session, level: Int, key: Key): Session = if (!key.usesStack) s else stepAt(s, level) { at ->
        val below = stack.drop(at + 1); val typed = entry
        repeat(below.size) { stack.removeAt(stack.lastIndex) }
        entry = Entry()
        act(key)
        stack += below; entry = typed
    }

    fun remove(s: Session, level: Int) = stepAt(s, level) { at -> stack.removeAt(at) }

    /** Takes a level out and puts it back so that it ends up as level [to]. */
    fun move(s: Session, from: Int, to: Int) = stepAt(s, from) { at -> val v = stack.removeAt(at); put(v, to) }

    fun insert(s: Session, v: Value, level: Int) = step(s) { put(v, level) }

    /** Drops level [from] onto level [onto]: 1/4 dropped on the minus of 1/3 is 1/3−1/4. */
    fun combine(s: Session, from: Int, onto: Int, key: Key) = if (from == onto || s.now.level(from) == null) s else stepAt(s, onto) { at ->
        val dropped = stack.size - from
        stack[at] = arithmetic.combine(key, stack[at], stack[dropped])
        stack.removeAt(dropped)
    }

    /** Brings a level down into the entry line. */
    fun open(s: Session, level: Int): Session {
        val v = s.now.level(level) ?: return s
        return step(s) {
            val at = stack.size - level
            stack.removeAt(at)
            // What was being typed takes its place on the stack first.
            enter()
            entry = Entry(Write.text(v)).copy(origin = v)
        }
    }

    /** Keeps a level in a memory. Without a [level] it is what was just typed, or level 1. */
    fun store(s: Session, name: Char, level: Int? = null) = step(s) {
        if (level == null) enter()
        memory[name] = stack.getOrNull(stack.size - (level ?: 1)) ?: throw CalcError(Problem.NOTHING_TO_STORE)
    }

    /** Empties a memory. */
    fun forget(s: Session, name: Char) = step(s) { memory -= name }

    /** Puts a memory on the stack, or its letter into a formula. */
    fun recall(s: Session, name: Char) = step(s) {
        if (entry.inBrackets) entry = entry.type("$name")
        else { enter(); stack += memory[name] ?: throw CalcError(Problem.EMPTY_MEMORY, "$name") }
    }

    fun cursor(s: Session, at: Int) = s.copy(now = s.now.copy(entry = s.now.entry.at(at)))

    /** Takes text from outside, such as another app. */
    fun paste(s: Session, text: String) = step(s) { enter(); entry = Entry.of(text); enter() }

    /** Takes something written with the pen, then carries out its sign if there is one. */
    fun write(s: Session, ink: Ink) = step(s) {
        if (ink.text != null) { enter(); entry = Entry.of(ink.text) }
        ink.sign?.let { act(SIGNS.getValue(it)) }
    }

    private fun stepAt(s: Session, level: Int, f: Step.(index: Int) -> Unit) = if (s.now.level(level) == null) s else step(s) { f(stack.size - level) }

    private fun step(s: Session, f: Step.() -> Unit): Session = try {
        val next = Step(s.now).apply(f).result()
        // Typing alone isn't a step: undo takes back whole operations. Clearing a line is one.
        val cleared = s.now.entry.text.length - next.entry.text.length > 1
        if (next.stack == s.now.stack && next.memory == s.now.memory && !cleared) Session(next, s.past, s.future)
        else Session(next, (s.past + s.now).takeLast(MAX_UNDO))
    } catch (e: CalcError) { s.copy(error = e) }

    private inner class Step(state: State) {
        val stack = state.stack.toMutableList()
        val memory = state.memory.toMutableMap()
        var entry = state.entry
        val arithmetic get() = Arithmetic(memory, algebra)

        fun result() = State(stack.toList(), entry, memory.toMap())

        fun press(k: Key) { entry = entry.press(k) ?: return act(k) }

        /** Moves what was typed onto the stack. */
        fun enter() { val v = entry.value(); entry = Entry(); if (v != null) stack += v }

        fun put(v: Value, level: Int) = stack.add(stack.size - (level - 1).coerceIn(0, stack.size), v)

        /** Takes the last [n] values off the stack, including the one being typed. */
        private fun take(n: Int): List<Value> {
            enter()
            if (stack.size < n) throw if (stack.isEmpty()) CalcError(Problem.EMPTY_STACK) else CalcError(Problem.NEEDS_VALUES, "$n")
            return stack.takeLast(n).also { repeat(n) { stack.removeAt(stack.lastIndex) } }
        }

        fun act(k: Key) {
            when (k) {
                Key.ENTER -> if (entry.text.isEmpty()) act(Key.DUP) else enter()
                Key.CANCEL -> { val v = entry.origin; entry = Entry(); if (v != null) stack += v }
                Key.CLEAR -> { stack.clear(); entry = Entry() }
                Key.PI -> { enter(); stack += Form(Expr.Sym("π")) }
                Key.DUP -> { val (a) = take(1); stack += listOf(a, a) }
                Key.OVER -> { val (a, b) = take(2); stack += listOf(a, b, a) }
                Key.ROT -> { val (a, b, c) = take(3); stack += listOf(b, c, a) }
                Key.SWAP -> { val (a, b) = take(2); stack += listOf(b, a) }
                Key.DROP, Key.BACK -> take(1)
                Key.SOLVE -> { val (a) = take(1); stack += arithmetic.solve(a) }
                Key.ADD, Key.SUB, Key.MUL, Key.DIV, Key.POW, Key.ROOT, Key.EQUATION, Key.MOD, Key.MIN, Key.MAX,
                Key.PCT, Key.PCT_ADD, Key.PCT_SUB, Key.PCT_CHANGE, Key.PCT_TOTAL -> { val (a, b) = take(2); stack += arithmetic.combine(k, a, b) }
                Key.SQRT, Key.SQUARE, Key.INV, Key.NEG, Key.EQUALS, Key.APPROX, Key.ROUND2, Key.ABS, Key.WHOLE, Key.FRACTION,
                Key.SIMPLIFY, Key.EXPAND, Key.FACTOR, Key.DIFF, Key.INTEGRATE -> { val (a) = take(1); stack += arithmetic.change(k, a) }
                else -> error("$k only types")
            }
        }
    }

    private companion object {
        const val MAX_UNDO = 100
        val SIGNS = mapOf('+' to Key.ADD, '-' to Key.SUB, '*' to Key.MUL, '/' to Key.DIV, '=' to Key.EQUALS)
    }
}
