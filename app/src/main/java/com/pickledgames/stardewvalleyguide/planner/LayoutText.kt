package com.pickledgames.stardewvalleyguide.planner

/** A tool's mark on the grid: a letter, filled for sprinklers and outlined for scarecrows (iOS `mark`). */
data class ToolMark(val letter: Char, val filled: Boolean)

/**
 * The Farm layout screen's words (iOS `FarmLayoutViewModel` and `Localizable.xcstrings`, `034ccf35`). English until the
 * languages ticket (S9, D9).
 */
object LayoutText {
    const val SCREEN_TITLE = "Farm layout"
    const val TOOL_TITLE = "Place"
    const val WIDTH_TITLE = "Width"
    const val HEIGHT_TITLE = "Height"
    const val CLEAR_TITLE = "Clear layout"
    const val REMOVE_TITLE = "Remove"
    const val GRID_LABEL = "Layout grid"
    const val HINT = "Tap a tile to place the tool; tap a placed tool to remove it."
    const val SHRINK_NOTE = "Making the grid smaller removes what is outside it."
    const val EMPTY_TEXT = "Nothing placed yet."

    /** Game item names: they stay English. */
    fun name(tool: CoverageTool): String = when (tool) {
        CoverageTool.SPRINKLER -> "Sprinkler"
        CoverageTool.QUALITY_SPRINKLER -> "Quality Sprinkler"
        CoverageTool.IRIDIUM_SPRINKLER -> "Iridium Sprinkler"
        CoverageTool.SCARECROW -> "Scarecrow"
        CoverageTool.DELUXE_SCARECROW -> "Deluxe Scarecrow"
    }

    fun mark(tool: CoverageTool): ToolMark = when (tool) {
        CoverageTool.SPRINKLER -> ToolMark('S', filled = true)
        CoverageTool.QUALITY_SPRINKLER -> ToolMark('Q', filled = true)
        CoverageTool.IRIDIUM_SPRINKLER -> ToolMark('I', filled = true)
        CoverageTool.SCARECROW -> ToolMark('C', filled = false)
        CoverageTool.DELUXE_SCARECROW -> ToolMark('D', filled = false)
    }

    private fun tiles(count: Int): String = if (count == 1) "1 tile" else "$count tiles"

    /** "24 tiles watered, 248 protected". */
    fun summary(watered: Int, protected: Int): String = "${tiles(watered)} watered, $protected protected"

    /** "15 by 15". */
    fun size(width: Int, height: Int): String = "$width by $height"

    /** "Iridium Sprinkler, waters 24 tiles" / "Scarecrow, protects 248 tiles". */
    fun rowTitle(tool: CoverageTool, covered: Int): String =
        "${name(tool)}, ${if (tool.waters) "waters" else "protects"} ${tiles(covered)}"

    /** "Column 8, row 8", counted from 1. */
    fun rowSubtitle(point: GridPoint): String = "Column ${point.x + 1}, row ${point.y + 1}"
}
