package com.pickledgames.stardewvalleyguide.ui.shell

import android.util.Log
import com.pickledgames.stardewvalleyguide.assistant.AppDestination
import com.pickledgames.stardewvalleyguide.assistant.AssistantDestinations
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import androidx.navigation.NavHostController

/** Where a link in the app goes: iOS `AppShellRoute` at `034ccf35`. */
sealed interface ShellLink {
    data object Villagers : ShellLink
    data class Villager(val name: String) : ShellLink
    data object Fishing : ShellLink
    data class Fish(val name: String) : ShellLink
    data object Crops : ShellLink
    data class Crop(val name: String) : ShellLink
    data object CommunityCenter : ShellLink
    data class Item(val id: String) : ShellLink
    data object Purchases : ShellLink
    data object Today : ShellLink
    data object Perfection : ShellLink
}

/**
 * The link for an assistant destination (iOS `AppNavigationCoordinator.route(for:)`): the knowledge bundle's seven
 * shapes, `purchase`, and the item shape. Anything else opens Villagers, never Pro.
 */
fun shellLinkOf(destination: AppDestination): ShellLink {
    val args = destination.navArgs
    return when {
        destination.outerTab == "villager" && destination.innerTab == 0 ->
            args["Villager"]?.let(ShellLink::Villager) ?: ShellLink.Villagers
        destination.outerTab == "checklist" && destination.innerTab == 0 -> ShellLink.CommunityCenter
        destination.outerTab == "checklist" && destination.innerTab == 1 ->
            args["Fish"]?.let(ShellLink::Fish) ?: ShellLink.Fishing
        destination.outerTab == "farm" && destination.innerTab == 0 ->
            args["Crop"]?.let(ShellLink::Crop) ?: ShellLink.Crops
        destination.outerTab == "purchase" -> ShellLink.Purchases
        else -> AssistantDestinations.itemId(destination)?.let(ShellLink::Item) ?: unknown(destination)
    }
}

private fun unknown(destination: AppDestination): ShellLink {
    Log.d("ShellLinks", "unknown destination $destination, opening Villagers")
    return ShellLink.Villagers
}

/**
 * What a link puts on screen: [tab]'s stack becomes its hub, then [list], then [detail]. [pro] is the Pro page, which
 * has its own opener.
 */
data class ShellTarget(val tab: ShellTab, val list: String? = null, val detail: String? = null, val pro: Boolean = false)

/**
 * [link]'s target (iOS `AppShellCoordinator.open(_:)` and `openItemRoute`). A name the tables do not hold stops at the
 * list; a fish's or crop's item id opens as that fish or crop; an unknown item opens the Explore hub.
 */
suspend fun shellTargetOf(link: ShellLink, guideData: GuideData): ShellTarget = when (link) {
    ShellLink.Villagers -> villagers(null)
    is ShellLink.Villager -> villagers(guideData.villagers().rows.firstOrNull { it.name == link.name }?.name)
    ShellLink.Fishing -> fishing(null)
    is ShellLink.Fish -> fishing(guideData.fish().rows.firstOrNull { it.name == link.name }?.itemId)
    ShellLink.Crops -> crops(null)
    is ShellLink.Crop -> crops(guideData.crops().rows.firstOrNull { it.name == link.name }?.itemId)
    ShellLink.CommunityCenter -> ShellTarget(ShellTab.Checklists, ChecklistsHubRoute.CommunityCenter.route)
    ShellLink.Purchases -> ShellTarget(ShellTab.Explore, pro = true)
    ShellLink.Today -> ShellTarget(ShellTab.Today)
    ShellLink.Perfection -> ShellTarget(ShellTab.Checklists, ChecklistsHubRoute.Perfection.route)
    is ShellLink.Item -> item(link.id, guideData)
}

private suspend fun item(id: String, guideData: GuideData): ShellTarget {
    guideData.fish().rows.firstOrNull { it.itemId == id }?.let { return fishing(it.itemId) }
    guideData.crops().rows.firstOrNull { it.itemId == id }?.let { return crops(it.itemId) }
    val known = guideData.itemGraph().item(id) != null
    if (!known) Log.d("ShellLinks", "no item $id, opening Explore")
    return ShellTarget(ShellTab.Explore, detail = if (known) ShellRoutes.item(ShellTab.Explore, id) else null)
}

private fun villagers(name: String?) = ShellTarget(
    ShellTab.Villagers,
    ShellRoutes.villagerList(ShellTab.Villagers),
    name?.let { ShellRoutes.villager(ShellTab.Villagers, it) },
)

// A fish or a crop opens its item page, as its list row does (iOS `makeFishItemScreen`, `makeCropItemScreen`): that page
// has the "Fishing details" and "Crops details" rows.
private fun fishing(itemId: String?) = ShellTarget(
    ShellTab.Checklists,
    FishingRoutes.hub,
    itemId?.let { ShellRoutes.item(ShellTab.Checklists, it) },
)

private fun crops(itemId: String?) = ShellTarget(
    ShellTab.Farm,
    CropsRoutes.crops(ShellTab.Farm),
    itemId?.let { ShellRoutes.item(ShellTab.Farm, it) },
)

/**
 * Puts [target] on screen (iOS `AppNavigationCoordinator.open`): its tab, that tab's stack replaced by the list and
 * then the detail. It is a link, not the player leaving a page: the tab's detail column closes and the page it takes
 * off is not timed for an ad. Call it on the main thread, once the shell's graph is set.
 */
fun NavHostController.openShellLink(target: ShellTarget, columns: DetailColumns, navigator: ShellNavigator) {
    if (target.pro) {
        columns.openPro()
        return
    }
    columns.close(target.tab, userLeft = false)
    columns.forgetContent()
    openTabRoot(target.tab)
    target.list?.let(::navigate)
    target.detail?.let(navigator::push)
}
