package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.monsters.MonsterDrop
import com.pickledgames.stardewvalleyguide.monsters.MonsterDropCondition
import com.pickledgames.stardewvalleyguide.monsters.MonsterRow
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [MinesResourceIndex] (ASV-566): iOS `MinesResourceIndexTests`
 * (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesResourceIndexTests.swift` at `034ccf35`), all 11 cases,
 * the real-table cases over the bundled `guidedata/` as iOS reads the generated JSON.
 */
class MinesResourceIndexTest {

    private val goldOre = "(O)384"

    private class RealTables(val floors: List<MineFloor>, val monsters: List<MonsterRow>, val items: List<ItemRow>)

    private fun realTables(): RealTables = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        RealTables(
            MinesTables.of(guideData).floors,
            MonstersTables(guideData).monsters(),
            guideData.itemGraph().allItems,
        )
    }

    private fun monster(id: String, drops: List<MonsterDrop>, name: String = id): MonsterRow = MonsterRow(
        id = id, name = name, inGameOrder = 0, hp = 1, damage = 1, xp = 1, description = "",
        eradicationGroupId = null, locations = emptyList(), drops = drops,
    )

    private fun item(id: String, name: String): ItemRow = ItemRow(
        id = id, name = name, category = null, spriteKey = null,
        sellPrices = QualityPrices(base = null, silver = null, gold = null, iridium = null),
        sources = emptyList(), aliases = emptyList(),
    )

    private fun MineFloor.emptied(): MineFloor = copy(
        ores = emptyList(), gems = emptyList(), geodes = emptyList(), forage = emptyList(), monsterIds = emptyList(),
        dangerousMonsterIds = emptyList(), possibleSpecialFloors = emptyList(), treasure = null, note = null,
    )

    // Gold Ore on the real tables (AC6)

    /**
     * Reads the first gold floor and the gold-dropping monsters from the shipped data rather than hard-coding them, so
     * the test follows the tables if they change.
     */
    @Test
    fun goldOreOnTheRealTables() {
        val tables = realTables()
        val floors = tables.floors
        val monsters = tables.monsters
        assertFalse(floors.isEmpty())
        assertFalse(monsters.isEmpty())
        val index = MinesResourceIndex(floors, monsters, items = tables.items)

        val firstGoldFloor = floors.filter { goldOre in it.ores }.minOfOrNull { it.floor }
        assertNotNull("a first gold floor is recorded", firstGoldFloor)
        firstGoldFloor!!
        val hits = index.find(goldOre, deepestFloor = 0)
        val ore = hits.firstOrNull { it.hit.kind == MinesResourceIndex.Kind.ORE_NODE }
        assertNotNull(ore)
        assertEquals(firstGoldFloor, ore!!.hit.lowestFloor)
        assertEquals("sorted by lowest floor", hits.map { it.hit.lowestFloor }.sorted(), hits.map { it.hit.lowestFloor })

        val droppingIds = monsters.filter { m -> m.drops.any { it.itemId == goldOre } }.map { it.id }.toSet()
        val metOnAFloor = droppingIds.filter { id -> floors.any { id in it.monsterIds } }.toSet()
        val dropHits = hits.filter { it.hit.kind == MinesResourceIndex.Kind.MONSTER_DROP }
        if (metOnAFloor.isEmpty()) {
            assertEquals(0, dropHits.size)
        } else {
            assertTrue(dropHits.size >= 1)
            assertEquals(metOnAFloor, dropHits.mapNotNull { it.hit.monsterId }.toSet())
            for (drop in dropHits) {
                val monsterFloors = floors.filter { (drop.hit.monsterId ?: "") in it.monsterIds }.map { it.floor }.toSet()
                assertEquals(monsterFloors, drop.hit.floorRanges.flatMap { it.toList() }.toSet())
            }
        }

        val before = index.find(goldOre, firstGoldFloor - 1).firstOrNull { it.hit.kind == MinesResourceIndex.Kind.ORE_NODE }
        val at = index.find(goldOre, firstGoldFloor).firstOrNull { it.hit.kind == MinesResourceIndex.Kind.ORE_NODE }
        assertEquals(false, before?.reachableNow)
        assertEquals(true, at?.reachableNow)
        assertEquals(index.elevatorStops.lastOrNull { it <= firstGoldFloor }, at?.nearestElevator)

        assertTrue(index.searchItems("gold ore").any { it.id == goldOre })
    }

    // Conditional drops (iOS SVG-494)

    /** Ghosts spawn on Mines floors 51+, so Ectoplasm is a Mines hit; it drops only during "A Curious Substance". */
    @Test
    fun ectoplasmOnAGhostFloorCarriesTheQuestCondition() {
        val tables = realTables()
        val floors = tables.floors
        val index = MinesResourceIndex(floors, tables.monsters, items = tables.items)
        val ectoplasm = "(O)875"
        val ghostHit = index.hits(ectoplasm).firstOrNull { it.monsterId == "ghost" }
        assertNotNull("Ectoplasm from a ghost is a Mines hit", ghostHit)
        ghostHit!!
        assertEquals(MinesResourceIndex.Kind.MONSTER_DROP, ghostHit.kind)
        assertTrue(
            "the hit lies on a ghost floor",
            ghostHit.floorRanges.any { range ->
                range.any { floor -> floors.firstOrNull { it.floor == floor }?.monsterIds?.contains("ghost") == true }
            },
        )
        assertEquals(MonsterDropCondition.QUEST, ghostHit.drop?.condition)
        assertEquals("Only while the quest \"A Curious Substance\" is active", ghostHit.drop?.conditionNote)

        val goldFromGhost = index.hits(goldOre).firstOrNull { it.monsterId == "ghost" }
        assertNotNull(goldFromGhost)
        assertNotNull("a monster-drop hit always carries its drop", goldFromGhost!!.drop)
        assertNull("Gold Ore from a ghost is unconditional", goldFromGhost.drop?.condition)
    }

    @Test
    fun conditionalDropsStayHitsAndCarryTheirCondition() {
        val item = "(O)999"
        val conditional = monster(
            "normal-frozen", name = "n",
            drops = listOf(
                MonsterDrop(
                    itemId = item, chancePercent = 21.0, condition = MonsterDropCondition.SEASON,
                    conditionNote = "Only in winter", season = Season.WINTER,
                ),
            ),
        )
        val index = MinesResourceIndex(MinesFixtures.floors, listOf(conditional))
        val hit = index.hits(item).firstOrNull()
        assertNotNull(hit)
        hit!!
        assertEquals(MinesResourceIndex.Kind.MONSTER_DROP, hit.kind)
        assertEquals(41..49, hit.floorRanges.firstOrNull())
        assertEquals(MonsterDropCondition.SEASON, hit.drop?.condition)
        assertEquals(Season.WINTER, hit.drop?.season)
        assertEquals(21.0, hit.drop?.chancePercent)

        val ore = MinesResourceIndex(MinesFixtures.floors, emptyList()).hits(MinesFixtures.IRON).firstOrNull()
        assertNotNull(ore)
        assertNull("only monster-drop hits carry a drop", ore!!.drop)
    }

    // Fixtures

    @Test
    fun oreRangesMergeAndAnnotate() {
        val index = MinesResourceIndex(MinesFixtures.floors, emptyList())
        val iron = index.hits(MinesFixtures.IRON)
        assertEquals(1, iron.size)
        assertEquals(MinesResourceIndex.Kind.ORE_NODE, iron[0].kind)
        assertEquals("reward floors split the ranges", 41..49, iron[0].floorRanges.firstOrNull())
        assertEquals(8, iron[0].floorRanges.size)

        val at42 = index.find(MinesFixtures.IRON, deepestFloor = 42)[0]
        assertTrue(at42.reachableNow)
        assertEquals(40, at42.nearestElevator)
        val at39 = index.find(MinesFixtures.IRON, deepestFloor = 39)[0]
        assertFalse(at39.reachableNow)
        assertFalse("35 → 40 window; 41 is not in it", at39.inCurrentWindow)
        assertTrue("40 → 45 window", index.find(MinesFixtures.IRON, deepestFloor = 40)[0].inCurrentWindow)
    }

    /** The patch's example: floor 80 at deepest 77 is not reached yet, but is on this elevator run. */
    @Test
    fun reachableNowMeansAlreadyReached() {
        val index = MinesResourceIndex(MinesFixtures.floors, emptyList())
        val chest80 = "(T)80"
        val at77 = index.find(chest80, deepestFloor = 77)[0]
        assertEquals(MinesResourceIndex.Kind.TREASURE, at77.hit.kind)
        assertFalse(at77.reachableNow)
        assertTrue(at77.inCurrentWindow)
        assertEquals(80, at77.nearestElevator)

        val at74 = index.find(chest80, deepestFloor = 74)[0]
        assertFalse("70 → 75 window", at74.inCurrentWindow)
        val at80 = index.find(chest80, deepestFloor = 80)[0]
        assertTrue(at80.reachableNow)
        assertFalse("80 → 85 window starts below 80", at80.inCurrentWindow)
    }

    @Test
    fun monsterDropsFollowTheFloorListsAndDangerousMode() {
        val drop = "(O)999"
        fun dropper(id: String) = monster(id, drops = listOf(MonsterDrop(itemId = drop, chancePercent = 5.0)))
        val monsters = listOf(dropper("normal-frozen"), dropper("dangerous-lava"))
        val normal = MinesResourceIndex(MinesFixtures.floors, monsters).hits(drop)
        assertEquals(listOf("normal-frozen"), normal.map { it.monsterId })
        assertEquals(MinesResourceIndex.Kind.MONSTER_DROP, normal.firstOrNull()?.kind)
        assertEquals(41..49, normal.firstOrNull()?.floorRanges?.firstOrNull())

        val dangerous = MinesResourceIndex(MinesFixtures.floors, monsters, dangerousMode = true).hits(drop)
        assertEquals(listOf("dangerous-lava"), dangerous.map { it.monsterId })
        assertEquals(81..89, dangerous.firstOrNull()?.floorRanges?.firstOrNull())
    }

    @Test
    fun hitsSortByLowestFloor() {
        val quartzAndCopper = MinesResourceIndex(MinesFixtures.floors, emptyList())
        assertEquals(MinesResourceIndex.Kind.FORAGE, quartzAndCopper.hits(MinesFixtures.QUARTZ).firstOrNull()?.kind)
        val item = "(O)1"
        val floors = MinesFixtures.floors.map { floor ->
            if (floor.floor != 3 && floor.floor != 50) return@map floor
            floor.emptied().copy(
                gems = if (floor.floor == 50) listOf(item) else emptyList(),
                geodes = if (floor.floor == 3) listOf(item) else emptyList(),
            )
        }
        val hits = MinesResourceIndex(floors, emptyList()).hits(item)
        assertEquals(listOf(MinesResourceIndex.Kind.GEODE, MinesResourceIndex.Kind.GEM_NODE), hits.map { it.kind })
    }

    @Test
    fun searchItemsCoversOnlyItemsWithHits() {
        val index = MinesResourceIndex(
            MinesFixtures.floors, emptyList(),
            items = listOf(
                item(MinesFixtures.COPPER, "Copper Ore"), item(MinesFixtures.IRON, "Iron Ore"), item("(O)2", "Ore Nowhere"),
            ),
        )
        assertEquals(listOf("Copper Ore", "Iron Ore"), index.searchItems("ore").map { it.name })
        assertEquals(listOf(MinesFixtures.COPPER), index.searchItems("  COPPER ").map { it.id })
        assertEquals(2, index.searchItems("").size)
        assertEquals(emptyList<MinesResourceIndex.Item>(), index.searchItems("nowhere"))
    }

    @Test
    fun mergeJoinsOnlyContiguousFloors() {
        assertEquals(listOf(1..3, 5..5, 7..8), MinesResourceIndex.merge(setOf(1, 2, 3, 5, 7, 8)))
        assertEquals(emptyList<IntRange>(), MinesResourceIndex.merge(emptySet()))
    }

    /**
     * Two monsters drop one item from the same lowest floor: the order is by monster id, whatever order the tables list
     * them in (the hits come out of a map).
     */
    @Test
    fun monsterDropTiesBreakByMonsterId() {
        val drop = "(O)999"
        fun dropper(id: String) = monster(id, drops = listOf(MonsterDrop(itemId = drop, chancePercent = 5.0)))
        for (order in listOf(listOf("zeta", "alpha", "mid"), listOf("mid", "zeta", "alpha"), listOf("alpha", "mid", "zeta"))) {
            // Android: the floor's own list is permuted too (iOS permutes only the monsters), so each pass inserts the
            // hits in a different order (review of #352, N1).
            val floors = MinesFixtures.floors.map { floor ->
                if (floor.floor != 3) return@map floor
                floor.emptied().copy(floor = 3, isElevatorStop = false, monsterIds = order)
            }
            val index = MinesResourceIndex(floors, order.map(::dropper))
            assertEquals(listOf("alpha", "mid", "zeta"), index.hits(drop).map { it.monsterId })
        }
    }

    @Test
    fun searchItemsIgnoresDiacritics() {
        val cafe = item(MinesFixtures.COPPER, "Café Ore")
        val index = MinesResourceIndex(MinesFixtures.floors, emptyList(), items = listOf(cafe))
        assertEquals(listOf(MinesFixtures.COPPER), index.searchItems("cafe").map { it.id })
        assertEquals(listOf(MinesFixtures.COPPER), index.searchItems("CAFÉ").map { it.id })
    }

    // Android-only cases (review of #352): each pins a rule the iOS cases leave open on Android, where the hits keep
    // insertion order.

    /** P1: the search list is by name, then id, not by the floor order the hits were found in. */
    @Test
    fun searchItemsSortByNameNotFloorOrder() {
        val index = MinesResourceIndex(
            MinesFixtures.floors, emptyList(),
            items = listOf(item(MinesFixtures.COPPER, "Zinc Ore"), item(MinesFixtures.IRON, "Alpha Ore")),
        )
        assertEquals(listOf("Alpha Ore", "Zinc Ore"), index.searchItems("").map { it.name })

        val tables = realTables()
        val real = MinesResourceIndex(tables.floors, tables.monsters, items = tables.items).searchItems("")
        assertTrue(real.isNotEmpty())
        assertEquals(real.sortedWith(compareBy({ it.name }, { it.id })), real)
    }

    /** N2: on one floor, a treasure found before a monster drop still sorts after it (kind order). */
    @Test
    fun sameFloorTiesBreakByKindOrder() {
        val item = "(O)999"
        val floors = MinesFixtures.floors.map { floor ->
            if (floor.floor != 3) return@map floor
            floor.emptied().copy(monsterIds = listOf("mid"), treasure = MineTreasure(item, null))
        }
        val dropper = monster("mid", drops = listOf(MonsterDrop(itemId = item, chancePercent = 5.0)))
        val hits = MinesResourceIndex(floors, listOf(dropper)).hits(item)
        assertEquals(listOf(MinesResourceIndex.Kind.MONSTER_DROP, MinesResourceIndex.Kind.TREASURE), hits.map { it.kind })
    }

    /** N3: a negative deepest floor reads as the entrance (clamped). */
    @Test
    fun findClampsANegativeDeepestFloor() {
        val index = MinesResourceIndex(MinesFixtures.floors, emptyList())
        assertEquals(index.find(MinesFixtures.COPPER, 0), index.find(MinesFixtures.COPPER, -5))
        assertTrue(index.find(MinesFixtures.COPPER, -5)[0].inCurrentWindow)
    }

    /** N5: a monster listing one item twice gives one hit carrying the first drop entry. */
    @Test
    fun aRepeatedDropKeepsTheFirstEntry() {
        val item = "(O)999"
        val twice = monster(
            "normal-frozen",
            drops = listOf(MonsterDrop(itemId = item, chancePercent = 5.0), MonsterDrop(itemId = item, chancePercent = 10.0)),
        )
        val hits = MinesResourceIndex(MinesFixtures.floors, listOf(twice)).hits(item)
        assertEquals(1, hits.size)
        assertEquals(5.0, hits[0].drop?.chancePercent)
    }
}
