package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.flow.first

/**
 * The farm as a save import sees it (ASV-493): read from [FarmStore], never written. iOS
 * `SaveImportMapping+Pipeline.swift` at `034ccf35` (`currentState` 161-187, `playerState` 189-230) and
 * `AppShellCoordinator.swift:1489-1497` (`currentSaveImportState`: the **host's** rows whoever this device is viewing,
 * because the save's `<player>` is the host and the applier writes the host's rows).
 *
 * The state starts from ASV-477's empty farm ([SaveImportMappingBuilder.emptyFarm]) and uses its keys: every flag
 * category is the stored completed ids ∩ the empty farm's known keys (iOS `playerState`; "only known fish are read"),
 * so a row the tables do not list (an old id, crafting's `materials`, a lost book, a `claimed.` goal) is never read.
 * The tracker rows are one [FarmStore.progressByDomain] query (one Room observer), taken once with `first()`.
 */
class SaveImportFarmState(
    private val store: FarmStore,
    private val guideData: GuideData,
) {
    /**
     * Farm [farmId]'s state for an import: its context (date, farm type, Joja route, remixed bundles) and the host's
     * rows ([ProgressScope.HOST]) of every category, whoever is viewed. Null when the farm does not exist.
     */
    suspend fun currentState(farmId: Long): CurrentFarmState? {
        val context = store.farms().first().firstOrNull { it.id == farmId }?.context ?: return null
        val rows = store.progressByDomain(farmId, DOMAINS, ProgressScope.HOST).first()
        return currentState(SaveImportMappingBuilder.emptyFarm(guideData), context, rows)
    }

    /**
     * [farm] (the empty farm when null) with player [playerId]'s per-player categories ([ImportCategory.perPlayer]) read
     * from their own rows; its world categories (date, farm type, Community Center, museum) are left as they are. For a
     * co-op farmhand (ASV-480); [currentState] reads the host through the same rules.
     */
    suspend fun playerState(
        farmId: Long,
        playerId: String,
        farm: CurrentFarmState? = null,
    ): CurrentFarmState {
        val rows = store.progressByDomain(farmId, PER_PLAYER_DOMAINS, playerId).first()
        return playerState(farm ?: SaveImportMappingBuilder.emptyFarm(guideData), rows)
    }

    /**
     * Farm [farmId]'s co-op players a save's farmhands ([uniqueMultiplayerIds]) can match (ASV-480; iOS
     * `knownCoopPlayers`, `AppShellCoordinator.swift:1503-1527`): each live farmhand recording one of those ids, with its
     * state read from its own rows ([playerState] over [farm], the empty farm when null), and which of those ids belong
     * to removed players. Only the save's ids are read: a player the save does not name costs nothing, and no id reads
     * nothing at all. One roster read ([CoopRoster.players] over the `coopPlayer` rows, at most `ROW_LIMIT + 1`
     * players), then one [playerState] per match. Never writes.
     */
    suspend fun knownCoopPlayers(
        farmId: Long,
        uniqueMultiplayerIds: Set<String>,
        farm: CurrentFarmState? = null,
    ): KnownCoopPlayers {
        if (uniqueMultiplayerIds.isEmpty()) return KnownCoopPlayers()
        val known = knownCoopPlayers(farmId, store.rows(farmId, CoopRoster.DOMAIN), uniqueMultiplayerIds)
        val template = farm ?: SaveImportMappingBuilder.emptyFarm(guideData)
        val players =
            known.players.mapValues { (_, record) ->
                KnownCoopPlayers.Player(
                    record.name,
                    playerState(farmId, PlayerRecord.progressPlayerId(record.id, farmId), template),
                )
            }
        return KnownCoopPlayers(players, known.removed)
    }

    /** The roster half of [knownCoopPlayers]: the matched live farmhands' records by id, and the removed ids. */
    data class KnownRoster(
        val players: Map<String, PlayerRecord>,
        val removed: Set<String>,
    )

    companion object {
        /**
         * The roster half of [knownCoopPlayers], pure, over farm [farmId]'s roster [rows] (entity id → slots): the live
         * non-host players ([CoopRoster.players]) recording one of [uniqueMultiplayerIds] (the first by roster order when
         * two record the same id, the one the applier writes to), and the removed ids: a tombstoned row's recorded id,
         * or the id a derived `farmhand-<id>` row names, at most [CoopRoster.SCAN_LIMIT] tombstones by id. Only
         * [uniqueMultiplayerIds] are kept, and a removed id is never also a player.
         */
        fun knownCoopPlayers(
            farmId: Long,
            rows: Map<String, TrackerSlots>,
            uniqueMultiplayerIds: Set<String>,
        ): KnownRoster {
            val players = linkedMapOf<String, PlayerRecord>()
            for (player in CoopRoster.players(farmId, rows)) {
                if (player.isHost) continue
                val id = player.uniqueMultiplayerId ?: continue
                if (id in uniqueMultiplayerIds && id !in players) players[id] = player
            }
            val prefix = PlayerRecord.farmhandId("")
            val removed = mutableSetOf<String>()
            for (rowId in rows.filterValues { it.completed }.keys.sorted().take(CoopRoster.SCAN_LIMIT)) {
                rows[rowId]?.textValue?.let { CoopRoster.decode(rowId, it) }?.uniqueMultiplayerId
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(removed::add)
                if (rowId.startsWith(prefix)) removed += rowId.removePrefix(prefix)
            }
            removed.retainAll(uniqueMultiplayerIds)
            return KnownRoster(players.filterKeys { it !in removed }, removed)
        }

        /** The domains of the per-player categories: every one is [ProgressScope.PER_PLAYER]. */
        val PER_PLAYER_DOMAINS: List<String> =
            listOf(
                TrackerDomains.FISH,
                TrackerDomains.COOKED_DISHES,
                TrackerDomains.FRIENDSHIP_HEARTS,
                TrackerDomains.SPOUSE,
                TrackerDomains.FRIENDSHIP_DATING,
                CraftingProgress.CRAFTING,
                CraftingProgress.CRAFTING_LEARNED,
                SaveImportKeys.flagDomain(ImportCategory.SHIPPED)!!,
                SaveImportKeys.flagDomain(ImportCategory.SECRET_NOTES)!!,
                SaveImportKeys.flagDomain(ImportCategory.MASTERY)!!,
                SaveImportKeys.KILLS_DOMAIN,
            )

        /** The world categories' domains (shared: always the host's rows). */
        val WORLD_DOMAINS: List<String> =
            listOf(
                SaveImportKeys.flagDomain(ImportCategory.COMMUNITY_CENTER)!!,
                SaveImportKeys.flagDomain(ImportCategory.MUSEUM)!!,
            )

        /** Every domain [currentState] reads. */
        val DOMAINS: List<String> = WORLD_DOMAINS + PER_PLAYER_DOMAINS

        /**
         * [template] with [context] and every category read from [rows] (by domain, then entity id: the host's rows,
         * as [FarmStore.progressByDomain] returns them). iOS `currentState` (161-187). Pure.
         */
        fun currentState(
            template: CurrentFarmState,
            context: FarmContext,
            rows: Map<String, Map<String, TrackerSlots>>,
        ): CurrentFarmState {
            val farm =
                template.copy(
                    date = SaveImportMappingBuilder.date(context),
                    farmType = SaveImportMappingBuilder.saveFarmType(context.farmType),
                    isJojaMember = context.route == FarmRoute.JOJA,
                    remixedBundles = context.remixedBundles,
                    museum = template.museum.read(rows, ImportCategory.MUSEUM),
                    communityCenter = template.communityCenter.read(rows, ImportCategory.COMMUNITY_CENTER),
                )
            return playerState(farm, rows)
        }

        /**
         * [farm] with its per-player categories read from one player's [rows]; the world categories as they are. iOS
         * `playerState` (189-230). Pure.
         */
        fun playerState(
            farm: CurrentFarmState,
            rows: Map<String, Map<String, TrackerSlots>>,
        ): CurrentFarmState {
            val villagers = farm.friendship.known.keys
            // iOS reads the spouse once (gate B1): the one `current` row's text, the villager id.
            val spouse = rows[TrackerDomains.SPOUSE]?.get(FriendshipProgress.SPOUSE_ENTRY_ID)?.textValue
            val heartRows = rows[TrackerDomains.FRIENDSHIP_HEARTS].orEmpty()
            val hearts = linkedMapOf<String, Int>()
            for (id in villagers) {
                val value = heartRows[id]?.intValue ?: continue
                val cap = if (id == spouse) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS
                hearts[id] = value.coerceIn(0, cap)
            }
            val datingRows = rows[TrackerDomains.FRIENDSHIP_DATING].orEmpty()
            val dating = villagers.filter { datingRows[it]?.textValue == FriendshipProgress.DATING_ON_VALUE }.toSet()

            val crafted = completed(rows, CraftingProgress.CRAFTING)
            val learned = completed(rows, CraftingProgress.CRAFTING_LEARNED)
            val crafting =
                farm.crafting.known.keys.filter { key ->
                    val entry = CraftingImportKey.decode(key) ?: return@filter false
                    entry.recipeId in (if (entry.crafted) crafted else learned)
                }

            // iOS `:223`: a known goal's stored count when above 0; never a `claimed.` row (a flag, not a goal).
            val killRows = rows[SaveImportKeys.KILLS_DOMAIN].orEmpty()
            val kills = linkedMapOf<String, Int>()
            for (goal in farm.monsters.known.keys) {
                if (goal.startsWith(EradicationProgress.CLAIMED_PREFIX)) continue
                val count = killRows[goal]?.intValue ?: continue
                if (count > 0) kills[goal] = count
            }

            return farm.copy(
                fish = farm.fish.read(rows, ImportCategory.FISH),
                cooking = farm.cooking.read(rows, ImportCategory.COOKING),
                friendship = farm.friendship.copy(hearts = hearts, spouse = spouse, dating = dating),
                crafting = farm.crafting.copy(done = crafting.toSet()),
                shipped = farm.shipped.read(rows, ImportCategory.SHIPPED),
                secretNotes = farm.secretNotes.read(rows, ImportCategory.SECRET_NOTES),
                monsters = farm.monsters.copy(kills = kills),
                mastery = farm.mastery.read(rows, ImportCategory.MASTERY),
            )
        }

        /** [this] with its done keys: the completed ids of [category]'s flag domain that are known keys. */
        private fun CategoryState.read(
            rows: Map<String, Map<String, TrackerSlots>>,
            category: ImportCategory,
        ): CategoryState {
            val stored = completed(rows, SaveImportKeys.flagDomain(category)!!)
            return copy(done = known.keys.filter { it in stored }.toSet())
        }

        private fun completed(
            rows: Map<String, Map<String, TrackerSlots>>,
            domain: String,
        ): Set<String> = rows[domain].orEmpty().filterValues { it.completed }.keys
    }
}
