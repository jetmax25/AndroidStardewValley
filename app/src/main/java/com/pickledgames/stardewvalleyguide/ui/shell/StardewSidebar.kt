package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTab
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric

/** The sidebar's measures and tags. */
object StardewSidebarMetric {
    const val TAG = "shell_sidebar"

    /** The tag of the row keyed [key] (the stable English name, never the translated title). */
    fun rowTag(key: String): String = "shell_sidebar_$key"

    val minimumRowHeight = 48.dp
    val iconSide = StardewWoodTabStripMetric.iconSide
}

/**
 * The split layout's sidebar (ASV-670, iOS `StardewSidebarViewController` at `034ccf35`): one row per tab, in the
 * strip's order, with the strip's icon and the tab's title, the chosen one filled as the strip fills it and marked
 * `selected`. No title, no hide button or swipe. [width] is the rows' width; the window's insets on the start side are
 * added to it, and the list scrolls when the window (less the keyboard) is shorter than its rows.
 *
 * A title wraps between words only: where its longest word does not fit beside the icon (large text), the title goes
 * under the icon.
 */
@Composable
fun StardewSidebar(
    tabs: List<StardewTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    width: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier
            .fillMaxHeight()
            .background(StardewTheme.colors.surfaceScreen)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Start + WindowInsetsSides.Top + WindowInsetsSides.Bottom,
                ),
            )
            .width(width)
            .testTag(StardewSidebarMetric.TAG)
            .verticalScroll(rememberScrollState())
            .selectableGroup()
            .padding(StardewSpace.s),
    ) {
        tabs.forEachIndexed { index, tab ->
            SidebarRow(tab, index == selectedIndex, width - StardewSpace.s * 4) { onSelect(index) }
        }
    }
}

/** One row; [inner] is the width between its own paddings. */
@Composable
private fun SidebarRow(tab: StardewTab, isSelected: Boolean, inner: Dp, onClick: () -> Unit) {
    val style = StardewTheme.textStyle(StardewTextRole.Body)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val longestWord = remember(tab.title, style, density) {
        with(density) {
            tab.title.split(' ').maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }.toDp()
        }
    }
    val beside = longestWord <= inner - StardewSidebarMetric.iconSide - StardewSpace.s
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val shape = RoundedCornerShape(StardewRadius.field)
    val row = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = StardewSidebarMetric.minimumRowHeight)
        .background(if (isSelected) StardewWoodTabStripMetric.selectedFill else Color.Transparent, shape)
        .border(2.dp, if (focused) StardewTheme.colors.tint else Color.Transparent, shape)
        .selectable(
            selected = isSelected,
            interactionSource = interactions,
            indication = null,
            role = Role.Tab,
            onClick = onClick,
        )
        .testTag(StardewSidebarMetric.rowTag(tab.key))
        .padding(StardewSpace.s)
    val icon: @Composable () -> Unit = {
        StardewArtImage(StardewWoodTabStripMetric.iconNames[tab.key], Modifier.size(StardewSidebarMetric.iconSide))
    }
    if (beside) {
        Row(row, Arrangement.spacedBy(StardewSpace.s), Alignment.CenterVertically) {
            icon()
            Text(tab.title, style = style)
        }
    } else {
        Column(row, Arrangement.spacedBy(StardewSpace.xs)) {
            icon()
            Text(tab.title, style = style)
        }
    }
}
