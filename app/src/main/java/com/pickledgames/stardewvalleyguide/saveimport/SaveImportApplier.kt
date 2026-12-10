package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.farm.CoopPlayerCount
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import java.time.Instant
import java.util.logging.Logger

/** The farm an apply names does not exist: nothing was written. iOS `SaveImportApplyError.farmNotFound`. */
class SaveImportFarmNotFoundException(
    val farmId: Long,
) : IllegalStateException("No farm $farmId to import into")

/**
 * Writes a save-import diff ([FarmImportDiff]) to one farm, all or nothing (ASV-478). iOS `SaveImportApplier.swift` at
 * `034ccf35` (class doc 24-47, `apply` 72-139, `applyFriendship` 203-216).
 *
 * - **One transaction.** Every write goes through ASV-495's [FarmStore.applyImport] and its [FarmStore.ImportWrites]:
 *   one `TrackerProgressDao.inTransaction`, the farm row through `FarmDao.updateContextAtomically` joined as a nested
 *   transaction, the rows through the tombstone-guarded writer. A throw anywhere in the block (a write's, caught or
 *   not by the caller, or this class's own [SaveImportFarmNotFoundException]) rolls back every write of the apply and
 *   is rethrown, as iOS's `context.rollback()` (134). This class has no transaction, lock or DAO code of its own.
 * - **Order:** the context (date, farm type, route, remixed bundles; iOS 101-110), then the Community Center, museum,
 *   fish and cooking flags, then friendship (spouse → hearts → dating), then the farmhands, then the player count,
 *   then the `saveImport` record ([SaveImportRecord], iOS 128-129) last.
 * - **Sets, never toggles,** so no check-off path (sound, `onCheckOff`, a model's toggle) runs.
 * - **Never a `joja`, `ccRemixed` or `ccRemix` row** (sprint-6b README decision 7): the route and the remixed flag go on
 *   the farm context only; Community Center keys go to `ccStandard` ([SaveImportKeys.flagDomain]).
 * - **The host's rows** ([ProgressScope.HOST]) whoever is viewed: the save's `<player>` is the host (iOS
 *   `currentSaveImportState`, `AppShellCoordinator.swift:1489-1497`; ASV-493 reads the same rows back).
 * - Friendship writes the spouse first, then caps hearts from the spouse read back inside the transaction (14 for the
 *   spouse, else 10, as `FriendshipProgress.setHearts`), so a new spouse's 14 hearts are within the cap. A roommate
 *   ([SaveImportMapping.roommates], Krobus) is never set dating: the save reads Krobus as Engaged during the move-in days.
 * - A museum key the empty farm does not list (a lost book) is never written; a cooking key that is not a `legacyKey`
 *   is skipped (iOS `dishID`).
 * - Crafting, shipped, secret notes, monsters and mastery (ASV-485) go through [applyTrackerCategory], iOS
 *   `SaveImportTrackerWrites.apply`: crafting's two flags, the three flag domains and the goals' kill counts; never a
 *   `secretNoteSolved` or `claimed.` row.
 * - **Co-op farmhands** (ASV-480; iOS class doc 40-45, `applyFarmhands` 145-168, `player(for:farmUUID:roster:)`
 *   169-191): after the host's categories, inside the same transaction and before [RECORD_CHECKPOINT], each of at most
 *   [SaveSnapshot.FARMHAND_LIMIT] farmhands that is not [FarmhandImport.Status.Removed] is written to its own co-op
 *   player ([farmhandPlayer]): the live farmhand recording the same `UniqueMultiplayerID`, else a new `coopPlayer` row
 *   `farmhand-<UMID>` ([PlayerRecord.farmhandId]) after [CoopRoster.checkAdd]. A removed player (its derived id
 *   tombstoned, or a tombstoned row recording the same id) is never re-created. Only [ImportCategory.perPlayer]
 *   categories are written for a farmhand, under its own `playerId` (the spouse read back for the hearts cap is theirs
 *   too); the shared ones (date, farm type, museum, Community Center) come from the host only. Every roster read is
 *   [FarmStore.ImportWrites.rows] on the transaction's connection, never `CoopPlayers.players` (a Flow).
 * - **Player count** (iOS 120-126): after the farmhands, `playerCount` = [CoopPlayerCount.playerCount] of the roster
 *   read again inside the transaction (so it counts the farmhand rows just written), written through
 *   [FarmStore.ImportWrites.updateContext] only when it changes. Room's one writer orders this against a roster add
 *   (`CoopPlayers.addPlayer`, which recounts from its own fresh read in its own transaction): whichever commits second
 *   counts both. No lock.
 *
 * [now] is the import time's seam; nothing but a test passes it.
 */
class SaveImportApplier(
    private val store: FarmStore,
    private val guideData: GuideData,
    private val now: () -> Instant = Instant::now,
) {
    /**
     * Writes [categories] of [diff] to farm [farmId], then records [uniqueMultiplayerId] and the time, in one transaction.
     * Throws [SaveImportFarmNotFoundException] when the farm is gone, and rethrows any write's exception; either way
     * nothing of this apply is kept. A cancelled caller is different: [FarmStore.applyImport] runs the transaction in
     * `withContext(io)`, so a [kotlinx.coroutines.CancellationException] can arrive after the commit. After a
     * cancellation, re-read the farm ([SaveImportFarmState.currentState]) rather than assume nothing was written.
     *
     * [farmhands] (ASV-480, iOS `farmhands:`) are written in the same transaction, each to its own co-op player. Their
     * per-player categories are written whatever [categories] holds, as iOS `applyFarmhands` does: the screen chooses
     * which farmhands to pass (ASV-487).
     */
    suspend fun apply(
        diff: FarmImportDiff,
        categories: Set<ImportCategory>,
        farmId: Long,
        uniqueMultiplayerId: String,
        farmhands: List<FarmhandImport> = emptyList(),
    ) {
        // Read before the transaction (its block cannot suspend); both are cached per pack generation (ASV-477).
        val roommates = SaveImportMappingBuilder.mapping(guideData).roommates
        val museumKeys = SaveImportMappingBuilder.emptyFarm(guideData).museum.known.keys
        val importedAt = SaveImportRecord.timestamp(now())
        val selected =
            ImportCategory.entries.filter { it in categories }.mapNotNull { category ->
                diff.categories[category]?.let { category to it }
            }
        val writing = farmhands.take(SaveSnapshot.FARMHAND_LIMIT).filter { it.status != FarmhandImport.Status.Removed }

        store.applyImport(farmId) {
            val context = applyContext(selected.flatMap { it.second.changed }, farmId)
            for ((category, part) in selected) {
                when (category) {
                    ImportCategory.DATE, ImportCategory.FARM_TYPE -> Unit // the context, above
                    ImportCategory.MUSEUM -> setFlags(category, part, ProgressScope.HOST) { key -> key.takeIf { it in museumKeys } }
                    ImportCategory.COMMUNITY_CENTER, ImportCategory.FISH, ImportCategory.COOKING, ImportCategory.FRIENDSHIP,
                    ImportCategory.CRAFTING, ImportCategory.SHIPPED, ImportCategory.SECRET_NOTES, ImportCategory.MONSTERS,
                    ImportCategory.MASTERY,
                    -> applyPlayerCategory(category, part, roommates, ProgressScope.HOST)
                }
            }
            for (farmhand in writing) {
                val playerId = farmhandPlayer(farmhand) ?: continue
                for (category in ImportCategory.entries) {
                    if (category !in ImportCategory.perPlayer) continue
                    val part = farmhand.diff.categories[category] ?: continue
                    applyPlayerCategory(category, part, roommates, playerId)
                }
            }
            // iOS 120-126: the roster read again here, inside the transaction, so it counts the rows just written.
            val players = CoopRoster.players(farmId, rows(CoopRoster.DOMAIN)).size
            checkpoint(PLAYER_COUNT_CHECKPOINT)
            val count = CoopPlayerCount.playerCount(players, current = context.playerCount)
            if (count != context.playerCount) updateContext { it.copy(playerCount = count) }
            checkpoint(RECORD_CHECKPOINT)
            setText(SaveImportRecord.DOMAIN, SaveImportRecord.UNIQUE_MULTIPLAYER_ID, uniqueMultiplayerId)
            setText(SaveImportRecord.DOMAIN, SaveImportRecord.LAST_IMPORTED_AT, importedAt)
        }
    }

    /**
     * The farm context's import fields from [changes] (date, farm type, route, remixed bundles; iOS 101-110), one write
     * through the farm row's one write path, deciding from the row read inside the transaction. Always written, so a
     * farm deleted before the apply throws here and the whole apply rolls back. Never a `joja` or `ccRemixed` row.
     * Returns the context as stored, read inside the transaction (the player count starts from it).
     */
    private fun FarmStore.ImportWrites.applyContext(
        changes: List<FarmImportChange>,
        farmId: Long,
    ): FarmContext =
        updateContext { context -> changes.fold(context) { ctx, change -> ctx.changedBy(change) } }
            ?: throw SaveImportFarmNotFoundException(farmId)

    /**
     * One flag, friendship or tracker [category] of [part], written for [playerId] ([ProgressScope.HOST] or a farmhand's
     * record id). The museum (its lost-book filter) and the context categories are [apply]'s own, the host's only.
     */
    private fun FarmStore.ImportWrites.applyPlayerCategory(
        category: ImportCategory,
        part: CategoryDiff,
        roommates: Set<String>,
        playerId: String,
    ) {
        when (category) {
            ImportCategory.COMMUNITY_CENTER, ImportCategory.FISH -> setFlags(category, part, playerId) { it }
            ImportCategory.COOKING ->
                setFlags(category, part, playerId) { key -> key.takeIf { SaveImportKeys.dishLegacyKey(it) != null } }
            ImportCategory.FRIENDSHIP -> applyFriendship(part, roommates, playerId)
            ImportCategory.CRAFTING, ImportCategory.SHIPPED, ImportCategory.SECRET_NOTES, ImportCategory.MONSTERS,
            ImportCategory.MASTERY,
            -> applyTrackerCategory(category, part, playerId)
            ImportCategory.DATE, ImportCategory.FARM_TYPE, ImportCategory.MUSEUM -> Unit
        }
    }

    /**
     * The co-op player [farmhand] is written to, its roster row added when the farm has none; null when it has no id,
     * was removed (its derived id tombstoned, or a tombstoned row recording the same `UniqueMultiplayerID`), or
     * [CoopRoster.checkAdd] refuses. iOS `player(for:farmUUID:roster:)` (169-191). Every read is [FarmStore.ImportWrites.rows]
     * on the transaction's connection, so it sees the farmhands this apply has already added.
     */
    private fun FarmStore.ImportWrites.farmhandPlayer(farmhand: FarmhandImport): String? {
        val umid = farmhand.uniqueMultiplayerId
        if (umid.isEmpty()) return null
        val rows = rows(CoopRoster.DOMAIN)
        val live = CoopRoster.players(farmId, rows)
        live.firstOrNull { !it.isHost && it.uniqueMultiplayerId == umid }?.let { return it.id }
        val id = PlayerRecord.farmhandId(umid)
        val removed = rows.filterValues { it.completed }.keys.sorted().take(CoopRoster.SCAN_LIMIT)
        if (id in removed ||
            removed.any { row -> rows[row]?.textValue?.let { CoopRoster.decode(row, it) }?.uniqueMultiplayerId == umid }
        ) {
            return null
        }
        if (live.any { it.id == id }) return id
        val record = PlayerRecord(id = id, name = farmhand.name, isHost = false, uniqueMultiplayerId = umid)
        CoopRoster.checkAdd(record, farmId, rows)?.let { refused ->
            log.warning("SaveImportApplier: farmhand $id not added: $refused")
            return null
        }
        setText(CoopRoster.DOMAIN, id, CoopRoster.encode(record))
        return id
    }

    /**
     * [part]'s keys of a flag [category] set done or not done in its domain for [playerId] (iOS `setFlags`; sets only,
     * never a toggle). [entity] turns a key into the row id, null to skip it. Sorted, so the write order is the same
     * every time.
     */
    private fun FarmStore.ImportWrites.setFlags(
        category: ImportCategory,
        part: CategoryDiff,
        playerId: String,
        entity: (String) -> String?,
    ) {
        val domain = checkNotNull(SaveImportKeys.flagDomain(category)) { "$category has no flag domain" }
        for (key in part.toComplete.sorted()) entity(key)?.let { setCompleted(domain, it, true, playerId) }
        for (key in part.toUncomplete.sorted()) entity(key)?.let { setCompleted(domain, it, false, playerId) }
    }

    /**
     * iOS `applyFriendship` (203-216): the spouse (the one `current` row; null clears), then hearts capped by the spouse
     * read back inside the transaction (null clears), then dating (`on`; never a roommate), then not dating. Every write
     * and the spouse read-back are [playerId]'s, so a farmhand's hearts are capped by their own spouse, never the host's
     * (iOS 150, 161: `FriendshipProgress` over a store pinned to the farmhand).
     */
    private fun FarmStore.ImportWrites.applyFriendship(
        part: CategoryDiff,
        roommates: Set<String>,
        playerId: String,
    ) {
        for (change in part.changed) {
            if (change !is FarmImportChange.Spouse) continue
            val row = SaveImportKeys.spouse(change.to)
            setText(row.domain, row.entityId, row.text, playerId)
        }
        val spouse = rows(TrackerDomains.SPOUSE, playerId)[FriendshipProgress.SPOUSE_ENTRY_ID]?.textValue
        for (change in part.changed) {
            if (change !is FarmImportChange.Hearts) continue
            val cap = if (change.villagerId == spouse) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS
            setValue(TrackerDomains.FRIENDSHIP_HEARTS, change.villagerId, change.to?.coerceIn(0, cap), playerId)
        }
        for (id in part.toComplete.sorted()) {
            if (id in roommates) continue
            val row = SaveImportKeys.dating(id, true)
            setText(row.domain, row.entityId, row.text, playerId)
        }
        for (id in part.toUncomplete.sorted()) {
            val row = SaveImportKeys.dating(id, false)
            setText(row.domain, row.entityId, row.text, playerId)
        }
    }

    /**
     * The five tracker categories (ASV-485; iOS `SaveImportTrackerWrites.apply`, `SaveImportMapping+Pipeline.swift`
     * 325-356), for [playerId] (the host or a farmhand), inside this same transaction, as sets (never a toggle, so no
     * check-off runs):
     * - crafting: each key split by [CraftingImportKey.decode] into the recipe id and the flag, set in
     *   [SaveImportKeys.craftingDomain] (`craftingLearned` or `crafting`); a key that does not decode is skipped;
     * - shipped (`shipped`), secret notes (`secretNote`, the found flag, never `secretNoteSolved`) and mastery
     *   (`mastery`), through [SaveImportKeys.flagDomain];
     * - monsters: each [FarmImportChange.Kills] set as the goal's int in [SaveImportKeys.KILLS_DOMAIN], clamped at 0 as
     *   `EradicationProgress.setKills` (iOS `max(0, kills)`). Never a `claimed.` row: "Reward claimed" is the user's.
     *
     * Save is truth: `toUncomplete` sets false, and a goal the save no longer counts arrives as `to = 0` and is stored
     * as 0 (iOS `setKills(goal, 0)`), which `SaveImportFarmState` reads as no kills.
     */
    private fun FarmStore.ImportWrites.applyTrackerCategory(
        category: ImportCategory,
        part: CategoryDiff,
        playerId: String,
    ) {
        when (category) {
            ImportCategory.CRAFTING ->
                for ((keys, done) in listOf(part.toComplete to true, part.toUncomplete to false)) {
                    for (key in keys.sorted()) {
                        val entry = CraftingImportKey.decode(key) ?: continue
                        setCompleted(SaveImportKeys.craftingDomain(entry), entry.recipeId, done, playerId)
                    }
                }
            ImportCategory.SHIPPED, ImportCategory.SECRET_NOTES, ImportCategory.MASTERY -> setFlags(category, part, playerId) { it }
            ImportCategory.MONSTERS ->
                for (change in part.changed) {
                    if (change !is FarmImportChange.Kills) continue
                    setValue(SaveImportKeys.KILLS_DOMAIN, change.goalId, maxOf(0, change.to), playerId)
                }
            ImportCategory.DATE, ImportCategory.FARM_TYPE, ImportCategory.COMMUNITY_CENTER, ImportCategory.MUSEUM,
            ImportCategory.FISH, ImportCategory.COOKING, ImportCategory.FRIENDSHIP,
            -> Unit
        }
    }

    companion object {
        /** The [FarmStore.ImportWrites.checkpoint] just before the `saveImport` record, the apply's last two writes. */
        const val RECORD_CHECKPOINT: String = "saveImportRecord"

        /**
         * The [FarmStore.ImportWrites.checkpoint] just after the roster is read for the player count, inside the
         * transaction (ASV-480's race test holds the apply here).
         */
        const val PLAYER_COUNT_CHECKPOINT: String = "saveImportPlayerCount"

        private val log = Logger.getLogger("SaveImportApplier")

        /** [this] with one import [change] to its context fields; every other change leaves it as it is. */
        internal fun FarmContext.changedBy(change: FarmImportChange): FarmContext =
            when (change) {
                is FarmImportChange.Date ->
                    copy(day = change.to.day, season = SaveImportMappingBuilder.season(change.to.season), year = change.to.year)
                is FarmImportChange.FarmType -> copy(farmType = SaveImportMappingBuilder.farmType(change.to))
                is FarmImportChange.Route -> copy(route = if (change.toJoja) FarmRoute.JOJA else FarmRoute.COMMUNITY_CENTER)
                is FarmImportChange.RemixedBundles -> copy(remixedBundles = change.to)
                is FarmImportChange.Hearts, is FarmImportChange.Spouse, is FarmImportChange.Kills -> this
            }
    }
}
