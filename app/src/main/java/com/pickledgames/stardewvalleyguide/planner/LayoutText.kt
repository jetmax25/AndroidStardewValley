package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn

/** A tool's mark on the grid: a letter, filled for sprinklers and outlined for scarecrows (iOS `mark`). */
data class ToolMark(val letter: Char, val filled: Boolean)

/**
 * The Farm layout screen's words (iOS `FarmLayoutViewModel` and `Localizable.xcstrings`, `034ccf35`), translated on
 * each read.
 */
object LayoutText {
    val SCREEN_TITLE: String get() = tr("Farm layout")
    val TOOL_TITLE: String get() = tr("Place")
    val WIDTH_TITLE: String get() = tr("Width")
    val HEIGHT_TITLE: String get() = tr("Height")
    val CLEAR_TITLE: String get() = tr("Clear layout")
    val REMOVE_TITLE: String get() = tr("Remove")
    val GRID_LABEL: String get() = tr("Layout grid")
    val HINT: String get() = tr("Tap a tile to place the tool; tap a placed tool to remove it.")
    val SHRINK_NOTE: String get() = tr("Making the grid smaller removes what is outside it.")
    val EMPTY_TEXT: String get() = tr("Nothing placed yet.")

    /** Game item names: they stay English (iOS `FarmLayoutViewModel.swift`, "content names"). */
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

    /** "24 tiles watered, 248 protected". */
    fun summary(watered: Int, protected: Int): String =
        trn(watered, "%lld tile watered, %lld protected", "%lld tiles watered, %lld protected", watered, protected)

    /** "15 by 15". */
    fun size(width: Int, height: Int): String = tr("%lld by %lld", width, height)

    /** "Iridium Sprinkler, waters 24 tiles" / "Scarecrow, protects 248 tiles". */
    fun rowTitle(tool: CoverageTool, covered: Int): String = if (tool.waters) {
        trn(covered, "%@, waters %lld tile", "%@, waters %lld tiles", name(tool), covered)
    } else {
        trn(covered, "%@, protects %lld tile", "%@, protects %lld tiles", name(tool), covered)
    }

    /** "Column 8, row 8", counted from 1. */
    fun rowSubtitle(point: GridPoint): String = tr("Column %@, row %@", point.x + 1, point.y + 1)
}
