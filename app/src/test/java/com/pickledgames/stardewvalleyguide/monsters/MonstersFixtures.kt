package com.pickledgames.stardewvalleyguide.monsters

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * iOS `MonstersFixtures` (`Packages/MonstersFeature/Tests/MonstersFeatureTests/MonstersFixtures.swift` at `034ccf35`):
 * small tables with one of each case the screens treat differently.
 */
internal object MonstersFixtures {
    const val SLIME = "(O)766"
    const val ECTOPLASM = "(O)875"
    const val RING = "(O)520"
    const val MUSK = "(O)879"
    const val BAT_WING = "(O)767"

    val NAMES = mapOf(
        SLIME to "Slime", ECTOPLASM to "Ectoplasm", RING to "Slime Charmer Ring", MUSK to "Monster Musk",
        BAT_WING to "Bat Wing",
    )

    fun mines(low: Int, high: Int, dangerous: Boolean = false) = MonsterLocation(MonsterArea.MINES, low, high, dangerous)

    fun area(area: MonsterArea) = MonsterLocation(area, null, null, false)

    val MONSTERS = listOf(
        MonsterRow(
            "green-slime", "Green Slime", 1, 24, 5, 3, "A bouncing blob.", "slimes",
            listOf(mines(1, 120), area(MonsterArea.OTHER)),
            listOf(
                MonsterDrop(SLIME, 80.0),
                MonsterDrop(
                    ECTOPLASM, 9.5, MonsterDropCondition.QUEST,
                    "Only while the quest \"A Curious Substance\" is active",
                ),
            ),
        ),
        MonsterRow(
            "bat", "Bat", 2, 24, 6, 3, "Flaps.", "bats",
            listOf(mines(31, 39), mines(31, 39, dangerous = true)), listOf(MonsterDrop(BAT_WING, 94.0)),
        ),
        MonsterRow("shadow-brute", "Shadow Brute", 3, 160, 18, 15, "Dark.", "void-spirits", listOf(mines(81, 119)), emptyList()),
        MonsterRow("magma-sprite", "Magma Sprite", 4, 150, 15, 10, "Hot.", null, listOf(area(MonsterArea.VOLCANO)), emptyList()),
        MonsterRow("serpent", "Serpent", 5, 150, 23, 20, "Long.", "serpents", listOf(area(MonsterArea.SKULL_CAVERN)), emptyList()),
        MonsterRow(
            "big-slime", "Big Slime", 6, 80, 9, 8, "Big.", "slimes",
            listOf(mines(41, 79), area(MonsterArea.QUARRY_MINE)), emptyList(),
        ),
    )

    val GOALS = listOf(
        EradicationGoalRow("slimes", "Slimes", 1, listOf("green-slime", "big-slime"), 500, EradicationReward.Item(RING, 1)),
        EradicationGoalRow("bats", "Bats", 3, listOf("bat"), 200, EradicationReward.Item(MUSK, 2)),
        EradicationGoalRow("void-spirits", "Void Spirits", 2, listOf("shadow-brute"), 150, EradicationReward.Text("Marlon's phone number")),
    )
}

/**
 * iOS `MonstersTestBed`: a Room in-memory [FarmStore] with farms A and B (A current), the device-wide choices, and one
 * [MonstersSource] per call over the current farm, as the screen group's holder builds it.
 */
internal class MonstersTestBed(private val room: RoomTestDb, name: String) {
    private val context: Context = ApplicationProvider.getApplicationContext()
    val preferences = context.getSharedPreferences("$name-farms", Context.MODE_PRIVATE)
    val optionsPreferences = context.getSharedPreferences("$name-options", Context.MODE_PRIVATE)
    val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmDao = room.db.getFarmDao()
    val trackerDao = room.db.getTrackerProgressDao()
    val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    val scope = room.scope()

    init {
        switchFarm(farmA)
    }

    fun source(
        monsters: List<MonsterRow> = MonstersFixtures.MONSTERS,
        goals: List<EradicationGoalRow> = MonstersFixtures.GOALS,
        names: (String) -> String? = MonstersFixtures.NAMES::get,
    ) = MonstersSource.forCurrentFarm(monsters, goals, store, scope, names)

    /** The farm switch the app makes. */
    fun switchFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    fun setDeepestFloor(floor: Int, farmId: Long = farmA) = runBlocking {
        store.setValue(farmId, MonsterReach.MINES_DOMAIN, MonsterReach.DEEPEST_FLOOR_ID, floor)
    }

    fun setGingerIsland(on: Boolean, farmId: Long = farmA) = runBlocking {
        val farm = store.farms().first().single { it.id == farmId }
        store.updateContext(farmId, farm.context.copy(gingerIslandUnlocked = on))
    }

    fun clear() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }
}

/** Picks a menu choice by its title, whatever its section (iOS `select(_:in:)`). */
internal fun select(title: String, menu: ListDisplayOptionsMenu) {
    val choice = menu.sections.flatMap { it.choices }.firstOrNull { it.title == title }
    checkNotNull(choice) { "no $title choice" }.select()
}

/** The first value of this state that [predicate] accepts, waiting up to 10 s (Room answers on its own thread). */
internal fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S =
    runBlocking { withTimeout(10_000) { first(predicate) } }
