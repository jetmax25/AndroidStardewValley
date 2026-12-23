package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.currentWhileActive
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

/**
 * One read of the island's progress on one farm, as one player sees it: what every island model draws from. The farm,
 * its context and the four domains' completed ids always belong together (one farm, one read).
 */
data class IslandSnapshot(
    /** Null with no farm. */
    val farmId: Long?,
    /** The farm's context: the Ginger Island flag (the locked banner) and the day (the Island Trader). */
    val context: FarmContext,
    /** The viewed player whose `journalScraps` rows these are (the three shared domains are the host's rows). */
    val playerId: String,
    /** Completed [IslandDomains.WALNUTS] ids: the sources found. */
    val walnuts: Set<String>,
    /** Completed [IslandDomains.PARROT_UNLOCKS] ids: the unlocks bought. */
    val parrotUnlocks: Set<String>,
    /** Completed [IslandDomains.FIELD_OFFICE] slot ids ([FieldOfficeProgress.slotId]): the slots donated. */
    val fieldOffice: Set<String>,
    /** Completed [IslandDomains.JOURNAL_SCRAPS] ids of [playerId]: the scraps found. */
    val journalScraps: Set<String>,
) {
    /** The farm's "Ginger Island unlocked" flag: off draws the locked banner. */
    val gingerIslandUnlocked: Boolean get() = context.gingerIslandUnlocked

    /** The completed ids of [domain], one of [IslandDomains.ALL]; empty for any other. */
    fun completed(domain: String): Set<String> = when (domain) {
        IslandDomains.WALNUTS -> walnuts
        IslandDomains.PARROT_UNLOCKS -> parrotUnlocks
        IslandDomains.FIELD_OFFICE -> fieldOffice
        IslandDomains.JOURNAL_SCRAPS -> journalScraps
        else -> emptySet()
    }

    fun isCompleted(domain: String, id: String): Boolean = id in completed(domain)

    /** The walnut counter over [tables]' walnuts and unlocks. */
    fun counter(tables: IslandTables): IslandCounter =
        IslandCounter.of(tables.walnuts, tables.parrotUnlocks, walnuts, parrotUnlocks)

    companion object {
        /** No farm: nothing found, the island locked (as a new farm). */
        val NO_FARM = IslandSnapshot(
            null, FarmContext.NEW_FARM_DEFAULT, ProgressScope.HOST, emptySet(), emptySet(), emptySet(), emptySet(),
        )

        internal fun of(
            farmId: Long, context: FarmContext, playerId: String, progress: Map<String, Map<String, TrackerSlots>>,
        ): IslandSnapshot {
            fun done(domain: String) = progress[domain].orEmpty().filterValues { it.completed }.keys
            return IslandSnapshot(
                farmId, context, playerId, done(IslandDomains.WALNUTS), done(IslandDomains.PARROT_UNLOCKS),
                done(IslandDomains.FIELD_OFFICE), done(IslandDomains.JOURNAL_SCRAPS),
            )
        }
    }
}

/**
 * ASV-580: the island screens' one source (DECISIONS A14: one source per screen group). iOS hands every island screen
 * the same tracker and farm context (`IslandFeature.swift:11-64` at `034ccf35`) and each model re-reads both on a
 * farm-change notification (`IslandViewModels.swift:22-35`, `IslandFarmObserver`); here one source follows the current
 * farm instead (the `MonstersSource` pattern).
 *
 * **Reads.** [snapshots] reads the current farm, its context, the viewed player of that farm
 * ([ChecklistPlayer.viewedOn], `coop.viewedPlayer(farmId)`, A20) and the four [IslandDomains] with **one**
 * [FarmStore.progressByDomain] read (one Room query per change). The context and the progress switch farms inside
 * one [flatMapLatest]: until the new farm's progress has answered, the old farm's snapshot stays, so a farm switch
 * never draws one farm's Ginger Island flag beside the other farm's rows. A context edit (a day change, the flag)
 * re-emits without a new progress read; a player switch re-reads the progress as that player.
 *
 * **Writes.** [toggle] flips one id through [FarmStore.toggleCompleted] (the read and the write in one Room transaction,
 * so no lock: sprint-6a LANES rule 2), for the player viewed **at write time** ([ChecklistPlayer.forWrite]), never the
 * player of the snapshot drawn. A shared domain lands on the host's row ([ProgressScope]); `journalScraps` on the
 * viewed player's.
 *
 * Lifecycle: [scope] belongs to the screen group (the island root and the pages pushed over it); cancel it when the
 * group closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IslandSource(
    val tables: IslandTables,
    private val store: FarmStore,
    private val player: ChecklistPlayer,
    private val scope: CoroutineScope,
    /** An item's display name from the item graph; null falls back to its id. */
    private val itemNames: (String) -> String? = { null },
    /** The farm the group follows: the store's current farm. */
    farm: Flow<StoredFarm?> = store.currentFarm(),
) {
    /** The current farm, one upstream read shared by the snapshots and the writes. */
    private val farm: SharedFlow<StoredFarm?> = farm.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The island's progress on the current farm as it changes; null until the first read has answered (loading). */
    val snapshots: StateFlow<IslandSnapshot?> = this.farm
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { farmId ->
            if (farmId == null) {
                flowOf(IslandSnapshot.NO_FARM)
            } else {
                val context = this.farm.mapNotNull { stored -> stored?.takeIf { it.id == farmId }?.context }
                    .distinctUntilChanged()
                val progress = player.viewedOn(farmId).flatMapLatest { playerId ->
                    store.progressByDomain(farmId, IslandDomains.ALL, playerId).map { playerId to it }
                }
                combine(context, progress) { ctx, (playerId, slots) -> IslandSnapshot.of(farmId, ctx, playerId, slots) }
            }
        }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** The item graph's name, else the raw id: no invented name (iOS `IslandFeatureDependencies.name(of:)`). */
    fun itemName(itemId: String): String = itemNames(itemId) ?: itemId

    /**
     * Flips [id]'s completion in [domain] (one of [IslandDomains.ALL]) on the current farm: the read and the write in one
     * Room transaction ([FarmStore.toggleCompleted]), for the player viewed now ([ChecklistPlayer.forWrite], A20).
     * Nothing with no farm, or once the group's [scope] is cancelled before the farm was read (`currentWhileActive`).
     */
    suspend fun toggle(domain: String, id: String) {
        val farmId = farm.currentWhileActive(scope)?.id ?: return
        // A check-off on iOS for all four boxes: `IslandWiringTests.testTheBoxesAreCheckOffsAndNothingElseIs` (walnut,
        // unlock) and `testTheSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot` (slot, scrap), all through the
        // one `tracker: trackerProgress` (`AppShellCoordinator.swift:529`). [FarmStore.writes] reports it.
        store.toggleCompleted(farmId, domain, id, player.forWrite(farmId))
    }

    companion object {
        /** Over the bundled island tables and item graph. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            player: ChecklistPlayer,
            scope: CoroutineScope,
        ): IslandSource {
            val tables = IslandTables.of(guideData)
            val items = guideData.itemGraph()
            return IslandSource(tables, store, player, scope, { id -> items.item(id)?.name })
        }
    }
}
