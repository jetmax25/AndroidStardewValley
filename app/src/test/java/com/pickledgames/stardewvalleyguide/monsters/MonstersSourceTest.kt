package com.pickledgames.stardewvalleyguide.monsters

import android.app.Application
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * [MonstersSource] (ASV-302): one [EradicationProgress] per farm id, a farm switch, and a failed table load; a farm
 * switch never mixes two farms in one snapshot (ASV-304).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MonstersSourceTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = MonstersTestBed(room, "monsters-source-test")

    @After
    fun clear() = bed.clear()

    private fun MonstersSource.awaitProgress(farmId: Long): EradicationProgress = runBlocking {
        withTimeout(10_000) { progress.first { it != null && isOn(it, farmId) }!! }
    }

    /** Which farm [progress] writes: it reads that farm's marker count. */
    private suspend fun isOn(progress: EradicationProgress, farmId: Long): Boolean =
        progress.currentKills(MARKER) == marker(farmId)

    private fun marker(farmId: Long) = if (farmId == bed.farmA) 1 else 2

    /**
     * ASV-301 review (b): a day change (another emission of the same current farm) keeps the farm's one
     * [EradicationProgress], so its lock keeps serializing every write; only a farm switch makes a new one.
     */
    @Test
    fun oneProgressPerFarmIdAcrossADayChange() = runBlocking {
        bed.store.setValue(bed.farmA, EradicationProgress.DOMAIN, MARKER, marker(bed.farmA))
        bed.store.setValue(bed.farmB, EradicationProgress.DOMAIN, MARKER, marker(bed.farmB))
        val source = bed.source()
        val seen = java.util.concurrent.CopyOnWriteArrayList<EradicationProgress>()
        bed.scope.launch { source.progress.collect { it?.let(seen::add) } }
        val first = source.awaitProgress(bed.farmA)

        val dayBefore = bed.store.currentFarm().first()!!.context.day
        bed.store.advanceDay(bed.farmA)
        withTimeout(10_000) { bed.store.currentFarm().first { it!!.context.day != dayBefore } }
        bed.setGingerIsland(true)
        withTimeout(10_000) { bed.store.currentFarm().first { it!!.context.gingerIslandUnlocked } }
        // The reach (read through the same farm id) has taken the edit, so the farm emissions have gone through.
        withTimeout(10_000) { source.snapshots().first { it.reach.gingerIslandUnlocked } }
        assertEquals("a day change or context edit made a new EradicationProgress", listOf(first), seen.distinct())
        assertSame(first, source.progress.first())

        bed.switchFarm(bed.farmB)
        val second = source.awaitProgress(bed.farmB)
        assertNotSame("a farm switch kept farm A's progress", first, second)
        source.write { it.step("slimes", 3) }
        assertEquals("the write missed farm B", 3, EradicationProgress(bed.store, bed.farmB).currentKills("slimes"))
        assertEquals(0, EradicationProgress(bed.store, bed.farmA).currentKills("slimes"))
    }

    /**
     * ASV-304, amendment (a) of the #168 / #178 reviews: a farm switch never draws farm B's goal line beside farm A's
     * reach (or A's line beside B's reach). Deterministic: Room's one thread is held while the farm id switches, so
     * farm B's kills cannot answer before its reach (a plain value here), and every snapshot is recorded (an
     * unconfined collector). With the reach switched apart from the kills, the switch emits (A's kills, B's reach)
     * at once and this fails; with all three in one switch, nothing is emitted until B's kills answer.
     */
    @Test
    fun aFarmSwitchNeverMixesTwoFarms() = runBlocking {
        bed.store.setValue(bed.farmA, EradicationProgress.DOMAIN, SLIMES, 1)
        bed.store.setValue(bed.farmB, EradicationProgress.DOMAIN, SLIMES, 2)
        val reachA = MonsterReach(deepestFloor = 0, gingerIslandUnlocked = false)
        val reachB = MonsterReach(deepestFloor = 120, gingerIslandUnlocked = true)
        val farmId = MutableStateFlow<Long?>(bed.farmA)
        val source = MonstersSource(
            monsters = MonstersFixtures.MONSTERS,
            goals = MonstersFixtures.GOALS,
            farmId = farmId,
            progressFor = { id, player -> EradicationProgress(bed.store, id, player) },
            reachFor = { id -> MutableStateFlow(if (id == bed.farmA) reachA else reachB) },
            scope = bed.scope,
        )
        val seen = CopyOnWriteArrayList<MonstersSnapshot>()
        bed.scope.launch { source.snapshots().collect { seen += it } }
        withTimeout(10_000) { source.snapshots().first { it.kills(SLIMES) == 1 } }

        val holding = CountDownLatch(1)
        val letGo = CountDownLatch(1)
        bed.scope.launch(room.io) {
            holding.countDown()
            letGo.await(10, TimeUnit.SECONDS)
        }
        try {
            check(holding.await(10, TimeUnit.SECONDS)) { "Room's thread was never held" }
            farmId.value = bed.farmB
        } finally {
            letGo.countDown()
        }
        withTimeout(10_000) { source.snapshots().first { it.kills(SLIMES) == 2 } }

        val farms = seen.map { it.kills(SLIMES) to it.reach }.distinct()
        assertEquals("a snapshot mixed two farms", listOf(1 to reachA, 2 to reachB), farms)
    }

    @Test
    fun aFailedTableLoadThrows() {
        val broken = GuideData(GuideDataSource { path ->
            if (path == "Monsters.json") throw IOException("no monsters") else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val failed = runCatching { runBlocking { MonstersSource.load(broken, bed.store, bed.scope) } }
        assertTrue(failed.exceptionOrNull().toString(), failed.isFailure)
        val loaded = runBlocking { MonstersSource.load(GuideDataTestFiles.guideData(), bed.store, bed.scope) }
        assertEquals(52, loaded.monsters.size)
        assertEquals("Slime Charmer Ring", loaded.itemName("(O)520"))
        assertEquals("an unknown item shows its id", "(O)nope", loaded.itemName("(O)nope"))
    }

    private companion object {
        const val MARKER = "marker"
        const val SLIMES = "slimes"
    }
}
