package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One material on a page or in the shopping list (iOS `UpgradeDetailViewModel.MaterialRow`); it opens its item. */
data class UpgradeMaterialRow(
    val itemId: String,
    /** The item graph's name, for the sprite. */
    val name: String,
    /** "Wood × 300". */
    val title: String,
) {
    companion object {
        fun of(catalog: BuildingsCatalog, itemId: String, quantity: Int): UpgradeMaterialRow {
            val name = catalog.itemName(itemId)
            return UpgradeMaterialRow(itemId, name, BuildingsText.quantity(quantity, name))
        }
    }
}

/** The page's boxes and facts as last read (iOS `UpgradeDetailViewModel` after `reload()`). */
data class UpgradePageState(
    /** False until the current farm's progress has been read once. */
    val isLoaded: Boolean = false,
    val farmId: Long? = null,
    val playerId: String? = null,
    val isDone: Boolean = false,
    /** False for a lower tier shown built because a later tier is ticked: the done row is not drawn. */
    val canToggleDone: Boolean = true,
    /** "In upgrade plan". */
    val isPlanned: Boolean = false,
    /** The About plank, one fact per line. */
    val facts: String = "",
)

/**
 * One building's, tool level's or renovation's page: iOS `UpgradeDetailViewModel` (`BuildingsViewModels.swift:88-201`
 * at `034ccf35`) without the view. Built through [of], which gives no page for an id the tables do not hold.
 *
 * - The done row ([doneTitle]: "Built", "Upgraded" or "Done") is the checklist row's own box ([toggleDone]); hidden
 *   while [UpgradePageState.canToggleDone] is false.
 * - "In upgrade plan" ([PLAN_TITLE], [togglePlanned]) flips the planner target through
 *   [BuildingsProgress.togglePlanned], which decides from the plan read fresh under the farm's lock (LANES rule 2):
 *   never from [state].
 * - The About plank's facts ([UpgradePageState.facts]) and the Materials plank ([materials]), each material opening its
 *   item ([open]).
 *
 * One source per farm id and viewed player ([BuildingsReads]); each write lands on the farm current and the player
 * viewed when it runs.
 */
class UpgradePageModel private constructor(
    val ref: UpgradeRef,
    val title: String,
    private val reads: BuildingsReads,
    scope: CoroutineScope,
    private val openItem: (String) -> Unit,
) {
    private val catalog = reads.catalog

    /** "Built", "Upgraded" or "Done", by kind. */
    val doneTitle: String = when (ref.kind) {
        UpgradeKind.BUILDING -> BUILT_TITLE
        UpgradeKind.TOOL_UPGRADE -> UPGRADED_TITLE
        UpgradeKind.RENOVATION -> DONE_TITLE
    }

    /** "Wood × 300", each opening its item. */
    val materials: List<UpgradeMaterialRow> =
        catalog.cost(ref)?.materials.orEmpty().map { UpgradeMaterialRow.of(catalog, it.itemId, it.quantity) }

    val state: StateFlow<UpgradePageState> = reads.reads().map { read ->
        if (read == null) {
            UpgradePageState(isLoaded = true)
        } else {
            UpgradePageState(
                isLoaded = true,
                farmId = read.farmId,
                playerId = read.playerId,
                isDone = catalog.isDone(ref, read.snapshot),
                canToggleDone = catalog.isToggleable(ref, read.snapshot),
                isPlanned = read.snapshot.isPlanned(ref),
                facts = facts(catalog, ref, read.snapshot, read.context.gingerIslandUnlocked).joinToString("\n"),
            )
        }
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, UpgradePageState())

    /** The done box: the checklist row's own write, on the farm current and for the player viewed when it runs. */
    suspend fun toggleDone() {
        val progress = reads.forWrite() ?: return
        catalog.toggle(progress, ref)
    }

    /**
     * "In upgrade plan": flips the target through [BuildingsProgress.togglePlanned] (text, an edit, never a check-off),
     * which decides inside the farm's lock. Returns whether it is planned now; null with no farm.
     */
    suspend fun togglePlanned(): Boolean? = reads.forWrite()?.togglePlanned(ref)

    fun open(material: UpgradeMaterialRow) {
        openItem(material.itemId)
    }

    companion object {
        val PLAN_TITLE: String get() = tr("In upgrade plan")
        val ABOUT_TITLE: String get() = trc("BuildingsFeature", "About")
        val MATERIALS_TITLE: String get() = tr("Materials")
        val BUILT_TITLE: String get() = tr("Built")
        val UPGRADED_TITLE: String get() = tr("Upgraded")
        val DONE_TITLE: String get() = trc("BuildingsFeature", "Done")

        /** The page of [ref]; null for an id the tables do not hold (iOS `init?`). */
        fun of(
            ref: UpgradeRef,
            reads: BuildingsReads,
            scope: CoroutineScope,
            openItem: (String) -> Unit = {},
        ): UpgradePageModel? {
            val name = reads.catalog.name(ref) ?: return null
            reads.catalog.cost(ref) ?: return null
            return UpgradePageModel(ref, name, reads, scope, openItem)
        }

        /** As [of], building the reads over [store] and the viewed-player helper [player]. */
        fun of(
            ref: UpgradeRef,
            catalog: BuildingsCatalog,
            store: FarmStore,
            player: ChecklistPlayer,
            scope: CoroutineScope,
            openItem: (String) -> Unit = {},
        ): UpgradePageModel? = of(ref, BuildingsReads(catalog, store, player), scope, openItem)

        /** The About plank's lines, by kind (iOS `factLines`). */
        fun facts(
            catalog: BuildingsCatalog,
            ref: UpgradeRef,
            snapshot: BuildingsSnapshot,
            gingerIslandUnlocked: Boolean,
        ): List<String> {
            val cost = catalog.cost(ref) ?: return emptyList()
            val costLine = tr("Cost: %@", BuildingsText.gold(cost.gold))
            return when (ref.kind) {
                UpgradeKind.BUILDING -> {
                    val building = catalog.building(ref.id) ?: return emptyList()
                    buildList {
                        add(building.summary)
                        add(costLine)
                        add(BuildingsText.buildTime(building))
                        add(tr("Footprint: %@ × %@ tiles", building.footprint.width, building.footprint.height))
                        if (building.id == BuildingsCatalog.ISLAND_OBELISK_ID && !gingerIslandUnlocked) {
                            add(tr("Needs: Ginger Island"))
                        }
                        building.upgradesFromId?.let(catalog::building)?.let { add(tr("Needs: %@", it.name)) }
                        val later = snapshot.tickedLaterTier(building.id)?.let(catalog::building)
                        if (later != null && !snapshot.isTicked(building.id)) add(tr("Built: upgraded to %@", later.name))
                    }
                }
                UpgradeKind.TOOL_UPGRADE -> {
                    val upgrade = catalog.toolUpgrade(ref.id) ?: return emptyList()
                    listOfNotNull(
                        costLine,
                        BuildingsText.blacksmith(upgrade.daysAtBlacksmith),
                        catalog.lowerLevel(upgrade)?.let { tr("Needs: %@", it.name) },
                    )
                }
                UpgradeKind.RENOVATION -> {
                    val renovation = catalog.renovation(ref.id) ?: return emptyList()
                    listOfNotNull(
                        renovation.summary,
                        costLine,
                        renovation.requiresId?.let(catalog::building)?.let { tr("Needs: %@", it.name) },
                    )
                }
            }
        }
    }
}
