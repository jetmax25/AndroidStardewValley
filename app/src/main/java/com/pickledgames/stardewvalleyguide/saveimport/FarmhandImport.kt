package com.pickledgames.stardewvalleyguide.saveimport

// What importing a co-op save's farmhands would change, per farmhand, as pure values. iOS `FarmhandImport.swift`
// (`Packages/SaveImport/Sources/SaveImport/FarmhandImport.swift` at `034ccf35`, 1-86). The app supplies the co-op
// players it already knows by `UniqueMultiplayerID` (with their state) and the ids of removed players (ASV-480); the
// applier resolves the player again at write time.

/**
 * The co-op players a farm already has, as the import sees them: live farmhands with a recorded
 * `UniqueMultiplayerID`, and the ids of removed ones (ids are never reused, so a removed player is never re-imported).
 * iOS `KnownCoopPlayers` (9-30).
 */
data class KnownCoopPlayers(
    /** Live farmhands by `UniqueMultiplayerID`. */
    val players: Map<String, Player> = emptyMap(),
    /** `UniqueMultiplayerID`s of removed players. */
    val removed: Set<String> = emptySet(),
) {
    data class Player(
        /** The name the app shows (the user may have renamed them). */
        val name: String,
        /** The player's progress as the import sees it (their per-player categories). */
        val state: CurrentFarmState,
    )
}

/**
 * One farmhand of a co-op save, ready to apply: its name and id, whether the farm already has them, and the change.
 * iOS `FarmhandImport` (33-85).
 */
data class FarmhandImport(
    val name: String,
    val uniqueMultiplayerId: String,
    val status: Status,
    /** Only [ImportCategory.perPlayer] categories, no information rows; empty for a removed player. */
    val diff: FarmImportDiff,
) {
    /** iOS `FarmhandImport.Status` (35-42). */
    sealed interface Status {
        /** The farm has no player with this id yet: applying creates one. */
        data object New : Status

        /** The farm's player with this id, by the name the app shows. */
        data class Existing(val name: String) : Status

        /** The farm's player with this id was removed: never re-imported (ids are never reused). */
        data object Removed : Status
    }

    /** iOS `Identifiable.id`. */
    val id: String get() = uniqueMultiplayerId

    /** Whether applying it writes anything: a new player, or a change for an existing one. iOS `writes` (60-66). */
    val writes: Boolean
        get() =
            when (status) {
                Status.New -> true
                is Status.Existing -> !diff.isEmpty
                Status.Removed -> false
            }

    companion object {
        /**
         * Each of [farmhands] against the player with its id in [known], or against [empty] when the farm has none;
         * categories cut to [ImportCategory.perPlayer], no information rows. iOS `make` (71-85). A farm made from the
         * save passes no known players.
         *
         * [farmhands] is a snapshot's [SaveSnapshot.farmhands]: at most [SaveSnapshot.FARMHAND_LIMIT] (taken again
         * here, as iOS `prefix`), ids unique and never the host's, each snapshot holding per-player sections only.
         * [SaveSnapshot.skippedFarmhands] is not read: a skipped slot has nothing to import.
         */
        fun make(
            farmhands: List<SaveFarmhand>,
            known: KnownCoopPlayers,
            empty: CurrentFarmState,
            mapping: SaveImportMapping,
        ): List<FarmhandImport> =
            farmhands.take(SaveSnapshot.FARMHAND_LIMIT).map { farmhand ->
                val id = farmhand.uniqueMultiplayerId
                if (id in known.removed) {
                    FarmhandImport(farmhand.name, id, Status.Removed, FarmImportDiff())
                } else {
                    val player = known.players[id]
                    val full = FarmImportDiff.make(current = player?.state ?: empty, incoming = farmhand.snapshot, mapping = mapping)
                    val diff = FarmImportDiff(categories = full.categories.filterKeys { it in ImportCategory.perPlayer })
                    FarmhandImport(farmhand.name, id, player?.let { Status.Existing(it.name) } ?: Status.New, diff)
                }
            }
    }
}
