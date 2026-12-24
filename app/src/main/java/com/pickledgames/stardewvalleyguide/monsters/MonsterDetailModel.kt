package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/*
 * A monster's page (ASV-302): iOS `MonsterDetailViewModel`
 * (`Packages/MonstersFeature/Sources/MonstersFeature/MonstersViewModels.swift:300-387` at `034ccf35`) over
 * [MonstersSource]. The screen is ASV-304's.
 */

/** One "Where it spawns" row: "The Mines · Floors 31–39 · Dangerous". */
data class MonsterSpawnRow(
    /** The location's index on the monster. */
    val id: Int,
    val title: String,
    /** The location's area (`MonsterArea.raw`, iOS `showCaveFloor`'s area) when the row opens a floor; null: it shows the area alone. */
    val area: String? = null,
    /** The Mines floor the row opens (iOS `SpawnRow.floor`: the location's first floor); null: the row shows the area alone. */
    val floor: Int? = null,
) {
    /** "Open floor 31": the row's named action when it opens a floor (iOS `actionName`); null: no tap, no mark. */
    val actionName: String? get() = floor?.let { tr("Open floor %@", it) }
}

/** One "Drops" chip: "Ectoplasm 9.5%", with the condition note of a conditional drop. Opens its item. */
data class MonsterDropChip(
    val itemId: String,
    val name: String,
    val title: String,
    /** iOS SVG-494's note on a conditional drop ("Only in winter"); null on an unconditional one. */
    val note: String?,
) {
    val id: String get() = itemId + (note ?: "")

    val actionName: String get() = tr("Open %@", name)
}

/** What on the page follows the farm: iOS `MonsterDetailViewModel`'s published values after `reload()`. */
data class MonsterDetailState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** Shows "Not reached yet". */
    val isNotReached: Boolean = false,
    /** "Slimes: 120 / 500 kills · 380 to go"; null for a monster with no goal. */
    val goalText: String? = null,
)

/**
 * One monster's page: "Not reached yet", the facts, the description, its kill goal's line, "Where it spawns" and
 * "Drops" (chips open the item through [openItem]). Writes nothing. Built with [of]: null for an id the table lacks.
 *
 * [showCaveFloor] is the host's way to the Cave Guide's floor (iOS `showCaveFloor`, `AppShellCoordinator.swift:561-567`):
 * only when it is set does a Mines row carry its first floor and an action ("Open floor 31"); a model built without it
 * has no tapping row (iOS `testWithoutShowCaveFloorNoSpawnRowTakesATap`).
 */
class MonsterDetailModel private constructor(
    val monster: MonsterRow,
    private val source: MonstersSource,
    /** The page's scope: the state is collected there. */
    scope: CoroutineScope,
    /** Opens a location's floor in the Cave Guide: called with the location's area (`MonsterArea.raw`) and floor. */
    private val showCaveFloor: ((area: String, floor: Int) -> Unit)? = null,
) {
    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    val title: String get() = monster.name

    val description: String get() = monster.description

    /** "HP 24 · Damage 5 · XP 3". */
    val factsText: String get() = tr("HP %@ · Damage %@ · XP %@", monster.hp, monster.damage, monster.xp)

    /** iOS `spawnRows`: a floor only for a Mines row, and only when the host passed [showCaveFloor]. */
    val spawnRows: List<MonsterSpawnRow> =
        monster.locations.mapIndexed { index, location ->
            val opensFloor = location.area == MonsterArea.MINES && showCaveFloor != null
            MonsterSpawnRow(
                id = index,
                title = MonsterText.spawn(location),
                area = if (opensFloor) location.area.raw else null,
                floor = if (opensFloor) location.floorMin else null,
            )
        }

    val dropChips: List<MonsterDropChip> = monster.drops.map { drop ->
        val name = source.itemName(drop.itemId)
        MonsterDropChip(
            itemId = drop.itemId,
            name = name,
            title = listOfNotNull(name, MonsterText.chance(drop.chancePercent)).joinToString(" "),
            note = drop.conditionNote,
        )
    }

    private val goal: EradicationGoalRow? = monster.eradicationGroupId?.let(source::goal)

    val state: StateFlow<MonsterDetailState> =
        source.snapshots()
            .map { snapshot -> state(monster, goal, snapshot) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, MonsterDetailState())

    /** A Mines spawn row's tap: the Cave Guide's floor browser on its floor (iOS `openSpawn`); a row with no floor does nothing. */
    fun openSpawn(row: MonsterSpawnRow) {
        val area = row.area ?: return
        val floor = row.floor ?: return
        showCaveFloor?.invoke(area, floor)
    }

    /** A drop chip's tap: its item. */
    fun openDrop(chip: MonsterDropChip) {
        openItem?.invoke(chip.itemId)
    }

    companion object {
        val SPAWNS_TITLE: String get() = tr("Where it spawns")
        val DROPS_TITLE: String get() = tr("Drops")

        /** The page for [monsterId] over [source]; null when the table lacks it. */
        fun of(
            monsterId: String,
            source: MonstersSource,
            scope: CoroutineScope,
            showCaveFloor: ((area: String, floor: Int) -> Unit)? = null,
        ): MonsterDetailModel? =
            source.monster(monsterId)?.let { MonsterDetailModel(it, source, scope, showCaveFloor) }

        /** "Slimes: 120 / 500 kills · 380 to go", as [snapshot] has it; null with no goal. */
        fun goalText(goal: EradicationGoalRow?, snapshot: MonstersSnapshot): String? {
            goal ?: return null
            val kills = snapshot.kills(goal.id)
            val stateText = KillGoalsModel.stateText(kills, goal.killTarget, snapshot.isClaimed(goal.id))
            return tr("%@: %@ / %@ kills · %@", goal.name, kills, goal.killTarget, stateText)
        }

        fun state(monster: MonsterRow, goal: EradicationGoalRow?, snapshot: MonstersSnapshot): MonsterDetailState =
            MonsterDetailState(
                isLoaded = true,
                isNotReached = snapshot.reach.isNotReachedYet(monster),
                goalText = goalText(goal, snapshot),
            )
    }
}
