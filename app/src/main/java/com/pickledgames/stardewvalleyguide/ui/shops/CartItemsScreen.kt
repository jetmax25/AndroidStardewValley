package com.pickledgames.stardewvalleyguide.ui.shops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.shops.CartItemsModel
import com.pickledgames.stardewvalleyguide.shops.CartItemsState
import com.pickledgames.stardewvalleyguide.shops.TravelingCartAlert
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The cart's items page's test tags (iOS accessibility identifiers). */
object CartItemsMetric {
    /** A line's row: `shops.cart.<bundle>/<name>` (the line's id). */
    fun lineTag(id: String): String = "shops.cart.$id"
}

/**
 * The open bundle items the Traveling Cart can sell (ASV-513): iOS `CartItemsView` / `CartItemsContent`
 * (`Packages/ShopsFeature/Sources/ShopsFeature/ShopsViews.swift:155-200` at `034ccf35`) and
 * `CartItemsHostingController` (`ShopsFeature.swift:194-213`) over ASV-512's [CartItemsModel]. The bar "Cart bundle
 * items" (iOS sets the title alone: no farm line, no co-op chrome), then the remix note on a remixed farm, then one row
 * per item read "<name>, <bundle>" (an item the item graph knows draws its sprite and opens its page through [onOpen];
 * one it does not know is text), or [CartItemsModel.EMPTY_TEXT] when there is none. The bar alone until loaded.
 */
@Composable
fun CartItemsScreen(
    state: CartItemsState,
    graph: ItemGraph?,
    onOpen: (CartItemsModel.Line) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ShopsStrings.CART_ITEMS_TITLE, Modifier.padding(vertical = StardewSpace.s))
            if (state.isLoaded) CartItemsContent(state, graph, onOpen)
        }
    }
}

@Composable
private fun CartItemsContent(state: CartItemsState, graph: ItemGraph?, onOpen: (CartItemsModel.Line) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m),
    ) {
        if (state.isRemixed) StardewFactCard(listOf(TravelingCartAlert.REMIX_NOTE))
        if (state.lines.isEmpty()) {
            StardewFactCard(listOf(CartItemsModel.EMPTY_TEXT))
        } else {
            Column(Modifier.fillMaxWidth()) {
                state.lines.forEach { line ->
                    val itemId = line.itemId
                    if (itemId != null) {
                        StardewRow(
                            title = line.name,
                            subtitle = line.bundleName,
                            sprite = ItemSprite.of(graph, itemId, line.name),
                            showsSprite = true,
                            accessory = StardewRowAccessory.Opens,
                            onOpen = { onOpen(line) },
                            modifier = Modifier.testTag(CartItemsMetric.lineTag(line.id)),
                        )
                    } else {
                        StardewRow(
                            title = line.name,
                            subtitle = line.bundleName,
                            accessory = StardewRowAccessory.None,
                            modifier = Modifier.testTag(CartItemsMetric.lineTag(line.id)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(StardewSpace.xl))
    }
}
