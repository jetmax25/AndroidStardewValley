package com.pickledgames.stardewvalleyguide.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** iOS `FarmCoverageTests` (`034ccf35`): own tile excluded, clipped at the grid's edges. */
class FarmCoverageTest {
    private val big = GridSize(41, 41)
    private val centre = GridPoint(20, 20)

    private fun count(tool: CoverageTool) = FarmCoverage.coverage(tool, centre, big).size

    @Test
    fun sprinklerCoverageCounts() {
        assertEquals(4, count(CoverageTool.SPRINKLER))
        assertEquals(8, count(CoverageTool.QUALITY_SPRINKLER))
        assertEquals(24, count(CoverageTool.IRIDIUM_SPRINKLER))
        assertEquals(
            setOf(GridPoint(20, 19), GridPoint(20, 21), GridPoint(19, 20), GridPoint(21, 20)),
            FarmCoverage.coverage(CoverageTool.SPRINKLER, centre, big),
        )
    }

    @Test
    fun scarecrowCoverageExcludesItsOwnTileAndMatchesTheWiki() {
        assertEquals(248, count(CoverageTool.SCARECROW))
        assertEquals(888, count(CoverageTool.DELUXE_SCARECROW))
        val tiles = FarmCoverage.coverage(CoverageTool.SCARECROW, centre, big)
        assertFalse(centre in tiles)
        // 8 to the north, 6 diagonally (6² + 6² = 72 < 81), not 7 diagonally (98).
        assertTrue(GridPoint(20, 12) in tiles)
        assertFalse(GridPoint(20, 11) in tiles)
        assertTrue(GridPoint(26, 26) in tiles)
        assertFalse(GridPoint(27, 27) in tiles)
    }

    @Test
    fun noToolCoversItsOwnTile() {
        for (tool in CoverageTool.values()) {
            assertFalse(tool.name, centre in FarmCoverage.coverage(tool, centre, big))
        }
    }

    @Test
    fun coverageIsClippedAtTheGridEdges() {
        val grid = GridSize(10, 10)
        val corner = GridPoint(0, 0)
        assertEquals(
            setOf(GridPoint(1, 0), GridPoint(0, 1)),
            FarmCoverage.coverage(CoverageTool.SPRINKLER, corner, grid),
        )
        assertEquals(3, FarmCoverage.coverage(CoverageTool.QUALITY_SPRINKLER, corner, grid).size)
        assertEquals(8, FarmCoverage.coverage(CoverageTool.IRIDIUM_SPRINKLER, corner, grid).size)
        assertEquals(3, FarmCoverage.coverage(CoverageTool.SPRINKLER, GridPoint(9, 5), grid).size)
        assertTrue(FarmCoverage.coverage(CoverageTool.DELUXE_SCARECROW, corner, grid).all(grid::contains))
        assertEquals(
            "the whole 10×10 less its tile",
            99, FarmCoverage.coverage(CoverageTool.DELUXE_SCARECROW, corner, grid).size,
        )
    }

    private val sprinklerAndScarecrow = FarmLayout(
        big,
        listOf(
            Placement(CoverageTool.IRIDIUM_SPRINKLER, centre),
            Placement(CoverageTool.SCARECROW, GridPoint(22, 20)),
        ),
    )

    @Test
    fun cropsCoveredByALayoutCountTillableTilesWateredAndProtected() {
        val summary = FarmCoverage.crops(sprinklerAndScarecrow)
        assertEquals("the scarecrow stands on one of the sprinkler's 24 tiles", 23, summary.watered)
        assertEquals("the sprinkler stands on one of the scarecrow's 248 tiles", 247, summary.protected)
        assertEquals(23, summary.wateredAndProtected)
    }

    @Test
    fun onlyTillableTilesCount() {
        val tillable = setOf(GridPoint(20, 19), GridPoint(20, 21), GridPoint(0, 0))
        val layout = FarmLayout(big, listOf(Placement(CoverageTool.SPRINKLER, centre)), tillable)
        assertEquals(CoverageSummary(watered = 2, protected = 0, wateredAndProtected = 0), FarmCoverage.crops(layout))
    }

    @Test
    fun cropTilesAreTheTilesTheCountsCount() {
        val tiles = FarmCoverage.cropTiles(sprinklerAndScarecrow)
        val summary = FarmCoverage.crops(sprinklerAndScarecrow)
        assertEquals(summary.watered, tiles.watered.size)
        assertEquals(summary.protected, tiles.protected.size)
        assertFalse("a tool's tile is never a crop tile", GridPoint(22, 20) in tiles.watered)
        assertFalse(centre in tiles.protected)
    }
}
