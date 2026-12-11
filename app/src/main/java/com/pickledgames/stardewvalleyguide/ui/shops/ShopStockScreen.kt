package com.pickledgames.stardewvalleyguide.ui.shops

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.shops.ShopStockModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground

/** The stock page's test tags (iOS accessibility identifiers). */
object ShopStockMetric {
    /** The facts card (iOS `shops.facts`). */
    const val FACTS_TAG: String = "shops.facts"
}

/**
 * A shop's page (ASV-514): iOS `ShopStockView` and `ShopsFactCardHeader` (`Packages/ShopsFeature/Sources/ShopsFeature/
 * ShopsViews.swift:119-151` at `034ccf35`) and `ShopStockHostingController` (`ShopsFeature.swift:163-192`) over
 * ASV-511's [ShopStockModel]. The bar is the shop's name with the farm line and no co-op chrome (iOS `makeShopsScreen`
 * is not `coopScoped`), then the tracker with no boxes (list id `shops.stock`, "Search stock", Sort & filter with
 * "Relevant now"; section planks when the shop sells several kinds; the price at the trailing end) under its pinned
 * facts card, one TalkBack stop whose text is the facts. A row with an item opens it (its tap and its "Open <name>"
 * action, through [ShopStockModel.openItem]); a row with none is text.
 *
 * Until the farm is read the page draws its bar and the search alone. The search text is the model's own
 * ([ShopStockModel.search]), held with the model on the page's back-stack entry; the time is the model's, fixed when
 * the page opened. Nothing here writes (gate G4).
 */
@Composable
fun ShopStockScreen(model: ShopStockModel, farmName: String?, modifier: Modifier = Modifier) {
    val state by model.state.collectAsState()
    val search by model.search.collectAsState()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(model.title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            StardewTrackerList(
                listId = ShopStockModel.LIST_ID,
                rows = if (state.isLoaded) state.rows else emptyList(),
                menu = model.menu,
                placeholder = ShopStockModel.PLACEHOLDER,
                search = search,
                onSearchChange = { model.search.value = it },
                progressTitle = null,
                onToggle = null,
                onOpenItem = { id -> model.openItem(id) },
                header = if (state.isLoaded) {
                    { ShopFactsHeader(state.facts) }
                } else {
                    null
                },
            )
        }
    }
}

/** The shop's facts pinned over its stock: one card, one stop, its text the facts (iOS `ShopsFactCardHeader`). */
@Composable
private fun ShopFactsHeader(facts: String) {
    StardewFactCard(
        listOf(facts),
        Modifier.fillMaxWidth().padding(StardewSpace.s).testTag(ShopStockMetric.FACTS_TAG),
    )
}
