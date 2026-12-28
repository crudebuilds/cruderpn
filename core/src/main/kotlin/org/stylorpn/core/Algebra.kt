package org.stylorpn.core

import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import org.matheclipse.core.eval.ExprEvaluator
import org.matheclipse.core.form.output.OutputFormFactory

/** Does algebra: takes and returns Symja's notation. */
fun interface Algebra { fun run(input: String): String }

/** Thrown when an operation needs [Algebra] and none was given, so that the screen can move the work off the main thread. */
class NeedsAlgebra : RuntimeException() { override fun fillInStackTrace() = this }

/** The Symja computer algebra system. Loading it takes a moment, so call [warmUp] early. */
class Symja(private val seconds: Long = 15) : Algebra {
    private class Worker {
        val pool: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(null, r, "symja", 32L shl 20).apply { isDaemon = true } }
        val evaluator by lazy { ExprEvaluator(false, 10.toShort()) }
    }
    private var worker = Worker()

    fun warmUp() { val w = worker; w.pool.execute { try { for (s in listOf("Simplify(Sqrt(8)+x)", "Solve(x^2==4,x)", "Factor(x^2-1)")) w.evaluator.eval(s) } catch (_: Throwable) { } } }

    @Synchronized override fun run(input: String): String {
        val w = worker
        val job = w.pool.submit<String> { OutputFormFactory.get(true, false, 15, 15).toString(w.evaluator.eval(input)) }
        try { return job.get(seconds, TimeUnit.SECONDS) }
        catch (_: TimeoutException) {
            // It may not stop at once, so start over with a fresh one.
            job.cancel(true); w.pool.shutdown(); worker = Worker()
            throw CalcError(Problem.TOO_SLOW)
        } catch (e: ExecutionException) { throw CalcError(Problem.FAILED) }
    }
}
