package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** One checklist row (iOS `BuildingsRow`): a building, a tool level or a renovation, as the tracker list draws it. */
data class BuildingsRow(
    /** [UpgradeRef.rowId]. */
    override val id: String,
    val ref: UpgradeRef,
    override val title: String,
    /** "4,000g · Wood × 300, Stone × 100"; "Free". */
    override val subtitle: String?,
    override val isCompleted: Boolean,
    /** The checklist's order (from 1): the sections' order, each table by its own `inGameOrder`. */
    override val inGameOrder: Int,
    override val sectionTitle: String?,
    override val relevantNow: Boolean?,
    /** "Upgraded", "Planned", or both joined by " · ". */
    override val badge: String?,
    override val isToggleable: Boolean,
) : TrackerRow

/**
 * The three tables, read as the checklist's rows, the pages' facts and the planner's costs: iOS `BuildingsCatalog`
 * (`Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsRows.swift:21-170` at `034ccf35`). Every answer that
 * depends on progress takes the [BuildingsSnapshot] it is read from; nothing here reads the store.
 */
class BuildingsCatalog(
    val tables: BuildingsTables,
    /** The item graph's name of an item id; null when the graph does not hold it. */
    private val itemNames: (String) -> String?,
) {
    fun building(id: String): BuildingRow? = tables.buildings.firstOrNull { it.id == id }
    fun toolUpgrade(id: String): ToolUpgradeRow? = tables.toolUpgrades.firstOrNull { it.id == id }
    fun renovation(id: String): RenovationRow? = tables.renovations.firstOrNull { it.id == id }

    /**
     * Every row, in the checklist's order: the buildings that are not house upgrades, the tool levels, then the house
     * upgrades, then the renovations; each table by its own in-game order (iOS `allRefs`).
     */
    val allRefs: List<UpgradeRef> = run {
        val buildings = tables.buildings.sortedBy { it.inGameOrder }
        buildings.filter { it.category != BuildingCategory.HOUSE }.map { UpgradeRef(UpgradeKind.BUILDING, it.id) } +
            tables.toolUpgrades.sortedBy { it.inGameOrder }.map { UpgradeRef(UpgradeKind.TOOL_UPGRADE, it.id) } +
            buildings.filter { it.category == BuildingCategory.HOUSE }.map { UpgradeRef(UpgradeKind.BUILDING, it.id) } +
            tables.renovations.sortedBy { it.inGameOrder }.map { UpgradeRef(UpgradeKind.RENOVATION, it.id) }
    }

    /** The row's name, or null for an id the tables do not hold. */
    fun name(ref: UpgradeRef): String? = when (ref.kind) {
        UpgradeKind.BUILDING -> building(ref.id)?.name
        UpgradeKind.TOOL_UPGRADE -> toolUpgrade(ref.id)?.name
        UpgradeKind.RENOVATION -> renovation(ref.id)?.name
    }

    /** The item graph's name, else the raw id: no invented name. */
    fun itemName(id: String): String = itemNames(id) ?: id

    // Done and relevant

    /** Built (or under a ticked later tier), the tool's level reached, renovated. */
    fun isDone(ref: UpgradeRef, snapshot: BuildingsSnapshot): Boolean = when (ref.kind) {
        UpgradeKind.BUILDING -> snapshot.isBuilt(ref.id)
        UpgradeKind.TOOL_UPGRADE -> toolUpgrade(ref.id)?.let(snapshot::isDone) ?: false
        UpgradeKind.RENOVATION -> snapshot.isRenovated(ref.id)
    }

    /**
     * False while the row's prerequisite is not done (a building's `upgradesFromId` built, a tool's lower level done,
     * a renovation's `requiresId` built); null for a row with none. The Island Obelisk waits for Ginger Island
     * ([gingerIslandUnlocked]) instead.
     */
    fun relevantNow(ref: UpgradeRef, snapshot: BuildingsSnapshot, gingerIslandUnlocked: Boolean): Boolean? =
        when (ref.kind) {
            UpgradeKind.BUILDING -> building(ref.id)?.let { building ->
                if (building.id == ISLAND_OBELISK_ID) gingerIslandUnlocked else building.upgradesFromId?.let(snapshot::isBuilt)
            }
            UpgradeKind.TOOL_UPGRADE -> toolUpgrade(ref.id)?.let(::lowerLevel)?.let(snapshot::isDone)
            UpgradeKind.RENOVATION -> renovation(ref.id)?.requiresId?.let(snapshot::isBuilt)
        }

    /** The row's box toggles; a lower tier shown built by a later one has no box (un-ticking it means nothing). */
    fun isToggleable(ref: UpgradeRef, snapshot: BuildingsSnapshot): Boolean =
        ref.kind != UpgradeKind.BUILDING || !snapshot.isBuiltByLaterTier(ref.id)

    /** The level below [upgrade] at Clint's, when the table has it ([BuildingsProgress.lowerLevel]'s one rule). */
    fun lowerLevel(upgrade: ToolUpgradeRow): ToolUpgradeRow? = BuildingsProgress.lowerLevel(tables.toolUpgrades, upgrade)

    /**
     * The box's write (iOS `toggle`): a building's or a renovation's flag (a check-off), a tool's level (an edit,
     * decided under [BuildingsProgress]'s lock). A building's box is ignored, on a fresh read, while it is shown built
     * by a later tier; an id the tables do not hold writes nothing.
     */
    suspend fun toggle(progress: BuildingsProgress, ref: UpgradeRef) {
        when (ref.kind) {
            UpgradeKind.BUILDING -> {
                if (building(ref.id) == null || !isToggleable(ref, progress.snapshot().first())) return
                progress.toggleBuilding(ref.id)
            }
            UpgradeKind.TOOL_UPGRADE -> toolUpgrade(ref.id)?.let { progress.toggleTool(it) }
            UpgradeKind.RENOVATION -> if (renovation(ref.id) != null) progress.toggleRenovation(ref.id)
        }
    }

    // Costs

    fun cost(ref: UpgradeRef): UpgradeCost? = when (ref.kind) {
        UpgradeKind.BUILDING -> building(ref.id)?.let { UpgradeCost(ref, it.name, it.goldCost, it.materials) }
        UpgradeKind.TOOL_UPGRADE -> toolUpgrade(ref.id)?.let {
            UpgradeCost(ref, it.name, it.goldCost, listOf(BuildingMaterial(it.barItemId, it.barQuantity)), it.daysAtBlacksmith)
        }
        UpgradeKind.RENOVATION -> renovation(ref.id)?.let { UpgradeCost(ref, it.name, it.goldCost, emptyList()) }
    }

    /** The planner's targets, in the checklist's order. */
    fun targets(snapshot: BuildingsSnapshot): List<UpgradeCost> = allRefs.filter(snapshot::isPlanned).mapNotNull(::cost)

    /** "4,000g · Wood × 300, Stone × 100"; "Free" for no gold and no materials. */
    fun costText(cost: UpgradeCost): String {
        val materials = cost.materials.joinToString(", ") { BuildingsText.quantity(it.quantity, itemName(it.itemId)) }
        return if (materials.isEmpty()) BuildingsText.gold(cost.gold) else "${BuildingsText.gold(cost.gold)} · $materials"
    }

    // Rows

    fun row(ref: UpgradeRef, order: Int, snapshot: BuildingsSnapshot, gingerIslandUnlocked: Boolean): BuildingsRow? {
        val name = name(ref) ?: return null
        val cost = cost(ref) ?: return null
        val section = when (ref.kind) {
            UpgradeKind.BUILDING -> if (building(ref.id)?.category == BuildingCategory.HOUSE) HOUSE_SECTION else BUILDINGS_SECTION
            UpgradeKind.TOOL_UPGRADE -> TOOLS_SECTION
            UpgradeKind.RENOVATION -> HOUSE_SECTION
        }
        val badges = listOfNotNull(
            UPGRADED_BADGE.takeIf { ref.kind == UpgradeKind.BUILDING && snapshot.isBuiltByLaterTier(ref.id) },
            PLANNED_BADGE.takeIf { snapshot.isPlanned(ref) },
        )
        return BuildingsRow(
            id = ref.rowId, ref = ref, title = name, subtitle = costText(cost), isCompleted = isDone(ref, snapshot),
            inGameOrder = order, sectionTitle = section, relevantNow = relevantNow(ref, snapshot, gingerIslandUnlocked),
            badge = badges.takeIf { it.isNotEmpty() }?.joinToString(" · "), isToggleable = isToggleable(ref, snapshot),
        )
    }

    /** Every row; `inGameOrder` is the checklist's order (sections: Buildings, Tool upgrades, House & renovations). */
    fun rows(snapshot: BuildingsSnapshot, gingerIslandUnlocked: Boolean): List<BuildingsRow> =
        allRefs.mapIndexedNotNull { index, ref -> row(ref, index + 1, snapshot, gingerIslandUnlocked) }

    companion object {
        val BUILDINGS_SECTION: String get() = tr("Buildings")
        val TOOLS_SECTION: String get() = tr("Tool upgrades")
        val HOUSE_SECTION: String get() = tr("House & renovations")
        val PLANNED_BADGE: String get() = tr("Planned")
        val UPGRADED_BADGE: String get() = tr("Upgraded")

        /** The one building the game lets a farm build only once Ginger Island is open. */
        const val ISLAND_OBELISK_ID: String = "islandObelisk"

        /** The bundled tables and the active packs' item graph. */
        suspend fun load(guideData: GuideData): BuildingsCatalog {
            val graph = guideData.itemGraph()
            return BuildingsCatalog(BuildingsTables.of(guideData)) { graph.item(it)?.name }
        }
    }
}

/** One read of the Buildings domains on a farm, with the farm's context: what every Buildings model draws from. */
data class BuildingsRead(
    val farmId: Long,
    /** The player whose `toolUpgrade` and `renovation` rows [snapshot] holds. */
    val playerId: String,
    val snapshot: BuildingsSnapshot,
    /** The farm's context (its date, Ginger Island), read with the snapshot. */
    val context: FarmContext,
)

/**
 * The Buildings models' one source and one write path, over [store] and the viewed-player helper [player] (ASV-496,
 * sprint-6a README decision 9).
 *
 * - **Reads** ([reads]) are keyed on [ChecklistPlayer.keys]: the current farm's id and its viewed player, each
 *   `distinctUntilChanged` (LANES rule 3), so a day change or a rename never rebuilds the progress read; the farm's
 *   context is read beside it.
 * - **Writes** ([forWrite]) go through a [BuildingsProgress] on the farm current **when the write runs**, whose
 *   `writePlayer` asks [ChecklistPlayer.forWrite] at each write: never `ShellEnvironment.viewedPlayer`, never the player
 *   a read keyed on, never one captured when this was built.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BuildingsReads(
    val catalog: BuildingsCatalog,
    private val store: FarmStore,
    private val player: ChecklistPlayer,
) {
    /**
     * Farm [farmId]'s progress, reading [readPlayer]'s rows; every write lands on the player viewed when it runs. The
     * one place a Buildings model builds a [BuildingsProgress].
     */
    fun progress(farmId: Long, readPlayer: String = ProgressScope.HOST): BuildingsProgress = BuildingsProgress(
        store, farmId, catalog.tables.buildings, catalog.tables.toolUpgrades, readPlayer,
        writePlayer = { player.forWrite(farmId) },
    )

    /** The current farm's read, per farm and viewed player; null with no farm. */
    fun reads(): Flow<BuildingsRead?> = player.keys(store).flatMapLatest { key ->
        if (key == null) {
            flowOf(null)
        } else {
            combine(progress(key.farmId, key.playerId).snapshot(), context(key.farmId)) { snapshot, context ->
                context?.let { BuildingsRead(key.farmId, key.playerId, snapshot, it) }
            }
        }
    }.distinctUntilChanged()

    /**
     * The progress of the farm current now, for one write; null with no farm. Its own reads are the host's, which only
     * the shared `building` answer a write consults ([BuildingsCatalog.toggle]'s later-tier check) uses.
     */
    suspend fun forWrite(): BuildingsProgress? = store.currentFarm().first()?.id?.let { progress(it) }

    private fun context(farmId: Long): Flow<FarmContext?> =
        store.farms().map { farms -> farms.firstOrNull { it.id == farmId }?.context }.distinctUntilChanged()
}
