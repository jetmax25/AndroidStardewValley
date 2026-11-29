package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** One tab of the strip: its title (as shown) and its stable English key, which picks the icon and the test tag. */
@Immutable
data class StardewTab(val title: String, val key: String = title)

/**
 * The strip's look, as iOS `WoodTabStrip` sets it. Its two fills are iOS's own literals, not roles
 * (the iOS role table has no role for them either): legacy's `toggleTab` black at 30% and
 * `UIColor.blue` at 70%.
 */
object StardewWoodTabStripMetric {
    /** Legacy pixel icons by tab key. iOS: `WoodTabStrip.iconNames`. */
    val iconNames: Map<String, String> = mapOf(
        "Today" to "calandar_icon",
        "Villagers" to "Friendship_Icon",
        "Checklists" to "Check_Icon",
        "Farm" to "single_farm_icon",
        "Explore" to "Map_Icon",
    )

    /** iOS: `WoodTabStrip.unselectedFill`, `UIColor.black.withAlphaComponent(0.3)`. */
    val unselectedFill: Color = Color(red = 0f, green = 0f, blue = 0f, alpha = 0.3f)

    /** iOS: `WoodTabStrip.selectedFill`, `UIColor.blue.withAlphaComponent(0.7)`. */
    val selectedFill: Color = Color(red = 0f, green = 0f, blue = 1f, alpha = 0.7f)

    /** The buttons' height above the system navigation bar. iOS: `WoodTabStrip.buttonHeight`. */
    val buttonHeight = 49.dp

    /** iOS: the icon's 26 × 26 constraint. */
    val iconSide = 26.dp

    /** iOS: `button.layer.cornerRadius = 4` (`radius.field`'s value). */
    val buttonRadius = StardewRadius.field

    /** Between the buttons. iOS: `row.spacing = 2`. */
    val spacing = StardewSpace.hairline

    /** Between the icon and the title. iOS: `stack.spacing = 1`. */
    val iconTitleSpacing = 1.dp

    /** A button is at least its title plus this. iOS: `button.width >= label.width + 6`. */
    val titleClearance = 6.dp

    /** Only when the titles together are wider than the strip, a title shrinks down to this share of its size; it never wraps. iOS: `minimumScaleFactor`. */
    const val MINIMUM_SCALE: Float = 0.5f

    /** The tag of tab [key]'s button. iOS: `accessibilityIdentifier = "wood_tab_\(key)"`. */
    fun testTag(key: String): String = "wood_tab_$key"
}

/**
 * The wooden tab strip (`chrome.strip`, iOS SVG-168): the `sign` art drawn whole and stretched over
 * [StardewColors.wood], a button per tab with its pixel icon over its title, the chosen one filled
 * [StardewWoodTabStripMetric.selectedFill]. The buttons stand [StardewWoodTabStripMetric.buttonHeight]
 * tall above the system navigation bar, and the wood runs down to the screen's edge under it.
 *
 * Titles are white ([StardewColors.textPrimary]) in the `tile` role with its hard shadow, capped at
 * the role's own size (the strip does not grow with text size), one line. A long title widens its
 * button and narrows the others ([allocateTabWidths]); it shrinks only when the titles cannot all fit.
 * The Today and Explore icons are iOS template images, drawn white ([StardewArt.TEMPLATE_IMAGES]). Each button is one TalkBack tab named by its title, selected when chosen.
 * The strip only paints [selectedIndex]; [onSelect] is the host's router.
 *
 * iOS source: `StardewValleyGuide/StardewValleyGuide/Appearance/TabBarAppearance.swift` (`WoodTabStrip`).
 */
@Composable
fun StardewWoodTabStrip(
    tabs: List<StardewTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
) {
    val sign = rememberStardewBitmap(StardewArtTokens.PLANK)
    val wood = StardewTheme.colors.wood
    val metric = StardewWoodTabStripMetric
    val style = titleStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wood_tab_strip")
            .drawBehind {
                drawRect(wood)
                sign?.let { drawStretched(it) }
            }
            .windowInsetsPadding(windowInsets),
    ) {
        val required = tabs.map { tab ->
            with(density) {
                measurer.measure(tab.title, style, maxLines = 1, softWrap = false).size.width.toDp() + metric.titleClearance
            }.value
        }
        val available = (maxWidth - metric.spacing * (tabs.size - 1).coerceAtLeast(0)).value
        val widths = allocateTabWidths(available, required)
        Row(horizontalArrangement = Arrangement.spacedBy(metric.spacing)) {
            tabs.forEachIndexed { index, tab ->
                WoodTabButton(
                    tab = tab,
                    isSelected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    style = style,
                    modifier = Modifier.width(widths[index].dp),
                )
            }
        }
    }
}

/**
 * The buttons' widths (dp), as iOS's strip lays them out: equal where the titles allow; a title
 * that needs more than an equal share takes it from the others, rather than shrinking or clipping
 * (`row.distribution = .fill`, equal widths at high priority, each button at least its title plus
 * 6). Only when the titles together need more than [available] are they shared in proportion, and
 * the titles shrink to fit ([StardewWoodTabStripMetric.MINIMUM_SCALE]). iOS: `WoodTabStrip.init`.
 */
fun allocateTabWidths(available: Float, required: List<Float>): List<Float> {
    if (required.isEmpty()) return emptyList()
    val total = required.sum()
    if (total >= available) return required.map { available * it / total }
    val fixed = BooleanArray(required.size)
    while (true) {
        val free = required.indices.filter { !fixed[it] }
        val taken = required.indices.filter { fixed[it] }.fold(0f) { sum, it -> sum + required[it] }
        val share = (available - taken) / free.size
        val grown = free.filter { required[it] > share }
        if (grown.isEmpty()) return required.indices.map { if (fixed[it]) required[it] else share }
        grown.forEach { fixed[it] = true }
    }
}

/** The titles' style: `tile`, capped at its own size (the strip follows small text sizes but never grows past it). */
@Composable
private fun titleStyle(): TextStyle {
    val tile = StardewTextRole.Tile
    return StardewTheme.textStyle(tile, maximumSize = tile.defaultSize).copy(textAlign = TextAlign.Center)
}

@Composable
private fun WoodTabButton(
    tab: StardewTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    style: TextStyle,
    modifier: Modifier,
) {
    val metric = StardewWoodTabStripMetric
    val maximum = style.fontSize
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = metric.buttonHeight)
            .background(
                if (isSelected) metric.selectedFill else metric.unselectedFill,
                RoundedCornerShape(metric.buttonRadius),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .testTag(metric.testTag(tab.key))
            .clearAndSetSemantics {
                contentDescription = tab.title
                role = Role.Tab
                selected = isSelected
                onClick { onClick(); true }
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(metric.iconTitleSpacing),
            modifier = Modifier.padding(horizontal = metric.titleClearance / 2),
        ) {
            StardewArtImage(metric.iconNames[tab.key], Modifier.size(metric.iconSide))
            BasicText(
                text = tab.title,
                style = style,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = maximum * metric.MINIMUM_SCALE,
                    maxFontSize = maximum,
                ),
            )
        }
    }
}
