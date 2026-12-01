package com.pickledgames.stardewvalleyguide.secretnotes

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The notes tracker domains: iOS `TrackerDomain.secretNote` / `.secretNoteSolved` (`SecretNotesProgress.swift:4-11` at
 * `034ccf35`). Raw values are persisted in `tracker_progress.domain`: never change one. Entity id = the note id
 * (`note-<n>`), a completion flag. [ProgressScope] already classifies both as per-player.
 */
object SecretNotesDomains {
    /** Found on this farm: the list's box and the page's "Found" box. */
    const val SECRET_NOTE = "secretNote"

    /** A found note's secret solved: the page's "Solved" box. */
    const val SECRET_NOTE_SOLVED = "secretNoteSolved"
}

/** One read of both flags. Solved reads as found **and** the solved flag (iOS `isSolved`). */
data class SecretNotesFlags(val found: Set<String> = emptySet(), val solvedFlags: Set<String> = emptySet()) {
    fun isFound(id: String): Boolean = id in found

    fun isSolved(id: String): Boolean = isFound(id) && id in solvedFlags
}

/**
 * A farm's notes as [playerId] sees them, over [FarmStore] (iOS `SecretNotesProgress`, `SecretNotesProgress.swift:13-46`).
 *
 * - Two flags per note, no settings domain: "Show solutions" is the list's display extra, never stored here.
 * - "Solved" toggles only while the note is found, guarded by a fresh read. Un-finding a note writes nothing else: its
 *   solved flag stays stored and reads again once the note is found again.
 * - The only writers are the two boxes (each a check-off). Revealing a solution and the spoiler switch never write.
 */
class SecretNotesProgress(
    private val store: FarmStore,
    private val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
) {
    /** Both flags, now and after every write. */
    fun flags(): Flow<SecretNotesFlags> =
        combine(
            store.completedIds(farmId, SecretNotesDomains.SECRET_NOTE, playerId),
            store.completedIds(farmId, SecretNotesDomains.SECRET_NOTE_SOLVED, playerId),
        ) { found, solved -> SecretNotesFlags(found, solved) }.distinctUntilChanged()

    suspend fun isFound(id: String): Boolean = store.slots(farmId, SecretNotesDomains.SECRET_NOTE, id, playerId).completed

    suspend fun isSolved(id: String): Boolean =
        isFound(id) && store.slots(farmId, SecretNotesDomains.SECRET_NOTE_SOLVED, id, playerId).completed

    /** The list's box and the page's "Found" box: flips the found flag only. */
    suspend fun toggleFound(id: String) = store.toggleCompleted(farmId, SecretNotesDomains.SECRET_NOTE, id, playerId)

    /** The page's "Solved" box: nothing unless a fresh read has the note found. */
    suspend fun toggleSolved(id: String) {
        if (!isFound(id)) return
        store.toggleCompleted(farmId, SecretNotesDomains.SECRET_NOTE_SOLVED, id, playerId)
    }
}
