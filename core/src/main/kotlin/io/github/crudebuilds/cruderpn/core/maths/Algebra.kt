package io.github.crudebuilds.cruderpn.core.maths

import org.matheclipse.core.basic.Config
import org.matheclipse.core.eval.ExprEvaluator
import org.matheclipse.core.form.output.OutputFormFactory
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread

/** Does algebra: takes and returns Symja's notation. */
fun interface Algebra {
    fun run(input: String): String
}

/** Thrown when an operation needs [Algebra] and none was given, so that the screen can move the work off the main thread. */
class NeedsAlgebra : RuntimeException() {
    override fun fillInStackTrace() = this
}

/** The Symja computer algebra system. Loading it takes a moment, so call [warmUp] early. */
class Symja(private val seconds: Long = 15) : Algebra {
    /** One thread with its own copy of Symja, which must not be used from several. Symja calls itself deeply and needs a large stack. */
    private class Worker {
        val pool: ExecutorService = Executors.newSingleThreadExecutor { work ->
            Thread(null, work, "symja", STACK_BYTES).apply { isDaemon = true }
        }
        val evaluator by lazy { ExprEvaluator(false, HISTORY) }

        /**
         * One interruption only ends the innermost of the many steps Symja is at, so it takes hundreds. Until the last has ended,
         * nobody else can integrate, because there is only one set of rules for that.
         */
        fun stop() {
            thread(isDaemon = true, name = "symja-stop") {
                do pool.shutdownNow() while (!pool.awaitTermination(1, TimeUnit.MILLISECONDS))
            }
        }
    }

    private var worker = Worker()

    fun warmUp() {
        val w = worker
        // What fails here fails again, with a message, when it is needed.
        w.pool.submit { for (s in TYPICAL) w.evaluator.eval(s) }
    }

    @Synchronized
    override fun run(input: String): String {
        val w = worker
        val job = w.pool.submit<String> { OutputFormFactory.get(true, false, ALL_DIGITS, ALL_DIGITS).toString(w.evaluator.eval(input)) }
        try {
            return job.get(seconds, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            // It doesn't stop at once, so start over with a fresh one.
            w.stop()
            worker = Worker()
            throw CalcError(Problem.TOO_SLOW)
        } catch (_: ExecutionException) {
            throw CalcError(Problem.FAILED)
        }
    }

    private companion object {
        init {
            // Otherwise it reads thousands of rules for integrals at every start, on a thread of its own, where a fault ends the app.
            // Now it reads them for the first integral, on the thread that asks. It has to be set before Symja is used at all.
            Config.JAS_NO_THREADS = true
        }

        const val STACK_BYTES = 32L shl 20
        const val HISTORY: Short = 10

        /** Where it rounds decimals itself, it makes 1E-55 of 1E-54. */
        const val ALL_DIGITS = -1
        val TYPICAL = listOf("Simplify(Sqrt(8)+x)", "Solve(x^2==4,x)", "Factor(x^2-1)")
    }
}
