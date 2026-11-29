package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * A rounded card of [StardewColors.surfaceCard] glass (`radius.card`, `space.m` padding) with
 * [StardewColors.textPrimary] on it: a block of facts. Flat, as every Stardew surface.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewCard.swift` (`StardewCard`).
 */
@Composable
fun StardewCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StardewTheme.colors.surfaceCard, RoundedCornerShape(StardewRadius.card))
            .padding(StardewSpace.m),
        content = content,
    )
}

/** Whether a promo button's sparkle drifts (false under Reduce Motion or without a sparkle). For tests. */
val StardewSparkleRunning = SemanticsPropertyKey<Boolean>("StardewSparkleRunning")
private var SemanticsPropertyReceiver.sparkleRunning by StardewSparkleRunning

/**
 * The one promotional button (iOS `StardewPromoButtonStyle`): [StardewColors.fillPromo],
 * `radius.promo`, `elevation.promo`'s shadow, white `sectionHeader` text, at most 300 dp wide and at
 * least 75 dp tall. With [sparkle], `BG_FX_sparkle` drifts through it at 25% over `motion.ambient`
 * (10 s, linear, repeating), which never starts under Reduce Motion (the sparkle then holds at `sparkleStart`); a press dims it to 85% over
 * `motion.press`. The sparkle is for the paid offer only; the Pro gate's button has none.
 */
@Composable
fun StardewPromoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sparkle: Boolean = false,
    enabled: Boolean = true,
    hint: String? = null,
) {
    val colors = StardewTheme.colors
    val metric = StardewNamedSize.PromoButton
    val reduceMotion = StardewMotion.rememberReduceMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val opacity by animateFloatAsState(
        targetValue = if (pressed) PRESSED_OPACITY else 1f,
        animationSpec = StardewMotion.press.spec(reduceMotion),
        label = "promoPressed",
    )
    val sparkleBitmap = if (sparkle) rememberStardewBitmap(StardewArt.SPARKLE) else null
    val drifts = sparkle && StardewMotion.ambient.shouldRun(reduceMotion)
    // Drifts from `sparkleStart` to rest; under Reduce Motion it holds at `sparkleStart`, as iOS (`drifted` stays false).
    val progress = if (drifts) {
        val transition = rememberInfiniteTransition(label = "promoSparkle")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            // Only reached while the token runs (not under Reduce Motion), so its full duration.
            animationSpec = infiniteRepeatable(
                tween(StardewMotion.ambient.durationMillis(reduceMotion), easing = StardewMotion.ambient.curve.easing),
                RepeatMode.Restart,
            ),
            label = "drift",
        )
    } else {
        null
    }
    val shape = RoundedCornerShape(StardewRadius.promo)
    val soft = StardewElevation.promo
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(max = metric.maximumWidth)
            .fillMaxWidth()
            .defaultMinSize(minHeight = metric.minimumHeight)
            .alpha(opacity)
            .shadow(
                elevation = soft.radius,
                shape = shape,
                ambientColor = colors.shadowSoft.copy(alpha = soft.opacity),
                spotColor = colors.shadowSoft.copy(alpha = soft.opacity),
            )
            .clip(shape)
            .background(colors.fillPromo)
            // Drawn behind the text and never sizing the button, as iOS's `.background` art.
            .drawBehind { sparkleBitmap?.let { drawSparkle(it, 1f - (progress?.value ?: 0f)) } }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(text, hint).joinToString(". ")
                role = Role.Button
                sparkleRunning = drifts
                if (enabled) onClick { onClick(); true }
            },
    ) {
        Text(
            text = text,
            style = StardewTheme.textStyle(StardewTextRole.SectionHeader).copy(
                color = colors.textOnFill.copy(alpha = if (enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA),
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = StardewSpace.m),
        )
    }
}

/**
 * The sparkle at its own size (one image pixel per dp, as one iOS point), centred and moved by
 * [away] (1 at `sparkleStart`, 0 at rest), at `sparkleOpacity`.
 */
private fun DrawScope.drawSparkle(image: ImageBitmap, away: Float) {
    val metric = StardewNamedSize.PromoButton
    val width = image.width * density
    val height = image.height * density
    val left = (size.width - width) / 2 + metric.sparkleStartX.toPx() * away
    val top = (size.height - height) / 2 + metric.sparkleStartY.toPx() * away
    drawImage(
        image = image,
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
        alpha = metric.SPARKLE_OPACITY,
    )
}

/** A pressed button's opacity. iOS: `configuration.isPressed ? 0.85 : 1.0`. */
private const val PRESSED_OPACITY: Float = 0.85f

/**
 * The Pro gate (iOS GUIDELINES "Offer page", INVENTORY "Pro gate"): with [isPro], [content]; without,
 * a [StardewCard] naming the feature in `rowTitle` (a heading, wrapping), and below it the "Unlock
 * Pro" [StardewPromoButton] without sparkle, which calls [onShowPaywall]. It knows no feature and no
 * purchase code.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/ProGateView.swift` (`ProGateView`).
 */
@Composable
fun StardewProGate(
    isPro: Boolean,
    featureName: String,
    onShowPaywall: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (isPro) {
        content()
        return
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier.fillMaxWidth(),
    ) {
        StardewCard {
            Text(
                featureName,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            )
        }
        StardewPromoButton(
            text = StardewComponentStrings.UNLOCK_PRO,
            onClick = onShowPaywall,
            hint = StardewComponentStrings.OPENS_PRO_PAGE,
        )
    }
}
