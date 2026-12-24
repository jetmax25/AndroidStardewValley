package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.l10n.tr
import java.util.UUID

/**
 * One co-op player on a farm: iOS `PlayerRecord` (`Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift` at
 * `034ccf35`). Every property but [id] has a default, so a row written by a later version with keys this one lacks, or
 * missing keys this one has, still reads ([CoopRoster.decode]).
 *
 * [id] is the `coopPlayer` row's entity id: `host-<farmId>` for the host ([hostId]; iOS `host-<farm UUID>`, sprint-6a
 * README decision 8), `farmhand-<UMID>` for a farmhand a save import creates ([farmhandId]) and `player-<UUID>` for one
 * added by hand ([newFarmhandId]). A farmhand's per-player progress rows use its id as `playerId`; the host's use
 * [ProgressScope.HOST] ([progressPlayerId]).
 */
data class PlayerRecord(
        val id: String,
        val name: String = "",
        val isHost: Boolean = false,
        /** The save's `UniqueMultiplayerID` for this player, when a save import named one. */
        val uniqueMultiplayerId: String? = null
) {
    /** What screens call the player: the trimmed name, or "Host" / "Player" when it is blank (iOS `displayName`). */
    val displayName: String
        get() {
            val trimmed = name.trim()
            if (trimmed.isNotEmpty()) return trimmed
            return if (isHost) UNNAMED_HOST_NAME else UNNAMED_PLAYER_NAME
        }

    /** Added by hand (no save named them), so a save import cannot match them by `UniqueMultiplayerID`. */
    val isHandAdded: Boolean
        get() = !isHost && uniqueMultiplayerId.isNullOrEmpty()

    companion object {
        /** What an unnamed host is called (iOS `unnamedHostName`). */
        val UNNAMED_HOST_NAME: String get() = tr("Host")

        /** What an unnamed farmhand is called. */
        val UNNAMED_PLAYER_NAME: String get() = tr("Player")

        /**
         * The host's record id on farm [farmId]: `host-` + the farm id. Derived, never random, so it never needs
         * storing to exist. Persisted as the roster row's entity id: never change the format.
         */
        fun hostId(farmId: Long): String = "host-$farmId"

        /**
         * The id a save import gives a farmhand it creates: `farmhand-` + the save's `UniqueMultiplayerID`. Persisted:
         * never change the format.
         */
        fun farmhandId(uniqueMultiplayerId: String): String = "farmhand-$uniqueMultiplayerId"

        /**
         * The id of a farmhand added by hand: `player-` + a new upper-case UUID (iOS `UUID().uuidString`, LANES rule
         * 10). Never reused, never `host-…` or `farmhand-…`. Persisted: never change the format.
         */
        fun newFarmhandId(): String = "player-" + UUID.randomUUID().toString().uppercase()

        /** The host as the roster shows it when no host row is stored (reading never writes it). */
        fun host(farmId: Long): PlayerRecord = PlayerRecord(id = hostId(farmId), isHost = true)

        /**
         * The `playerId` progress rows use for player id [viewedId] on farm [farmId]: the derived host id ([hostId])
         * maps to [ProgressScope.HOST] (`""`), every other id to itself. The id form, for a reader pinned to one
         * player id (iOS `SDTrackerProgressService.farmhandID()`, `.pinned`: an empty id or `host-<uuid>` is the host,
         * at `034ccf35`). The viewed player goes through the record form below. With it, the one place that bridges
         * iOS's host id and Android's `""` (sprint-6a README decision 8).
         */
        fun progressPlayerId(viewedId: String, farmId: Long): String =
                if (viewedId == hostId(farmId)) ProgressScope.HOST else viewedId

        /**
         * The `playerId` progress rows use for roster player [record] on farm [farmId]: [ProgressScope.HOST] for any
         * record whose [isHost] is true (a host row stored off the derived id too), else the record's id. The record
         * form, for the viewed player (iOS `SDTrackerProgressService.farmhandID()`, `.active`: the viewed id resolved
         * against the roster, and any `isHost` record reads the host's rows, at `034ccf35`; ASV-532).
         */
        fun progressPlayerId(record: PlayerRecord, farmId: Long): String =
                if (record.isHost) ProgressScope.HOST else progressPlayerId(record.id, farmId)
    }
}
