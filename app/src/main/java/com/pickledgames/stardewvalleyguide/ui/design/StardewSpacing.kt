package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The spacing steps (iOS GUIDELINES "Spacing"). iOS points map to dp one to one. Components and
 * screens space with these; art geometry is not spacing (see [StardewNamedSize]).
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewSpacing.swift` (`StardewSpace`).
 */
object StardewSpace {
    /** 2: gaps inside a stats pair; a plank's rule; the gap around a footer plate. iOS: `StardewSpace.hairline`. */
    val hairline: Dp = 2.dp

    /** 4: a field's inset; a sprite's inset in its row frame. iOS: `StardewSpace.xxs`. */
    val xxs: Dp = 4.dp

    /** 6: tile padding; row content inset from its glass. iOS: `StardewSpace.xs`. */
    val xs: Dp = 6.dp

    /** 8: tile spacing; plank spacing and vertical inset; glass inset from the cell. iOS: `StardewSpace.s`. */
    val s: Dp = 8.dp

    /** 12: detail-header spacing; card padding; text inset inside a footer plate. iOS: `StardewSpace.m`. */
    val m: Dp = 12.dp

    /** 16: plank horizontal inset; the screen's side margin; a footer plate's side inset. iOS: `StardewSpace.l`. */
    val l: Dp = 16.dp

    /** 24: between sections that have no plank. iOS: `StardewSpace.xl`. */
    val xl: Dp = 24.dp

    /** Every step with its iOS name, smallest first. For the catalog and tests. */
    val steps: List<Pair<String, Dp>> = listOf(
        "hairline" to hairline,
        "xxs" to xxs,
        "xs" to xs,
        "s" to s,
        "m" to m,
        "l" to l,
        "xl" to xl,
    )
}
