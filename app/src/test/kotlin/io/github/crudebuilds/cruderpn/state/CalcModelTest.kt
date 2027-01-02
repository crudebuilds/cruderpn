package io.github.crudebuilds.cruderpn.state

import androidx.lifecycle.SavedStateHandle
import io.github.crudebuilds.cruderpn.core.Key
import io.github.crudebuilds.cruderpn.core.Macro
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.core.Spec
import io.github.crudebuilds.cruderpn.core.State
import io.github.crudebuilds.cruderpn.core.maths.Algebra
import io.github.crudebuilds.cruderpn.core.maths.Format
import io.github.crudebuilds.cruderpn.core.maths.Num
import io.github.crudebuilds.cruderpn.core.maths.Problem
import io.github.crudebuilds.cruderpn.core.maths.Rational
import io.github.crudebuilds.cruderpn.core.maths.Symja
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The state without a screen: actions go in, a new state and something to save come out. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalcModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val test = TestScope(dispatcher)
    private val storage = Memory()

    private class Memory : Storage {
        var saved = Saved()
        var saves = 0
        val ready = CompletableDeferred<Unit>()

        override suspend fun load(): Saved = ready.await().let { saved }

        override fun save(saved: Saved) {
            this.saved = saved
            saves++
        }
    }

    @Before
    fun before() = Dispatchers.setMain(dispatcher)

    @After
    fun after() = Dispatchers.resetMain()

    private fun start(handle: SavedStateHandle = SavedStateHandle(), algebra: Algebra = Symja()): CalcModel {
        storage.ready.complete(Unit)
        return CalcModel(storage, handle, algebra, dispatcher).also { test.runCurrent() }
    }

    private fun CalcModel.press(vararg keys: Key) = keys.forEach { on(Action.Press(it)) }

    private val CalcModel.stack get() = state.value.session.now.stack.map(Format::show)

    @Spec("GEN-5")
    @Test
    fun `nothing is saved over what hasn't been loaded yet`() = test.runTest {
        storage.saved = Saved(settings = Settings(Theme.DARK))
        val model = CalcModel(storage, SavedStateHandle(), Symja(), dispatcher)
        runCurrent()
        assertEquals(Page.LOADING, model.state.value.page)
        model.press(Key.D1)
        model.on(Action.Change(Settings()))
        assertEquals(0, storage.saves)
        storage.ready.complete(Unit)
        runCurrent()
        assertEquals(Page.CALCULATOR, model.state.value.page)
        assertEquals(Theme.DARK, model.state.value.settings.theme)
        assertEquals("", model.state.value.session.now.entry.text)
    }

    @Spec("SHARE-5")
    @Test
    fun `what comes from another app waits until everything is loaded`() = test.runTest {
        storage.saved = Saved(Session(State(listOf(Num(Rational.of(7))))))
        val model = CalcModel(storage, SavedStateHandle(), Symja(), dispatcher)
        model.on(Action.Receive("1/3"))
        runCurrent()
        assertEquals(0, storage.saves)
        storage.ready.complete(Unit)
        runCurrent()
        assertEquals(listOf("7", "1/3"), model.stack)
    }

    @Spec("GEN-5")
    @Test
    fun `every step is saved at once and the next start goes on from there`() = test.runTest {
        val first = start()
        first.press(Key.D1, Key.ENTER, Key.D2)
        first.on(Action.Store('A', 1))
        first.press(Key.D5, Key.LEFT)
        first.on(Action.Change(Settings(Theme.DARK)))
        assertEquals(first.state.value.saved, storage.saved)

        val second = start()
        assertEquals(first.state.value.saved, second.state.value.saved)
        second.press(Key.UNDO, Key.UNDO, Key.UNDO, Key.UNDO, Key.UNDO)
        assertEquals(emptyList<String>(), second.stack)
    }

    @Test
    fun `what is only on the screen isn't saved`() = test.runTest {
        val model = start()
        model.on(Action.SwitchFunctions)
        model.on(Action.Open(Page.SETTINGS))
        model.on(Action.Say(Notice.Copied))
        model.on(Action.Filter(true))
        model.on(Action.Show(Menu.Macros))
        assertEquals(0, storage.saves)
    }

    @Spec("GEN-5")
    @Test
    fun `the page comes back if Android ended the app, but not after a fresh start`() = test.runTest {
        val handle = SavedStateHandle()
        start(handle).run {
            on(Action.ShowGroup(Board.NUMBERS))
            on(Action.Open(Page.ARRANGE_KEYS))
        }
        start(handle).state.value.run {
            assertEquals(Page.ARRANGE_KEYS, page)
            assertEquals(true to Board.NUMBERS, functions to board)
        }
        start().state.value.run {
            assertEquals(Page.CALCULATOR, page)
            assertFalse(functions)
        }
    }

    @Spec("ALG-2")
    @Test
    fun `steps wait for one in the background and keep their order`() = test.runTest {
        val model = start()
        model.press(Key.X, Key.ENTER, Key.D2, Key.POW, Key.D9, Key.SUB, Key.SOLVE)
        assertTrue(model.state.value.busy)
        model.press(Key.D5, Key.ENTER)
        model.on(Action.Remove(Dragged.Level(2)))
        runCurrent()
        assertFalse(model.state.value.busy)
        assertEquals(listOf("x=−3", "5"), model.stack)
        assertEquals(Notice.Removed, model.state.value.notice)
        assertEquals(model.state.value.saved, storage.saved)
    }

    @Spec("GEN-4")
    @Test
    fun `a mistake in the program costs nothing`() = test.runTest {
        val model = start(algebra = { error("broken") })
        model.press(Key.X, Key.ENTER)
        val before = model.state.value.session.now
        model.press(Key.SOLVE)
        runCurrent()
        assertEquals(Problem.FAILED, (model.state.value.notice as Notice.Problem).error.problem)
        assertEquals(before, model.state.value.session.now)
        assertFalse(model.state.value.busy)
        model.press(Key.D5)
        assertEquals("5", model.state.value.session.now.entry.text)
    }

    @Spec("GEN-4")
    @Test
    fun `a level that isn't there changes nothing`() = test.runTest {
        val model = start()
        model.press(Key.D7, Key.ENTER, Key.D5)
        val before = model.state.value.session.now
        for (a in listOf(Action.Edit(9), Action.PressAt(9, Key.SQRT), Action.Select(9), Action.Remove(Dragged.Level(9)))) model.on(a)
        assertEquals(before, model.state.value.session.now)
    }

    @Spec("CALC-5")
    @Test
    fun `problems are told and go away with the next step`() = test.runTest {
        val model = start()
        model.press(Key.D5, Key.ADD)
        assertEquals(Problem.NEEDS_VALUES, (model.state.value.notice as Notice.Problem).error.problem)
        assertEquals("5", model.state.value.session.now.entry.text)
        model.press(Key.D1)
        assertEquals(null, model.state.value.notice)
    }

    @Spec("CALC-8")
    @Test
    fun `clear empties the line first and then the stack`() = test.runTest {
        val model = start()
        model.press(Key.D1, Key.ENTER, Key.D2, Key.CLEAR)
        assertEquals(listOf("1"), model.stack)
        assertFalse(model.state.value.typing)
        model.press(Key.CLEAR)
        assertEquals(emptyList<String>(), model.stack)
        model.press(Key.UNDO, Key.UNDO)
        assertEquals(listOf("1"), model.stack)
        assertTrue(model.state.value.typing)
    }

    @Test
    fun `a function puts the functions away unless it is used several times in a row`() = test.runTest {
        val model = start()
        model.press(Key.D1, Key.ENTER, Key.D2, Key.ENTER, Key.D3, Key.ENTER)
        model.on(Action.SwitchFunctions)
        model.on(Action.Tap(Key.ROT))
        assertTrue(model.state.value.functions)
        model.on(Action.Tap(Key.SQUARE))
        assertFalse(model.state.value.functions)
    }

    @Spec("KEY-8")
    @Test
    fun `the group that was used last comes back`() = test.runTest {
        val model = start()
        model.on(Action.SwitchFunctions)
        assertEquals(Board.SCIENCE, model.state.value.board)
        model.on(Action.ShowGroup(Board.ALGEBRA))
        model.press(Key.X)
        model.on(Action.Tap(Key.SQUARE))
        assertEquals(Board.CLASSIC, model.state.value.board)
        model.on(Action.SwitchFunctions)
        assertEquals(Board.ALGEBRA, model.state.value.board)
    }

    @Spec("LAST-1", "LAST-3")
    @Test
    fun `the last function is one that isn't at hand, and it is there the next time`() = test.runTest {
        val model = start()
        assertEquals(null, model.state.value.lastFunction)
        model.press(Key.D9, Key.ENTER, Key.D9, Key.SQRT, Key.ADD)
        assertEquals(null, model.state.value.lastFunction)
        for (key in listOf(Key.SQUARE, Key.ROUND2, Key.SQUARE)) model.on(Action.Tap(key))
        model.on(Action.PressAt(1, Key.ABS))
        model.on(Action.Hold(Key.SUM))
        model.on(Action.LetGo(carryOut = true))
        // The sum is at hand on the plus.
        val used = listOf(Key.ABS, Key.SQUARE, Key.ROUND2)
        assertEquals(used, model.state.value.lastFunctions)
        assertEquals(used, start().state.value.lastFunctions)
        // Eight are enough.
        for (key in listOf(Key.SIN, Key.COS, Key.TAN, Key.LN, Key.LOG, Key.EXP)) model.press(key)
        assertEquals(listOf(Key.EXP, Key.LOG, Key.LN, Key.TAN, Key.COS, Key.SIN) + used.take(2), model.state.value.lastFunctions)
        // Once one gets a place on the layout, the next one moves up.
        model.on(Action.Open(Page.ARRANGE_KEYS))
        model.on(Action.Place(Key.EXP, 0))
        assertEquals(listOf(Key.LOG, Key.LN, Key.TAN, Key.COS, Key.SIN) + used, model.state.value.lastFunctions)
    }

    @Spec("LAST-1", "LAST-2", "MAC-5")
    @Test
    fun `C and M have the last one on top, and only what is still there`() = test.runTest {
        val model = start()
        model.press(Key.PI)
        assertEquals('π' to listOf('π', 'e'), model.state.value.run { lastConstant to lastConstants })
        model.on(Action.Store('B'))
        assertEquals('B' to listOf('B', 'π', 'e'), model.state.value.run { lastConstant to lastConstants })
        model.press(Key.UNDO)
        assertEquals('π' to listOf('π', 'e'), model.state.value.run { lastConstant to lastConstants })
        model.on(Action.Recall('e'))
        assertEquals('e' to listOf("π", "e"), model.state.value.lastConstant to model.stack)
        assertEquals(listOf('e', 'π'), start().state.value.lastConstants)

        fun macro(vararg keys: Key) {
            model.on(Action.NewMacro)
            for (key in keys) model.on(Action.Record(key))
            model.on(Action.Open(Page.CALCULATOR))
        }
        macro(Key.DUP)
        macro(Key.DROP)
        val (dup, drop) = listOf(Key.DUP, Key.DROP).map { Macro(keys = listOf(it)) }
        assertEquals(listOf(drop, dup), model.state.value.macros)
        model.on(Action.RunMacro(1))
        assertEquals(listOf(dup, drop), model.state.value.macros)
        model.on(Action.EditMacro(1))
        assertEquals(listOf(drop, dup), model.state.value.macros)
        model.on(Action.DeleteMacro)
        // The one before it moves up.
        assertEquals(dup to Menu.Macros, model.state.value.run { lastMacro to menu })
        model.on(Action.RestoreMacro)
        assertEquals(drop to null, model.state.value.run { lastMacro to menu })
        assertEquals(listOf(drop, dup), start().state.value.macros)
    }

    @Spec("CALC-12")
    @Test
    fun `the angle unit is still set the next time`() = test.runTest {
        val model = start()
        model.on(Action.SwitchFunctions)
        model.on(Action.Tap(Key.ANGLE_UNIT))
        // The key shows it, and the sine is next to it.
        assertTrue(model.state.value.functions)
        assertFalse(start().state.value.session.degrees)
    }

    @Spec("KEY-2")
    @Test
    fun `keys are arranged with two taps`() = test.runTest {
        val model = start()
        model.on(Action.Open(Page.ARRANGE_KEYS))
        model.on(Action.TapPlace(0))
        assertEquals(Key.X, model.state.value.picked)
        model.on(Action.TapPlace(1))
        assertEquals(null, model.state.value.picked)
        assertEquals(listOf(Key.PAREN, Key.X), storage.saved.settings.layout[Board.CLASSIC].take(2))
        model.on(Action.Pick(Key.SQUARE))
        model.on(Action.Pick(Key.SQUARE))
        assertEquals(null, model.state.value.picked)
        model.on(Action.ResetBoard)
        assertEquals(KeyLayout(), storage.saved.settings.layout)
    }

    @Spec("KEY-6")
    @Test
    fun `holding only shows, and letting go carries it out`() {
        val model = start()
        model.press(Key.D2, Key.ENTER, Key.D3)
        val saves = storage.saves
        model.on(Action.Hold(Key.PRODUCT))
        test.runCurrent()
        assertEquals("6", model.state.value.preview?.now?.stack?.joinToString(transform = Format::show))
        model.on(Action.LetGo(carryOut = false))
        assertEquals(null, model.state.value.preview)
        assertEquals(listOf("2"), model.stack)
        assertEquals(saves, storage.saves)
        // Faster than the preview.
        model.on(Action.Hold(Key.PRODUCT))
        model.on(Action.LetGo(carryOut = true))
        test.runCurrent()
        assertEquals(listOf("6"), model.stack)
        assertEquals(null, model.state.value.preview)
    }

    @Spec("MAC-2")
    @Test
    fun `a macro with algebra is one step`() {
        val model = start()
        for (key in listOf(Key.X, Key.ENTER, Key.D2, Key.POW, Key.DIFF)) {
            if (key == Key.X) model.on(Action.NewMacro)
            model.on(Action.Record(key))
        }
        model.on(Action.Open(Page.CALCULATOR))
        model.on(Action.RunMacro(0))
        test.runCurrent()
        assertEquals(listOf("2x"), model.stack)
        model.press(Key.UNDO)
        assertEquals(emptyList<String>(), model.stack)
    }

    @Spec("MAC-5")
    @Test
    fun `an empty macro goes away, and the editor comes back after a restart`() {
        val handle = SavedStateHandle()
        val model = start(handle)
        model.on(Action.NewMacro)
        model.on(Action.Open(Page.CALCULATOR))
        assertEquals(emptyList<Macro>(), storage.saved.macros)
        model.on(Action.NewMacro)
        model.on(Action.Record(Key.DUP))
        // Not in a macro: undo would undo what came before it.
        model.on(Action.Record(Key.UNDO))
        assertEquals(listOf(Macro(keys = listOf(Key.DUP))), storage.saved.macros)
        val again = start(handle).state.value
        assertEquals(Page.EDIT_MACRO to 1, again.page to again.macroCursor)
        // Without what the system keeps, it starts with the calculator.
        assertEquals(Page.CALCULATOR, start().state.value.page)
    }
}
