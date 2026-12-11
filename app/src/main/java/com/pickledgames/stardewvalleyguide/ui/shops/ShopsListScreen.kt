package com.pickledgames.stardewvalleyguide.ui.shops

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import com.pickledgames.stardewvalleyguide.shops.ShopTime
import com.pickledgames.stardewvalleyguide.shops.ShopsListModel
import com.pickledgames.stardewvalleyguide.shops.ShopsListState
import com.pickledgames.stardewvalleyguide.shops.TravelingCartAlert
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground

/** The Shops screens' words (iOS `ShopsFeatureFactory.title`, `cartItemsTitle`). */
object ShopsStrings {
    /** The list's bar title, equal to the Explore hub row's title. */
    const val TITLE: String = "Shops"

    /** The cart's bundle items page's bar title. */
    const val CART_ITEMS_TITLE: String = "Cart bundle items"
}

/** The Shops list's test tags (iOS accessibility identifiers). */
object ShopsListMetric {
    const val DAY_TAG: String = "shops.day"
    const val TIME_TAG: String = "shops.time"
    const val CART_ALERT_TAG: String = "shops.cartAlert"
    const val CART_ITEMS_TAG: String = "shops.cartItems"

    /** The time stepper's − and + buttons (touch only; TalkBack adjusts the one "Time" stop). */
    const val EARLIER_TAG: String = "shops.time.earlier"
    const val LATER_TAG: String = "shops.time.later"
}

/**
 * The Explore hub's Shops row (ASV-513): iOS `ShopsListView`, `ShopsListHeader`, `ShopsTimeStepper`
 * (`Packages/ShopsFeature/Sources/ShopsFeature/ShopsViews.swift:33-117` at `034ccf35`) and `ShopsListHostingController`
 * (`ShopsFeature.swift:132-161`) over ASV-512's [ShopsListModel]. The bar "Shops" with the farm line and no co-op chrome
 * (iOS `makeShopsScreen` is not `coopScoped`), then the tracker with no boxes ("Search shops", Sort & filter; each row
 * reads its status at the picked time and opens the shop's stock) under its pinned header: the day and the time
 * stepper in one card, and on the cart's days the Traveling Cart alert and, when it counts any item, the row to them.
 *
 * [model] is null while the tables load (the bar alone); until the farm is read the list draws its header alone. The
 * search text is the screen's saved state ([search], [onSearchChange]); the time is the model's, which the route keeps
 * in the screen's saved state (A13). Nothing here writes (gate G4).
 */
@Composable
fun ShopsListScreen(
    model: ShopsListModel?,
    farmName: String?,
    search: String,
    onSearchChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ShopsStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (model != null) ShopsList(model, search, onSearchChange)
        }
    }
}

@Composable
private fun ShopsList(model: ShopsListModel, search: String, onSearchChange: (String) -> Unit) {
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    StardewTrackerList(
        listId = ShopsListModel.LIST_ID,
        rows = if (state.isLoaded) state.rows else emptyList(),
        menu = model.menu,
        placeholder = ShopsListModel.PLACEHOLDER,
        search = search,
        onSearchChange = onSearchChange,
        progressTitle = null,
        onToggle = null,
        onOpen = { id -> model.open(id) },
        header = { ShopsListHeader(state, onStep = model::stepTime, onOpenCart = model::openCart) },
    )
}

/**
 * Pinned over the shops (iOS `ShopsListHeader`): the farm's day and the time stepper in one card, then, on the cart's
 * days, the alert (with the remix note on a remixed farm) and, when it counts any item, the opening row to them.
 */
@Composable
private fun ShopsListHeader(state: ShopsListState, onStep: (Int) -> Unit, onOpenCart: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier.fillMaxWidth().padding(StardewSpace.s),
    ) {
        StardewCard {
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                if (state.dayLine.isNotEmpty()) {
                    Text(
                        state.dayLine,
                        style = StardewTheme.textStyle(StardewTextRole.Body),
                        modifier = Modifier.testTag(ShopsListMetric.DAY_TAG),
                    )
                }
                ShopsTimeStepper(state, onStep)
            }
        }
        val alert = state.cartAlert
        if (alert != null) {
            val text = if (alert.isRemixed) "${alert.text}\n${TravelingCartAlert.REMIX_NOTE}" else alert.text
            StardewFactCard(listOf(text), Modifier.testTag(ShopsListMetric.CART_ALERT_TAG))
            // iOS `ShopsViews.swift:71-74`: the row only when the alert counts an item.
            if (alert.count > 0) {
                StardewRow(
                    title = ShopsListModel.CART_ITEMS_ROW_TITLE,
                    accessory = StardewRowAccessory.Opens,
                    onOpen = onOpenCart,
                    modifier = Modifier.testTag(ShopsListMetric.CART_ITEMS_TAG),
                )
            }
        }
    }
}

/**
 * The session's time picker (iOS `ShopsTimeStepper`): "Time: 9:00 AM" beside − and +, at least 44 dp. One TalkBack stop
 * named "Time" with the value "9:00 AM", adjusted by the slider gestures or its Increase / Decrease actions (iOS's one
 * adjustable stop); the − and + buttons are for touch only. A button at its end is dimmed and does nothing.
 */
@Composable
private fun ShopsTimeStepper(state: ShopsListState, onStep: (Int) -> Unit) {
    fun step(up: Boolean): Boolean {
        if (if (up) !state.canStepLater else !state.canStepEarlier) return false
        onStep(if (up) 1 else -1)
        return true
    }
    val place = StardewStepperCard.place(canDecrement = state.canStepEarlier, canIncrement = state.canStepLater)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
            .testTag(ShopsListMetric.TIME_TAG)
            .semantics(mergeDescendants = true) {
                contentDescription = ShopsListModel.TIME_LABEL
                stateDescription = ShopTime.text(state.time)
                progressBarRangeInfo = ProgressBarRangeInfo(current = place, range = 0f..2f, steps = 1)
                setProgress { target ->
                    when {
                        target > place -> step(up = true)
                        target < place -> step(up = false)
                        else -> false
                    }
                }
                customActions = listOf(
                    CustomAccessibilityAction(StardewStepperCard.INCREASE) { step(up = true) },
                    CustomAccessibilityAction(StardewStepperCard.DECREASE) { step(up = false) },
                )
            }
            .padding(vertical = StardewSpace.xxs),
    ) {
        Text(
            state.timeText,
            style = StardewTheme.textStyle(StardewTextRole.Body),
            modifier = Modifier.weight(1f),
        )
        TimeStepButton("−", enabled = state.canStepEarlier, tag = ShopsListMetric.EARLIER_TAG) { step(up = false) }
        TimeStepButton("+", enabled = state.canStepLater, tag = ShopsListMetric.LATER_TAG) { step(up = true) }
    }
}

/** The − / + button: [StardewStepperCard]'s look (iOS `stardewStepperTint`), 44 dp, no ripple (D3). */
@Composable
private fun TimeStepButton(sign: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(StardewNamedSize.Button.minimumHeight)
            .testTag(tag)
            .semantics { hideFromAccessibility() }
            .background(StardewTheme.colors.fillButton, RoundedCornerShape(StardewRadius.field))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA),
    ) {
        Text(sign, style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textOnFill))
    }
}
