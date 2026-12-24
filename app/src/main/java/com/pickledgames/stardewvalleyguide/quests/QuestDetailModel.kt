package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.search.providers.QuestsSearchProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn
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
    /**
     * "Add to to-do", or "Added" while an open to-do links the page; null hides the button (no link: no farm; or not
     * doable in-game now, [QuestDetailModel.isDoable]). iOS `addToTodoTitle` (ASV-431).
     */
    val addToTodoTitle: String? = null,
) {
    /**
     * The day a to-do added here is due (iOS `todoDueDay`): an order under way's last day, the day before the
     * countdown's 0 ("Last day"), as `FarmDate.absoluteDay`; null for a quest or an order not under way.
     */
    val todoDueDay: Int? get() = activeCard?.let { it.dueDay - 1 }
}

/**
 * A quest's or order's page: its box, facts, requirements and rewards, and for an order Start, or once under way its
 * card with "Complete" and "Remove" (iOS `QuestDetailViewModel`, `QuestsViewModels.swift:208-359`), and "Add to to-do"
 * (ASV-431, iOS `reloadTodo` / `addToTodo`). Built with [of]: null for an id neither table holds.
 *
 * [todoLink] is the current farm's link for [todoEntityId] (null with no farm). Whether an open to-do links the page is
 * re-read on every link emission (a farm switch, a to-do change), on every progress or date read and after every
 * [addToTodo]; a link read that fails reads as not added, a link flow that fails as no link.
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
    todoLink: Flow<TodoLink?>,
) {
    enum class Kind { QUEST, ORDER }

    private val reads = MutableStateFlow(0)

    /** Bumped after each [addToTodo]: re-reads whether the page is on the to-do list. */
    private val todoReads = MutableStateFlow(0)

    /** The current farm's link, one subscription for the state and [addToTodo]. A link flow that fails is none. */
    private val links: SharedFlow<TodoLink?> = todoLink
        .catch { e ->
            if (e is CancellationException) throw e
            emit(null)
        }
        .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    /** The to-do's link, `quest:<id>` (iOS `todoEntityID`: the search id; quests and orders share one id space). */
    val todoEntityId: String get() = todoEntityId(id)

    val state: StateFlow<QuestDetailState> =
        combine(reads.flatMapLatest { source.catalogs() }.map { state(it) }, links, todoReads) { base, link, _ -> base to link }
            .mapLatest { (base, link) -> base.copy(addToTodoTitle = todoTitle(base, link)) }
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

    /**
     * Adds a to-do titled with the page's [title], linked by [todoEntityId], due on [QuestDetailState.todoDueDay]
     * (iOS `addToTodo`), then re-reads "Added". Whether the page is doable and its due day come from a fresh read of
     * the farm's progress and date, never from the drawn state; every tap reaches the link, whose store decides under
     * its lock and returns the open to-do instead of adding a second. Nothing with no link or when not doable; a fresh
     * read or an add that fails changes nothing and never throws (ASV-538: iOS `addToTodo` has no failing path,
     * `QuestsViewModels.swift:322-326`), as the bundle and item pages; cancellation still ends it. An edit, never a
     * check-off. The screen runs it through `launchEdit`.
     */
    suspend fun addToTodo() {
        val link = links.first() ?: return
        try {
            val fresh = state(freshCatalog())
            if (!isDoable(fresh)) return
            link.add(todoEntityId, title, fresh.todoDueDay)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing written: the re-read below shows the stored state.
        }
        todoReads.value += 1
    }

    /**
     * One fresh read of the current farm's progress and date (the tables alone with no farm), as the player viewed now
     * holds it ([QuestsProgress.forWrite]).
     */
    private suspend fun freshCatalog(): QuestsCatalog {
        val progress = source.progress.first()?.forWrite()
        return if (progress != null) source.read(progress) else source.catalogs().first()
    }

    /** iOS `reloadTodo`: hidden with no link or when not doable, else "Added" while an open to-do links the page. */
    private suspend fun todoTitle(state: QuestDetailState, link: TodoLink?): String? {
        if (link == null || !isDoable(state)) return null
        return if (isAdded(link)) TodoLink.ADDED_TITLE else TodoLink.ADD_TITLE
    }

    /**
     * Doable in-game now (iOS `reloadTodo`, the sprint-6 lesson): not ticked, and for a quest its box shows; for an
     * order, under way with a day left, or else one the board could post today. Done, expired, not posted yet: not.
     */
    internal fun isDoable(state: QuestDetailState): Boolean {
        if (!state.isLoaded || state.isDone) return false
        return when (kind) {
            Kind.QUEST -> state.canToggleDone
            Kind.ORDER -> state.activeCard?.let { it.daysLeft >= 1 } ?: state.canStart
        }
    }

    /** [link]'s read; one that fails reads as not added. */
    private suspend fun isAdded(link: TodoLink): Boolean = try {
        link.isAdded()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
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
        val DONE_TITLE: String get() = trc("QuestsFeature", "Completed")
        val START_TITLE: String get() = tr("Start")
        val COMPLETE_TITLE: String get() = tr("Complete")
        val REMOVE_TITLE: String get() = tr("Remove")
        val ABOUT_TITLE: String get() = trc("QuestsFeature", "About")
        val REQUIREMENTS_TITLE: String get() = tr("Requirements")
        val REWARDS_TITLE: String get() = tr("Rewards")

        val ANY_REQUIREMENT: String get() = tr("Any one requirement is enough.")
        val NOT_POSTED_YET: String get() = tr("Not posted yet on this farm.")
        val NOT_POSTED_THIS_SEASON: String get() = tr("Not posted this season.")

        /** "From: Robin". */
        fun from(name: String): String = tr("From: %@", name)

        /** "Starts: …". */
        fun starts(text: String): String = tr("Starts: %@", text)

        /** "Time: 7 days". */
        fun time(duration: String): String = trc("QuestsFeature", "Time: %@", duration)

        /** "Offered: …". */
        fun offered(text: String): String = tr("Offered: %@", text)

        /** The to-do link of the quest or order [id]: `quest:<id>`, its search id (iOS `todoEntityID`). */
        fun todoEntityId(id: String): String = QuestsSearchProvider.ID_PREFIX + id

        /**
         * The page for [id] over [source]: a story quest, else an order; null when neither table holds it. [todoLink]
         * is the current farm's "Add to to-do" link for [todoEntityId] (iOS `dependencies.addToTodo`); none (the
         * default) shows no button.
         */
        fun of(
            id: String,
            source: QuestsSource,
            scope: CoroutineScope,
            todoLink: Flow<TodoLink?> = flowOf(null),
        ): QuestDetailModel? {
            // Item names only: a catalog over the tables and any context answers the rows.
            val names = QuestsCatalog(
                source.quests, source.specialOrders, FarmContext.NEW_FARM_DEFAULT, items = source.items,
            )
            source.quests.firstOrNull { it.id == id }?.let { quest ->
                return QuestDetailModel(
                    id, Kind.QUEST, quest.name, names.requirementRows(quest.requirements),
                    names.rewardRows(quest.rewards), names.rewardLines(quest.rewards), source, scope, todoLink,
                )
            }
            source.specialOrders.firstOrNull { it.id == id }?.let { order ->
                return QuestDetailModel(
                    id, Kind.ORDER, order.name, names.requirementRows(order.requirements),
                    names.rewardRows(order.rewards), names.rewardLines(order.rewards), source, scope, todoLink,
                )
            }
            return null
        }
    }
}
