package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * The plain Stardew button (iOS `.buttonStyle(.stardew)`): [title] in `rowTitle`, centred and
 * wrapping, in [StardewColors.textOnFill] on a [StardewColors.fillButton] fill with `radius.card`
 * corners, 20 dp across and 12 dp down around the text, as wide as its place and never under 44 dp
 * tall. A press dims it to 85% over `motion.press` (none under Reduce Motion). Disabled, it keeps its
 * fill, dims its text to `DISABLED_TEXT_ALPHA` and does not fire. One TalkBack stop, a button named
 * by its title. Flat, with no Material ripple.
 *
 * With an [icon] (iOS `UIButton.stardew` with `configuration.image`, `imagePlacement = .top`, as the
 * villager page's Schedule button, `makeScheduleButton`): the icon over the title,
 * [StardewButtonMetric.iconGap] apart, [StardewButtonMetric.iconPadding] all round, as wide as its
 * content (the caller sizes it). The icon is art only: TalkBack reads the button by its title alone.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewButtonStyles.swift`
 * (`StardewButtonStyle`, `StardewButtonBody`) and `StardewButton.swift` (`StardewButtonMetric`).
 */
@Composable
fun StardewButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    val colors = StardewTheme.colors
    val reduceMotion = StardewMotion.rememberReduceMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val opacity by animateFloatAsState(
        targetValue = if (pressed) StardewButtonMetric.PRESSED_OPACITY else 1f,
        animationSpec = StardewMotion.press.spec(reduceMotion),
        label = "buttonPressed",
    )
    val text: @Composable () -> Unit = {
        Text(
            text = title,
            style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(
                color = colors.textOnFill.copy(alpha = if (enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA),
            ),
            textAlign = TextAlign.Center,
        )
    }
    val look = Modifier
        .defaultMinSize(minHeight = StardewButtonMetric.minimumHeight)
        .alpha(opacity)
        .background(colors.fillButton, RoundedCornerShape(StardewButtonMetric.cornerRadius))
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
    if (icon == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .then(look)
                .padding(horizontal = StardewButtonMetric.paddingHorizontal, vertical = StardewButtonMetric.paddingVertical),
        ) {
            text()
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StardewButtonMetric.iconGap, Alignment.CenterVertically),
            modifier = modifier
                .then(look)
                .clearAndSetSemantics {
                    contentDescription = title
                    role = Role.Button
                    if (enabled) onClick { onClick(); true } else disabled()
                }
                .padding(StardewButtonMetric.iconPadding),
        ) {
            icon()
            text()
        }
    }
}

/** The button's metrics. iOS: `StardewButtonMetric` and the style's literal padding. */
internal object StardewButtonMetric {
    val cornerRadius = StardewRadius.card
    val minimumHeight = StardewNamedSize.Button.minimumHeight
    val paddingHorizontal = 20.dp
    val paddingVertical = 12.dp

    /** With an icon: between the icon and the title (iOS `imagePadding = 4`), and all round (iOS `contentInsets`, `StardewSpace.s`). */
    val iconGap = 4.dp
    val iconPadding = StardewSpace.s

    /** A pressed button's opacity. iOS: `configuration.isPressed ? 0.85 : 1.0`. */
    const val PRESSED_OPACITY: Float = 0.85f
}
