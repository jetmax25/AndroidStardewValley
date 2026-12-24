package com.pickledgames.stardewvalleyguide.villagers

import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.EventChoice
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.HeartEvent
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * One heart event as the Heart Events list shows it: iOS `EventsFeature.Event` (`EventsModels.swift` at `034ccf35`).
 * [villagerId] is the Villagers id, the key hearts and the spouse are stored by.
 */
data class HeartEventRow(
        val id: Int,
        val villagerId: String,
        val villagerName: String,
        val hearts: Int,
        val trigger: String,
        val details: String,
        val choices: List<EventChoice>,
        val isSeen: Boolean,
        /** The line under the name on the event page ("Fall 13"). */
        val villagerBirthday: Birthday?,
        /** A 14-heart event only the farm's spouse or roommate sees (gate G2). */
        val spouseOnly: Boolean
) {
    companion object {
        fun of(event: HeartEvent, villager: VillagerRow, isSeen: Boolean) = HeartEventRow(
                id = event.id, villagerId = villager.id, villagerName = villager.name, hearts = event.hearts,
                trigger = event.trigger, details = event.details, choices = event.choices, isSeen = isSeen,
                villagerBirthday = villager.birthday, spouseOnly = event.spouseOnly
        )
    }
}

/** A villager with their heart events, in heart order: iOS `EventsFeature.Villager`. */
data class EventVillager(val id: String, val name: String, val events: List<HeartEventRow>) {
    val completedCount: Int get() = events.count { it.isSeen }
    val totalCount: Int get() = events.size
}

/**
 * One snapshot of the Heart Events list: every computed list plus the gates (iOS `EventsViewModel` after `reload()`).
 * The gates read this snapshot's spouse, hearts and island, as iOS reads its last `reload()`.
 */
data class HeartEventsState(
        /** Villagers with events (one, when the list is one villager's), A–Z, each one's events by hearts then id. */
        val villagers: List<EventVillager>,
        /** The list's rows before "Missing | All": shown ([isShown]), kept by Relevant now when on, in the sort order. */
        val events: List<HeartEventRow>,
        val spouseId: String?,
        /** Stored hearts per villager id (clamped like [FriendshipProgress.storedHearts]); absent = nothing stored. */
        val storedHearts: Map<String, Int>,
        val islandUnlocked: Boolean,
        /** [ListSort.IN_GAME] = the "Hearts" order; [ListSort.ALPHABETICAL] = A–Z. */
        val sort: ListSort,
        val showOnlyIncomplete: Boolean,
        val relevantNow: Boolean,
        /** The one villager the list is kept to, or null for everyone. */
        val villagerName: String?
) {
    /** [events] after "Missing | All": the rows the list draws (before a search). */
    val visible: List<HeartEventRow> get() = visible(events)

    /** The rows "Missing" leaves, or every row under "All". */
    fun visible(events: List<HeartEventRow>): List<HeartEventRow> =
            if (showOnlyIncomplete) events.filter { !it.isSeen } else events

    /**
     * G2: a 14-heart (`spouseOnly`) event shows only for the farm's spouse or roommate, or once seen. Not a Relevant
     * now choice: with it off the event still stays hidden.
     */
    fun isShown(event: HeartEventRow): Boolean = !event.spouseOnly || event.villagerId == spouseId || event.isSeen

    /**
     * G3, what Relevant now keeps. A seen event always stays. Leo's events need Ginger Island. Hearts apply only to a
     * villager with a stored value: an event above it is not reachable yet; with nothing stored every event is relevant.
     */
    fun isRelevantNow(event: HeartEventRow): Boolean {
        if (event.isSeen) return true
        if (event.villagerId == HeartEventsModel.ISLAND_VILLAGER_ID && !islandUnlocked) return false
        val hearts = storedHearts[event.villagerId]
        return hearts == null || event.hearts <= hearts
    }

    /**
     * Why [event] cannot be ticked now, or null when it can. A seen event can always be unticked.
     * G2: a `spouseOnly` event only for the spouse or roommate; G3: Leo's events only with Ginger Island.
     */
    fun lockReason(event: HeartEventRow): String? = when {
        event.isSeen -> null
        event.spouseOnly && event.villagerId != spouseId -> HeartEventsModel.PARTNER_LOCK
        event.villagerId == HeartEventsModel.ISLAND_VILLAGER_ID && !islandUnlocked -> HeartEventsModel.ISLAND_LOCK
        else -> null
    }

    fun canTick(event: HeartEventRow): Boolean = lockReason(event) == null

    /** The one-villager list's hearts line ("Hearts: 4 of 10", or "Hearts: not set"); null on the whole list. */
    val heartsLine: String?
        get() {
            val name = villagerName ?: return null
            val cap = if (spouseId == name) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS
            return storedHearts[name]?.let { HeartEventsModel.heartsOf(it, cap) } ?: HeartEventsModel.HEARTS_NOT_SET
        }

    /**
     * What the list says when the filters leave none of [matching] (the events a search keeps); null when nothing is
     * hidden, so a search that alone empties the list is the list's to say. Through the shared [ListEmptyState.resolve].
     */
    fun emptyState(matching: List<HeartEventRow>): ListEmptyState? = ListEmptyState.resolve(
            hidingCompleted = showOnlyIncomplete,
            matchesWithCompleted = matching.isNotEmpty(),
            filtersActive = relevantNow && hidesAny
    )

    /** [event] as of this snapshot (its seen state current), so a gate reads what the store says now. */
    fun current(event: HeartEventRow): HeartEventRow =
            villagers.firstNotNullOfOrNull { v -> v.events.firstOrNull { it.id == event.id } } ?: event

    /** Whether Relevant now is hiding any shown event. */
    private val hidesAny: Boolean
        get() = villagers.any { v -> v.events.any { isShown(it) && !isRelevantNow(it) } }
}

/**
 * The Heart Events list's logic: a port of iOS `EventsViewModel` at `034ccf35`
 * (`Packages/EventsFeature/Sources/EventsFeature/EventsViewModel.swift`) as a plain class fed by [Flow]s. Screens
 * (ASV-173) collect [state] and set the display choices; nothing here is Compose or Android UI.
 *
 * [villagerName] keeps the list to that one villager. Build it for a farm with [forFarm], which reads the seen events,
 * the spouse and every villager's hearts in one query and flips a seen flag in one transaction ([HeartEventProgress]).
 */
class HeartEventsModel private constructor(
        villagers: Flow<List<VillagerRow>>,
        /** The seen events, the spouse and the stored hearts: one read of the farm (ASV-347). */
        progress: Flow<FarmProgress>,
        gingerIslandUnlocked: Flow<Boolean>,
        /**
         * Flips an event's seen flag when `allow` passes for the flag as stored now and the write player's spouse, the
         * check made on those reads; returns whether it wrote.
         */
        private val toggleSeen: suspend (eventId: Int, allow: (seen: Boolean, spouseId: String?) -> Boolean) -> Boolean,
        val villagerName: String?
) {
    /**
     * The model over separate flows, [setSeen] writing a seen flag: the seam the model tests use. A toggle reads
     * [seenIds] and [spouseId] afresh, then writes.
     */
    @VisibleForTesting
    constructor(
            villagers: Flow<List<VillagerRow>>,
            seenIds: Flow<Set<Int>>,
            spouseId: Flow<String?>,
            storedHearts: Flow<Map<String, Int>>,
            gingerIslandUnlocked: Flow<Boolean>,
            setSeen: suspend (eventId: Int, seen: Boolean) -> Unit,
            villagerName: String? = null
    ) : this(
            villagers, combine(seenIds, spouseId, storedHearts, ::FarmProgress), gingerIslandUnlocked,
            { id, allow ->
                val seen = id in seenIds.first()
                allow(seen, spouseId.first()).also { if (it) setSeen(id, !seen) }
            },
            villagerName
    )

    /**
     * The sort: [ListSort.IN_GAME] = "Hearts" (hearts, villager, id), [ListSort.ALPHABETICAL] = A–Z (villager, hearts,
     * id). A–Z until the saved choice says otherwise, as iOS `EventsViewModel.sort`.
     */
    val sort = MutableStateFlow(ListSort.ALPHABETICAL)

    /** "Missing | All": true hides seen events (applied by [HeartEventsState.visible]). */
    val showOnlyIncomplete = MutableStateFlow(false)

    /** "Relevant now | Show all" (gate G3): on until the list's `relevantNow` extra says `off`. */
    val relevantNow = MutableStateFlow(true)

    private val facts: Flow<Facts> = combine(villagers, progress, gingerIslandUnlocked) { rows, farm, island ->
        Facts(eventVillagers(rows, farm.seenIds, villagerName), farm.spouseId, farm.storedHearts, island)
    }

    val state: Flow<HeartEventsState> =
            combine(facts, sort, showOnlyIncomplete, relevantNow) { facts, sort, onlyIncomplete, relevant ->
                val base = HeartEventsState(
                        villagers = facts.villagers, events = emptyList(), spouseId = facts.spouseId,
                        storedHearts = facts.storedHearts, islandUnlocked = facts.islandUnlocked, sort = sort,
                        showOnlyIncomplete = onlyIncomplete, relevantNow = relevant, villagerName = villagerName
                )
                val shown = facts.villagers.flatMap { it.events }
                        .filter { base.isShown(it) && (!relevant || base.isRelevantNow(it)) }
                base.copy(events = sorted(shown, sort))
            }.distinctUntilChanged()

    /**
     * Flips [event]'s seen flag when [HeartEventsState.canTick] allows it; returns false and writes nothing when it is
     * locked. The island is the farm's, read from the store as it is now. The seen flag and the spouse the gate uses
     * are read inside the write, for the player the write lands on ([HeartEventProgress.toggleIf]), never taken from
     * the drawn row or the drawn player's spouse: just after a co-op switch the gate and the tick are the same
     * player's, as on iOS (ASV-533), and a quick second tap flips back what the first wrote.
     */
    suspend fun toggle(event: HeartEventRow): Boolean {
        val now = state.first()
        val current = now.current(event)
        return toggleSeen(current.id) { seen, spouse ->
            now.copy(spouseId = spouse).canTick(current.copy(isSeen = seen))
        }
    }

    /** One read of the farm's heart-event facts: seen event ids, the spouse's id, stored hearts by villager id. */
    private data class FarmProgress(val seenIds: Set<Int>, val spouseId: String?, val storedHearts: Map<String, Int>)

    private data class Facts(
            val villagers: List<EventVillager>,
            val spouseId: String?,
            val storedHearts: Map<String, Int>,
            val islandUnlocked: Boolean
    )

    companion object {
        /** The villager whose events need Ginger Island (gate G3). */
        const val ISLAND_VILLAGER_ID = "Leo"

        /** A locked event's "Mark Seen" says why it is off. */
        val ISLAND_LOCK: String get() = tr("Needs Ginger Island")
        val PARTNER_LOCK: String get() = tr("Needs spouse or roommate")
        val HEARTS_NOT_SET: String get() = tr("Hearts: not set")

        fun heartsOf(hearts: Int, cap: Int): String = tr("Hearts: %@ of %@", hearts, cap)

        /** Villagers with events (kept to [villagerName] when set), A–Z, each one's events by hearts then id. */
        fun eventVillagers(rows: List<VillagerRow>, seen: Set<Int>, villagerName: String? = null): List<EventVillager> =
                rows.filter { it.events.isNotEmpty() && (villagerName == null || it.name == villagerName) }
                        .sortedBy { it.name }
                        .map { v ->
                            EventVillager(
                                    v.id, v.name,
                                    v.events.map { HeartEventRow.of(it, v, it.id in seen) }
                                            .sortedWith(compareBy<HeartEventRow> { it.hearts }.thenBy { it.id })
                            )
                        }

        /** In-game ("Hearts"): hearts, villager, id. A–Z: villager, hearts, id. */
        fun sorted(events: List<HeartEventRow>, sort: ListSort): List<HeartEventRow> = events.sortedWith(
                when (sort) {
                    ListSort.IN_GAME -> compareBy<HeartEventRow>({ it.hearts }, { it.villagerName }, { it.id })
                    ListSort.ALPHABETICAL -> compareBy<HeartEventRow>({ it.villagerName }, { it.hearts }, { it.id })
                }
        )

        /** The tracker domains [forFarm] reads in its one query: seen events, hearts and the spouse. */
        private val FARM_DOMAINS = listOf(
                TrackerDomains.VILLAGER_EVENT_IDS, TrackerDomains.FRIENDSHIP_HEARTS, TrackerDomains.SPOUSE
        )

        /**
         * The model for farm [farmId] as [playerId] sees it: villagers from [guideData]; seen events, the spouse and
         * every villager's stored hearts (as [HeartEventProgress] and [FriendshipProgress] read them) from one query
         * of the store, so the list holds one Room observer of the progress table, not one per villager (ASV-347);
         * Ginger Island from the farm. A tick goes through [HeartEventProgress.toggleIf], on the player [writePlayer]
         * names when the write runs (ASV-411).
         */
        fun forFarm(
                guideData: GuideData,
                store: FarmStore,
                farmId: Long,
                playerId: String = ProgressScope.HOST,
                villagerName: String? = null,
                writePlayer: suspend () -> String
        ): HeartEventsModel {
            val events = HeartEventProgress(store, farmId, playerId, writePlayer)
            val villagers = flow { emit(guideData.villagers().rows) }
            val progress = combine(villagers, store.progressByDomain(farmId, FARM_DOMAINS, playerId)) { rows, slots ->
                val spouse = slots[TrackerDomains.SPOUSE]?.get(FriendshipProgress.SPOUSE_ENTRY_ID)?.textValue
                val stored = slots[TrackerDomains.FRIENDSHIP_HEARTS].orEmpty()
                val hearts = rows.filter { it.events.isNotEmpty() }.mapNotNull { row ->
                    val cap = if (row.id == spouse) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS
                    stored[row.id]?.intValue?.let { row.id to it.coerceIn(0, cap) }
                }.toMap()
                FarmProgress(HeartEventProgress.seenIds(slots[TrackerDomains.VILLAGER_EVENT_IDS].orEmpty()), spouse, hearts)
            }.distinctUntilChanged()
            val island = store.farms().map { farms -> farms.firstOrNull { it.id == farmId }?.context?.gingerIslandUnlocked == true }
            return HeartEventsModel(
                    villagers, progress, island.distinctUntilChanged(),
                    { id, allow -> events.toggleIf(id, allow) != null },
                    villagerName
            )
        }
    }
}
