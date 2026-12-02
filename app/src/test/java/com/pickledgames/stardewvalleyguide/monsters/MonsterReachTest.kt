package com.pickledgames.stardewvalleyguide.monsters

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [MonsterReach] (ASV-301): ports of iOS `MonsterDetailViewModelTests`' "Not reached yet" cases
 * (`MonsterDetailViewModelTests.swift:93-126` at `034ccf35`) over iOS `MonstersFixtures`' monsters, reading the
 * deepest floor and Ginger Island from a Room in-memory [FarmStore] as the models will.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MonsterReachTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val farmDao = room.db.getFarmDao()
    private val preferences = context.getSharedPreferences("monster-reach-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))

    private fun reach(farmId: Long = farmA) = runBlocking { MonsterReach.observe(store, farmId).first() }

    private fun setDeepestFloor(floor: Int, farmId: Long = farmA) = runBlocking {
        store.setValue(farmId, MonsterReach.MINES_DOMAIN, MonsterReach.DEEPEST_FLOOR_ID, floor)
    }

    private fun setGingerIsland(on: Boolean) = runBlocking {
        val farm = store.farms().first().single { it.id == farmA }
        store.updateContext(farmA, farm.context.copy(gingerIslandUnlocked = on))
    }

    /** iOS `testNotReachedYetFollowsTheStoredDeepestFloorForAMinesOnlyMonster`. */
    @Test
    fun notReachedYetFollowsTheStoredDeepestFloor() {
        assertTrue("a new farm has reached no floor", reach().isNotReachedYet(SHADOW_BRUTE))
        setDeepestFloor(80)
        assertTrue("deepest 80 < floorMin 81", reach().isNotReachedYet(SHADOW_BRUTE))
        setDeepestFloor(81)
        assertFalse("deepest == floorMin is reached", reach().isNotReachedYet(SHADOW_BRUTE))
        setDeepestFloor(40)
        assertTrue("lowering the floor brings the badge back", reach().isNotReachedYet(SHADOW_BRUTE))
        setDeepestFloor(120)
        assertFalse(reach().isNotReachedYet(SHADOW_BRUTE))
        assertTrue("farm A's floor reached farm B", reach(farmB).isNotReachedYet(SHADOW_BRUTE))
    }

    /** iOS `testNotReachedYetForTheVolcanoFollowsGingerIslandBothWays`. */
    @Test
    fun volcanoFollowsGingerIslandBothWays() {
        setGingerIsland(false)
        assertTrue(reach().isNotReachedYet(MAGMA_SPRITE))
        setGingerIsland(true)
        assertFalse(reach().isNotReachedYet(MAGMA_SPRITE))
        assertTrue("farm A's island reached farm B", reach(farmB).isNotReachedYet(MAGMA_SPRITE))
        setGingerIsland(false)
        assertTrue(reach().isNotReachedYet(MAGMA_SPRITE))
    }

    /** iOS `testAMonsterWithAReachableAreaIsNeverBadged`; plus: Dangerous mode is not read, and no location is no badge. */
    @Test
    fun aMonsterWithAReachableAreaIsNeverBadged() {
        setGingerIsland(false)
        val fresh = reach()
        assertFalse("the Quarry Mine counts as reached", fresh.isNotReachedYet(BIG_SLIME))
        assertFalse("Skull Cavern is not modelled: reached", fresh.isNotReachedYet(SERPENT))
        assertFalse("Elsewhere is reached", fresh.isNotReachedYet(GREEN_SLIME))
        assertFalse("a monster with no location is never badged", fresh.isNotReachedYet(SERPENT.copy(locations = emptyList())))
        val dangerous = SHADOW_BRUTE.copy(locations = listOf(mines(81, 119, dangerous = true)))
        assertFalse(MonsterReach(deepestFloor = 81, gingerIslandUnlocked = false).isNotReachedYet(dangerous))
    }

    /**
     * ASV-301 review (e): one kept-open collector of [MonsterReach.observe] sees every change the store makes, the deepest
     * floor and the Ginger Island flag, without collecting again.
     */
    @Test
    fun observeEmitsAgainWhenTheStoreChanges() = runBlocking {
        val seen = java.util.concurrent.CopyOnWriteArrayList<MonsterReach>()
        val collector = room.scope().launch { MonsterReach.observe(store, farmA).collect { seen += it } }
        suspend fun awaitReach(expected: MonsterReach) = withTimeout(10_000) {
            while (seen.lastOrNull() != expected) delay(10)
        }
        awaitReach(MonsterReach(0, false))
        setDeepestFloor(81)
        awaitReach(MonsterReach(81, false))
        setGingerIsland(true)
        awaitReach(MonsterReach(81, true))
        setDeepestFloor(5, farmB)
        setDeepestFloor(40)
        awaitReach(MonsterReach(40, true))
        assertTrue("the collector stopped", collector.isActive)
        assertEquals(
            "farm B's floor reached farm A's collector, or a change was missed",
            listOf(MonsterReach(0, false), MonsterReach(81, false), MonsterReach(81, true), MonsterReach(40, true)),
            seen.toList(),
        )
        collector.cancel()
    }

    private companion object {
        fun mines(low: Int, high: Int, dangerous: Boolean = false) = MonsterLocation(MonsterArea.MINES, low, high, dangerous)

        fun area(area: MonsterArea) = MonsterLocation(area, null, null, false)

        fun monster(id: String, vararg locations: MonsterLocation) =
            MonsterRow(id, id, 1, 1, 1, 1, "", null, locations.toList(), emptyList())

        val GREEN_SLIME = monster("green-slime", mines(1, 120), area(MonsterArea.OTHER))
        val SHADOW_BRUTE = monster("shadow-brute", mines(81, 119))
        val MAGMA_SPRITE = monster("magma-sprite", area(MonsterArea.VOLCANO))
        val SERPENT = monster("serpent", area(MonsterArea.SKULL_CAVERN))
        val BIG_SLIME = monster("big-slime", mines(41, 79), area(MonsterArea.QUARRY_MINE))
    }
}
