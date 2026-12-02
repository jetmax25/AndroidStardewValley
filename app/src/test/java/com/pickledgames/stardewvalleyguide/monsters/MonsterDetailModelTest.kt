package com.pickledgames.stardewvalleyguide.monsters

import android.app.Application
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [MonsterDetailModel] (ASV-302) over [MonstersFixtures] and a Room in-memory store, plus the shipped tables where a
 * figure is the content's: ports of iOS `MonsterDetailViewModelTests` (`MonsterDetailViewModelTests.swift` at
 * `034ccf35`), named per test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MonsterDetailModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = MonstersTestBed(room, "monster-detail-model-test")
    private val opened = mutableListOf<String>()

    @After
    fun clear() = bed.clear()

    private fun detail(id: String, source: MonstersSource = bed.source()) =
        MonsterDetailModel.of(id, source, bed.scope)!!.apply { openItem = { opened += it } }

    private fun MonsterDetailModel.awaitState(predicate: (MonsterDetailState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    /**
     * iOS `testWithoutShowCaveFloorNoSpawnRowTakesATap` (the host passes no `showCaveFloor` until the Cave Guide, S7),
     * with the spawn titles of `testOnlyMinesSpawnRowsCallShowCaveFloorWithTheirAreaAndFloor`.
     */
    @Test
    fun withoutShowCaveFloorNoTap() {
        val bat = detail("bat")
        assertEquals(listOf("The Mines · Floors 31–39", "The Mines · Floors 31–39 · Dangerous"), bat.spawnRows.map { it.title })
        assertEquals(listOf(null, null), bat.spawnRows.map { it.actionName })
        bat.spawnRows.forEach(bat::openSpawn)
        assertEquals("a spawn row opened something", emptyList<String>(), opened)
        assertEquals(listOf("The Mines · Floors 1–120", "Elsewhere"), detail("green-slime").spawnRows.map { it.title })
        assertEquals(listOf("Volcano Dungeon"), detail("magma-sprite").spawnRows.map { it.title })
        assertEquals(listOf("Skull Cavern"), detail("serpent").spawnRows.map { it.title })
        val every = MonstersFixtures.MONSTERS.flatMap { detail(it.id).spawnRows }
        assertTrue("no spawn row has an action", every.all { it.actionName == null })
    }

    /** iOS `testDropChipsCallOpenItemWithTheirItemsAndConditionalOnesCarryTheirNote`. */
    @Test
    fun dropChipsOpenItem() {
        val slime = detail("green-slime")
        assertEquals(listOf("Slime 80%", "Ectoplasm 9.5%"), slime.dropChips.map { it.title })
        assertEquals(listOf(null, "Only while the quest \"A Curious Substance\" is active"), slime.dropChips.map { it.note })
        assertEquals(listOf("Open Slime", "Open Ectoplasm"), slime.dropChips.map { it.actionName })
        slime.dropChips.forEach(slime::openDrop)
        assertEquals(listOf(MonstersFixtures.SLIME, MonstersFixtures.ECTOPLASM), opened)
        val noChance = MonstersFixtures.MONSTERS[1].copy(id = "x", drops = listOf(MonsterDrop(MonstersFixtures.BAT_WING, null)))
        val source = bed.source(monsters = MonstersFixtures.MONSTERS + noChance)
        assertEquals("no chance, no figure", listOf("Bat Wing"), detail("x", source).dropChips.map { it.title })
    }

    /** iOS `testTheShippedConditionalDropsShowTheirNotes`: Haunted Skull's season and exclusive-group notes. */
    @Test
    fun shippedConditionalDropsShowNotes() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val tables = MonstersTables(guideData)
        val items = guideData.itemGraph()
        val monsters = tables.monsters()
        val source = bed.source(monsters, tables.eradicationGoals()) { id -> items.item(id)?.name }
        val skull = detail("haunted-skull", source)
        val notes = skull.dropChips.mapNotNull { it.note }
        assertTrue(notes.toString(), "Only in winter" in notes)
        assertTrue(notes.toString(), "Only once the Vault bundles are complete" in notes)
        assertEquals(
            monsters.single { it.id == "haunted-skull" }.drops.count { it.condition != null },
            skull.dropChips.count { it.note != null },
        )
        assertTrue("an item id reached the screen", skull.dropChips.none { it.name.startsWith("(") })
    }

    /** iOS `testTheDetailShowsItsFactsAndItsGoalsProgress`: the kept-open state follows the store. */
    @Test
    fun detailFactsAndGoalProgress() = runBlocking {
        val slime = detail("green-slime")
        assertEquals("HP 24 · Damage 5 · XP 3", slime.factsText)
        assertEquals("A bouncing blob.", slime.description)
        assertEquals("Slimes: 0 / 500 kills · 500 to go", slime.awaitState().goalText)
        EradicationProgress(bed.store, bed.farmA).setKills("slimes", 500)
        assertEquals(
            "Slimes: 500 / 500 kills · Reward ready at the Guild",
            slime.awaitState { it.goalText?.contains("Guild") == true }.goalText,
        )
        EradicationProgress(bed.store, bed.farmA).toggleClaimed("slimes")
        assertEquals(
            "Slimes: 500 / 500 kills · Reward claimed",
            slime.awaitState { it.goalText?.endsWith("claimed") == true }.goalText,
        )
        bed.switchFarm(bed.farmB)
        // The first farm-B line: farm B's kills never show with farm A's claim (they switch together).
        assertEquals(
            "Slimes: 0 / 500 kills · 500 to go",
            slime.awaitState { it.goalText?.startsWith("Slimes: 0 ") == true }.goalText,
        )
        assertNull("a monster with no goal shows none", detail("magma-sprite").awaitState().goalText)
        assertNull(MonsterDetailModel.of("nope", bed.source(), bed.scope))
    }

    /** iOS `testNotReachedYetFollowsTheStoredDeepestFloorForAMinesOnlyMonster`, through the page. */
    @Test
    fun notReachedYetFollowsTheStoredDeepestFloor() {
        val brute = detail("shadow-brute")
        assertTrue("a new farm has reached no floor", brute.awaitState().isNotReached)
        bed.setDeepestFloor(80)
        bed.setDeepestFloor(81)
        assertFalse("deepest == floorMin is reached", brute.awaitState { !it.isNotReached }.isNotReached)
        bed.setDeepestFloor(40)
        assertTrue("lowering the floor brings the badge back", brute.awaitState { it.isNotReached }.isNotReached)
        bed.setDeepestFloor(120)
        brute.awaitState { !it.isNotReached }
        bed.switchFarm(bed.farmB)
        assertTrue("farm A's floor reached farm B", brute.awaitState { it.isNotReached }.isNotReached)
    }

    /** iOS `testNotReachedYetForTheVolcanoFollowsGingerIslandBothWays`, through the page. */
    @Test
    fun volcanoFollowsGingerIslandBothWays() {
        val sprite = detail("magma-sprite")
        assertTrue(sprite.awaitState().isNotReached)
        bed.setGingerIsland(true)
        assertFalse(sprite.awaitState { !it.isNotReached }.isNotReached)
        bed.setGingerIsland(false)
        assertTrue(sprite.awaitState { it.isNotReached }.isNotReached)
    }
}
