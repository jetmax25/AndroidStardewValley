package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/*
 * The quests catalog (ASV-249): iOS `QuestsRow`, `QuestItemRow`, `ActiveOrderCard` and `QuestsCatalog`
 * (`Packages/QuestsFeature/Sources/QuestsFeature/QuestsRows.swift:8-229` at `034ccf35`), over the ASV-248 rows,
 * [FarmContext] and [QuestsProgress]. iOS re-reads its tracker on every call; here [QuestsCatalog] is one read of the
 * three progress domains (a snapshot, as `MuseumSnapshot`), and the writes re-check their guard against it.
 */

/** One checklist row, as the tracker list draws it: a story quest or a special order (iOS `QuestsRow`). */
data class QuestsRow(
    /** A `Quests.json` or `SpecialOrders.json` id (one id space). */
    override val id: String,
    override val title: String,
    override val subtitle: String?,
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    override val relevantNow: Boolean?,
    /** "Active" on an order under way. */
    override val badge: String?,
    /** The countdown on an order under way ("5 days left"). */
    override val trailingText: String?,
    override val isToggleable: Boolean,
) : TrackerRow

/**
 * One thing a quest or order asks for or pays (iOS `QuestItemRow`): a row with an [itemId] opens the item's detail;
 * [itemId] null ("24 eggs of any kind") is static text.
 */
data class QuestItemRow(
    /** Unique within its list: "requirement.0", "reward.0", "recipe.0". */
    val id: String,
    val itemId: String?,
    /** The item graph's name (the sprite's), else the requirement's text. */
    val name: String,
    val title: String,
)

/** An order under way, as its pinned card draws it (iOS `ActiveOrderCard`). */
data class ActiveOrderCard(
    val id: String,
    val title: String,
    val board: SpecialOrderBoard,
    /** [FarmDate.absoluteDay] of the due day, as [QuestsDomains.ACTIVE_SPECIAL_ORDER] stores it. */
    val dueDay: Int,
    val daysLeft: Int,
    /** "Town board · 5 days left". */
    val status: String,
    /** "Due Spring 8, year 1". */
    val dueText: String,
    val requirements: List<QuestItemRow>,
) {
    /**
     * "A Curious Substance, Town board · 5 days left, Due Spring 8, year 1": the card's one spoken stop (iOS
     * `"\(title), \(status), \(dueText)"`; the iOS doc comment drops the "·", the code keeps it).
     */
    val accessibilityLabel: String get() = "$title, $status, $dueText"
}

/**
 * The two tables read against one farm (iOS `QuestsCatalog`): relevance (gate G4), what can be done in-game now, the
 * rows, the reward text and the active orders. Pure over its fields; the writes ([toggleQuest], [toggleOrder],
 * [start]) go through a [QuestsProgress] and do nothing when this read says the action is not offered.
 */
class QuestsCatalog(
    /** Story quests (any order; [questRows] sorts by `inGameOrder`). */
    val quests: List<QuestRow>,
    val specialOrders: List<SpecialOrderRow>,
    val context: FarmContext,
    val doneQuestIds: Set<String> = emptySet(),
    val doneOrderIds: Set<String> = emptySet(),
    /** Orders under way, with their due day ([QuestsProgress.dueDays]). */
    val dueDays: Map<String, Int> = emptyMap(),
    /** The item graph, for requirement and reward names; null names every item by its raw id. */
    private val items: ItemGraph? = null,
) {

    /** The farm's day. */
    val today: FarmDate = FarmDate.of(context)

    private val questsById = quests.associateBy { it.id }
    private val ordersById = specialOrders.associateBy { it.id }

    fun quest(id: String): QuestRow? = questsById[id]

    fun order(id: String): SpecialOrderRow? = ordersById[id]

    /** [board]'s orders by `inGameOrder`. */
    fun orders(board: SpecialOrderBoard): List<SpecialOrderRow> =
        specialOrders.filter { it.board == board }.sortedBy { it.inGameOrder }

    // Story quests

    fun isQuestDone(id: String): Boolean = id in doneQuestIds

    /**
     * G4: the farm type matches when only one farm type gets the quest; the dated letter has arrived (a day-less date
     * is day 1; with no season only the year counts); the prerequisite quest is done.
     */
    fun isRelevant(quest: QuestRow): Boolean {
        if (quest.farmType != null && quest.farmType != iosFarmType(context.farmType)) return false
        val trigger = quest.trigger
        if (trigger.season != null) {
            val date = FarmDate(day = trigger.day ?: 1, season = trigger.season, year = maxOf(1, trigger.year))
            if (today < date) return false
        } else if (today.year < trigger.year) {
            return false
        }
        if (trigger.prerequisiteQuestId != null && !isQuestDone(trigger.prerequisiteQuestId)) return false
        return true
    }

    /** A box shows only when the quest can be finished now, or is ticked (so a stray tick can be undone). */
    fun isToggleable(quest: QuestRow): Boolean = isRelevant(quest) || isQuestDone(quest.id)

    /** The quest's box; nothing for an unknown id or a quest with no box. */
    suspend fun toggleQuest(progress: QuestsProgress, id: String) {
        val quest = quest(id) ?: return
        if (!isToggleable(quest)) return
        progress.toggleQuest(id)
    }

    // Special orders

    fun isOrderDone(id: String): Boolean = id in doneOrderIds

    /**
     * The board posts orders: the town board from its first day (Fall 2, year 1, `unlock`; a day-less date is day 1,
     * a year-less one year 1), Qi's board once Ginger Island is open.
     */
    fun isBoardOpen(order: SpecialOrderRow): Boolean {
        val unlock = order.unlock
        if (unlock.gingerIsland && !context.gingerIslandUnlocked) return false
        if (unlock.season != null) {
            val first = FarmDate(day = unlock.day ?: 1, season = unlock.season, year = unlock.year ?: 1)
            if (today < first) return false
        }
        return true
    }

    /** The board offers it this season (`unlock.seasons`; empty is every season). */
    fun isInOfferSeason(order: SpecialOrderRow): Boolean =
        order.unlock.seasons.isEmpty() || context.season in order.unlock.seasons

    /** Under way: it has a stored due day. */
    fun isActive(order: SpecialOrderRow): Boolean = order.id in dueDays

    /** G4: under way, or on an open board this season. */
    fun isRelevant(order: SpecialOrderRow): Boolean =
        isActive(order) || (isBoardOpen(order) && isInOfferSeason(order))

    /** The board could post it today and it is not under way; a finished one-off order is never posted again. */
    fun canStart(order: SpecialOrderRow): Boolean {
        if (isActive(order) || !isBoardOpen(order) || !isInOfferSeason(order)) return false
        return !(isOrderDone(order.id) && order.repeatable == false)
    }

    /** A box shows once the board is open, or when ticked. */
    fun isToggleable(order: SpecialOrderRow): Boolean = isBoardOpen(order) || isOrderDone(order.id)

    /** The order's box; nothing for an unknown id or an order with no box. */
    suspend fun toggleOrder(progress: QuestsProgress, id: String) {
        val order = order(id) ?: return
        if (!isToggleable(order)) return
        progress.toggleOrder(id)
    }

    /** Start: stores the due day from today's anchor; nothing unless [canStart]. */
    suspend fun start(progress: QuestsProgress, id: String) {
        val order = order(id) ?: return
        if (!canStart(order)) return
        progress.start(order, today)
    }

    // Items

    /** The item's name in the item graph, else its raw id: no invented name. */
    fun itemName(id: String): String = items?.item(id)?.name ?: id

    /** One row per requirement: an item row when it names one item, else its text. */
    fun requirementRows(requirements: List<QuestRequirement>): List<QuestItemRow> =
        requirements.mapIndexed { index, requirement ->
            QuestItemRow(
                id = "requirement.$index",
                itemId = requirement.itemId,
                name = requirement.itemId?.let(::itemName) ?: requirement.text,
                title = requirement.text,
            )
        }

    /** The reward items, then the items whose recipe is the reward ("Recipe: Tub o' Flowers"). */
    fun rewardRows(rewards: QuestRewards): List<QuestItemRow> =
        rewards.itemIds.mapIndexed { index, id ->
            QuestItemRow(id = "reward.$index", itemId = id, name = itemName(id), title = itemName(id))
        } + rewards.recipeItemIds.mapIndexed { index, id ->
            QuestItemRow(id = "recipe.$index", itemId = id, name = itemName(id), title = recipe(itemName(id)))
        }

    /** "1,000g", "50 Qi Gems", "+250 friendship with Wizard", then the notes: what a reward card says. */
    fun rewardLines(rewards: QuestRewards): List<String> {
        val lines = mutableListOf<String>()
        rewards.gold?.let { lines += QuestsStrings.gold(it) }
        rewards.qiGems?.let { lines += qiGems(it) }
        rewards.friendship?.let { lines += friendship(it) }
        return lines + rewards.notes
    }

    // Active orders

    /** G2: every order under way (on [board], or both), by days left, then town before Qi, then in-game order. */
    fun activeCards(board: SpecialOrderBoard? = null): List<ActiveOrderCard> =
        specialOrders
            .mapNotNull { order ->
                if (board != null && order.board != board) return@mapNotNull null
                val due = dueDays[order.id] ?: return@mapNotNull null
                val left = SpecialOrderCountdown.daysLeft(due, today)
                ActiveOrderCard(
                    id = order.id,
                    title = order.name,
                    board = order.board,
                    dueDay = due,
                    daysLeft = left,
                    status = "${QuestsStrings.board(order.board)} · ${SpecialOrderCountdown.text(left)}",
                    dueText = SpecialOrderCountdown.dueText(due),
                    requirements = requirementRows(order.requirements),
                )
            }
            .sortedWith(
                compareBy<ActiveOrderCard>(
                    { it.daysLeft },
                    { if (it.board == SpecialOrderBoard.TOWN) 0 else 1 },
                    { order(it.id)?.inGameOrder ?: 0 },
                ),
            )

    // Rows

    /** Every story quest by `inGameOrder`: subtitle "From <giver>", else the trigger's text. */
    val questRows: List<QuestsRow>
        get() = quests.sortedBy { it.inGameOrder }.map { quest ->
            QuestsRow(
                id = quest.id,
                title = quest.name,
                subtitle = quest.giverName?.let(::from) ?: quest.trigger.text,
                isCompleted = isQuestDone(quest.id),
                inGameOrder = quest.inGameOrder,
                relevantNow = isRelevant(quest),
                badge = null,
                trailingText = null,
                isToggleable = isToggleable(quest),
            )
        }

    /** [board]'s orders: subtitle "<requester> · <duration>"; an order under way has "Active" and its countdown. */
    fun orderRows(board: SpecialOrderBoard): List<QuestsRow> = orders(board).map { order ->
        val due = dueDays[order.id]
        QuestsRow(
            id = order.id,
            title = order.name,
            subtitle = "${order.requesterName} · ${QuestsStrings.duration(order.durationDays)}",
            isCompleted = isOrderDone(order.id),
            inGameOrder = order.inGameOrder,
            relevantNow = isRelevant(order),
            badge = if (due == null) null else ACTIVE_BADGE,
            trailingText = due?.let { SpecialOrderCountdown.text(SpecialOrderCountdown.daysLeft(it, today)) },
            isToggleable = isToggleable(order),
        )
    }

    companion object {
        /** The badge on an order under way (iOS `activeBadge`). */
        val ACTIVE_BADGE: String get() = tr("Active")

        // The catalog's own words (iOS `QuestsRows.swift` `String(localized:)` keys); S9 moves them to resources (D9).

        /** "From Robin". */
        fun from(giver: String): String = tr("From %@", giver)

        /** "Recipe: Keg". */
        fun recipe(name: String): String = tr("Recipe: %@", name)

        /** "50 Qi Gems" (iOS interpolates `String(gems)`: no plural variation). */
        fun qiGems(gems: Int): String = tr("%@ Qi Gems", gems)

        /** "+250 friendship with Wizard"; "+N friendship with everyone you have met" when nobody is named. */
        fun friendship(friendship: QuestRewards.Friendship): String =
            friendship.villagerId?.let { tr("+%@ friendship with %@", friendship.points, it) }
                ?: tr("+%@ friendship with everyone you have met", friendship.points)

        /**
         * The iOS `GDFarmType` raw value `Quests.json`'s `farmType` uses for [type] (`Enums.swift:15-19`; "forrest"
         * is iOS's spelling).
         */
        fun iosFarmType(type: FarmType): String = when (type) {
            FarmType.Standard -> "standard"
            FarmType.Riverland -> "riverland"
            FarmType.Forest -> "forrest"
            FarmType.Hilltop -> "hilltop"
            FarmType.Wilderness -> "wilderness"
            FarmType.FourCorners -> "four corners"
            FarmType.Beach -> "beach"
            FarmType.Meadowlands -> "meadowlands"
        }

        /**
         * The catalog as [progress] and [context] change: every write to the three quests domains, or a new farm
         * context, makes a fresh read.
         */
        fun observe(
            progress: QuestsProgress,
            quests: List<QuestRow>,
            specialOrders: List<SpecialOrderRow>,
            context: Flow<FarmContext>,
            items: ItemGraph? = null,
        ): Flow<QuestsCatalog> =
            combine(context, progress.doneQuestIds(), progress.doneOrderIds(), progress.dueDays()) { c, q, o, d ->
                QuestsCatalog(quests, specialOrders, c, q, o, d, items)
            }
    }
}
