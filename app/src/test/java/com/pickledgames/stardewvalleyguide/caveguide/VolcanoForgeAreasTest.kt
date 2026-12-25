package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-575: [VolcanoProgress], [ForgeBrowser] and [CaveSecretAreasChecklist]. Ports all 10 cases of iOS
 * `Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/VolcanoForgeAreasTests.swift` (at `034ccf35`) by name, over a
 * Room [FarmStore] (iOS's in-memory store switching farms becomes two farms' engines); the real tables are the bundled
 * `guidedata/` (iOS `PipelineGuideDataLoader`). The co-op case is Android's (DECISIONS A20).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class VolcanoForgeAreasTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("volcano-forge-areas-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm1 = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farm2 = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val tables by lazy { runBlocking { CaveAreaTables.of(GuideDataTestFiles.guideData()) } }

    private fun reached(volcano: VolcanoProgress) = runBlocking { volcano.reachedIds().first() }

    private fun rows(checklist: CaveSecretAreasChecklist, showCompleted: Boolean, sortAlphabetically: Boolean) =
        runBlocking { checklist.rows(showCompleted, sortAlphabetically).first() }

    // VolcanoProgressTests

    /** AC5: per farm, and "Forge reached" follows the forge floor's flag. */
    @Test
    fun floorFlagsPerFarmAndForgeReached() = runBlocking {
        val volcano = VolcanoProgress(CaveAreaFixtures.volcanoFloors(), CaveAreaFixtures.shop, store, farm1)
        assertEquals((1..10).toList(), volcano.floors.map { it.floor })
        val forge = volcano.forgeFloor!!
        assertEquals(10, forge.floor)
        assertEquals(5, volcano.dwarfShopFloor?.floor)
        assertEquals(CaveAreaFixtures.shop, volcano.dwarfShop)

        volcano.setReached(volcano.floors[2], true)
        assertEquals(listOf(3), volcano.reachedFloors(reached(volcano)))
        assertFalse(volcano.forgeReached(reached(volcano)))
        volcano.setReached(forge, true)
        assertTrue(volcano.forgeReached(reached(volcano)))
        assertTrue(
            "storage shape: the floor row's id",
            "volcano-10" in store.completedIds(farm1, CaveGuideDomains.VOLCANO).first(),
        )

        val onFarm2 = VolcanoProgress(CaveAreaFixtures.volcanoFloors(), CaveAreaFixtures.shop, store, farm2)
        assertEquals(emptyList<Int>(), onFarm2.reachedFloors(reached(onFarm2)))
        assertFalse(onFarm2.forgeReached(reached(onFarm2)))
        assertEquals(listOf(3, 10), volcano.reachedFloors(reached(volcano)))

        volcano.toggle(forge)
        assertFalse(volcano.forgeReached(reached(volcano)))

        DailyDomainRegistrations.registerAll()
        volcano.setReached(forge, true)
        store.advanceDay(farm1)
        assertTrue("volcano is not daily", volcano.forgeReached(reached(volcano)))
    }

    @Test
    fun forgeFloorComesFromTheData() = runBlocking {
        val moved = VolcanoProgress(CaveAreaFixtures.volcanoFloors(forge = 7), emptyList(), store, farm1)
        assertEquals(7, moved.forgeFloor?.floor)
        moved.setReached(moved.floors[6], true)
        assertTrue(moved.forgeReached(reached(moved)))

        val real = VolcanoProgress(tables.volcanoFloors, tables.volcanoDwarfShop, store, farm1)
        assertEquals("volcano-10", real.forgeFloor?.id)
        assertFalse(real.dwarfShop.isEmpty())
    }

    // ForgeBrowserTests

    /** AC6. */
    @Test
    fun filterByAppliesToReturnsOnlyMatches() {
        val browser = ForgeBrowser(CaveAreaFixtures.enchantments)
        assertEquals(listOf("efficient", "shaving", "swift"), browser.entries(appliesTo = ForgeTarget.AXE).map { it.id })
        assertEquals(listOf("artful", "bug-killer"), browser.entries(appliesTo = ForgeTarget.WEAPON).map { it.id })
        assertEquals(emptyList<String>(), browser.entries(appliesTo = ForgeTarget.PAN).map { it.id })
        assertEquals(CaveAreaFixtures.enchantments.size, browser.entries().size)
    }

    @Test
    fun filterOverRealTable() {
        val all = tables.forgeEnchantments
        val browser = ForgeBrowser(all)
        for (target in ForgeTarget.entries) {
            val ids = browser.entries(appliesTo = target).map { it.id }.toSet()
            assertEquals("$target", all.filter { target in it.appliesTo }.map { it.id }.toSet(), ids)
        }
        assertFalse(browser.entries(appliesTo = ForgeTarget.WEAPON).isEmpty())
    }

    @Test
    fun searchAndCostLines() {
        val browser = ForgeBrowser(CaveAreaFixtures.enchantments) { if (it == "(O)74") "Prismatic Shard" else null }
        assertEquals(listOf("bug-killer"), browser.entries(search = "  bug ").map { it.id })
        assertEquals(listOf("swift"), browser.entries(appliesTo = ForgeTarget.AXE, search = "SW").map { it.id })
        assertEquals(emptyList<String>(), browser.entries(appliesTo = ForgeTarget.WEAPON, search = "sw").map { it.id })
        val lines = browser.entries.first().costLines
        assertEquals("unnamed items fall back to the id", listOf("Prismatic Shard", "(O)848"), lines.map { it.name })
        assertEquals(listOf(1, 20), lines.map { it.quantity })
    }

    /** Review fix V6: search folds diacritics (and case) on the name. */
    @Test
    fun searchIsDiacriticInsensitive() {
        val browser = ForgeBrowser(
            listOf(
                CaveAreaFixtures.enchantment("eclair", listOf(ForgeTarget.WEAPON), name = "Éclair"),
                CaveAreaFixtures.enchantment("plain", listOf(ForgeTarget.WEAPON), name = "Plain"),
            ),
        )
        assertEquals(listOf("eclair"), browser.entries(search = "e").map { it.id })
        assertEquals(listOf("eclair"), browser.entries(search = "ÉCL").map { it.id })
        assertEquals(listOf("eclair"), browser.entries(search = "écl").map { it.id })
    }

    /** Review fix N1: the name order is case-insensitive, id breaks ties. */
    @Test
    fun nameOrderIsCaseInsensitive() {
        val browser = ForgeBrowser(
            listOf(
                CaveAreaFixtures.enchantment("z-upper", listOf(ForgeTarget.AXE), name = "Zeal"),
                CaveAreaFixtures.enchantment("b-lower", listOf(ForgeTarget.AXE), name = "bravo"),
                CaveAreaFixtures.enchantment("a-upper", listOf(ForgeTarget.AXE), name = "Alpha"),
                CaveAreaFixtures.enchantment("c-same-2", listOf(ForgeTarget.AXE), name = "charlie"),
                CaveAreaFixtures.enchantment("c-same-1", listOf(ForgeTarget.AXE), name = "Charlie"),
            ),
        )
        assertEquals(listOf("a-upper", "b-lower", "c-same-1", "c-same-2", "z-upper"), browser.entries.map { it.id })
        assertEquals(browser.entries.map { it.id }, browser.entries(appliesTo = ForgeTarget.AXE).map { it.id })
    }

    // CaveSecretAreasChecklistTests

    /** AC7: hide-completed and both sort modes. */
    @Test
    fun hideCompletedAndSortModes() = runBlocking {
        val checklist = CaveSecretAreasChecklist(CaveAreaFixtures.areas, store, farm1)
        assertEquals(
            listOf("quarry-mine", "sewers", "mutant-bug-lair", "volcano-dungeon"),
            rows(checklist, showCompleted = true, sortAlphabetically = false).map { it.id },
        )
        assertEquals(
            listOf("mutant-bug-lair", "quarry-mine", "sewers", "volcano-dungeon"),
            rows(checklist, showCompleted = true, sortAlphabetically = true).map { it.id },
        )

        val sewers = CaveAreaFixtures.areas[0]
        checklist.setCompleted(sewers, true)
        assertTrue(
            "storage shape: the area row's id",
            "sewers" in store.completedIds(farm1, CaveGuideDomains.CAVE_AREAS).first(),
        )
        assertEquals(
            listOf("sewers"),
            rows(checklist, showCompleted = true, sortAlphabetically = false).filter { it.isCompleted }.map { it.id },
        )
        assertEquals(
            listOf("quarry-mine", "mutant-bug-lair", "volcano-dungeon"),
            rows(checklist, showCompleted = false, sortAlphabetically = false).map { it.id },
        )
        assertEquals(
            listOf("mutant-bug-lair", "quarry-mine", "volcano-dungeon"),
            rows(checklist, showCompleted = false, sortAlphabetically = true).map { it.id },
        )

        val onFarm2 = CaveSecretAreasChecklist(CaveAreaFixtures.areas, store, farm2)
        assertEquals("per farm", 4, rows(onFarm2, showCompleted = false, sortAlphabetically = false).size)
        checklist.toggle(sewers)
        assertFalse(sewers.id in checklist.completedIds().first())
    }

    /** Review fix V9: A–Z ignores case; the same name in two cases ties on id. */
    @Test
    fun alphabeticalIsCaseInsensitive() {
        val areas = listOf(
            CaveAreaFixtures.area("d", "delta", order = 1),
            CaveAreaFixtures.area("b", "Bravo", order = 2),
            CaveAreaFixtures.area("c", "charlie", order = 3),
            CaveAreaFixtures.area("a", "Alpha", order = 4),
            CaveAreaFixtures.area("e", "Delta", order = 5),
        )
        val checklist = CaveSecretAreasChecklist(areas, store, farm1)
        assertEquals(
            listOf("a", "b", "c", "d", "e"),
            rows(checklist, showCompleted = true, sortAlphabetically = true).map { it.id },
        )
    }

    /** ASV-690: the secret areas' A–Z is [CaveNameOrder]: spaces and hyphens count, as on iOS. */
    @Test
    fun alphabeticalCountsSpacesAndPunctuation() {
        val areas = listOf("Sewerage", "Sewer-Pipe", "Sewer Grate", "Séwer").mapIndexed { index, name ->
            CaveAreaFixtures.area("area-$index", name, order = index + 1)
        }
        val checklist = CaveSecretAreasChecklist(areas, store, farm1)
        assertEquals(
            listOf("Séwer", "Sewer Grate", "Sewer-Pipe", "Sewerage"),
            rows(checklist, showCompleted = true, sortAlphabetically = true).map { it.area.name },
        )
    }

    @Test
    fun realAreasInGameOrder() {
        val real = CaveSecretAreasChecklist(tables.caveSecretAreas, store, farm1)
        val rows = rows(real, showCompleted = true, sortAlphabetically = false)
        assertFalse(rows.isEmpty())
        assertEquals(rows.map { it.area.inGameOrder }.sorted(), rows.map { it.area.inGameOrder })
        assertEquals("quarry-mine", rows.first().id)

        // Android's addition (review N1 of #353): the shipped A–Z is by name, which an id sort would not give.
        assertEquals(
            listOf(
                "Dangerous Mines", "Dangerous Skull Cavern", "Mutant Bug Lair", "Quarry Mine", "Skull Cavern",
                "The Sewers", "Volcano Dungeon",
            ),
            rows(real, showCompleted = true, sortAlphabetically = true).map { it.area.name },
        )
    }

    // Android's (DECISIONS A20)

    /**
     * Both domains are shared: with the farmhand Sam viewed, a floor and an area written at once land under the host
     * (`playerId ""`), and the host reads them.
     */
    @Test
    fun writesAfterASwitchToAFarmhandLandOnTheFarm() = runBlocking {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam = coop.addPlayer(farm1, "Sam")
        val viewer = ChecklistPlayer(coop)
        val volcano = VolcanoProgress(CaveAreaFixtures.volcanoFloors(), emptyList(), store, farm1, viewer)
        val checklist = CaveSecretAreasChecklist(CaveAreaFixtures.areas, store, farm1, viewer)
        assertTrue(coop.setViewedPlayer(farm1, sam.id))

        volcano.toggle(volcano.floors[4])
        checklist.toggle(CaveAreaFixtures.areas[0])

        val rows = room.db.getTrackerProgressDao().allRows(farm1)
            .filter { it.domain == CaveGuideDomains.VOLCANO || it.domain == CaveGuideDomains.CAVE_AREAS }
        assertEquals(
            setOf(
                Triple(CaveGuideDomains.VOLCANO, "volcano-5", ProgressScope.HOST),
                Triple(CaveGuideDomains.CAVE_AREAS, "sewers", ProgressScope.HOST),
            ),
            rows.filter { it.completed }.map { Triple(it.domain, it.entityId, it.playerId) }.toSet(),
        )
        val host = VolcanoProgress(CaveAreaFixtures.volcanoFloors(), emptyList(), store, farm1)
        assertEquals("the host reads it", listOf(5), host.reachedFloors(reached(host)))
    }
}
