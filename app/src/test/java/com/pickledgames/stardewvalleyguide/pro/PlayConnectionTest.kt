package com.pickledgames.stardewvalleyguide.pro

import kotlin.concurrent.thread
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-601: the waiting for Play, without Play. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayConnectionTest {

    private var ready = false
    private var connecting = false
    private var starts = 0
    private var connected = 0

    private fun TestScope.connection() = PlayConnection(
        isReady = { ready },
        start = { starts++ },
        onConnected = { connected++ },
        dispatcher = StandardTestDispatcher(testScheduler),
        isConnecting = { connecting },
    )

    @Test
    fun everyWaiterHearsOneConnection() = runTest {
        val connection = connection()
        val first = async { connection.connect() }
        val second = async { connection.connect() }
        runCurrent()
        assertEquals(1, starts)
        connection.onSetupFinished(true)
        connection.onSetupFinished(false)
        runCurrent()
        assertTrue(first.await())
        assertTrue(second.await())
        assertEquals(1, connected)
    }

    @Test
    fun aReadyClientIsNotStartedAgain() = runTest {
        ready = true
        assertTrue(connection().connect())
        assertEquals(0, starts)
    }

    @Test
    fun aReportFromAnotherThreadIsHandledOnTheDispatcher() = runTest {
        val connection = connection()
        val result = async { connection.connect() }
        runCurrent()
        thread { connection.onSetupFinished(true) }.join()
        assertEquals("nothing runs on the library's thread", 0, connected)
        runCurrent()
        assertEquals(1, connected)
        assertTrue(result.await())
    }

    @Test
    fun aPlayThatNeverAnswersEndsTheWaitAndIsAskedAgain() = runTest {
        val connection = connection()
        val result = async { connection.connect() }
        advanceTimeBy(PlayConnection.TIMEOUT_MS)
        assertFalse(result.isCompleted)
        advanceTimeBy(1)
        runCurrent()
        assertTrue(result.isCompleted)
        assertFalse(result.await())

        val again = async { connection.connect() }
        runCurrent()
        assertEquals(2, starts)
        connection.onSetupFinished(true)
        runCurrent()
        assertTrue(again.await())
    }

    /** Play refuses a second start while the client is connecting, and that refusal would fail every waiter. */
    @Test
    fun aClientStillConnectingAfterTheTimeoutIsNotStartedAgain() = runTest {
        val connection = connection()
        val first = async { connection.connect() }
        runCurrent()
        connecting = true
        advanceTimeBy(PlayConnection.TIMEOUT_MS + 1)
        runCurrent()
        assertFalse(first.await())

        val second = async { connection.connect() }
        runCurrent()
        assertEquals(1, starts)
        connection.onSetupFinished(true)
        runCurrent()
        assertTrue(second.await())
    }

    @Test
    fun aCancelledCallerLeavesNoWaiter() = runTest {
        val connection = connection()
        val result = async { connection.connect() }
        runCurrent()
        assertEquals(1, connection.waiting)
        result.cancel()
        runCurrent()
        assertEquals(0, connection.waiting)
    }

    @Test
    fun aDroppedConnectionIsRetriedThreeTimesThenGivenUp() = runTest {
        val connection = connection()
        val result = async { connection.connect() }
        runCurrent()
        repeat(3) { connection.onDisconnected() }
        runCurrent()
        assertEquals(4, starts)
        assertFalse(result.isCompleted)
        connection.onDisconnected()
        runCurrent()
        assertEquals(4, starts)
        assertFalse(result.await())
    }
}
