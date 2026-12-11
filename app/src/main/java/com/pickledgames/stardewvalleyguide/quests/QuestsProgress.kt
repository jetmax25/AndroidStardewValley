package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The quests tracker domains (ASV-248): iOS `TrackerDomain.quest`, `.specialOrder`, `.activeSpecialOrder`
 * (`QuestsProgress.swift:6-25` at `034ccf35`). Raw values are persisted in `tracker_progress.domain`: never change one.
 * [ProgressScope] already classifies them (`quest` per-player; the other two shared).
 */
object QuestsDomains {
    /** A completion flag per `Quests.json` id, set only by a tap on that quest's box. */
    const val QUEST = "quest"

    /** A completion flag per `SpecialOrders.json` id, set by the order's box or its "Complete". */
    const val SPECIAL_ORDER = "specialOrder"

    /**
     * An int per `SpecialOrders.json` id: the due day as [FarmDate.absoluteDay] (0-based: Spring 1, year 1 is 0);
     * no value = not under way. Start writes it; Complete and Remove clear it.
     */
    const val ACTIVE_SPECIAL_ORDER = "activeSpecialOrder"
}

/**
 * The deadline arithmetic (iOS `SpecialOrderCountdown`, `QuestsProgress.swift:27-63`): due = anchor + `durationDays`,
 * the anchor being the Monday of the acceptance week, day 1 of its season, or the day itself; then
 * N = due − today in [FarmDate.absoluteDay]. N ≥ 2 reads "N days left", 1 "Last day", ≤ 0 "Expired".
 */
object SpecialOrderCountdown {

    /** The anchor's absolute day for an order accepted on [today] (day 1 of a season is a Monday). */
    fun anchorDay(anchor: SpecialOrderAnchor, today: FarmDate, weekday: FarmWeekday = today.weekday): Int =
        when (anchor) {
            SpecialOrderAnchor.WEEK -> today.absoluteDay - weekday.ordinal
            SpecialOrderAnchor.SEASON -> today.startOfSeason.absoluteDay
            SpecialOrderAnchor.ACCEPTED -> today.absoluteDay
        }

    /** The due day an order accepted on [today] is stored with. */
    fun dueDay(order: SpecialOrderRow, today: FarmDate, weekday: FarmWeekday = today.weekday): Int =
        anchorDay(order.anchor, today, weekday) + order.durationDays

    fun daysLeft(due: Int, today: FarmDate): Int = due - today.absoluteDay

    /** "5 days left", "Last day", "Expired". */
    fun text(daysLeft: Int): String = when {
        daysLeft <= 0 -> QuestsStrings.EXPIRED
        daysLeft == 1 -> QuestsStrings.LAST_DAY
        else -> QuestsStrings.daysLeft(daysLeft)
    }

    /** "Due Summer 8, year 1": the day the order leaves the board (the countdown's 0). */
    fun dueText(due: Int): String = QuestsStrings.due(FarmDate(absoluteDay = maxOf(0, due)))
}

/**
 * Finished and under way on farm [farmId], as [playerId] sees it (iOS `QuestsProgress`, `QuestsProgress.swift:65-115`),
 * over [FarmStore]. Only a quest's or order's own box and "Complete" are check-offs; Start and Remove are edits of the
 * active value.
 *
 * On a co-op screen (ASV-412) [playerId] is the viewed player the reads show; a write goes through [forWrite], which
 * asks [writer] for the player viewed when the write runs.
 */
class QuestsProgress(
    private val store: FarmStore,
    /** The farm: [QuestsSource.lockFor]'s key. */
    internal val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
    /** Who a write lands on, asked at write time ([forWrite]); null writes as [playerId]. */
    private val writer: ChecklistPlayer? = null,
) {
    /**
     * This farm's quests as the player viewed **now** holds them ([ChecklistPlayer.forWrite], iOS `farmhandID()` at
     * write time): what a write's fresh read and the write itself use. This one with no [writer].
     */
    suspend fun forWrite(): QuestsProgress = writer?.let { QuestsProgress(store, farmId, it.forWrite(farmId)) } ?: this

    /** Every finished quest id. */
    fun doneQuestIds(): Flow<Set<String>> =
        store.completedIds(farmId, QuestsDomains.QUEST, playerId).distinctUntilChanged()

    /** Every finished order id. */
    fun doneOrderIds(): Flow<Set<String>> =
        store.completedIds(farmId, QuestsDomains.SPECIAL_ORDER, playerId).distinctUntilChanged()

    /** Every order under way, with its due day. */
    fun dueDays(): Flow<Map<String, Int>> =
        store.progress(farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, playerId)
            .map { slots -> slots.mapNotNull { (id, s) -> s.intValue?.let { id to it } }.toMap() }
            .distinctUntilChanged()

    suspend fun isQuestDone(id: String): Boolean = store.slots(farmId, QuestsDomains.QUEST, id, playerId).completed

    /** The quest's own box: a check-off. */
    suspend fun toggleQuest(id: String) = store.toggleCompleted(farmId, QuestsDomains.QUEST, id, playerId)

    suspend fun isOrderDone(id: String): Boolean =
        store.slots(farmId, QuestsDomains.SPECIAL_ORDER, id, playerId).completed

    /** The order's own box: a check-off. */
    suspend fun toggleOrder(id: String) = store.toggleCompleted(farmId, QuestsDomains.SPECIAL_ORDER, id, playerId)

    /** The order's stored due day, or null when it is not under way. */
    suspend fun dueDay(id: String): Int? =
        store.slots(farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, id, playerId).intValue

    /** Start: the due day from today's anchor. An edit; other active orders are left as they are. */
    suspend fun start(order: SpecialOrderRow, today: FarmDate) =
        store.setValue(
            farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, order.id, SpecialOrderCountdown.dueDay(order, today), playerId,
        )

    /** Remove: no longer under way, not finished. An edit. */
    suspend fun remove(id: String) = store.setValue(farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, id, null, playerId)

    /** Complete: ticks the order (a check-off) and clears it from the active set. */
    suspend fun complete(id: String) {
        store.setCompleted(farmId, QuestsDomains.SPECIAL_ORDER, id, true, playerId)
        store.setValue(farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, id, null, playerId)
    }

    companion object {
        /**
         * The current farm's quests as [player] views them ([ChecklistPlayer.keys]: re-made on a farm switch or a player
         * switch, never on a day change), writing through [forWrite]; null with no farm.
         */
        fun forCurrentFarm(store: FarmStore, player: ChecklistPlayer): Flow<QuestsProgress?> =
            player.keys(store).map { key -> key?.let { QuestsProgress(store, it.farmId, it.playerId, player) } }
    }
}
