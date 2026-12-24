package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

// ASV-573: iOS `SkullCavernViewModel`
// (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernViewModel.swift:1-326` at `034ccf35`) without the
// view, English word for word.

/** One snapshot of the Skull Cavern screen: iOS `SkullCavernViewModel`'s published values after `reload()`. */
data class SkullCavernState(
    /** False until the farm's kit, luck and Mines rows have been read once: the screen draws its header alone. */
    val isLoaded: Boolean = false,
    /** The stored kit with today's luck, every count clamped to [SkullCavernModel.COUNT_RANGE]. */
    val kit: RunKit = RunKit.EMPTY,
    /** [SkullCavernModel.LOCKED_BANNER_TEXT] while the Mines' bottom is not reached; null after. */
    val lockedBanner: String? = null,
    val countRows: List<SkullCavernModel.CountRow> = emptyList(),
    /** The label of the picked tier ("Ordinary luck"). */
    val luckText: String = "",
    /** The "Estimate" card; the empty kit's before the first read. */
    val estimate: SkullCavernModel.EstimateCard,
    val qiRows: List<SkullCavernModel.QiRow> = emptyList(),
    /** [ListEmptyState.NoMatches] while a search leaves no Qi target; null otherwise. */
    val qiEmptyState: ListEmptyState? = null,
    /** The search text the rows were built for. */
    val search: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
)

/**
 * Everything the Skull Cavern screen shows, as text: the locked banner, the kit's inputs, the "Estimate" card, Mr. Qi's
 * targets with their verdicts, and the facts (iOS `SkullCavernViewModel`).
 *
 * - The Qi targets are the screen's list, saved under [LIST_ID] (placeholder [PLACEHOLDER]); the search narrows the
 *   targets only, matching the title and the subtitle ([StardewListSearch]); a blank search filters nothing.
 *   Nothing on the list completes, so the menu has the Sort section only: in-game keeps the table's order, A–Z sorts
 *   by the target's name. No extras.
 * - Every count clamps to [COUNT_RANGE] (0…999, one inventory stack), both when a stepper writes and when a stored kit
 *   is read, so the engine's saturation is never reached and no breakdown line can show `Long.MAX_VALUE`.
 * - The kit and today's luck are edits, not check-offs (iOS writes them past its check-off wrapper): a stepper writes
 *   through [SkullCavernProgress.update] (the stored kit read fresh under its per-farm lock, so a tap never writes the
 *   luck the screen drew over today's), the luck picker through [SkullCavernProgress.setLuck]. Luck lives in the daily
 *   `skullLuck` domain, so "Next day" sets it back to neutral; the counts stay.
 * - The explosive and staircase labels open their items ([ITEM_IDS]); food servings name no single item.
 * - The locked banner shows while the farm's Mines deepest floor is under 120; the planner stays usable underneath.
 * - A missing planner table plans with no weights (no explosive floors); the breakdown then leaves out the lines that
 *   would print a made-up "÷ 0 per floor".
 * - The engine's "÷ … per floor on veryGood luck" line is rewritten with the picker's own label ("… per floor
 *   (Very lucky day) → …"), so the screen never shows a raw tier name.
 *
 * [state] is one flow over [SkullCavernProgress.observe], [MinesProgress.observe], the menu's options and [search]: a
 * write, a day advance or a choice re-emits it (iOS reloads after each write and on `farmContextDidChange`). The model
 * is keyed on the farm id (DECISIONS A13): a farm switch is a new model. Both domains are shared, so the reads are the
 * host's; each write asks [player] at write time ([ChecklistPlayer.forWrite], A20). Writes are `suspend` (the screen
 * runs them through `launchEdit`) and land through the store's flow.
 */
class SkullCavernModel(
    private val tables: CaveGuideTables,
    store: FarmStore,
    /** The farm whose kit this screen plans. */
    val farmId: Long,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
) {
    private val itemOpener = openItem

    /** One stepper of the kit, in drawn order (iOS `Count`). */
    enum class Count { STAIRCASES, CHERRY_BOMBS, BOMBS, MEGA_BOMBS, FOOD_SERVINGS }

    /**
     * A stepper row: the item's name (a chip that opens the item) or "Food servings", and the count (iOS `CountRow`).
     * One screen-reader stop: adjustable, named by [title], its value the count, with "Open <item>" as a custom action
     * when the label opens an item.
     */
    data class CountRow(val count: Count, val title: String, val value: Long, val itemId: String?) {
        val id: Count get() = count

        /** The row's custom actions: "Open Staircase", or none for food. */
        val actionNames: List<String> get() = if (itemId == null) emptyList() else listOf(tr("Open %@", title))
    }

    /** One of the luck picker's tiers with the rules table's label (iOS `LuckChoice`). */
    data class LuckChoice(val tier: LuckTier, val label: String) {
        val id: LuckTier get() = tier
    }

    /** The Skull Key's id and name, for the banner's chip. */
    data class SkullKey(val id: String, val name: String)

    /**
     * The output card (iOS `EstimateCard`). **Never a bare number:** [title] is always "Estimate", and the disclosure
     * says the figure is an app heuristic.
     */
    data class EstimateCard(
        val title: String,
        val caption: String,
        /** "Floor 14". */
        val floorText: String,
        val estimatedFloor: Long,
        /** The engine's arithmetic, one line per step, in the screen's words. */
        val breakdown: List<String>,
        /** "Pack at least 2 servings of food for this depth"; null when the kit carries enough. */
        val foodWarning: String?,
        val disclosureTitle: String,
        val disclosureText: String,
    ) {
        /** What a screen reader reads for the card's figure: the title with it. */
        val accessibilityLabel: String get() = "$title: $floorText"

        companion object {
            val TITLE: String get() = tr("Estimate")

            /** Always shown under the figure, so the number never stands without its kind. */
            val CAPTION: String get() = tr("An app heuristic, not game data")
            val DISCLOSURE_TITLE: String get() = tr("How this is estimated")
            val DISCLOSURE_TEXT: String
                get() = tr("This is an app heuristic, not game data. Each staircase counts as one floor. Each bomb counts as a number of cherry bombs, and a day's luck sets how many cherry bombs one floor takes; the total is rounded down. Food is a rule of thumb too: about one serving for every ten floors. Ladders, shafts and monsters are not counted, so a real run can go deeper or stop sooner.")
        }
    }

    /** One of Mr. Qi's Skull Cavern targets with the planned run's verdict (iOS `QiRow`). */
    data class QiRow(
        val id: String,
        /** The quest's or order's name. */
        val title: String,
        /** "Floor 25 · Quest · 10,000g, sent by mail the next day". */
        val subtitle: String,
        val verdict: QiVerdict,
    ) {
        /** "On track", "Stretch" or "Short". */
        val badge: String get() = badge(verdict)
    }

    /** The planner's table, or an empty one (no weights, no divisors) when the table is missing (iOS `init`). */
    private val constants: SkullCavernPlannerConstants = tables.caveAreas.skullCavernPlannerConstants
        ?: SkullCavernPlannerConstants(
            isAppEstimate = true, explosiveWeights = emptyMap(), cherryEquivalentsPerFloor = emptyMap(),
        )
    private val planner = SkullCavernRunPlanner(constants, tables.caveAreas.qiFloorTargets)
    private val rules: SkullCavernRules? = tables.caveAreas.skullCavernRules
    private val progress = SkullCavernProgress(store, farmId, player)
    private val mines = MinesProgress(store, farmId, player)

    /** The Qi list's search field ([PLACEHOLDER]); matched against each target's title and subtitle. */
    val search = MutableStateFlow("")

    /** Sort only (in-game / A–Z), saved under [LIST_ID]: nothing on the list completes. */
    val menu: ListDisplayOptionsMenu =
        ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions, showsCompletedSection = false)

    /** The five tiers, best first, with the table's own-words labels. */
    val luckChoices: List<LuckChoice> = LuckTier.entries.map { LuckChoice(it, luckLabel(it, rules)) }

    /** The Skull Key's id and name, for the banner's chip; null without the rules table. */
    val skullKey: SkullKey? = rules?.let { SkullKey(it.unlockItemId, name(it.unlockItemId)) }

    /** The rules table's facts, in its order. */
    val facts: List<String> = rules?.facts.orEmpty()

    val state: StateFlow<SkullCavernState> = combine(
        progress.observe(),
        mines.observe().map { it.deepestFloor }.distinctUntilChanged(),
        menu.options,
        search,
        ::state,
    )
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, SkullCavernState(estimate = card(RunKit.EMPTY)))

    /** iOS `reload()`: every published value for the [stored] kit, the Mines' [deepest] floor and the list. */
    private fun state(stored: RunKit, deepest: Int, options: ListDisplayOptions, text: String): SkullCavernState {
        val kit = clamped(stored)
        val countRows = Count.entries.map { count ->
            val itemId = ITEM_IDS[count]
            CountRow(count, itemId?.let(::name) ?: FOOD_SERVINGS_TITLE, value(count, kit), itemId)
        }
        val result = planner.estimate(kit)
        val query = StardewListSearch(text)
        val rows = result.qiVerdicts.map(::qiRow).filter { query.matches(it.title) || query.matches(it.subtitle) }
        // A stable sort by title, ties in the table's order: iOS's (title, offset). Kotlin compares UTF-16 code units and
        // Swift's `String <` Unicode scalars: the same order for the table's titles.
        val qiRows = if (options.sort == ListSort.ALPHABETICAL) rows.sortedBy { it.title } else rows
        return SkullCavernState(
            isLoaded = true,
            kit = kit,
            lockedBanner = if (deepest < MinesState.MAX_FLOOR) LOCKED_BANNER_TEXT else null,
            countRows = countRows,
            luckText = luckLabel(kit.luck, rules),
            estimate = card(kit, result),
            qiRows = qiRows,
            qiEmptyState = if (qiRows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = false, matchesWithCompleted = false, filtersActive = query.isActive,
                )
            } else {
                null
            },
            search = text,
            options = options,
        )
    }

    /** A tap on the empty state: No matches clears the search. */
    fun resolve(state: ListEmptyState) {
        if (state == ListEmptyState.NoMatches) search.value = ""
    }

    // Controls

    /**
     * An edit (iOS writes it past the check-off wrapper): the stepper's [value] clamped to [COUNT_RANGE], into the kit
     * stored now (read under [SkullCavernProgress]'s per-farm lock). Only the count changes: today's luck is not
     * written, so a tap never sets back a luck the screen had not drawn yet, nor one "Next day" cleared.
     */
    suspend fun setCount(count: Count, value: Long) {
        progress.update { stored -> withCount(count, clamp(value), clamped(stored)) }
    }

    /** An edit (iOS writes it past the check-off wrapper): +1 from the stored count (clamped), never the drawn one. */
    suspend fun increment(count: Count) {
        progress.update { stored -> clamped(stored).let { withCount(count, clamp(value(count, it) + 1), it) } }
    }

    /** An edit (iOS writes it past the check-off wrapper): −1, as [increment]. */
    suspend fun decrement(count: Count) {
        progress.update { stored -> clamped(stored).let { withCount(count, clamp(value(count, it) - 1), it) } }
    }

    /** An edit (iOS writes it past the check-off wrapper): the luck picker, today's luck on the farm (daily). */
    suspend fun setLuck(tier: LuckTier) {
        progress.setLuck(tier)
    }

    // Taps

    fun openItem(id: String) {
        itemOpener(id)
    }

    /** A count row's label chip, or its "Open <item>" custom action; food opens nothing. */
    fun open(row: CountRow) {
        row.itemId?.let(::openItem)
    }

    // Text

    /** The item graph's name, else the raw id: no invented name (iOS `name(of:)`). */
    private fun name(id: String): String = tables.items.item(id)?.name ?: id

    private fun card(kit: RunKit, estimate: RunEstimate = planner.estimate(kit)): EstimateCard = EstimateCard(
        title = EstimateCard.TITLE,
        caption = EstimateCard.CAPTION,
        floorText = tr("Floor %@", estimate.estimatedFloor),
        estimatedFloor = estimate.estimatedFloor,
        breakdown = breakdown(estimate.breakdown, kit, constants, rules),
        // N is at most 450 at the 0…999 clamp: no grouping separator to match (ticket Decisions).
        foodWarning = if (estimate.foodWarning) {
            // The English stays as it was, "1 servings" included; the other languages take their own count forms.
            trn(
                estimate.recommendedFoodServings,
                "Pack at least %lld servings of food for this depth",
                "Pack at least %lld servings of food for this depth",
            )
        } else {
            null
        },
        disclosureTitle = EstimateCard.DISCLOSURE_TITLE,
        disclosureText = EstimateCard.DISCLOSURE_TEXT,
    )

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R4). */
        const val LIST_ID: String = "caveGuide.qiTargets"

        val PLACEHOLDER: String get() = tr("Search targets")

        val SCREEN_NAME: String get() = tr("Skull Cavern")

        val LOCKED_BANNER_TEXT: String get() = tr("Reach the bottom of the Mines for the Skull Key")

        /** What a count can be set to: one inventory stack at most. */
        val COUNT_RANGE: LongRange = 0L..999L

        val LUCK_TITLE: String get() = tr("Luck today")

        val QI_TARGETS_TITLE: String get() = tr("Qi targets")

        val FACTS_TITLE: String get() = tr("Facts")

        /** The food row's title: food servings name no single item. */
        val FOOD_SERVINGS_TITLE: String get() = tr("Food servings")

        /** The kit's item ids in the item graph: the staircase and the three bombs. */
        val ITEM_IDS: Map<Count, String> = mapOf(
            Count.STAIRCASES to "(BC)71",
            Count.CHERRY_BOMBS to "(O)286",
            Count.BOMBS to "(O)287",
            Count.MEGA_BOMBS to "(O)288",
        )

        fun badge(verdict: QiVerdict): String = when (verdict) {
            QiVerdict.ON_TRACK -> tr("On track")
            QiVerdict.STRETCH -> tr("Stretch")
            QiVerdict.SHORT -> tr("Short")
        }

        /** The rules table's label for [tier]; its raw name without the table. */
        fun luckLabel(tier: LuckTier, rules: SkullCavernRules?): String =
            rules?.luckTiers?.firstOrNull { it.tier == tier }?.label ?: tier.raw

        fun value(count: Count, kit: RunKit): Long = when (count) {
            Count.STAIRCASES -> kit.staircases
            Count.CHERRY_BOMBS -> kit.cherryBombs
            Count.BOMBS -> kit.bombs
            Count.MEGA_BOMBS -> kit.megaBombs
            Count.FOOD_SERVINGS -> kit.foodServings
        }

        /** [kit] with [count] set to [value]. */
        private fun withCount(count: Count, value: Long, kit: RunKit): RunKit = when (count) {
            Count.STAIRCASES -> kit.copy(staircases = value)
            Count.CHERRY_BOMBS -> kit.copy(cherryBombs = value)
            Count.BOMBS -> kit.copy(bombs = value)
            Count.MEGA_BOMBS -> kit.copy(megaBombs = value)
            Count.FOOD_SERVINGS -> kit.copy(foodServings = value)
        }

        private fun clamp(value: Long): Long = value.coerceIn(COUNT_RANGE)

        /** Every count of [kit] clamped to [COUNT_RANGE]; the luck kept. */
        fun clamped(kit: RunKit): RunKit = RunKit(
            luck = kit.luck, staircases = clamp(kit.staircases), cherryBombs = clamp(kit.cherryBombs),
            bombs = clamp(kit.bombs), megaBombs = clamp(kit.megaBombs), foodServings = clamp(kit.foodServings),
        )

        /**
         * The engine's breakdown in the screen's words: the luck tier by its label, and no "÷ 0 per floor". Without
         * weights both the "Explosives" and the "÷ … per floor" lines go; without a divisor for the day's luck, the
         * "÷ … per floor" line.
         */
        fun breakdown(
            lines: List<String>,
            kit: RunKit,
            constants: SkullCavernPlannerConstants,
            rules: SkullCavernRules?,
        ): List<String> {
            val hasWeights = constants.explosiveWeights.isNotEmpty()
            val hasDivisor = (constants.cherryEquivalentsPerFloor[kit.luck] ?: 0) > 0
            val raw = " per floor on ${kit.luck.raw} luck"
            return lines.mapNotNull { line ->
                when {
                    line.startsWith("Explosives:") -> line.takeIf { hasWeights }
                    line.contains(raw) -> if (hasWeights && hasDivisor) {
                        line.replace(raw, " per floor (${luckLabel(kit.luck, rules)})")
                    } else {
                        null
                    }
                    else -> line
                }
            }
        }

        fun qiRow(verdict: QiTargetVerdict): QiRow {
            val target = verdict.target
            val source = when (target.source) {
                QiFloorTarget.Source.QUEST -> tr("Quest")
                QiFloorTarget.Source.SPECIAL_ORDER -> tr("Special order")
            }
            val parts = buildList {
                add(tr("Floor %@", target.targetFloor))
                add(source)
                if (target.dangerous) add(tr("Dangerous"))
                target.timeLimitDays?.let { add(tr("%@ days", it)) }
                add(target.reward)
            }
            return QiRow(
                id = target.id, title = target.sourceId, subtitle = parts.joinToString(" · "), verdict = verdict.verdict,
            )
        }
    }
}
