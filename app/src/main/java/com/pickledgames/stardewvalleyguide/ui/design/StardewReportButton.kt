package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings

/**
 * The bar's **Report** button (iOS `installReportIncorrectInfoButton`, SVG-003 / SVG-154): the word "Report" in `body`,
 * in the bar's [StardewColors.tint], 44 dp to hit each way, with no Material ripple (D3), as the hub's "Cancel".
 * TalkBack reads it as a button named in full, "Report incorrect info" (iOS keeps the short word visible and the full
 * label spoken); test tag [StardewReportButtonMetric.TEST_TAG], iOS's accessibility identifier.
 *
 * A page does not place it itself: it passes `onReport` to [StardewBarTitle], which puts it at the bar's trailing
 * edge. [onClick] runs on each tap.
 *
 * iOS source: `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift:286-321` (`ReportIncorrectInfo`).
 */
@Composable
fun StardewReportButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .testTag(StardewReportButtonMetric.TEST_TAG)
            .defaultMinSize(minWidth = StardewNamedSize.Button.minimumHeight, minHeight = StardewNamedSize.Button.minimumHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            // The clickable above gives the node its role and click; this names it in full.
            .clearAndSetSemantics { contentDescription = StardewReportButtonMetric.LABEL }
            .padding(horizontal = StardewSpace.s),
    ) {
        Text(
            StardewReportButtonMetric.TITLE,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.tint),
        )
    }
}

/** The button's words and tag. iOS: `ReportIncorrectInfo`. */
object StardewReportButtonMetric {
    /** The visible word (iOS `barButtonTitle`). */
    const val TITLE: String = "Report"

    /** What TalkBack reads (iOS `accessibilityLabel`): the item page's own button title. */
    const val LABEL: String = ItemDetailStrings.REPORT_INCORRECT_INFO

    /** iOS `accessibilityIdentifier`. */
    const val TEST_TAG: String = "report_incorrect_info"
}
