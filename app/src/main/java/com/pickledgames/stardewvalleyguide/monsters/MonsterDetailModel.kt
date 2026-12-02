package com.pickledgames.stardewvalleyguide.monsters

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
) {
    /**
     * The row's named action: none. iOS opens the Cave Guide's floor only when the host passes `showCaveFloor`
     * (`MonstersViewModels.swift:351`); the Cave Guide is S7, so for now no spawn row takes a tap.
     */
    val actionName: String? get() = null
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

    val actionName: String get() = "Open $name"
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
 */
class MonsterDetailModel private constructor(
    val monster: MonsterRow,
    private val source: MonstersSource,
    /** The page's scope: the state is collected there. */
    scope: CoroutineScope,
) {
    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    val title: String get() = monster.name

    val description: String get() = monster.description

    /** "HP 24 · Damage 5 · XP 3". */
    val factsText: String = "HP ${monster.hp} · Damage ${monster.damage} · XP ${monster.xp}"

    val spawnRows: List<MonsterSpawnRow> =
        monster.locations.mapIndexed { index, location -> MonsterSpawnRow(index, MonsterText.spawn(location)) }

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

    /** A spawn row's tap: nothing until the Cave Guide (S7) gives a row an action. */
    @Suppress("UNUSED_PARAMETER")
    fun openSpawn(row: MonsterSpawnRow) = Unit

    /** A drop chip's tap: its item. */
    fun openDrop(chip: MonsterDropChip) {
        openItem?.invoke(chip.itemId)
    }

    companion object {
        const val SPAWNS_TITLE: String = "Where it spawns"
        const val DROPS_TITLE: String = "Drops"

        /** The page for [monsterId] over [source]; null when the table lacks it. */
        fun of(monsterId: String, source: MonstersSource, scope: CoroutineScope): MonsterDetailModel? =
            source.monster(monsterId)?.let { MonsterDetailModel(it, source, scope) }

        /** "Slimes: 120 / 500 kills · 380 to go", as [snapshot] has it; null with no goal. */
        fun goalText(goal: EradicationGoalRow?, snapshot: MonstersSnapshot): String? {
            goal ?: return null
            val kills = snapshot.kills(goal.id)
            val stateText = KillGoalsModel.stateText(kills, goal.killTarget, snapshot.isClaimed(goal.id))
            return "${goal.name}: $kills / ${goal.killTarget} kills · $stateText"
        }

        fun state(monster: MonsterRow, goal: EradicationGoalRow?, snapshot: MonstersSnapshot): MonsterDetailState =
            MonsterDetailState(
                isLoaded = true,
                isNotReached = snapshot.reach.isNotReachedYet(monster),
                goalText = goalText(goal, snapshot),
            )
    }
}
