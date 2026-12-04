package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp

/**
 * A name's initials on a tile of the strip's wood (ASV-407): the co-op player switcher's avatar
 * ([StardewPlayerSwitcherChip]) and, from ASV-410, the portrait of a content pack's villager, which has no art.
 *
 * - Initials ([StardewInitialsAvatar.initials]): the first letter of each of the first two words that have one ("Pack
 *   Fixture" → "PF", "Abigail" → "A", "Mr. Qi" → "MQ"), upper-cased; a name with no letter reads "?".
 * - Colours: `textPrimary` on `wood`, one palette in both appearances, as iOS.
 * - The letters are [StardewInitialsAvatar.LETTER_SCALE] of [side] tall in the primary face with no shadow, fixed to the
 *   tile (the place sets [side]; the text size does not grow them past it).
 * - [shape]: round by default (the chip); a portrait passes its own frame's shape.
 * - Not a TalkBack node: the chip, tile or header beside it carries the name.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewInitialsAvatar.swift` (`StardewInitialsAvatar`).
 */
@Composable
fun StardewInitialsAvatar(name: String, side: Dp, modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    val colors = StardewTheme.colors
    // The letters' size is a share of the tile, in px: toSp divides out the font scale, so the drawn size stays fixed.
    val letterSize = with(LocalDensity.current) { (side * StardewInitialsAvatar.LETTER_SCALE).toSp() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(side)
            .clip(shape)
            .background(colors.wood)
            .clearAndSetSemantics {},
    ) {
        Text(
            StardewInitialsAvatar.initials(name),
            style = StardewTheme.textStyle(StardewTextStyle.Title1).copy(color = colors.textPrimary, fontSize = letterSize),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** [StardewInitialsAvatar]'s rules (iOS `StardewInitialsAvatar`). */
object StardewInitialsAvatar {
    /** The letters' height as a share of the side. iOS: `letterScale`. */
    const val LETTER_SCALE: Float = 0.42f

    /** What a name with no letter reads. */
    const val NO_LETTER: String = "?"

    /** Up to two letters for [name]: the first letter of each of its first two words that have one, upper-cased. */
    fun initials(name: String): String {
        val letters = name.split(Regex("\\s+"))
            .mapNotNull { word -> word.firstOrNull(Char::isLetter) }
            .take(2)
            .joinToString("")
            .uppercase()
        return letters.ifEmpty { NO_LETTER }
    }
}
