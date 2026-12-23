package com.pickledgames.stardewvalleyguide.planner

/** A tile on a layout grid; (0, 0) is the top-left corner. */
data class GridPoint(val x: Int, val y: Int)

/** A layout grid of [width] × [height] tiles. */
data class GridSize(val width: Int, val height: Int) {
    fun contains(point: GridPoint): Boolean = point.x in 0 until width && point.y in 0 until height
}

/**
 * What can be placed on a layout (iOS `CoverageTool`, `FarmCoverage.swift` at `034ccf35`; the pressure nozzle is out of
 * scope). [kind] is persisted in the stored layout: never change it.
 */
enum class CoverageTool(val kind: String, val waters: Boolean, private val reach: Int) {
    SPRINKLER("sprinkler", true, 1),
    QUALITY_SPRINKLER("qualitySprinkler", true, 1),
    IRIDIUM_SPRINKLER("iridiumSprinkler", true, 2),

    /** Tiles at Euclidean distance under 9 (radius 8). */
    SCARECROW("scarecrow", false, 8),

    /** Tiles at Euclidean distance under 17 (radius 16). */
    DELUXE_SCARECROW("deluxeScarecrow", false, 16);

    private fun covers(dx: Int, dy: Int): Boolean = when (this) {
        SPRINKLER -> Math.abs(dx) + Math.abs(dy) == 1
        QUALITY_SPRINKLER, IRIDIUM_SPRINKLER -> true
        SCARECROW, DELUXE_SCARECROW -> dx * dx + dy * dy < (reach + 1) * (reach + 1)
    }

    /** The covered tiles around a tool, as packed (dx, dy) pairs; its own tile is never one. */
    internal val offsets: IntArray by lazy {
        val pairs = ArrayList<Int>()
        for (dy in -reach..reach) {
            for (dx in -reach..reach) {
                if ((dx != 0 || dy != 0) && covers(dx, dy)) {
                    pairs += dx
                    pairs += dy
                }
            }
        }
        pairs.toIntArray()
    }

    companion object {
        /** The tool stored as [kind]; null for a kind this build does not know. */
        fun ofKind(kind: String): CoverageTool? = values().firstOrNull { it.kind == kind }
    }
}

/** One placed tool. */
data class Placement(val tool: CoverageTool, val point: GridPoint)

/** A placed layout: tools on a grid, and the tiles that can be tilled (null: every tile). */
data class FarmLayout(val size: GridSize, val placements: List<Placement>, val tillable: Set<GridPoint>? = null)

/** How many crop tiles a layout looks after. */
data class CoverageSummary(val watered: Int, val protected: Int, val wateredAndProtected: Int)

/** The crop tiles a layout waters and protects. */
data class CropTiles(val watered: Set<GridPoint>, val protected: Set<GridPoint>)

/** Sprinkler and scarecrow coverage. A tool never covers its own tile, and coverage stops at the grid's edges. */
object FarmCoverage {

    /** The tiles [tool] at [point] covers inside [size]. */
    fun coverage(tool: CoverageTool, point: GridPoint, size: GridSize): Set<GridPoint> {
        val tiles = LinkedHashSet<GridPoint>()
        forEachCovered(tool, point, size) { x, y -> tiles += GridPoint(x, y) }
        return tiles
    }

    /** How many tiles [tool] at [point] covers inside [size] that [occupied] (by `y * width + x`) does not hold. */
    internal fun coveredCount(tool: CoverageTool, point: GridPoint, size: GridSize, occupied: BooleanArray): Int {
        var count = 0
        forEachCovered(tool, point, size) { x, y -> if (!occupied[y * size.width + x]) count++ }
        return count
    }

    private inline fun forEachCovered(tool: CoverageTool, point: GridPoint, size: GridSize, action: (Int, Int) -> Unit) {
        val offsets = tool.offsets
        var i = 0
        while (i < offsets.size) {
            val x = point.x + offsets[i]
            val y = point.y + offsets[i + 1]
            if (x >= 0 && x < size.width && y >= 0 && y < size.height) action(x, y)
            i += 2
        }
    }

    /**
     * The tiles [layout]'s sprinklers water and its scarecrows protect: tillable tiles holding no placed tool.
     */
    fun cropTiles(layout: FarmLayout): CropTiles {
        val size = layout.size
        val occupied = occupied(size, layout.placements.map { it.point })
        val watered = BooleanArray(occupied.size)
        val protected = BooleanArray(occupied.size)
        for (placement in layout.placements) {
            val mask = if (placement.tool.waters) watered else protected
            forEachCovered(placement.tool, placement.point, size) { x, y -> mask[y * size.width + x] = true }
        }
        fun crops(mask: BooleanArray): Set<GridPoint> {
            val tiles = LinkedHashSet<GridPoint>()
            for (index in mask.indices) {
                if (!mask[index] || occupied[index]) continue
                val point = GridPoint(index % size.width, index / size.width)
                if (layout.tillable == null || point in layout.tillable) tiles += point
            }
            return tiles
        }
        return CropTiles(crops(watered), crops(protected))
    }

    /** The counts of [cropTiles]. */
    fun crops(layout: FarmLayout): CoverageSummary {
        val tiles = cropTiles(layout)
        return CoverageSummary(
            watered = tiles.watered.size,
            protected = tiles.protected.size,
            wateredAndProtected = tiles.watered.count { it in tiles.protected },
        )
    }

    /** The grid's tiles that hold one of [points] (those outside [size] are ignored), by `y * width + x`. */
    internal fun occupied(size: GridSize, points: Collection<GridPoint>): BooleanArray {
        val mask = BooleanArray(size.width * size.height)
        for (point in points) if (size.contains(point)) mask[point.y * size.width + point.x] = true
        return mask
    }
}
