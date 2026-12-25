package com.pickledgames.stardewvalleyguide.database

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the saved database can be used in this process (ASV-700; iOS `StorageCoordinator.openFailure`). When it
 * cannot be opened or migrated, the app runs on a throwaway in-memory database ([ProtectedOpenHelper]) and nothing it
 * does is saved. The file is left as it is, and the next process tries it again.
 */
class StoreHealth {
    private val fallenBack = MutableStateFlow(false)

    /** True once this process serves the throwaway database. It never goes back. */
    val failed: StateFlow<Boolean> = fallenBack.asStateFlow()

    private val closed = MutableStateFlow(false)

    /** True once the player has closed the report of [failed]. Held here, not in saved state: a new process asks again. */
    val reportClosed: StateFlow<Boolean> = closed.asStateFlow()

    fun closeReport() {
        closed.value = true
    }

    /** Set by the database's open helper: whether the saved file opens now. */
    internal var probe: () -> Boolean = { true }

    /**
     * For work with no screen (widgets, reminders), which has nothing to tell the player and so must do nothing: opens
     * the saved database if it is not open yet and says whether it can be used. It never starts the throwaway one, so a
     * screen opened later in the same process tries the file again. Off the main thread.
     */
    fun canUseSaved(): Boolean = !fallenBack.value && probe()

    internal fun fellBack() {
        fallenBack.value = true
    }
}
