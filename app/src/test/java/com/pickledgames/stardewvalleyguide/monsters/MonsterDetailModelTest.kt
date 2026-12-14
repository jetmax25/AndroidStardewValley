package com.pickledgames.stardewvalleyguide.monsters

import android.app.Application
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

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
    fun clear() {
        bed.clear()
        modelThread.shutdown()
    }

    /** The thread one model's state runs on, apart from Room's ([detailFactsAndGoalProgress]). */
    private val modelThread = Executors.newSingleThreadExecutor()

    private val floorsShown = mutableListOf<String>()

    private fun detail(
        id: String,
        source: MonstersSource = bed.source(),
        scope: CoroutineScope = bed.scope,
        showCaveFloor: ((String, Int) -> Unit)? = null,
    ) = MonsterDetailModel.of(id, source, scope, showCaveFloor)!!.apply { openItem = { opened += it } }

    /** A host that records each floor it is asked to open (iOS `MonstersTestBed.floorsShown`, "mines 31"). */
    private fun floors(id: String) = detail(id, showCaveFloor = { area, floor -> floorsShown += "$area $floor" })

    private fun MonsterDetailModel.awaitState(predicate: (MonsterDetailState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    /**
     * iOS `testOnlyMinesSpawnRowsCallShowCaveFloorWithTheirAreaAndFloor` (`MonsterDetailViewModelTests.swift:24`): bat's
     * two rows each call `mines 31`; green slime's rows are "The Mines · Floors 1–120" with "Open floor 1" and "Elsewhere"
     * with none, and only the first calls; magma sprite and serpent have no floor and call nothing.
     */
    @Test
    fun onlyMinesSpawnRowsCallShowCaveFloorWithTheirAreaAndFloor() {
        val bat = floors("bat")
        assertEquals(listOf("The Mines · Floors 31–39", "The Mines · Floors 31–39 · Dangerous"), bat.spawnRows.map { it.title })
        bat.spawnRows.forEach(bat::openSpawn)
        assertEquals(listOf("mines 31", "mines 31"), floorsShown)

        floorsShown.clear()
        val slime = floors("green-slime")
        assertEquals(listOf("The Mines · Floors 1–120", "Elsewhere"), slime.spawnRows.map { it.title })
        assertEquals(listOf("Open floor 1", null), slime.spawnRows.map { it.actionName })
        slime.spawnRows.forEach(slime::openSpawn)
        assertEquals("the area-only row called showCaveFloor", listOf("mines 1"), floorsShown)

        floorsShown.clear()
        for (id in listOf("magma-sprite", "serpent")) {
            val monster = floors(id)
            assertEquals(id, listOf<Int?>(null), monster.spawnRows.map { it.floor })
            monster.spawnRows.forEach(monster::openSpawn)
        }
        assertEquals(listOf("Volcano Dungeon"), floors("magma-sprite").spawnRows.map { it.title })
        assertEquals(listOf("Skull Cavern"), floors("serpent").spawnRows.map { it.title })
        assertEquals("a Volcano or Skull Cavern row called showCaveFloor", emptyList<String>(), floorsShown)

        // Android's addition: a non-Mines location that carries floors (the shipped table has none) still opens nothing.
        val odd = MonstersFixtures.MONSTERS[3].copy(
            id = "odd",
            locations = listOf(MonsterLocation(MonsterArea.VOLCANO, 5, 9, false), MonsterLocation(MonsterArea.SKULL_CAVERN, 3, 4, false)),
        )
        val deepOdd = detail(
            "odd", bed.source(monsters = MonstersFixtures.MONSTERS + odd),
            showCaveFloor = { area, floor -> floorsShown += "$area $floor" },
        )
        assertEquals(listOf<Int?>(null, null), deepOdd.spawnRows.map { it.floor })
        deepOdd.spawnRows.forEach(deepOdd::openSpawn)
        assertEquals(emptyList<String>(), floorsShown)
    }

    /**
     * iOS `testWithoutShowCaveFloorNoSpawnRowTakesATap` (`MonsterDetailViewModelTests.swift:48`: a model built without
     * `showCaveFloor`), with the spawn titles of `testOnlyMinesSpawnRowsCallShowCaveFloorWithTheirAreaAndFloor`.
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
        // The model's state runs on its own thread, so each state it sets resumes the recorder below at once (an
        // unconfined collector resumed from Room's unconfined chain would be queued, and see only the last of two).
        val modelScope = room.scope(modelThread.asCoroutineDispatcher())
        val slime = detail("green-slime", scope = modelScope)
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
        // Every line the page shows across the switch, recorded by a collector kept open (ASV-445, review of #168): a
        // conflated `first {}` could miss a mixed line that lasted one frame.
        val lines = CopyOnWriteArrayList<String?>()
        val recorder = room.scope().launch { slime.state.collect { if (it.isLoaded) lines += it.goalText } }
        bed.switchFarm(bed.farmB)
        // Farm B's line, and before it no line mixing farm B's kills with farm A's claim (they switch together).
        slime.awaitState { it.goalText == "Slimes: 0 / 500 kills · 500 to go" }
        // The recorder collects on its own thread: wait until it has recorded farm B's line too, or cancelling it now
        // could drop that line and fail the list below (ASV-413, review of #228).
        runBlocking {
            withTimeout(5_000) { while ("Slimes: 0 / 500 kills · 500 to go" !in lines) delay(10) }
        }
        recorder.cancel()
        modelScope.cancel()
        assertFalse("a line mixed farm B's kills with farm A's claim: $lines", "Slimes: 0 / 500 kills · Reward claimed" in lines)
        assertEquals(
            "the page's lines across the switch",
            listOf("Slimes: 500 / 500 kills · Reward claimed", "Slimes: 0 / 500 kills · 500 to go"),
            lines.distinct(),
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
