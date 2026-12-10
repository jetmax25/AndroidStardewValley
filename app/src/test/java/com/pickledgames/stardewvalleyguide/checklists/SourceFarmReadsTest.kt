package com.pickledgames.stardewvalleyguide.checklists

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ASV-537 (BACKLOG 13.4.2): [currentWhileActive] waits for a source's first farm only while the source's scope lives.
 * [CancelledSourceWriteTest] covers a scope cancelled before the read; these cover the wait itself: a scope cancelled
 * **during** the wait ends it with null, and a live scope's first emission is what a write just after the source was
 * built gets.
 */
class SourceFarmReadsTest {

    @Test
    fun aScopeCancelledDuringTheWait_endsItWithNull() = runBlocking {
        val scope = CoroutineScope(Job())
        val farm = flow<String?> {
            delay(60_000)
            emit("farm")
        }.shareIn(scope, SharingStarted.Eagerly, replay = 1)
        val read = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) { farm.currentWhileActive(scope) }
        try {
            // UNDISPATCHED: the read ran until it suspended, so it is waiting (nothing replayed, the scope active).
            scope.cancel()
            assertNull("a cancelled source's read answered a farm", withTimeout(TIMEOUT) { read.await() })
        } finally {
            read.cancel()
            scope.cancel()
        }
    }

    @Test
    fun aLiveScopesFirstEmission_isWhatTheWaitReturns() = runBlocking {
        val scope = CoroutineScope(Job())
        val release = CompletableDeferred<Unit>()
        val farm = flow<String?> {
            release.await()
            emit("farm")
        }.shareIn(scope, SharingStarted.Eagerly, replay = 1)
        val read = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) { farm.currentWhileActive(scope) }
        try {
            release.complete(Unit)
            assertEquals("farm", withTimeout(TIMEOUT) { read.await() })
        } finally {
            read.cancel()
            scope.cancel()
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
