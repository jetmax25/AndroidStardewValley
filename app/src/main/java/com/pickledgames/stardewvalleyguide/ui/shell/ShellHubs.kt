package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Immutable
import com.pickledgames.stardewvalleyguide.ui.checklists.checklistsHubRowRoute
import com.pickledgames.stardewvalleyguide.ui.explore.exploreHubRowRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmHubRowRoute
import com.pickledgames.stardewvalleyguide.ui.villagers.villagersHubRowRoute

/**
 * The shell's five tabs, in the strip's order. [key] is the stable English name the strip picks
 * the icon and test tag by (iOS `ShellTabItem.key`); [title] is the words shown, which are also
 * the hub's bar title.
 *
 * iOS source: `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:277`
 * (`tabs.viewControllers = [today, villagers, checklists, farm, explore]`).
 */
enum class ShellTab(val key: String, val title: String) {
    Today("Today", "Today"),
    Villagers("Villagers", "Villagers"),
    Checklists("Checklists", "Checklists"),
    Farm("Farm", "Farm"),
    Explore("Explore", "Explore");

    /** The tab's navigation graph. */
    val route: String get() = "tab/$key"

    /** The tab's first screen: its hub, or the Today placeholder. */
    val rootRoute: String get() = "tab/$key/root"

    /** The "Coming soon" screen for row [row] of this tab's hub. */
    fun comingSoonRoute(row: Int): String = "tab/$key/soon/$row"

    internal val comingSoonPattern: String get() = "tab/$key/soon/{$ROW_ARGUMENT}"

    /**
     * Where row [row] of this tab's hub goes: the Villagers tab's rows open that tab's own routes
     * ([villagersHubRowRoute], ASV-167), the Checklists tab's rows that tab's own routes
     * ([checklistsHubRowRoute], ASV-200), the Farm hub's rows the Farm features' routes on the Farm tab
     * ([farmHubRowRoute], ASV-400: `tab/Farm/farmSettings` … `tab/Farm/notes`, Fish Ponds `tab/Farm/fishPonds`), the
     * Explore hub's rows the Explore features' routes on the Explore tab ([exploreHubRowRoute], ASV-500:
     * `tab/Explore/map` … `tab/Explore/more`, Pro `tab/Explore/pro`); a row with no route of its own opens its
     * [comingSoonRoute].
     */
    fun hubRowRoute(row: Int): String = when (this) {
        Villagers -> villagersHubRowRoute(row)
        Checklists -> checklistsHubRowRoute(row)
        Farm -> farmHubRowRoute(row)
        Explore -> exploreHubRowRoute(row)
        Today -> null
    } ?: comingSoonRoute(row)

    /** The hub's rows, in iOS order; Today has no hub. */
    val hubRows: List<ShellHubRow> get() = ShellHubs.rows(this)

    internal companion object {
        const val ROW_ARGUMENT = "row"
    }
}

/**
 * One hub destination as iOS registers it (`HubRow(title:icon:group:…)`): [icon] is the iOS asset
 * name, resolved through `SpriteResolver`. [showsCurrentFarm] puts the current farm's display name
 * under the title (iOS: the Farm Settings row's `subtitle` closure).
 */
@Immutable
data class ShellHubRow(
    val title: String,
    val icon: String,
    val group: String,
    val showsCurrentFarm: Boolean = false,
)

/**
 * Every hub row iOS has, per tab, in iOS order, transcribed from
 * `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` at `034ccf35`
 * (`makeRootTabBarController`, lines 178–279). Each tab's rows open their features' routes
 * ([ShellTab.hubRowRoute]: Villagers ASV-167, Checklists ASV-200, Farm ASV-400, Explore ASV-500), each Coming soon
 * until its screen lands; Goal Planner opens its screen (ASV-612), Crop Planner's route is Coming soon until ASV-616,
 * and Pro opens the Pro page (ASV-602).
 */
object ShellHubs {

    private const val GUIDES = "Guides"
    private const val APP = "App"
    private const val VILLAGERS = "Villagers"
    private const val TOWN = "Town"
    private const val SKILLS = "Skills"
    private const val PROGRESS = "Progress"
    private const val YOUR_FARM = "Your Farm"
    private const val PLANNING = "Planning"

    /** iOS lines 207–214. */
    val villagers: List<ShellHubRow> = listOf(
        ShellHubRow("Villagers", "Lewis", VILLAGERS),
        ShellHubRow("Gifts", "Golden_Pumpkin", VILLAGERS),
        ShellHubRow("Birthdays", "CakeIcon", VILLAGERS),
        ShellHubRow("Heart Events", "Fairy_Rose", VILLAGERS),
        ShellHubRow("Friendship", "Pink_Cake", VILLAGERS),
    )

    /** iOS lines 217–242. */
    val checklists: List<ShellHubRow> = listOf(
        ShellHubRow("Community Center", "Spring_Crops_Bundle", TOWN),
        ShellHubRow("Museum", "Ancient_Doll", TOWN),
        ShellHubRow("Quests", "Bulletin_Board", TOWN),
        ShellHubRow("Secret Notes", "Dwarf_Scroll_I", TOWN),
        ShellHubRow("Raccoon Requests", "Hazelnut", TOWN),
        ShellHubRow("Fishing", "Fish_Icon", SKILLS),
        ShellHubRow("Cooking", "Fried_Egg", SKILLS),
        ShellHubRow("Monsters", "Slime", SKILLS),
        ShellHubRow("Crafting", "Sprinkler", SKILLS),
        ShellHubRow("Books", "Lost Book", SKILLS),
        ShellHubRow("Perfection", "Prismatic_Shard", PROGRESS),
        ShellHubRow("Skills", "Iridium_Bar", PROGRESS),
        ShellHubRow("Achievements", "Golden_Mask", PROGRESS),
        ShellHubRow("Equipment", "Ancient_Sword", PROGRESS),
    )

    /** iOS lines 243–273. Farm Settings shows the current farm (iOS line 249). */
    val farm: List<ShellHubRow> = listOf(
        ShellHubRow("Farm Settings", "House", YOUR_FARM, showsCurrentFarm = true),
        ShellHubRow("Farms", "Barn", YOUR_FARM),
        ShellHubRow("Import from Save", "Traveling_Cart", YOUR_FARM),
        ShellHubRow("Crops", "Strawberry", PLANNING),
        ShellHubRow("Machines", "Keg", PLANNING),
        ShellHubRow("Animals", "Egg", PLANNING),
        ShellHubRow("Buildings", "Hardwood", PLANNING),
        ShellHubRow("Fish Ponds", "Roe", PLANNING),
        ShellHubRow("Notes & To-dos", "Dwarf_Scroll_II", PLANNING),
        ShellHubRow("Goal Planner", "Golden_Relic", PLANNING),
        ShellHubRow("Crop Planner", "Parsnip_Seeds", PLANNING),
    )

    /** iOS lines 191–205. */
    val explore: List<ShellHubRow> = listOf(
        ShellHubRow("Map", "Map", GUIDES),
        ShellHubRow("Ginger Island", "Mango_Sticky_Rice", GUIDES),
        ShellHubRow("Cave Guide", "Geode", GUIDES),
        ShellHubRow("Calendar", "Jack-O-Lantern", GUIDES),
        ShellHubRow("Shops", "Pierre", GUIDES),
        ShellHubRow("Pro", "Gold", APP),
        ShellHubRow("More", "Lost Book", APP),
    )

    fun rows(tab: ShellTab): List<ShellHubRow> = when (tab) {
        ShellTab.Today -> emptyList()
        ShellTab.Villagers -> villagers
        ShellTab.Checklists -> checklists
        ShellTab.Farm -> farm
        ShellTab.Explore -> explore
    }
}
