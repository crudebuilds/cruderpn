package io.github.crudebuilds.cruderpn.core

import io.github.crudebuilds.cruderpn.core.maths.Algebra
import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.Expr
import io.github.crudebuilds.cruderpn.core.maths.Form
import io.github.crudebuilds.cruderpn.core.maths.Num
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Value
import io.github.crudebuilds.cruderpn.core.maths.Write
import io.github.crudebuilds.cruderpn.core.maths.expr
import java.util.Collections
import java.util.IdentityHashMap

/**
 * The rules of the stack. Every function takes a session and returns the next one; what fails changes nothing but the error.
 * Without [algebra] it is quick, but throws [io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra] where Symja would have to help.
 */
class Calculator(private val algebra: Algebra? = null) {
    // --- Keys ---

    fun press(s: Session, key: Key): Session = when (key) {
        Key.UNDO -> undo(s)
        Key.REDO -> redo(s)
        Key.ANGLE_UNIT -> s.copy(degrees = !s.degrees, error = null)
        else -> stepThere(s) { press(key) }
    }

    /** Switches between RPN and the regular way. What is on the line is finished as it was begun, or stays if it can't be. */
    fun choose(s: Session, regular: Boolean): Session {
        if (s.regular == regular) return s
        val done = if (s.now.entry.isOpen) step(s) { enter() } else s
        return (if (done.error == null) done else s).copy(regular = regular, error = null)
    }

    /** Presses all keys of a macro as one step. If one of them can't work, none has. They are always meant as RPN. */
    fun run(s: Session, macro: Macro) = stepThere(s) {
        if (regular) enter()
        regular = false
        // As if a new line began: 5 and a macro that starts with 19 are two numbers.
        // In a field its signs would be written.
        if (macro.keys.firstOrNull() in Macro.WRITING || entry.level != null) enter()
        macro.keys.forEach(::press)
    }

    private fun undo(s: Session): Session {
        if (s.now.entry.level != null) return s.copy(now = s.now.withoutField(), error = null)
        val last = s.past.lastOrNull() ?: return s.copy(error = CalcError(Problem.NOTHING_TO_UNDO))
        return s.copy(now = last, past = s.past.dropLast(1), future = s.future + s.now, error = null)
    }

    private fun redo(s: Session): Session {
        val next = s.future.lastOrNull() ?: return s.copy(error = CalcError(Problem.NOTHING_TO_REDO))
        return s.copy(now = next, past = s.past + s.now.withoutField(), future = s.future.dropLast(1), error = null)
    }

    /** Uses a key as if [level] were level 1. The levels below it and the entry stay as they are. */
    fun pressAt(s: Session, level: Int, key: Key): Session {
        if (!key.usesStack) return s
        return stepAt(s, level) {
            val typed = entry
            entry = Entry()
            seenFrom(level) { act(key) }
            entry = typed
        }
    }

    // --- Levels ---

    fun remove(s: Session, level: Int) = stepAt(s, level) { at -> stack.removeAt(at) }

    /** Takes a level out and puts it back so that it ends up as level [to]. */
    fun move(s: Session, from: Int, to: Int) = stepAt(s, from) { at -> put(stack.removeAt(at), to) }

    /** Puts what was typed into the stack, so that it becomes [level]. */
    fun insertLine(s: Session, level: Int) = step(s) {
        val typed = typed()
        entry = Entry()
        for (v in typed) put(v, level)
    }

    /** Drops level [from] onto level [onto]: 1/4 dropped on the minus of 1/3 is 1/3−1/4. */
    fun combine(s: Session, from: Int, onto: Int, key: Key): Session {
        if (from == onto || s.now.level(from) == null) return s
        return stepAt(s, onto) { at ->
            val dropped = stack.size - from
            val (result) = calculate(key, listOf(stack[at], stack[dropped])) { (a, b) -> listOf(arithmetic.combine(key, a, b)) }
            stack[at] = result
            stack.removeAt(dropped)
        }
    }

    /** Makes a level a field in its place. */
    fun edit(s: Session, level: Int) = stepAt(s, level) { at ->
        val v = stack[at]
        // What was being typed goes on the stack first, which gives the levels above it new numbers.
        enter()
        entry = Entry(Write.text(v), level = stack.size - at)
    }

    /** Brings a level down into the entry line. */
    fun open(s: Session, level: Int) = stepAt(s, level) { at ->
        val v = stack.removeAt(at)
        // What was being typed takes its place on the stack first.
        enter()
        entry = Entry(Write.text(v)).copy(origin = v)
    }

    // --- The selected level ---

    /**
     * A tap on a level selects it, so that keys work there. What is typed goes in below it. A second tap, or null for one beside
     * it, ends that. While there is a field, a tap gives that up and does nothing else.
     */
    fun select(s: Session, level: Int?): Session {
        val there = level?.takeIf { s.now.level(it) != null }
        return when {
            s.now.entry.level != null -> press(s, Key.CANCEL)
            there != null && s.now.entry.isOpen && s.regular -> step(s) {
                entry = entry.write(stack[stack.size - there])
                selected = s.now.selected
            }
            there != null && s.now.entry.isOpen -> stepThere(s, there) { enter() }
            else -> s.copy(now = s.now.copy(selected = there.takeIf { it != s.now.selected }), error = null)
        }
    }

    // --- Memories ---

    /** Keeps a level in a memory. Without a [level] it is what was just typed, or level 1. */
    fun store(s: Session, name: Char, level: Int? = null) = stepThere(s, if (level == null) s.now.selected else null) {
        val from = level ?: entry.level ?: 1
        if (level == null) enter()
        memory[name] = stack.getOrNull(stack.size - from) ?: throw CalcError(Problem.NOTHING_TO_STORE)
    }

    /** Puts a memory on the stack, or its letter into a formula. */
    fun recall(s: Session, name: Char) = stepThere(s) {
        if (entry.inBrackets || regular) {
            entry = entry.type("$name")
        } else {
            enter()
            stack += memory[name] ?: throw CalcError(Problem.EMPTY_MEMORY, "$name")
        }
    }

    // --- The line ---

    fun cursor(s: Session, at: Int) = s.copy(now = s.now.copy(entry = s.now.entry.at(at)))

    /** Takes text from outside, such as another app. A worksheet brings its steps along. */
    fun paste(s: Session, text: String) = step(s) {
        enter()
        val sheet = Worksheet.read(text)
        if (sheet != null) {
            stack += sheet.stack
            steps += sheet.steps
        } else {
            // Meant as it is, also in the regular way.
            stack += Entry.of(text).values()
        }
    }

    /** Puts results from the worksheet on the stack again. */
    fun reuse(s: Session, results: List<Value>) = step(s) {
        enter()
        stack += results
    }

    // --- Steps ---

    private fun stepAt(s: Session, level: Int, f: Step.(index: Int) -> Unit) = if (s.now.level(level) == null) {
        s
    } else {
        step(s) {
            closeField()
            f(stack.size - level)
        }
    }

    /** After a whole operation, which undo takes back. */
    private fun Session.next(new: State) =
        copy(now = new, past = (past + now.withoutField()).takeLast(MAX_UNDO), future = emptyList(), error = null)

    /** A step that sees the [selected] level as level 1, and nothing of what is below it. */
    private fun stepThere(s: Session, selected: Int? = s.now.selected, f: Step.() -> Unit) = step(s) {
        this.selected = selected
        seenFrom(selected ?: 1) {
            f()
            if (stack.isEmpty()) this.selected = null
        }
        // Level 1 is where keys work anyway.
        if (this.selected == 1 && stack != s.now.stack) this.selected = null
    }

    private fun step(s: Session, f: Step.() -> Unit): Session = try {
        val step = Step(s.now, s.degrees, s.regular).apply(f)
        val next = step.result()
        // Typing alone isn't a step: undo takes back whole operations. Clearing a line is one.
        if (next.stack == s.now.stack && next.memory == s.now.memory && !step.cleared) {
            s.copy(now = next, error = null)
        } else {
            s.next(next)
        }
    } catch (e: CalcError) {
        s.copy(error = e)
    }

    /** A state that is being changed. If something throws, it is forgotten, so that no key is ever half done. */
    private inner class Step(state: State, private val degrees: Boolean, var regular: Boolean) {
        private val before = state.stack
        val stack = before.toMutableList()
        val memory = state.memory.toMutableMap()
        private val stepsBefore = state.steps

        /** What was calculated here. */
        val steps = ArrayList<Calculation>()
        var entry = state.entry

        /** What is selected afterwards. That is nothing where a step finds the levels itself, because the numbers may not fit any more. */
        var selected: Int? = null

        /** Whether typed characters were given up, which undo has to bring back. */
        var cleared = false
            private set
        val arithmetic get() = Arithmetic(memory, algebra, degrees)

        fun result(): State {
            val known = Collections.newSetFromMap(IdentityHashMap<Value, Boolean>()).apply { addAll(before) }
            if (stack.any { it !in known && !it.expr.fits }) throw CalcError(Problem.OVERFLOW)
            return State(stack.toList(), entry, memory.toMap(), selected, if (stack == before) stepsBefore else worthKeeping())
        }

        private fun worthKeeping(): List<Calculation> {
            val there = stack + memory.values + listOfNotNull(entry.origin)
            return Calculation.leadingTo(there, stepsBefore + steps).takeLast(MAX_STEPS)
        }

        /** What [f] makes of [values], and a line about it for the worksheet. */
        fun calculate(k: Key, values: List<Value>, f: (List<Value>) -> List<Value>): List<Value> {
            val results = f(values)
            // A number stays the same as a decimal or a fraction, and one with the other sign is found all the same.
            if ((k == Key.APPROX || k == Key.NEG) && values.single() is Num) return results
            note(Calculation(arithmetic.task(k, values), results))
            return results
        }

        private fun note(done: Calculation) {
            if (done.fits && done.saysSomething) steps += done
        }

        /** Does [f] as if [level] were level 1. */
        fun seenFrom(level: Int, f: () -> Unit) {
            val hidden = stack.subList(stack.size - minOf(level - 1, stack.size), stack.size)
            val below = hidden.toList()
            hidden.clear()
            f()
            stack += below
        }

        fun press(k: Key) {
            val typed = if (regular) typeRegular(k) else entry.press(k)
            if (typed != null) entry = typed else act(k)
        }

        /** The entry after this key in the regular way, or null if it works on the stack. */
        private fun typeRegular(k: Key): Entry? {
            val last = stack.lastOrNull()
            return when {
                k == Key.SPACE -> entry.write(last ?: throw CalcError(Problem.EMPTY_STACK))
                entry.isOpen -> entry.pressRegular(k, degrees)
                k in GOING_ON && last != null -> entry.write(last).pressRegular(k, degrees)
                k == Key.SUB -> entry.type("-")
                k in GOING_ON -> throw CalcError(Problem.EMPTY_STACK)
                // What there is no line for works on the stack, and so does what changes the selected level.
                k == Key.BACK || (selected != null && k.kind == KeyKind.ONE_VALUE) -> null
                else -> entry.pressRegular(k, degrees)
            }
        }

        /** What is on the line. In the regular way it is worked out. */
        fun typed(): List<Value> {
            val values = entry.values()
            if (!regular) return values
            return values.map { v -> arithmetic.line(v).also { note(Calculation(arithmetic.fill(v), listOf(it))) } }
        }

        /** Moves what was typed onto the stack, or from a field to its level. */
        fun enter() {
            val values = typed()
            val field = entry.level
            if (field == null) {
                stack += values
            } else if (values.isNotEmpty()) {
                val at = stack.size - field
                stack.removeAt(at)
                stack.addAll(at, values)
            }
            entry = Entry()
        }

        /** What is typed on the line can wait while something else is done with the stack. A field belongs to the stack, and can't. */
        fun closeField() {
            if (entry.level != null) enter()
        }

        fun put(v: Value, level: Int) = stack.add(stack.size - (level - 1).coerceIn(0, stack.size), v)

        /** Puts what [f] makes of the last [n] values in their place. What is being typed counts as one. */
        private fun replace(n: Int, f: (List<Value>) -> List<Value>) {
            enter()
            if (stack.isEmpty()) throw CalcError(Problem.EMPTY_STACK)
            if (stack.size < n) throw CalcError(Problem.NEEDS_VALUES, "$n")
            val last = stack.subList(stack.size - n, stack.size)
            val new = f(last.toList())
            last.clear()
            stack += new
        }

        private fun calculate(k: Key, n: Int, f: (List<Value>) -> List<Value>) = replace(n) { calculate(k, it, f) }

        /** Puts the whole stack together with [sign], from the top down. */
        private fun calculateAll(k: Key, sign: Key) {
            enter()
            calculate(k, maxOf(1, stack.size)) { all -> listOf(all.reduce { a, b -> arithmetic.combine(sign, a, b) }) }
        }

        fun act(k: Key) {
            when (k) {
                Key.ENTER -> if (entry.isOpen) {
                    enter()
                } else if (!regular) {
                    act(Key.DUP)
                }
                Key.CANCEL -> cancel()
                // First what is being typed, then the selection, then the stack, so that one press never takes more than what is in front.
                Key.CLEAR -> if (entry.isOpen || selected != null) cancel() else stack.clear()
                Key.PI -> constant("π")
                Key.EULER -> constant("e")
                Key.EQUALS_SIGN -> act(Key.EQUATION)
                Key.DUP -> replace(1) { (a) -> listOf(a, a) }
                Key.OVER -> replace(2) { (a, b) -> listOf(a, b, a) }
                Key.ROT -> replace(3) { (a, b, c) -> listOf(b, c, a) }
                Key.SWAP -> replace(2) { (a, b) -> listOf(b, a) }
                Key.DROP, Key.BACK -> {
                    replace(1) { emptyList() }
                    selected = null
                }
                Key.SUM -> calculateAll(k, Key.ADD)
                Key.PRODUCT -> calculateAll(k, Key.MUL)
                Key.SOLVE -> calculate(k, 1) { (a) -> arithmetic.solve(a) }
                else -> when (k.kind) {
                    KeyKind.ONE_VALUE -> calculate(k, 1) { (a) -> listOf(arithmetic.change(k, a)) }
                    KeyKind.TWO_VALUES -> calculate(k, 2) { (a, b) -> listOf(arithmetic.combine(k, a, b)) }
                    KeyKind.TYPING, KeyKind.STACK -> error("Nothing says what $k does")
                }
            }
        }

        private fun constant(name: String) {
            enter()
            stack += Form(Expr.Sym(name))
        }

        /** Empties the line, or closes the field, where a level that was being edited goes back. Without either it ends the selection. */
        private fun cancel() {
            if (!entry.isOpen) selected = null
            cleared = entry.text.isNotEmpty() && entry.level == null
            entry.origin?.let { stack += it }
            entry = Entry()
        }
    }

    private companion object {
        /** In the regular way, these need something before them. */
        val GOING_ON = SIGNS + listOf(Key.SQUARE, Key.INV, Key.PCT, Key.EQUATION, Key.EQUALS_SIGN)
        const val MAX_UNDO = 100

        /** More would make a sheet that nobody reads, and be written to the file with every key. */
        const val MAX_STEPS = 100
    }
}
