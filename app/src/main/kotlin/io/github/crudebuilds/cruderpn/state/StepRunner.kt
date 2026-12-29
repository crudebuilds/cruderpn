package io.github.crudebuilds.cruderpn.state

import android.util.Log
import io.github.crudebuilds.cruderpn.core.Calculator
import io.github.crudebuilds.cruderpn.core.Session
import io.github.crudebuilds.cruderpn.core.maths.Algebra
import io.github.crudebuilds.cruderpn.core.maths.CalcError
import io.github.crudebuilds.cruderpn.core.maths.NeedsAlgebra
import io.github.crudebuilds.cruderpn.core.maths.Problem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Something the calculator does to a session. */
typealias Step = Calculator.(Session) -> Session

/**
 * Carries out steps strictly one after another: at once where that is possible, so that keys feel immediate, and in the background where
 * Symja has to help. What comes in meanwhile waits. Use it on the main thread.
 */
internal class StepRunner(
    private val scope: CoroutineScope,
    private val background: CoroutineDispatcher,
    algebra: Algebra,
    private val session: () -> Session,
    private val onResult: (Session, Notice?) -> Unit,
    private val onBusy: (Boolean) -> Unit,
) {
    private class Waiting(val step: Step, val done: Notice?)

    private val quick = Calculator()
    private val full = Calculator(algebra)
    private val queue = ArrayDeque<Waiting>()
    private var busy = false

    /** [done] is what to say if it works. */
    fun run(done: Notice?, step: Step) {
        if (!busy) {
            try {
                return onResult(quick.carryOut(step, session()), done)
            } catch (_: NeedsAlgebra) {
                // Then it goes to the background.
            }
        }
        queue += Waiting(step, done)
        if (!busy) {
            busy = true
            onBusy(true)
            scope.launch { workOff() }
        }
    }

    /** What a step would make of the session as it is now. Nothing changes. */
    suspend fun preview(step: Step): Session {
        val from = session()
        return try {
            quick.carryOut(step, from)
        } catch (_: NeedsAlgebra) {
            withContext(background) { full.carryOut(step, from) }
        }
    }

    private suspend fun workOff() {
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            val from = session()
            onResult(withContext(background) { full.carryOut(next.step, from) }, next.done)
        }
        busy = false
        onBusy(false)
    }

    /** A mistake in the program must not cost anyone their stack: it is logged, and the session stays as it was. */
    @Suppress("TooGenericExceptionCaught")
    private fun Calculator.carryOut(step: Step, from: Session): Session = try {
        step(from)
    } catch (e: NeedsAlgebra) {
        throw e
    } catch (e: RuntimeException) {
        failed(from, e)
    } catch (e: StackOverflowError) {
        failed(from, e)
    }

    private fun failed(from: Session, e: Throwable): Session {
        Log.e("CrudeRPN", "A step failed", e)
        return from.copy(error = CalcError(Problem.FAILED))
    }
}
