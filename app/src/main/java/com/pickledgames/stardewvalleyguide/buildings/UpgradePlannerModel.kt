package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One planner target (iOS `UpgradePlannerViewModel.TargetRow`); it opens its page. */
data class UpgradeTargetRow(
    /** [UpgradeRef.rowId]. */
    val id: String,
    val title: String,
    /** "10,000g · Wood × 400, Stone × 150", then " · Done" when the farm has it. */
    val subtitle: String,
)

/** The planner as last read (iOS `UpgradePlannerViewModel` after `reload()`). */
data class UpgradePlannerState(
    /** False until the current farm's progress has been read once. */
    val isLoaded: Boolean = false,
    val farmId: Long? = null,
    val playerId: String? = null,
    /** The Targets plank, in the checklist's order. */
    val targets: List<UpgradeTargetRow> = emptyList(),
    val shoppingList: ShoppingList = ShoppingList.of(emptyList()),
    /** "Gold: 14,000g". */
    val goldText: String = "",
    /** The shopping list's materials, each opening its item. */
    val materials: List<UpgradeMaterialRow> = emptyList(),
    /** One per target tool upgrade: "Copper Axe: Clint keeps the tool for 2 days — ready on Summer 1". */
    val clintLines: List<String> = emptyList(),
)

/**
 * The upgrade planner: iOS `UpgradePlannerViewModel` (`BuildingsViewModels.swift:203-280` at `034ccf35`) without the
 * view. The farm's targets (each opens its page, [openRow]), Clint's reminder for each target tool upgrade counted from
 * the farm's date (a date change re-reads), and the shopping list: the gold and each material summed across the
 * targets, minus nothing (a target already done still counts and reads " · Done"). A material opens its item ([open]).
 *
 * Read-only. One source per farm id and viewed player ([BuildingsReads], LANES rule 3).
 */
class UpgradePlannerModel(
    private val reads: BuildingsReads,
    scope: CoroutineScope,
    private val openItem: (String) -> Unit = {},
) {
    constructor(
        catalog: BuildingsCatalog,
        store: FarmStore,
        player: ChecklistPlayer,
        scope: CoroutineScope,
        openItem: (String) -> Unit = {},
    ) : this(BuildingsReads(catalog, store, player), scope, openItem)

    private val catalog = reads.catalog

    /** The host pushes a target's page here, with its [UpgradeRef.rowId]. */
    var openRow: ((String) -> Unit)? = null

    val state: StateFlow<UpgradePlannerState> = reads.reads().map { read -> state(catalog, read) }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, UpgradePlannerState())

    fun open(rowId: String) {
        openRow?.invoke(rowId)
    }

    fun open(material: UpgradeMaterialRow) {
        openItem(material.itemId)
    }

    companion object {
        val SCREEN_TITLE: String get() = tr("Upgrade planner")
        val TARGETS_TITLE: String get() = tr("Targets")
        val CLINT_TITLE: String get() = tr("Clint's Blacksmith")
        val SHOPPING_TITLE: String get() = tr("Shopping list")
        val EMPTY_TEXT: String get() = tr("No targets yet. Open a building, tool upgrade or renovation and tick \"In upgrade plan\".")
        val NO_TARGETS: String get() = tr("No targets yet")
        val DONE_SUFFIX: String get() = tr(" · Done")

        /** The list's pinned row: "No targets yet", "1 target · Free", "2 targets · 14,000g". */
        fun summary(targets: List<UpgradeCost>): String {
            if (targets.isEmpty()) return NO_TARGETS
            return trn(
                targets.size, "%lld target · %@", "%lld targets · %@",
                targets.size, BuildingsText.gold(ShoppingList.of(targets).gold),
            )
        }

        /** The planner [read] gives (iOS `reload()`). */
        fun state(catalog: BuildingsCatalog, read: BuildingsRead?): UpgradePlannerState {
            if (read == null) return UpgradePlannerState(isLoaded = true, goldText = goldText(0))
            val costs = catalog.targets(read.snapshot)
            val list = ShoppingList.of(costs)
            val today = FarmDate.of(read.context)
            return UpgradePlannerState(
                isLoaded = true,
                farmId = read.farmId,
                playerId = read.playerId,
                targets = costs.map { cost ->
                    val done = if (catalog.isDone(cost.ref, read.snapshot)) DONE_SUFFIX else ""
                    UpgradeTargetRow(cost.ref.rowId, cost.name, catalog.costText(cost) + done)
                },
                shoppingList = list,
                goldText = goldText(list.gold),
                materials = list.materials.map { UpgradeMaterialRow.of(catalog, it.itemId, it.quantity) },
                clintLines = costs.mapNotNull { cost ->
                    cost.daysAtBlacksmith?.let { "${cost.name}: ${ClintReminder.text(it, today)}" }
                },
            )
        }

        /** "Gold: 14,000g" ("Gold: Free" for none, as iOS). */
        fun goldText(gold: Int): String = tr("Gold: %@", BuildingsText.gold(gold))
    }
}
