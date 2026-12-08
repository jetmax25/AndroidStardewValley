package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * The Buildings tracker domains (iOS `TrackerDomain.building`, `.toolUpgrade`, `.renovation`, `.buildingPlan`,
 * `Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsProgress.swift` at `034ccf35`). Raw values are persisted
 * in `tracker_progress.domain`: never change one. [ProgressScope] already classifies them: [BUILDING] and
 * [BUILDING_PLAN] are the farm's (shared), [TOOL_UPGRADE] and [RENOVATION] the player's.
 */
object BuildingsDomains {
    /**
     * A completion flag per [BuildingRow.id], set only by a tap on that row's box (a check-off). A lower tier of a
     * chain (Coop under Big Coop) is shown built when a later tier is ticked; that is computed, never written.
     */
    const val BUILDING = "building"

    /**
     * An int per tool id ([ToolUpgradeRow.tool], `pickaxe`): the highest level done, 1 copper … 4 iridium; no value is
     * the basic tool. An edit, never a check-off.
     */
    const val TOOL_UPGRADE = "toolUpgrade"

    /** A completion flag per [RenovationRow.id]: a check-off. */
    const val RENOVATION = "renovation"

    /** The upgrade planner's targets: text [BuildingsProgress.PLANNED_VALUE] per [UpgradeRef.rowId]. An edit. */
    const val BUILDING_PLAN = "buildingPlan"

    val all: List<String> = listOf(BUILDING, TOOL_UPGRADE, RENOVATION, BUILDING_PLAN)
}

/** Which of the three tables a row comes from (iOS `UpgradeKind`); [raw] is part of the persisted [UpgradeRef.rowId]. */
enum class UpgradeKind(val raw: String) {
    BUILDING("building"),
    TOOL_UPGRADE("toolUpgrade"),
    RENOVATION("renovation"),
    ;

    companion object {
        fun fromRaw(raw: String): UpgradeKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** One row of the checklist: a table and an id in it (iOS `UpgradeRef`). */
data class UpgradeRef(val kind: UpgradeKind, val id: String) {
    /** `<kind>:<id>`: `building:coop`, `toolUpgrade:pickaxe.gold`, `renovation:addAttic`. The planner's stored id. */
    val rowId: String get() = "${kind.raw}:$id"

    companion object {
        /**
         * The ref [rowId] names, or null for anything else (iOS `init?(rowID:)`): split at the first `:`, an unknown
         * kind or an empty id is null.
         */
        fun parse(rowId: String): UpgradeRef? {
            val colon = rowId.indexOf(':')
            if (colon < 0) return null
            val kind = UpgradeKind.fromRaw(rowId.substring(0, colon)) ?: return null
            val id = rowId.substring(colon + 1)
            if (id.isEmpty()) return null
            return UpgradeRef(kind, id)
        }
    }
}

/**
 * The four domains of one farm as one player sees them, read at one moment: what iOS `BuildingsProgress`'s reads
 * answer (`BuildingsProgress.swift:84-160`). [buildings] is the table [laterTiers] walks.
 */
data class BuildingsSnapshot(
    val buildings: List<BuildingRow>,
    /** Building ids whose own box is ticked. */
    val tickedBuildings: Set<String>,
    /** Tool id → its stored level (1…4); a tool with no value is absent (the basic tool). */
    val toolLevels: Map<String, Int>,
    val renovated: Set<String>,
    /** Planned [UpgradeRef.rowId]s: text [BuildingsProgress.PLANNED_VALUE]. */
    val plannedRowIds: Set<String>,
) {
    /** The row's own box. */
    fun isTicked(buildingId: String): Boolean = buildingId in tickedBuildings

    /** Ticked, or a later tier of its chain is (Coop under Big Coop or Deluxe Coop): computed, no write. */
    fun isBuilt(buildingId: String): Boolean =
        isTicked(buildingId) || BuildingsProgress.laterTiers(buildings, buildingId).any(::isTicked)

    /** Shown built only because a later tier is ticked. */
    fun isBuiltByLaterTier(buildingId: String): Boolean = !isTicked(buildingId) && isBuilt(buildingId)

    /** The first (nearest) later tier that is ticked, for "Upgraded to Big Coop". */
    fun tickedLaterTier(buildingId: String): String? =
        BuildingsProgress.laterTiers(buildings, buildingId).firstOrNull(::isTicked)

    /**
     * Every built building id: ticked, or under a ticked later tier. A ticked id no longer in [buildings] stays in the
     * set (where iOS's per-id `isBuilt` lookups never ask about it). Co-op Perfection (ASV-473) does not read this: it
     * reads the shared `building` flag in `PerfectionCalculator`.
     */
    val builtIds: Set<String> get() = buildings.map { it.id }.filterTo(LinkedHashSet(), ::isBuilt) + tickedBuildings

    /** The tool's highest level done, 0 for the basic tool. */
    fun toolLevel(tool: String): Int = toolLevels[tool] ?: 0

    /** Done when the tool's level is at least this one: marking gold reports copper and steel done. */
    fun isDone(upgrade: ToolUpgradeRow): Boolean = toolLevel(upgrade.tool) >= upgrade.level.tier

    fun isRenovated(renovationId: String): Boolean = renovationId in renovated

    fun isPlanned(ref: UpgradeRef): Boolean = ref.rowId in plannedRowIds

    companion object {
        /** The snapshot four domains' slots make (by domain, then entity id, as [FarmStore.progressByDomain] reads). */
        fun of(buildings: List<BuildingRow>, slots: Map<String, Map<String, TrackerSlots>>): BuildingsSnapshot {
            fun domain(name: String) = slots[name].orEmpty()
            return BuildingsSnapshot(
                buildings = buildings,
                tickedBuildings = domain(BuildingsDomains.BUILDING).filterValues { it.completed }.keys,
                toolLevels = domain(BuildingsDomains.TOOL_UPGRADE).mapNotNull { (id, s) -> s.intValue?.let { id to it } }.toMap(),
                renovated = domain(BuildingsDomains.RENOVATION).filterValues { it.completed }.keys,
                plannedRowIds = domain(BuildingsDomains.BUILDING_PLAN)
                    .filterValues { it.textValue == BuildingsProgress.PLANNED_VALUE }.keys,
            )
        }
    }
}

/**
 * Built, upgraded, renovated and planned on farm [farmId], over [FarmStore]: iOS `BuildingsProgress`
 * (`Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsProgress.swift:63-167` at `034ccf35`).
 *
 * - A building's and a renovation's own box is a check-off (a completion flag, [toggleBuilding], [toggleRenovation]).
 * - A tool level is an int, an edit ([toggleTool]); a planner target is text `on`, an edit ([setPlanned]).
 * - A lower building tier is shown built when a later tier is ticked; that is computed ([BuildingsSnapshot.isBuilt]),
 *   never written.
 *
 * Co-op: reads are [playerId]'s (a screen keys its source on `CoopPlayers.viewedPlayer(farmId)` through
 * `ChecklistPlayer`, sprint-6a README decision 9, DECISIONS co-op viewed player, ASV-496); the shared
 * domains ([BuildingsDomains.BUILDING], [BuildingsDomains.BUILDING_PLAN]) read and write the host's rows through
 * [ProgressScope]. A write lands on the player [writePlayer] names **when the write runs** (a co-op screen passes
 * `CoopPlayers.viewedPlayerId(farmId)`), never a player captured when this was built or the one the screen drew. A
 * co-op summary reads any player's progress with [snapshot]`(forPlayer)`.
 *
 * [toggleTool] is a read-modify-write: it reads the level fresh under the farm's and player's lock ([lockFor]), shared
 * by every instance in the process, so two quick taps (two tabs, two sources) each act on the other's write.
 */
class BuildingsProgress(
    private val store: FarmStore,
    val farmId: Long,
    private val buildings: List<BuildingRow>,
    private val toolUpgrades: List<ToolUpgradeRow>,
    val playerId: String = ProgressScope.HOST,
    /**
     * The player a write lands on, asked at each write: a co-op screen passes `{ coop.viewedPlayerId(farmId) }`. No
     * default, so a write never silently takes the player this was built for.
     */
    private val writePlayer: suspend () -> String,
) {
    /**
     * Every Buildings domain of the farm as [forPlayer] sees it, in one store query (one Room observer): what a
     * screen's state, or a co-op summary of each player, is derived from.
     */
    fun snapshot(forPlayer: String = playerId): Flow<BuildingsSnapshot> =
        store.progressByDomain(farmId, BuildingsDomains.all, forPlayer)
            .map { BuildingsSnapshot.of(buildings, it) }
            .distinctUntilChanged()

    // Buildings

    fun isTicked(buildingId: String): Flow<Boolean> = read { it.isTicked(buildingId) }

    fun isBuilt(buildingId: String): Flow<Boolean> = read { it.isBuilt(buildingId) }

    fun isBuiltByLaterTier(buildingId: String): Flow<Boolean> = read { it.isBuiltByLaterTier(buildingId) }

    fun tickedLaterTier(buildingId: String): Flow<String?> = read { it.tickedLaterTier(buildingId) }

    /** Every built building id ([BuildingsSnapshot.builtIds]); shared, so the same for every player. */
    fun builtIds(): Flow<Set<String>> = read { it.builtIds }

    /** The row's box: a check-off (ticking or unticking), the read and the write in one transaction. */
    suspend fun toggleBuilding(buildingId: String) =
        store.toggleCompleted(farmId, BuildingsDomains.BUILDING, buildingId, writePlayer())

    // Tool upgrades

    fun toolLevel(tool: String): Flow<Int> = read { it.toolLevel(tool) }

    fun isDone(upgrade: ToolUpgradeRow): Flow<Boolean> = read { it.isDone(upgrade) }

    /**
     * The row's box (iOS gate G1): marking level L stores L; un-marking L stores L − 1, and 0 stores no value. Whether
     * this marks or un-marks is decided from the level read fresh **inside** the farm's and player's lock ([lockFor]),
     * never from the box a screen drew, so two quick taps from the basic tool mark then un-mark. An edit. Returns the
     * level now stored (0 for none).
     */
    suspend fun toggleTool(upgrade: ToolUpgradeRow): Int {
        val player = writePlayer()
        return lockFor(farmId, ProgressScope.storedPlayerId(BuildingsDomains.TOOL_UPGRADE, player)).withLock {
            val level = store.slots(farmId, BuildingsDomains.TOOL_UPGRADE, upgrade.tool, player).intValue ?: 0
            val tier = upgrade.level.tier
            val next = if (level >= tier) tier - 1 else tier
            store.setValue(farmId, BuildingsDomains.TOOL_UPGRADE, upgrade.tool, next.takeIf { it > 0 }, player)
            next
        }
    }

    /** The level below [upgrade] at Clint's, when the table has it (a pan starts at copper, so its steel has none). */
    fun lowerLevel(upgrade: ToolUpgradeRow): ToolUpgradeRow? = lowerLevel(toolUpgrades, upgrade)

    // Renovations

    fun isRenovated(renovationId: String): Flow<Boolean> = read { it.isRenovated(renovationId) }

    /** The row's box: a check-off (ticking or unticking). */
    suspend fun toggleRenovation(renovationId: String) =
        store.toggleCompleted(farmId, BuildingsDomains.RENOVATION, renovationId, writePlayer())

    // Plan

    fun isPlanned(ref: UpgradeRef): Flow<Boolean> = read { it.isPlanned(ref) }

    /** Adds or drops a planner target: text [PLANNED_VALUE] or none, an edit, never a check-off. */
    suspend fun setPlanned(ref: UpgradeRef, planned: Boolean) =
        store.setText(farmId, BuildingsDomains.BUILDING_PLAN, ref.rowId, if (planned) PLANNED_VALUE else null, writePlayer())

    /**
     * Flips a planner target, deciding from the text read fresh under the shared domain's lock (`lockFor(farmId,
     * HOST)`), never from what a screen drew; an edit. Returns whether [ref] is planned now.
     */
    suspend fun togglePlanned(ref: UpgradeRef): Boolean {
        val player = writePlayer()
        return lockFor(farmId, ProgressScope.storedPlayerId(BuildingsDomains.BUILDING_PLAN, player)).withLock {
            val planned = store.slots(farmId, BuildingsDomains.BUILDING_PLAN, ref.rowId, player).textValue == PLANNED_VALUE
            store.setText(farmId, BuildingsDomains.BUILDING_PLAN, ref.rowId, if (planned) null else PLANNED_VALUE, player)
            !planned
        }
    }

    private fun <T> read(answer: (BuildingsSnapshot) -> T): Flow<T> = snapshot().map(answer).distinctUntilChanged()

    companion object {
        /** The text a planner target stores. Persisted: never change it. */
        const val PLANNED_VALUE = "on"

        /**
         * Every building that upgrades from [buildingId], directly or through another, nearest first (iOS
         * `laterTiers(of:)`, breadth-first over [BuildingRow.upgradesFromId]).
         */
        fun laterTiers(buildings: List<BuildingRow>, buildingId: String): List<String> {
            val found = mutableListOf<String>()
            val frontier = ArrayDeque(listOf(buildingId))
            while (frontier.isNotEmpty()) {
                val current = frontier.removeFirst()
                for (next in buildings) {
                    if (next.upgradesFromId == current && next.id !in found && next.id != buildingId) {
                        found += next.id
                        frontier += next.id
                    }
                }
            }
            return found
        }

        /** The level below [upgrade] in [toolUpgrades], when the table has it (iOS `lowerLevel(of:)`). */
        fun lowerLevel(toolUpgrades: List<ToolUpgradeRow>, upgrade: ToolUpgradeRow): ToolUpgradeRow? =
            toolUpgrades.firstOrNull { it.tool == upgrade.tool && it.level.tier == upgrade.level.tier - 1 }

        /** One lock per farm and stored player, for the whole process (as `SkillsProgress.lockFor`). */
        private val locks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /** The lock every [BuildingsProgress] on farm [farmId] for stored player [playerId] steps a tool level (or, for [ProgressScope.HOST], flips a plan) under. */
        internal fun lockFor(farmId: Long, playerId: String): Mutex = locks.computeIfAbsent(farmId to playerId) { Mutex() }
    }
}
