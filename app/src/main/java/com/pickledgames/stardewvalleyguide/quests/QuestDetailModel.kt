package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One snapshot of a quest's or order's page: iOS `QuestDetailViewModel`'s published values after `reload()`. */
data class QuestDetailState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    val isDone: Boolean = false,
    /** The box shows (iOS `canToggleDone`). */
    val canToggleDone: Boolean = false,
    /** An order the board could post today, not under way. Never for a quest. */
    val canStart: Boolean = false,
    /** The order's countdown card while under way. */
    val activeCard: ActiveOrderCard? = null,
    /** The About lines. */
    val facts: List<String> = emptyList(),
    /** The Requirements section shows: there are requirements and no active card (which lists them). */
    val showsRequirements: Boolean = false,
)

/**
 * A quest's or order's page: its box, facts, requirements and rewards, and for an order Start, or once under way its
 * card with "Complete" and "Remove" (iOS `QuestDetailViewModel`, `QuestsViewModels.swift:208-359`; "Add to to-do" is
 * S6's). Built with [of]: null for an id neither table holds.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuestDetailModel private constructor(
    val id: String,
    val kind: Kind,
    val title: String,
    val requirements: List<QuestItemRow>,
    val rewardRows: List<QuestItemRow>,
    val rewardLines: List<String>,
    private val source: QuestsSource,
    scope: CoroutineScope,
) {
    enum class Kind { QUEST, ORDER }

    private val reads = MutableStateFlow(0)

    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<QuestDetailState> =
        reads.flatMapLatest { source.catalogs() }
            .map { state(it) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, QuestDetailState())

    /** The box: the same write as the checklist row's (a check-off). Then re-read. */
    suspend fun toggleDone() = written { progress, catalog ->
        when (kind) {
            Kind.QUEST -> catalog.toggleQuest(progress, id)
            Kind.ORDER -> catalog.toggleOrder(progress, id)
        }
    }

    /** Start: an edit (G3); other orders under way stay (G2). Nothing unless a fresh read offers it. */
    suspend fun start() = written { progress, catalog -> catalog.start(progress, id) }

    suspend fun complete() {
        if (kind != Kind.ORDER) return
        written { progress, catalog -> QuestsListModel.completeOrder(progress, catalog, id) }
    }

    suspend fun remove() {
        if (kind != Kind.ORDER) return
        written { progress, catalog -> QuestsListModel.removeOrder(progress, catalog, id) }
    }

    fun open(row: QuestItemRow) {
        row.itemId?.let { openItem?.invoke(it) }
    }

    private suspend fun written(action: suspend (QuestsProgress, QuestsCatalog) -> Unit) {
        source.write(action)
        reads.value += 1
    }

    private fun state(catalog: QuestsCatalog): QuestDetailState = when (kind) {
        Kind.QUEST -> {
            val quest = catalog.quest(id)
            if (quest == null) {
                QuestDetailState(isLoaded = true)
            } else {
                QuestDetailState(
                    isLoaded = true,
                    isDone = catalog.isQuestDone(id),
                    canToggleDone = catalog.isToggleable(quest),
                    facts = listOfNotNull(quest.summary, quest.giverName?.let(::from), starts(quest.trigger.text)),
                    showsRequirements = requirements.isNotEmpty(),
                )
            }
        }
        Kind.ORDER -> {
            val order = catalog.order(id)
            if (order == null) {
                QuestDetailState(isLoaded = true)
            } else {
                val card = catalog.activeCards().firstOrNull { it.id == id }
                val facts = mutableListOf(
                    order.summary,
                    from(order.requesterName),
                    QuestsStrings.board(order.board),
                    time(QuestsStrings.duration(order.durationDays)),
                    offered(order.unlock.text),
                )
                if (order.requirementsMode == RequirementsMode.ANY) facts += ANY_REQUIREMENT
                if (!catalog.isBoardOpen(order)) {
                    facts += NOT_POSTED_YET
                } else if (!catalog.isInOfferSeason(order)) {
                    facts += NOT_POSTED_THIS_SEASON
                }
                QuestDetailState(
                    isLoaded = true,
                    isDone = catalog.isOrderDone(id),
                    canToggleDone = catalog.isToggleable(order),
                    canStart = catalog.canStart(order),
                    activeCard = card,
                    facts = facts,
                    showsRequirements = requirements.isNotEmpty() && card == null,
                )
            }
        }
    }

    companion object {
        const val DONE_TITLE: String = "Completed"
        const val START_TITLE: String = "Start"
        const val COMPLETE_TITLE: String = "Complete"
        const val REMOVE_TITLE: String = "Remove"
        const val ABOUT_TITLE: String = "About"
        const val REQUIREMENTS_TITLE: String = "Requirements"
        const val REWARDS_TITLE: String = "Rewards"

        const val ANY_REQUIREMENT: String = "Any one requirement is enough."
        const val NOT_POSTED_YET: String = "Not posted yet on this farm."
        const val NOT_POSTED_THIS_SEASON: String = "Not posted this season."

        /** "From: Robin". */
        fun from(name: String): String = "From: $name"

        /** "Starts: …". */
        fun starts(text: String): String = "Starts: $text"

        /** "Time: 7 days". */
        fun time(duration: String): String = "Time: $duration"

        /** "Offered: …". */
        fun offered(text: String): String = "Offered: $text"

        /** The page for [id] over [source]: a story quest, else an order; null when neither table holds it. */
        fun of(id: String, source: QuestsSource, scope: CoroutineScope): QuestDetailModel? {
            // Item names only: a catalog over the tables and any context answers the rows.
            val names = QuestsCatalog(
                source.quests, source.specialOrders, FarmContext.NEW_FARM_DEFAULT, items = source.items,
            )
            source.quests.firstOrNull { it.id == id }?.let { quest ->
                return QuestDetailModel(
                    id, Kind.QUEST, quest.name, names.requirementRows(quest.requirements),
                    names.rewardRows(quest.rewards), names.rewardLines(quest.rewards), source, scope,
                )
            }
            source.specialOrders.firstOrNull { it.id == id }?.let { order ->
                return QuestDetailModel(
                    id, Kind.ORDER, order.name, names.requirementRows(order.requirements),
                    names.rewardRows(order.rewards), names.rewardLines(order.rewards), source, scope,
                )
            }
            return null
        }
    }
}
