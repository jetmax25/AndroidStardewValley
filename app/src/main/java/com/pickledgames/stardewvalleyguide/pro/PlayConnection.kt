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
    /** True while the client is still connecting: [start] would then be refused at once. */
    private val isConnecting: () -> Boolean,
) {
    private val scope = CoroutineScope(dispatcher)
    private val waiters = mutableListOf<CompletableDeferred<Boolean>>()
    private var connecting = false
    private var reconnects = 0

    /** For tests: the calls still waiting. */
    internal val waiting: Int get() = waiters.size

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
        val answer = try {
            withTimeoutOrNull(TIMEOUT_MS) { waiter.await() }
        } finally {
            // A cancelled caller leaves nothing behind.
            waiters -= waiter
        }
        // Play never answered: the next call starts a connection again, unless the client is still at the last one.
        // A second start then gets DEVELOPER_ERROR at once, which would fail every other waiter (ASV-602).
        if (answer == null) connecting = isConnecting()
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
