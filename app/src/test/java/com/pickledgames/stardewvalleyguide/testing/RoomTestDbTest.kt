package com.pickledgames.stardewvalleyguide.testing

import android.app.Application
import android.os.Looper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.internal.runners.statements.FailOnTimeout
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.junit.runners.model.TestTimedOutException
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.util.concurrent.TimeUnit

/**
 * ASV-531: [RoomTestDb]'s [TestWatchdog]. A hung database test fails at the bound with every thread's stack, the test
 * keeps Robolectric's main thread, and a shorter JUnit `@Test(timeout)` inside the watchdog still fails first with
 * JUnit's own exception.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RoomTestDbTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    /**
     * A statement blocked in `runBlocking { CompletableDeferred<Unit>().await() }` under a 2 s watchdog fails within 5 s;
     * the failure names the bound and stderr holds the `room-test-db` thread's stack.
     */
    @Test
    fun aHungTestFailsWithEveryThreadsStack() {
        val hung = RoomTestDb(TestWatchdog(boundMillis = 2_000))
        val hang = object : Statement() {
            override fun evaluate() {
                // Room's thread exists once it has been handed work.
                runBlocking { withContext(hung.io) {} }
                runBlocking { CompletableDeferred<Unit>().await() }
            }
        }
        val stderr = ByteArrayOutputStream()
        val originalErr = System.err
        val started = System.nanoTime()
        val failure = try {
            System.setErr(PrintStream(stderr, true))
            hung.apply(hang, Description.createTestDescription(RoomTestDbTest::class.java, "hang")).evaluate()
            null
        } catch (t: Throwable) {
            t
        } finally {
            System.setErr(originalErr)
        }
        val elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)

        if (failure == null) fail("the hung statement passed")
        assertTrue("failed within 5 s, took $elapsedMillis ms", elapsedMillis < 5_000)
        assertTrue("the failure names the bound: ${failure!!.message}", failure.message!!.contains("bound of 2000 ms"))
        val dump = stderr.toString()
        val roomThread = dump.substringAfter("\"room-test-db\"", missingDelimiterValue = "")
        assertTrue("stderr holds the room-test-db thread: $dump", roomThread.isNotEmpty())
        assertTrue("with its stack", roomThread.substringBefore("\n\n").contains("ThreadPoolExecutor"))
        assertFalse("the interrupt does not outlive the test", Thread.currentThread().isInterrupted)
    }

    /**
     * A test that ends on the watchdog's interrupt without throwing (it spins until interrupted, then returns) still
     * fails naming the bound, and the interrupt never reaches the next rule's teardown or the next test.
     */
    @Test
    fun anInterruptNeverOutlivesTheWatchdog() {
        val spins = object : Statement() {
            override fun evaluate() {
                while (!Thread.currentThread().isInterrupted) Thread.onSpinWait()
            }
        }
        val failure = try {
            TestWatchdog(boundMillis = 500)
                .apply(spins, Description.createTestDescription(RoomTestDbTest::class.java, "spins")).evaluate()
            null
        } catch (t: Throwable) {
            t
        }

        assertTrue("the failure names the bound: ${failure?.message}", failure?.message.orEmpty().contains("bound of 500 ms"))
        assertFalse("the interrupt does not outlive the test", Thread.interrupted())
    }

    /** A Robolectric test under the rule runs on Robolectric's main thread (JUnit's `Timeout` would move it). */
    @Test
    fun theWatchdogKeepsRobolectricsThread() {
        assertTrue(Looper.getMainLooper().isCurrentThread)
    }

    /**
     * A plain JVM statement with a 1 s JUnit timeout under a 10 s watchdog fails with JUnit's [TestTimedOutException],
     * not the watchdog's message.
     */
    @Test
    fun aJUnitTimeoutInsideTheWatchdog_failsWithJUnitsMessage() {
        val sleeps = object : Statement() {
            override fun evaluate() = Thread.sleep(60_000)
        }
        val junitTimeout = FailOnTimeout.builder().withTimeout(1, TimeUnit.SECONDS).build(sleeps)
        val started = System.nanoTime()
        val failure = try {
            TestWatchdog(boundMillis = 10_000)
                .apply(junitTimeout, Description.createTestDescription(RoomTestDbTest::class.java, "junit")).evaluate()
            null
        } catch (t: Throwable) {
            t
        }
        val elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)

        assertEquals(TestTimedOutException::class.java, failure?.javaClass)
        assertFalse("not the watchdog's message: ${failure!!.message}", failure.message!!.contains("watchdog"))
        assertTrue("JUnit's 1 s bound, not the watchdog's 10 s: $elapsedMillis ms", elapsedMillis < 10_000)
    }
}
