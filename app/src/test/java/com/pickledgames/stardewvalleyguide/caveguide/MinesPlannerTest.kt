package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-563: [MinesPlanner] over [MinesFixtures] and the bundled tables. Ports iOS `MinesPlannerTests`
 * (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/MinesPlannerTests.swift` at `034ccf35`) by name: every case
 * but the progress ones ASV-562 ported (`testTreasureCollectionPersistsPerFarm`, `testStorageShapes`, the progress half
 * of `testDeepestFloorClampsAtBothEnds`). `testTreasureCollectionPersistsPerFarm`'s two planner checks (`:113`, `:120`)
 * are in `MinesProgressTest.treasureCollectionPersistsPerFarm`, through [planner] `(floorsFrom)`. Three Android-only
 * cases (review of #351) pin what iOS leaves untested: the id tie-break on the real tables, `detail(ofFloor)`, and the
 * season order of the open date.
 */
class MinesPlannerTest {

    private data class ElevatorCase(val deepest: Int, val start: Int, val next: Int?, val toNext: Int)

    private val elevatorCases = listOf(
        ElevatorCase(0, 0, 5, 5), ElevatorCase(4, 0, 5, 1), ElevatorCase(5, 5, 10, 5), ElevatorCase(37, 35, 40, 3),
        ElevatorCase(119, 115, 120, 1), ElevatorCase(120, 120, null, 0),
    )

    private fun realPlanner(state: MinesState): MinesPlanner =
        MinesPlanner(REAL.floors, REAL.guildShop, REAL.rules, state)

    // Elevator

    @Test
    fun elevatorStartNextAndDistanceOnFixtures() {
        for (row in elevatorCases) {
            val planner = planner(deepest = row.deepest)
            assertEquals("elevatorStart at ${row.deepest}", row.start, planner.elevatorStart)
            assertEquals("nextElevator at ${row.deepest}", row.next, planner.nextElevator)
            assertEquals("floorsToNextElevator at ${row.deepest}", row.toNext, planner.floorsToNextElevator)
        }
    }

    @Test
    fun elevatorStartNextAndDistanceOnTheRealTables() {
        assertEquals(120, REAL.floors.size)
        for (row in elevatorCases) {
            val planner = realPlanner(MinesState(deepestFloor = row.deepest))
            assertEquals("elevatorStart at ${row.deepest}", row.start, planner.elevatorStart)
            assertEquals("nextElevator at ${row.deepest}", row.next, planner.nextElevator)
            assertEquals("floorsToNextElevator at ${row.deepest}", row.toNext, planner.floorsToNextElevator)
        }
    }

    /** The planner half of iOS `testDeepestFloorClampsAtBothEnds` (the progress half is `MinesProgressTest`'s). */
    @Test
    fun deepestFloorClampsAtBothEnds() {
        assertEquals(120, MinesState(deepestFloor = 121).deepestFloor)
        assertEquals(0, MinesState(deepestFloor = -3).deepestFloor)

        val high = planner(deepest = 121)
        assertEquals(120, high.elevatorStart)
        assertNull(high.nextElevator)
        assertEquals(0, high.floorsToNextElevator)
        val low = planner(deepest = -3)
        assertEquals(0, low.elevatorStart)
        assertEquals(5, low.nextElevator)
        assertEquals(5, low.floorsToNextElevator)
    }

    // Upcoming floors

    @Test
    fun upcomingFloorsAt37AreThirtySixToFortyWithABandChange() {
        val planner = planner(deepest = 37)
        val upcoming = planner.upcomingFloors(count = 5)
        assertEquals(listOf(36, 37, 38, 39, 40), upcoming.map { it.floor })
        assertEquals(MinesPlanner.BandChange(40, MineBand.EARTH, MineBand.FROZEN), planner.bandChangeAhead(count = 5))
        assertEquals(listOf("normal-earth"), upcoming.firstOrNull()?.monsterIds)

        val dangerous = planner(deepest = 37, dangerous = true).upcomingFloors(count = 5)
        assertEquals(listOf("dangerous-earth"), dangerous.firstOrNull()?.monsterIds)
    }

    @Test
    fun noBandChangeInsideOneBand() {
        assertNull(planner(deepest = 0).bandChangeAhead())
        assertNull(planner(deepest = 42).bandChangeAhead())
        assertEquals(
            "nothing below the bottom",
            emptyList<MinesPlanner.UpcomingFloor>(),
            planner(deepest = 120).upcomingFloors(),
        )
        assertEquals(listOf(116, 117, 118, 119, 120), planner(deepest = 117).upcomingFloors().map { it.floor })
    }

    @Test
    fun upcomingFloorsOnTheRealTablesUseTheDangerousList() {
        fun planner(dangerous: Boolean) = realPlanner(MinesState(deepestFloor = 37, dangerousMode = dangerous))
        val floors = REAL.floors.associateBy { it.floor }
        assertEquals(listOf(36, 37, 38, 39, 40), planner(dangerous = false).upcomingFloors().map { it.floor })
        assertEquals(40, planner(dangerous = false).bandChangeAhead()?.floor)
        for (floor in planner(dangerous = false).upcomingFloors()) {
            assertEquals(floors[floor.floor]?.monsterIds, floor.monsterIds)
        }
        val dangerous = planner(dangerous = true).upcomingFloors()
        for (floor in dangerous) {
            assertEquals(floors[floor.floor]?.dangerousMonsterIds, floor.monsterIds)
        }
        assertNotEquals(
            "the real data's dangerous lists differ on floors 36–39",
            dangerous.map { it.monsterIds }, planner(dangerous = false).upcomingFloors().map { it.monsterIds },
        )
    }

    // Treasure

    @Test
    fun collectedTreasureIsOmittedFromUpcomingFloors() {
        assertNotNull(planner(deepest = 37).upcomingFloors().lastOrNull()?.treasure)
        assertNull(planner(deepest = 37, collected = setOf(40)).upcomingFloors().lastOrNull()?.treasure)
    }

    // Gear

    @Test
    fun recommendedGearAtTheEntranceIsFloorZeroOnly() {
        val gear = planner(deepest = 0).recommendedGear
        assertEquals(
            listOf(GuildShopCategory.WEAPON, GuildShopCategory.BOOTS, GuildShopCategory.RING),
            gear.guild.map { it.category },
        )
        for (recommendation in gear.guild) {
            assertEquals("${recommendation.category}", 0, recommendation.current?.unlockFloor)
        }
        assertEquals("tie on floor → higher price", "starter-sword", gear.guild[0].current?.id)
        assertEquals("next unlock: floor 20, higher price first", "mid-sword", gear.guild[0].next?.id)
        assertEquals(10, gear.guild[1].next?.unlockFloor)
        assertEquals("ring-b", gear.guild[2].next?.id)
        assertEquals(emptyList<MinesPlanner.ReachedTreasure>(), gear.treasures)
    }

    @Test
    fun recommendedGearAtAnUnlockFloorReturnsThatUnlock() {
        val gear = planner(deepest = 20, collected = setOf(10)).recommendedGear
        assertEquals("mid-sword", gear.guild[0].current?.id)
        assertEquals("deep-sword", gear.guild[0].next?.id)
        assertEquals(45, gear.guild[0].next?.unlockFloor)
        assertEquals("leather-boots", gear.guild[1].current?.id)
        assertNull("no boots unlock deeper in the fixture", gear.guild[1].next)
        assertEquals(listOf(10, 20), gear.treasures.map { it.floor })
        assertEquals(listOf(true, false), gear.treasures.map { it.collected })

        val nineteen = planner(deepest = 19).recommendedGear
        assertEquals("one floor short of the unlock", "starter-sword", nineteen.guild[0].current?.id)
        assertEquals("mid-sword", nineteen.guild[0].next?.id)
    }

    @Test
    fun recommendedGearAtTheEntranceOnTheRealTables() {
        val gear = realPlanner(MinesState(deepestFloor = 0)).recommendedGear
        for (recommendation in gear.guild) {
            assertEquals("${recommendation.category}", 0, recommendation.current?.unlockFloor)
            assertTrue("${recommendation.category}", (recommendation.next?.unlockFloor ?: 0) > 0)
        }
    }

    /**
     * Android-only (review of #351): the real tables tie on floor and price, so the id decides (iOS `isWorse`,
     * `isSooner`).
     */
    @Test
    fun recommendedGearTiesOnTheRealTablesGoToTheEarlierId() {
        val entrance = realPlanner(MinesState(deepestFloor = 0)).recommendedGear.guild
        assertEquals("rusty-sword ties wooden-blade (0, 250)", "rusty-sword", entrance[0].current?.id)
        assertEquals("amethyst-ring ties topaz-ring (0, 1000)", "amethyst-ring", entrance[2].current?.id)
        assertEquals("aquamarine-ring ties jade-ring (40, 2500)", "aquamarine-ring", entrance[2].next?.id)
        val fifteen = realPlanner(MinesState(deepestFloor = 15)).recommendedGear.guild
        assertEquals("iron-dirk", fifteen[0].current?.id)
        assertEquals("elf-blade ties silver-saber and steel-smallsword (20, 750)", "elf-blade", fifteen[0].next?.id)
    }

    // Floor detail

    /** Android-only (review of #351): iOS `detail(ofFloor:)` draws any floor as the window does. */
    @Test
    fun detailOfAFloorMatchesTheWindowAndOmitsACollectedChest() {
        val planner = planner(deepest = 37)
        assertNull("the entrance is not a floor of the table", planner.detail(0))
        assertNull("below the bottom", planner.detail(121))
        assertEquals(planner.upcomingFloors().first(), planner.detail(36))
        assertNotNull(planner.detail(40)?.treasure)
        assertNull("a collected chest", planner(deepest = 37, collected = setOf(40)).detail(40)?.treasure)
    }

    // Opening

    @Test
    fun isOpenFromTheRulesOpenDate() {
        val planner = planner(deepest = 0)
        fun date(season: Season, day: Int, year: Int): FarmContext =
            FarmContext.NEW_FARM_DEFAULT.copy(season = season, day = day, year = year)
        assertFalse(planner.isOpen(date(Season.SPRING, 1, 1)))
        assertFalse(planner.isOpen(date(Season.SPRING, 4, 1)))
        assertTrue(planner.isOpen(date(Season.SPRING, 5, 1)))
        assertTrue(planner.isOpen(date(Season.SUMMER, 1, 1)))
        assertTrue("Year 2 is never before the open date", planner.isOpen(date(Season.SPRING, 1, 2)))
        // Android-only (review of #351): seasons compare in game order, not by name.
        assertTrue(planner.isOpen(date(Season.FALL, 1, 1)))
        assertTrue(planner.isOpen(date(Season.WINTER, 28, 1)))

        val real = REAL.rules
        val open = requireNotNull(real?.openDate)
        val realPlanner = MinesPlanner(emptyList(), emptyList(), real, MinesState(deepestFloor = 0))
        assertTrue(realPlanner.isOpen(date(open.season, open.day, open.year)))
        assertFalse(realPlanner.isOpen(date(open.season, open.day - 1, open.year)))
    }

    /** Fail-open: when `MinesRules` failed to load, a content error must not hide the Mines. */
    @Test
    fun isOpenIsTrueWhenTheRulesFailedToLoad() {
        val planner =
            MinesPlanner(MinesFixtures.floors, MinesFixtures.guild, rules = null, MinesState(deepestFloor = 0))
        val context = FarmContext.NEW_FARM_DEFAULT.copy(season = Season.SPRING, day = 1, year = 1)
        assertTrue(planner.isOpen(context))
    }

    companion object {
        /** The bundled tables, read once (iOS `PipelineGuideDataLoader()`). */
        private val REAL: MinesTables by lazy { runBlocking { MinesTables.of(GuideDataTestFiles.guideData()) } }

        /** iOS `Fixtures.planner(deepest:dangerous:collected:)` (`Fixtures.swift:58-61`) over [MinesFixtures]. */
        fun planner(deepest: Int, dangerous: Boolean = false, collected: Set<Int> = emptySet()): MinesPlanner =
            MinesPlanner(
                MinesFixtures.floors, MinesFixtures.guild, MinesFixtures.rules,
                MinesState(deepestFloor = deepest, dangerousMode = dangerous, treasureCollected = collected),
            )

        /**
         * iOS `Fixtures.planner(floorsFrom:)` (`MinesPlannerTests.swift:223-228`): the fixture tables over [progress]'s
         * current state. Suspends because Android's progress is a flow ([MinesProgress.observe]), not iOS's synchronous
         * `state`.
         */
        suspend fun planner(floorsFrom: MinesProgress): MinesPlanner =
            MinesPlanner(MinesFixtures.floors, MinesFixtures.guild, MinesFixtures.rules, floorsFrom.observe().first())
    }
}
