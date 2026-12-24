package com.pickledgames.stardewvalleyguide.ui.pro

import com.pickledgames.stardewvalleyguide.l10n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pickledgames.stardewvalleyguide.pro.ProAlert
import com.pickledgames.stardewvalleyguide.pro.ProBenefit
import com.pickledgames.stardewvalleyguide.pro.ProModel
import com.pickledgames.stardewvalleyguide.pro.ProStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPromoButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/*
 * The Pro page (ASV-602). iOS source (`034ccf35`): `PurchasesFeatureViewController.swift` (`PurchasesFeatureRootView`):
 * the top of the `Pro_Page` art, the benefits card with the store's price, Purchase and Restore, and the two notes.
 */

/**
 * The page: the bar "Pro" over the backdrop, then one scrolling column. With Pro the card says so in place of the price,
 * and Purchase and the Ad-Free note are gone; Restore stays. Both buttons are disabled while a purchase or restore is in
 * flight. [onPurchase] starts a purchase over the screen's `Activity`.
 */
@Composable
fun ProScreen(model: ProModel, onPurchase: () -> Unit, modifier: Modifier = Modifier) {
    // StateFlows: the first frame already has the entitlement, so an owner never sees a price or Purchase.
    val isPro by model.isPro.collectAsState()
    val price by model.price.collectAsState()
    val busy by model.busy.collectAsState()
    val alert by model.alert.collectAsState()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ProStrings.TITLE, Modifier.padding(vertical = StardewSpace.s))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xl),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag(ProScreenMetric.ROOT_TAG)
                    .verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .padding(horizontal = StardewSpace.xl, vertical = StardewSpace.l),
            ) {
                StardewArtImage(
                    ProScreenMetric.TITLE_ART,
                    Modifier
                        .widthIn(max = ProScreenMetric.titleMaxWidth)
                        .fillMaxWidth()
                        .aspectRatio(ProScreenMetric.TITLE_RATIO)
                        .semantics {
                            contentDescription = ProStrings.TITLE_ART
                            heading()
                        },
                )
                NoteCard {
                    Line(ProStrings.PRO_TITLE, Modifier.semantics { heading() })
                    ProBenefit.entries.forEach { Line(tr(it.title)) }
                    val shownPrice = price
                    if (isPro) {
                        Line(ProStrings.YOU_HAVE_PRO)
                    } else if (shownPrice != null) {
                        Text(
                            shownPrice,
                            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clearAndSetSemantics { contentDescription = ProStrings.price(shownPrice) },
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.l),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!isPro) {
                        StardewPromoButton(ProStrings.PURCHASE, onClick = onPurchase, sparkle = true, enabled = !busy)
                    }
                    StardewPromoButton(ProStrings.RESTORE, onClick = model::restore, enabled = !busy)
                }
                NoteCard {
                    if (!isPro) Line(ProStrings.GRANDFATHERING)
                    Line(ProStrings.FREE_FOOTNOTE)
                }
            }
        }
    }
    alert?.let { ProAlertDialog(it, onDismiss = model::dismissAlert) }
}

/** A card of centred lines. */
@Composable
private fun NoteCard(content: @Composable () -> Unit) {
    StardewCard {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
            modifier = Modifier.fillMaxWidth(),
        ) {
            content()
        }
    }
}

/** Every line on a card is `rowTitle`, as iOS's (large text, which reads on the glass). It wraps, never truncates. */
@Composable
private fun Line(text: String, modifier: Modifier = Modifier) {
    Text(text, style = StardewTheme.textStyle(StardewTextRole.RowTitle), textAlign = TextAlign.Center, modifier = modifier)
}

/** [alert] with its "OK", drawn as More's alert. */
@Composable
private fun ProAlertDialog(alert: ProAlert, onDismiss: () -> Unit) {
    val colors = StardewTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .testTag(ProScreenMetric.ALERT_TAG)
                .semantics { paneTitle = tr(alert.title) }
                .width(ProScreenMetric.alertWidth)
                .clip(RoundedCornerShape(StardewRadius.card))
                .background(colors.surfaceCard),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
            ) {
                Text(
                    tr(alert.title),
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    tr(alert.message),
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
            }
            HorizontalDivider(thickness = (1f / LocalDensity.current.density).dp, color = colors.separator)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
                Text(
                    ProStrings.OK,
                    style = StardewTheme.textStyle(StardewTextRole.Body)
                        .copy(color = colors.tint, shadow = null, fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The page's tags and sizes. */
object ProScreenMetric {
    const val ROOT_TAG: String = "pro_root"
    const val ALERT_TAG: String = "pro_alert"

    /** The top of iOS's `Pro_Page` art: the badge and "Lifetime Pro Pass", with no price in it. */
    const val TITLE_ART: String = "Pro_Page_Title"

    /** The art's own size, 1242 × 371. */
    const val TITLE_RATIO: Float = 1242f / 371f

    /** iOS `frame(maxWidth: 500)`. */
    val titleMaxWidth = 500.dp

    /** iOS's alert width (270 pt), as More's. */
    val alertWidth = 270.dp
}
