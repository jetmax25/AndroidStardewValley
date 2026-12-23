package com.pickledgames.stardewvalleyguide.secretnotes

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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
 * - On screen the only writers are the two boxes (each a check-off), through `SecretNotesSource.write` under its
 *   process-wide lock. Revealing a solution and the spoiler switch never write. Import from Save also writes
 *   `secretNote` (the found flag, never `secretNoteSolved`; `SaveImportApplier`, ASV-485) inside its own Room
 *   transaction, without that lock: save is truth (sprint 6b README decision 11). A Solved tap whose fresh read lands
 *   just before an import that clears the note's found flag can still flip the solved flag; it stays stored unread, as
 *   after an un-find.
 * - On a co-op screen (ASV-412) [playerId] is the viewed player the reads show; a write goes through [forWrite], which
 *   asks [writer] for the player viewed when the write runs.
 */
class SecretNotesProgress(
    private val store: FarmStore,
    /** The farm: half of `SecretNotesSource.lockFor`'s key. */
    internal val farmId: Long,
    /** The player the reads show: the other half of that key. */
    internal val playerId: String = ProgressScope.HOST,
    /** Who a write lands on, asked at write time ([forWrite]); null writes as [playerId]. */
    private val writer: ChecklistPlayer? = null,
) {
    /**
     * This farm's notes as the player viewed **now** holds them ([ChecklistPlayer.forWrite], iOS `farmhandID()` at
     * write time): what a box's fresh read and its write use. This one with no [writer].
     */
    suspend fun forWrite(): SecretNotesProgress =
        writer?.let { SecretNotesProgress(store, farmId, it.forWrite(farmId)) } ?: this

    /** Both flags, now and after every write. */
    fun flags(): Flow<SecretNotesFlags> =
        combine(
            store.completedIds(farmId, SecretNotesDomains.SECRET_NOTE, playerId),
            store.completedIds(farmId, SecretNotesDomains.SECRET_NOTE_SOLVED, playerId),
        ) { found, solved -> SecretNotesFlags(found, solved) }.distinctUntilChanged()

    suspend fun isFound(id: String): Boolean = store.slots(farmId, SecretNotesDomains.SECRET_NOTE, id, playerId).completed

    suspend fun isSolved(id: String): Boolean =
        isFound(id) && store.slots(farmId, SecretNotesDomains.SECRET_NOTE_SOLVED, id, playerId).completed

    /** The list's box and the page's "Found" box: flips the found flag only. A check-off. */
    suspend fun toggleFound(id: String) = store.toggleCompleted(farmId, SecretNotesDomains.SECRET_NOTE, id, playerId)

    /** The page's "Solved" box: nothing unless a fresh read has the note found. A check-off. */
    suspend fun toggleSolved(id: String) {
        if (!isFound(id)) return
        store.toggleCompleted(farmId, SecretNotesDomains.SECRET_NOTE_SOLVED, id, playerId)
    }

    companion object {
        /**
         * The current farm's notes as [player] views them ([ChecklistPlayer.keys]: re-made on a farm switch or a player
         * switch, never on a day change), writing through [forWrite]; null with no farm.
         */
        fun forCurrentFarm(store: FarmStore, player: ChecklistPlayer): Flow<SecretNotesProgress?> =
            player.keys(store).map { key -> key?.let { SecretNotesProgress(store, it.farmId, it.playerId, player) } }
    }
}
