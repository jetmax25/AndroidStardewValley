package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription

/**
 * "Shared" (ASV-407): the bar item of a tracker whose progress every co-op player shares. The shell decides where
 * (`CoopScreen.chrome`, from `ProgressScope`), and shows it only on a farm with more than one player
 * (`rememberCoopChrome`). Not a control: a word on a pill.
 *
 * - Colours: `textPrimary` on `wood` (`radius.plate`), one palette in both appearances, as [StardewInitialsAvatar].
 * - Type: `tile`, capped at the bar's cap ([StardewTypography.BAR_TITLE_MAXIMUM]); `space.s` beside the word,
 *   `space.xxs` above and below.
 * - TalkBack: one stop, "Shared" with iOS's hint after it ([StardewSharedBadgeMetric.HINT]); test tag
 *   [StardewSharedBadgeMetric.TEST_TAG] (iOS `coop.sharedBadge`).
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewSharedBadge.swift` (`StardewSharedBadge`).
 */
@Composable
fun StardewSharedBadge(modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    Box(
        modifier
            .testTag(StardewSharedBadgeMetric.TEST_TAG)
            .clearAndSetSemantics {
                contentDescription = "${StardewSharedBadgeMetric.TEXT}. ${StardewSharedBadgeMetric.HINT}"
            }
            .background(colors.wood, RoundedCornerShape(StardewRadius.plate))
            .padding(horizontal = StardewSpace.s, vertical = StardewSpace.xxs),
    ) {
        Text(
            StardewSharedBadgeMetric.TEXT,
            style = StardewTheme.textStyle(StardewTextRole.Tile, StardewTypography.BAR_TITLE_MAXIMUM)
                .copy(color = colors.textPrimary),
            maxLines = 1,
        )
    }
}

/** [StardewSharedBadge]'s words and tag. English only until the languages ticket (S9, decision D9). */
object StardewSharedBadgeMetric {
    /** iOS: `StardewSharedBadge.text`. */
    const val TEXT: String = "Shared"

    /** iOS: `StardewSharedBadge.hint`. */
    const val HINT: String = "Every player on this farm shares this progress"

    /** iOS: `StardewSharedBadge.accessibilityIdentifier`. */
    const val TEST_TAG: String = "coop.sharedBadge"
}
