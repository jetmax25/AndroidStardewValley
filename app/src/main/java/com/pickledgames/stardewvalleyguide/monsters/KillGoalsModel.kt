package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

/*
 * The kill goals list (ASV-302): iOS `EradicationRow` and `EradicationViewModel`
 * (`Packages/MonstersFeature/Sources/MonstersFeature/MonstersViewModels.swift:34-204` at `034ccf35`) over
 * [MonstersSource]. The screen is ASV-303's.
 */

/** A goal's reward as the row shows it (iOS `EradicationRow.Reward`). */
sealed interface KillGoalReward {
    data class Item(val itemId: String, val name: String, val quantity: Int) : KillGoalReward

    data class Text(val text: String) : KillGoalReward
}

/** A tap a goal row offers besides its box (iOS `EradicationRow.Action`). */
sealed interface KillGoalAction {
    data class Add(val delta: Int) : KillGoalAction

    /** The screen asks for the number, then calls [KillGoalsModel.setKills]. */
    data object SetKills : KillGoalAction

    data class OpenReward(val itemId: String) : KillGoalAction
}

/** One Adventurer's Guild goal: kills over the target, the reward, and "Reward claimed" (the row's box). */
data class KillGoalRow(
    val id: String,
    val name: String,
    val kills: Int,
    val target: Int,
    val isClaimed: Boolean,
    val memberNames: List<String>,
    val reward: KillGoalReward,
) {
    /** Complete at the target, not one kill before. */
    val isComplete: Boolean get() = kills >= target

    /** `min(1, kills / target)`; 1 for a target of 0. */
    val fraction: Double get() = if (target > 0) minOf(1.0, kills.toDouble() / target) else 1.0

    /** "120 / 1000". */
    val progressText: String get() = "$kills / $target"

    /** "Reward claimed", "Reward ready at the Guild", or "880 to go". */
    val stateText: String get() = KillGoalsModel.stateText(kills, target, isClaimed)

    /** "Slime Charmer Ring", "Monster Musk ×2", or the reward's own words. */
    val rewardTitle: String
        get() = when (reward) {
            is KillGoalReward.Item -> if (reward.quantity > 1) "${reward.name} ×${reward.quantity}" else reward.name
            is KillGoalReward.Text -> reward.text
        }

    /** "Reward: Slime Charmer Ring": the reward line. */
    val rewardText: String get() = tr("Reward: %@", rewardTitle)

    /** "Monsters: Green Slime, Big Slime". */
    val membersText: String get() = tr("Monsters: %@", memberNames.joinToString(", "))

    /** The row's actions in drawn order, with their names: −10, −1, +1, +10, Set kills, then the reward chip. */
    val actions: List<Pair<String, KillGoalAction>>
        get() = buildList {
            add(tr("Subtract 10") to KillGoalAction.Add(-10))
            add(tr("Subtract 1") to KillGoalAction.Add(-1))
            add(tr("Add 1") to KillGoalAction.Add(1))
            add(tr("Add 10") to KillGoalAction.Add(10))
            add(KillGoalsModel.SET_KILLS_TITLE to KillGoalAction.SetKills)
            if (reward is KillGoalReward.Item) add(tr("Open %@", reward.name) to KillGoalAction.OpenReward(reward.itemId))
        }

    val accessibilityLabel: String get() = tr("%@, %@ kills, Reward: %@, %@", name, progressText, rewardTitle, membersText)
}

/** One snapshot of the kill goals list: iOS `EradicationViewModel` after `reload()`. */
data class KillGoalsState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    val rows: List<KillGoalRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(id: String): KillGoalRow? = rows.firstOrNull { it.id == id }
}

/**
 * Every eradication goal: a bar `kills / killTarget`, the kill count editor (−10, −1, +1, +10, "Set kills"), the reward
 * chip and "Reward claimed". Saved choices (sort, show-completed) under [LIST_ID]; the search is session state.
 * Hide-completed hides the **claimed** goals. Kills are an edit; "Reward claimed" is a check-off, and can be ticked
 * below the target (iOS SVG-217, for a player whose kills were never counted here).
 */
class KillGoalsModel(
    private val source: MonstersSource,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's scope: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]); never saved. */
    val search = MutableStateFlow("")

    /** Sort, then Completed; saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions)

    /** Where the host opens an item's detail (the reward chip). */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<KillGoalsState> =
        combine(source.snapshots(), menu.options, search) { snapshot, options, text ->
            state(source, snapshot, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, KillGoalsState())

    /** Adds [delta] kills (negative removes), never below 0: an edit. */
    suspend fun add(goalId: String, delta: Int) {
        if (source.goal(goalId) == null) return
        source.write { it.step(goalId, delta) }
    }

    /**
     * "Set kills": a whole number, spaces around it ignored; a negative one sets 0. Returns false, and writes nothing,
     * when [text] is not a whole number.
     */
    suspend fun setKills(goalId: String, text: String): Boolean {
        val kills = parseKills(text) ?: return false
        if (source.goal(goalId) == null) return false
        source.write { it.setKills(goalId, kills) }
        return true
    }

    /** The row's box, "Reward claimed": a check-off, whatever the kill count. */
    suspend fun toggleClaimed(goalId: String) {
        if (source.goal(goalId) == null) return
        source.write { it.toggleClaimed(goalId) }
    }

    /** A row action: a step, the reward's item, or nothing for "Set kills" (its field calls [setKills]). */
    suspend fun perform(action: KillGoalAction, goalId: String) {
        when (action) {
            is KillGoalAction.Add -> add(goalId, action.delta)
            is KillGoalAction.OpenReward -> openItem?.invoke(action.itemId)
            KillGoalAction.SetKills -> Unit
        }
    }

    /** The empty state's way out: show the claimed goals, or clear the search. Never a progress write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID: String = "monsters.goals"

        val PLACEHOLDER: String get() = tr("Search monsters")

        /** The bar title (iOS `screenName`). */
        val SCREEN_NAME: String get() = tr("Kill goals")

        val SET_KILLS_TITLE: String get() = tr("Set kills")
        val READY_TEXT: String get() = tr("Reward ready at the Guild")
        val CLAIMED_TEXT: String get() = tr("Reward claimed")

        /** "Reward claimed", "Reward ready at the Guild", or "N to go" (iOS `stateText`; the page's goal line too). */
        fun stateText(kills: Int, target: Int, isClaimed: Boolean): String = when {
            isClaimed -> CLAIMED_TEXT
            kills >= target -> READY_TEXT
            else -> tr("%@ to go", target - kills)
        }

        /**
         * iOS `Int(text.trimmingCharacters(in: .whitespaces))`: tabs and space separators trimmed (not line breaks),
         * then an optional sign and digits within iOS's 64-bit `Int`. Null otherwise. A number past [Int.MAX_VALUE]
         * (which iOS stores) is clamped to it, the most a kill count holds here (ASV-303, carry-over from the #168
         * review); one past the 64-bit range is no number on iOS either.
         */
        fun parseKills(text: String): Int? =
            text.trim { it == '\t' || Character.getType(it) == Character.SPACE_SEPARATOR.toInt() }
                .takeIf { it.matches(WHOLE_NUMBER) }?.toLongOrNull()
                ?.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())?.toInt()

        private val WHOLE_NUMBER = Regex("[+-]?[0-9]+")

        /** Every goal as a row, sorted: iOS `shown(showCompleted:)` before the hide and search filters. */
        fun rows(source: MonstersSource, snapshot: MonstersSnapshot, sort: ListSort): List<KillGoalRow> {
            val order = if (sort == ListSort.ALPHABETICAL) {
                compareBy<EradicationGoalRow> { it.name }.thenBy { it.inGameOrder }
            } else {
                compareBy<EradicationGoalRow> { it.inGameOrder }.thenBy { it.name }
            }
            return source.goals.sortedWith(order).map { goal ->
                KillGoalRow(
                    id = goal.id,
                    name = goal.name,
                    kills = snapshot.kills(goal.id),
                    target = goal.killTarget,
                    isClaimed = snapshot.isClaimed(goal.id),
                    memberNames = goal.memberMonsterIds.map(source::monsterName),
                    reward = when (val prize = goal.reward) {
                        is EradicationReward.Item -> KillGoalReward.Item(prize.itemId, source.itemName(prize.itemId), prize.quantity)
                        is EradicationReward.Text -> KillGoalReward.Text(prize.text)
                    },
                )
            }
        }

        /** The list as [snapshot], [options] and [searchText] leave it: iOS `reload()`. */
        fun state(
            source: MonstersSource,
            snapshot: MonstersSnapshot,
            options: ListDisplayOptions,
            searchText: String,
        ): KillGoalsState {
            val query = StardewListSearch(searchText)
            val all = rows(source, snapshot, options.sort)
                .filter { row -> !query.isActive || query.matches(row.name) || row.memberNames.any(query::matches) }
            val shown = if (options.showCompleted) all else all.filterNot { it.isClaimed }
            val empty = if (shown.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = all.isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            }
            return KillGoalsState(true, shown, empty, options, searchText)
        }
    }
}
