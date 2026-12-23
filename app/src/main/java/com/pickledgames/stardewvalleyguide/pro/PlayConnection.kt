package com.pickledgames.stardewvalleyguide.pro

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Who is waiting for Play to connect, for [PlayBillingGateway] (ASV-601). Play Billing 9 reports setup on a library
 * pool thread, so all state here is touched on [dispatcher] only (the main thread in the app).
 */
internal class PlayConnection(
    private val isReady: () -> Boolean,
    private val start: () -> Unit,
    private val onConnected: () -> Unit,
    private val dispatcher: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(dispatcher)
    private val waiters = mutableListOf<CompletableDeferred<Boolean>>()
    private var connecting = false
    private var reconnects = 0

    /** True when Play can be asked; false when it says no, or says nothing for [TIMEOUT_MS]. */
    suspend fun connect(): Boolean = withContext(dispatcher) {
        if (isReady()) return@withContext true
        val waiter = CompletableDeferred<Boolean>()
        waiters += waiter
        if (!connecting) {
            connecting = true
            reconnects = 0
            start()
        }
        val answer = withTimeoutOrNull(TIMEOUT_MS) { waiter.await() }
        waiters -= waiter
        // Play never answered: the next call starts a connection again.
        if (answer == null) connecting = false
        answer == true
    }

    /** Safe from any thread. */
    fun onSetupFinished(ok: Boolean) {
        scope.launch {
            finish(ok)
            if (ok) onConnected()
        }
    }

    /** Safe from any thread. */
    fun onDisconnected() {
        scope.launch {
            if (reconnects < MAX_RECONNECTS) {
                reconnects++
                connecting = true
                start()
            } else {
                finish(false)
            }
        }
    }

    private fun finish(ok: Boolean) {
        connecting = false
        // A deferred completes once, so a second report changes nothing for the same waiter.
        waiters.toList().forEach { it.complete(ok) }
    }

    companion object {
        const val TIMEOUT_MS = 10_000L
        private const val MAX_RECONNECTS = 3
    }
}
