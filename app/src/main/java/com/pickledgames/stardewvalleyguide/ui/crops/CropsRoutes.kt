package com.pickledgames.stardewvalleyguide.ui.crops

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.crops.FruitTreeRow
import com.pickledgames.stardewvalleyguide.crops.fruitTrees
import com.pickledgames.stardewvalleyguide.crops.known
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailScreen
import com.pickledgames.stardewvalleyguide.ui.map.MapRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Crops' routes (ASV-400; iOS the Farm hub's "Crops" row and the `.crops` / `.crop(name:)` routes,
 * `AppShellCoordinator.swift:319-324`, Today's `openCrops` 639-642, an item's "Crops details" 2388-2391). Registered on
 * every tab's graph by `farmDestinations`. ASV-420 puts the Crops list ([CropsScreen]) on `crops`; ASV-421 the crop page
 * ([CropPageScreen]) on `crop/{itemId}` and the fruit tree page ([FruitTreePageScreen]) on `fruitTree/{id}`; ASV-423
 * the harvest calculator ([HarvestCalculatorScreen]) on `crop/{itemId}/calculator`; ASV-424 My plantings
 * ([PlantingsScreen]) on `crops/plantings` (pushed from the Crops list's "My plantings" row and the calculator's).
 * ASV-481 puts the co-op player switcher on the Crops list's bar alone (iOS `coopScoped(.crops, …)` on the root builder,
 * `AppShellCoordinator.swift:711`); the pages pushed from it carry none.
 *
 * ASV-540 adds `fruitTree/{id}/item`: a fruit tree row of the list opens the fruit's item page with the tree page as its
 * "Crops details", as iOS does (`CropsListViewController.swift:348-359`: `openItem(tree.fruitItemID) {
 * makeFruitTreeDetail(tree) }`, through `cropsDeps`' `itemOpener(on: nav, domainName: "Crops")`,
 * `AppShellCoordinator.swift:717-721, 2349-2376`). The route is Crops' own, not an argument on the shell's `item/{id}`,
 * which is not this ticket's file (`StardewShell.kt` is a hotspot edited in order ASV-500, ASV-547, ASV-524; LANES rule
 * 14 keeps a feature's extra routes in its own route file); the screens stack as iOS's (the item page, then the tree
 * page). Both page lookups go through [com.pickledgames.stardewvalleyguide.crops.known].
 */

/** Crops' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object CropsRoutes {
    const val ITEM_ID: String = "itemId"
    const val ID: String = "id"

    /** The Crops list, on [tab]. */
    fun crops(tab: ShellTab): String = "${tab.route}/crops"

    /** My plantings, on [tab]. */
    fun plantings(tab: ShellTab): String = "${crops(tab)}/plantings"

    /** The crop page of the seed's or crop's item [itemId] (`(O)24`), on [tab]. */
    fun crop(tab: ShellTab, itemId: String): String = "${tab.route}/crop/${Uri.encode(itemId)}"

    /** The harvest calculator of the crop [itemId], on [tab]. */
    fun calculator(tab: ShellTab, itemId: String): String = "${crop(tab, itemId)}/calculator"

    /** The fruit tree page of [id], on [tab]. */
    fun fruitTree(tab: ShellTab, id: String): String = "${tab.route}/fruitTree/${Uri.encode(id)}"

    /** The item page of the fruit of the tree [treeId], whose "Crops details" opens [fruitTree], on [tab]. */
    fun fruitItem(tab: ShellTab, treeId: String): String = "${fruitTree(tab, treeId)}/item"

    internal fun cropPattern(tab: ShellTab): String = "${tab.route}/crop/{$ITEM_ID}"
    internal fun calculatorPattern(tab: ShellTab): String = "${cropPattern(tab)}/calculator"
    internal fun fruitTreePattern(tab: ShellTab): String = "${tab.route}/fruitTree/{$ID}"
    internal fun fruitItemPattern(tab: ShellTab): String = "${fruitTreePattern(tab)}/item"
}

/**
 * `crops` (the Crops list, ASV-420: the Farm hub's row on the Farm tab, Today's `openCrops` on Today), `crops/plantings`,
 * `crop/{itemId}`, `crop/{itemId}/calculator`, `fruitTree/{id}` and `fruitTree/{id}/item` on [tab], each registered once.
 */
fun NavGraphBuilder.cropsDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    val itemId = listOf(navArgument(CropsRoutes.ITEM_ID) { type = NavType.StringType })
    composable(CropsRoutes.crops(tab)) { CropsScreen(deps(tab), tab) }
    composable(CropsRoutes.plantings(tab)) { PlantingsScreen(deps(tab), tab) }
    composable(CropsRoutes.cropPattern(tab), arguments = itemId) { entry ->
        CropPageScreen(deps(tab), tab, entry.arguments?.getString(CropsRoutes.ITEM_ID).orEmpty())
    }
    composable(CropsRoutes.calculatorPattern(tab), arguments = itemId) { entry ->
        HarvestCalculatorScreen(deps(tab), tab, entry.arguments?.getString(CropsRoutes.ITEM_ID).orEmpty())
    }
    composable(
        CropsRoutes.fruitTreePattern(tab),
        arguments = listOf(navArgument(CropsRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        FruitTreePageScreen(deps(tab), tab, entry.arguments?.getString(CropsRoutes.ID).orEmpty())
    }
    composable(
        CropsRoutes.fruitItemPattern(tab),
        arguments = listOf(navArgument(CropsRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        FruitItemScreen(deps(tab), tab, entry.arguments?.getString(CropsRoutes.ID).orEmpty())
    }
}

/**
 * The item page of the fruit of the tree [treeId] (`FruitTrees.json`), its domain button "Crops details" (iOS
 * `domainName: "Crops"`) pushing the tree page on [tab]; its item links open on [tab] ([FarmDependencies.openItem]) and
 * its "Loved by" tiles push the villager on [tab]. The backdrop alone while the table loads. An id the table does not
 * hold, or a tree with a season name this build does not know (iOS's loader drops it), shows the item page of no item
 * (its own "This item isn't in the guide.").
 */
@Composable
private fun FruitItemScreen(deps: FarmDependencies, tab: ShellTab, treeId: String, modifier: Modifier = Modifier) {
    val trees by produceState<List<FruitTreeRow>?>(null, deps.guideData) { value = deps.guideData.fruitTrees().rows }
    val loaded = trees
    if (loaded == null) {
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val tree = loaded.known(treeId)
    ItemDetailScreen(
        itemId = tree?.fruitItemId.orEmpty(),
        onOpenItem = deps.openItem,
        onOpenDomain = { deps.push(CropsRoutes.fruitTree(tab, treeId)) },
        onOpenVillager = { name -> deps.push(ShellRoutes.villager(tab, name)) },
        modifier = modifier,
        domainName = ItemDetailStrings.DOMAIN_CROPS,
        // ASV-524: every item page has "Show on map" (iOS `makeItemScreen`); no fruit has a forage pin today.
        onShowOnMap = { focus -> deps.push(MapRoutes.mapFocus(tab, focus.pinId, focus.layer.raw)) },
    )
}
