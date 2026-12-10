package com.pickledgames.stardewvalleyguide.testing

import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * ASV-531 (BACKLOG 13.8.3): fails a hung test after [boundMillis] instead of letting it run until CI cancels the job.
 *
 * The test runs **on the thread JUnit gave it**: a Robolectric test runs on its sandbox's main thread, and JUnit's own
 * `Timeout` rule (`FailOnTimeout`) moves the statement to a new thread, where the main looper and the Compose rule are
 * not the current thread's (`RoomTestDbTest.theWatchdogKeepsRobolectricsThread` fails with `Timeout` in its place).
 * Instead, a shared daemon timer fires at the bound: it prints every thread's stack ([Thread.getAllStackTraces]) to
 * stderr and interrupts the test thread, again every [REINTERRUPT_MILLIS] until the test returns, so `runBlocking`, a
 * `Mutex.lock` under `runBlocking` and `Thread.sleep` end. The test then fails with a message naming the bound, whatever
 * it threw. A test that swallows every interrupt is not ended here; the Gradle task's `timeout` (`app/build.gradle`)
 * ends it.
 *
 * With a `@Test(timeout = …)` as well, the method's timeout is applied inside every rule, so the smaller bound wins: a
 * shorter one fails first with `TestTimedOutException`
 * (`RoomTestDbTest.aJUnitTimeoutInsideTheWatchdog_failsWithJUnitsMessage`). Under the plain JUnit runner that is
 * `FailOnTimeout`, which runs the body on a new thread; the watchdog then fires only past its own bound and interrupts
 * the thread waiting on JUnit's. Under Robolectric (4.16) it is `org.robolectric.internal.TimeLimitedStatement`, which
 * runs the body on the same thread and interrupts it from a timer thread, so it works alongside the watchdog.
 *
 * Only the test thread is interrupted: a thread the test starts itself (a writer in a race test) is never interrupted.
 *
 * [RoomTestDb] applies it to every test that opens a database (where every recorded hang came from: #227's held lock,
 * ASV-453's `CoopChromeTest`). [DEFAULT_BOUND_MILLIS] is 3 × the slowest single test of a full `testDebugUnitTest` run,
 * rounded up to whole minutes (the measurement is in ASV-531's close-out).
 */
class TestWatchdog(val boundMillis: Long = DEFAULT_BOUND_MILLIS) : TestRule {

    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val testThread = Thread.currentThread()
            val state = Any()
            var finished = false
            var fired = false
            val alarm: ScheduledFuture<*> = timer.scheduleAtFixedRate(
                {
                    synchronized(state) {
                        if (finished) return@scheduleAtFixedRate
                        if (!fired) {
                            fired = true
                            System.err.println(threadDump(description))
                        }
                        testThread.interrupt()
                    }
                },
                boundMillis,
                REINTERRUPT_MILLIS,
                TimeUnit.MILLISECONDS,
            )
            var failure: Throwable? = null
            try {
                base.evaluate()
            } catch (t: Throwable) {
                failure = t
            } finally {
                alarm.cancel(false)
                synchronized(state) { finished = true }
            }
            if (fired) {
                // The alarm's interrupt must not reach the next rule's teardown or the next test.
                Thread.interrupted()
                throw AssertionError(
                    "${description.displayName} ran past the test watchdog's bound of $boundMillis ms " +
                        "(every thread's stack is in this test's system-err: app/build/test-results/, " +
                        "or CI's reports artifact)",
                    failure,
                )
            }
            failure?.let { throw it }
        }
    }

    private fun threadDump(description: Description): String = buildString {
        append("TestWatchdog: ").append(description.displayName)
        append(" ran past ").append(boundMillis).append(" ms; every thread's stack:\n")
        Thread.getAllStackTraces().entries.sortedBy { it.key.name }.forEach { (thread, frames) ->
            append('"').append(thread.name).append('"')
            if (thread.isDaemon) append(" daemon")
            append(" state=").append(thread.state).append('\n')
            frames.forEach { append("\tat ").append(it).append('\n') }
            append('\n')
        }
    }

    companion object {
        /**
         * 3 × the slowest single test of a full `testDebugUnitTest` run, rounded up to whole minutes: 2 min. Measured for
         * ASV-531: `VillagerDetailScreenTest.gaveAsGiftToday_writesTodaysStamp_thenIsDisabledOnEveryTileThatDay`, 21.3 s
         * locally and 21.1 s on CI (`app/build/test-results/`); 3 × 21.3 s = 64 s.
         */
        const val DEFAULT_BOUND_MILLIS: Long = 2 * 60_000L

        /** After the bound, the test thread is interrupted again this often until the test returns. */
        const val REINTERRUPT_MILLIS: Long = 1_000L

        private val timer = ScheduledThreadPoolExecutor(1) { task ->
            Thread(task, "test-watchdog").apply { isDaemon = true }
        }.apply { removeOnCancelPolicy = true }
    }
}
