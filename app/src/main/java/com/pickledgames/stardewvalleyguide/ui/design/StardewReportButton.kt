package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.pickledgames.stardewvalleyguide.feedback.FeedbackAlertHost
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * The bar's **Report** button (iOS `installReportIncorrectInfoButton`, SVG-003 / SVG-154): the word "Report" as iOS
 * draws a bar button's title (`StardewTheme` bar button appearance): `callout` (Pixellari 16) capped at
 * [StardewTypography.BAR_BUTTON_MAXIMUM] (22) however large the font scale, with no shadow, in the bar's
 * [StardewColors.tint]; at 60% while pressed ([StardewReportButtonMetric.PRESSED_ALPHA], UIKit's highlighted bar
 * button); 44 dp to hit each way, with no Material ripple (D3). TalkBack reads it as a button named in full, "Report
 * incorrect info" (iOS keeps the short word visible and the full label spoken); test tag
 * [StardewReportButtonMetric.TEST_TAG], iOS's accessibility identifier.
 *
 * A page with a [StardewBarTitle] passes `onReport` to it, which places this button at the bar's trailing edge with
 * the title centred clear of it. A page whose bar is not a [StardewBarTitle] places this button at its bar's trailing
 * edge itself. [onClick] runs on each tap.
 *
 * iOS source: `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift:286-321` (`ReportIncorrectInfo`).
 */
@Composable
fun StardewReportButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .testTag(StardewReportButtonMetric.TEST_TAG)
            .defaultMinSize(minWidth = StardewNamedSize.Button.minimumHeight, minHeight = StardewNamedSize.Button.minimumHeight)
            .clickable(
                interactionSource = interaction,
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
            style = StardewTheme.textStyle(StardewTextStyle.Callout, StardewTypography.BAR_BUTTON_MAXIMUM)
                .copy(color = StardewTheme.colors.tint),
            modifier = Modifier.alpha(if (pressed) StardewReportButtonMetric.PRESSED_ALPHA else 1f),
        )
    }
}

/**
 * A reportable page's Report action (iOS `installReportIncorrectInfoButton { screen.reportContext }`, ASV-352: shared by
 * every page with a bar Report, ASV-351's `villagerReport` among them): sends [context], read on each tap, as a
 * data-issue email through [feedback], and hosts that composer's "Email Not Available" alert. Null when [feedback] is
 * null (a host with no shell), so the bar draws no button. Pass the result to [StardewBarTitle]'s `onReport`, or to
 * [StardewReportButton] on a page whose bar is not a [StardewBarTitle].
 */
@Composable
fun stardewReport(feedback: FeedbackComposer?, context: () -> String): (() -> Unit)? {
    feedback ?: return null
    FeedbackAlertHost(feedback)
    return { feedback.present(FeedbackKind.DATA_ISSUE, context()) }
}

/** The button's words and tag. iOS: `ReportIncorrectInfo`. */
object StardewReportButtonMetric {
    /** The visible word (iOS `barButtonTitle`). */
    val TITLE: String get() = tr("Report")

    /** What TalkBack reads (iOS `accessibilityLabel`): the item page's own button title. */
    val LABEL: String get() = ItemDetailStrings.REPORT_INCORRECT_INFO

    /** The title's opacity while pressed (UIKit's highlighted bar button). */
    const val PRESSED_ALPHA: Float = 0.6f

    /** iOS `accessibilityIdentifier`. */
    const val TEST_TAG: String = "report_incorrect_info"
}
