package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The shell's tabs and hub rows equal iOS's (ASV-007). Every expected row below is transcribed by
 * hand from `Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift` at `034ccf35`, with the
 * line it is on, so a change to [ShellHubs] that drifts from iOS fails here.
 */
class ShellHubsTest {

    /** One iOS `HubRow(title:icon:group:…)`, with its line in `AppShellCoordinator.swift` at `034ccf35`. */
    private data class Ios(val line: Int, val title: String, val icon: String, val group: String)

    private val iosVillagers = listOf(
        Ios(208, "Villagers", "Lewis", "Villagers"),
        Ios(209, "Gifts", "Golden_Pumpkin", "Villagers"),
        Ios(210, "Birthdays", "CakeIcon", "Villagers"),
        Ios(211, "Heart Events", "Fairy_Rose", "Villagers"),
        Ios(213, "Friendship", "Pink_Cake", "Villagers"),
    )

    private val iosChecklists = listOf(
        Ios(218, "Community Center", "Spring_Crops_Bundle", "Town"),
        Ios(220, "Museum", "Ancient_Doll", "Town"),
        Ios(222, "Quests", "Bulletin_Board", "Town"),
        Ios(224, "Secret Notes", "Dwarf_Scroll_I", "Town"),
        Ios(226, "Raccoon Requests", "Hazelnut", "Town"),
        Ios(227, "Fishing", "Fish_Icon", "Skills"),
        Ios(228, "Cooking", "Fried_Egg", "Skills"),
        Ios(230, "Monsters", "Slime", "Skills"),
        Ios(232, "Crafting", "Sprinkler", "Skills"),
        Ios(234, "Books", "Lost Book", "Skills"),
        Ios(235, "Perfection", "Prismatic_Shard", "Progress"),
        Ios(237, "Skills", "Iridium_Bar", "Progress"),
        Ios(239, "Achievements", "Golden_Mask", "Progress"),
        Ios(241, "Equipment", "Ancient_Sword", "Progress"),
    )

    private val iosFarm = listOf(
        Ios(248, "Farm Settings", "House", "Your Farm"),
        Ios(252, "Farms", "Barn", "Your Farm"),
        Ios(254, "Import from Save", "Traveling_Cart", "Your Farm"),
        Ios(256, "Crops", "Strawberry", "Planning"),
        Ios(258, "Machines", "Keg", "Planning"),
        Ios(260, "Animals", "Egg", "Planning"),
        Ios(262, "Buildings", "Hardwood", "Planning"),
        Ios(264, "Fish Ponds", "Roe", "Planning"),
        Ios(266, "Notes & To-dos", "Dwarf_Scroll_II", "Planning"),
        Ios(269, "Goal Planner", "Golden_Relic", "Planning"),
        Ios(272, "Crop Planner", "Parsnip_Seeds", "Planning"),
    )

    private val iosExplore = listOf(
        Ios(192, "Map", "Map", "Guides"),
        Ios(194, "Ginger Island", "Mango_Sticky_Rice", "Guides"),
        Ios(197, "Cave Guide", "Geode", "Guides"),
        Ios(199, "Calendar", "Jack-O-Lantern", "Guides"),
        Ios(201, "Shops", "Pierre", "Guides"),
        Ios(203, "Pro", "Gold", "App"),
        Ios(204, "More", "Lost Book", "App"),
    )

    private fun assertHub(tab: ShellTab, ios: List<Ios>) {
        val actual = tab.hubRows
        assertEquals("$tab row titles, in iOS order", ios.map { it.title }, actual.map { it.title })
        ios.zip(actual).forEach { (expected, row) ->
            assertEquals("$tab '${expected.title}' icon (AppShellCoordinator.swift:${expected.line})", expected.icon, row.icon)
            assertEquals("$tab '${expected.title}' group (AppShellCoordinator.swift:${expected.line})", expected.group, row.group)
        }
    }

    @Test fun villagersHub_equalsIos() = assertHub(ShellTab.Villagers, iosVillagers)

    @Test fun checklistsHub_equalsIos() = assertHub(ShellTab.Checklists, iosChecklists)

    @Test fun farmHub_equalsIos() = assertHub(ShellTab.Farm, iosFarm)

    @Test fun exploreHub_equalsIos() = assertHub(ShellTab.Explore, iosExplore)

    @Test
    fun todayHasNoHub() {
        assertEquals(emptyList<ShellHubRow>(), ShellTab.Today.hubRows)
    }

    /** ASV-400: the Farm hub's S6 rows open their routes; Goal Planner and Crop Planner stay Coming soon (S8). */
    @Test
    fun farmHub_rowsOpenTheirRoutes_andThePlannersStayComingSoon() {
        val slugs = listOf(
            "farmSettings", "farms", "saveImport", "crops", "machines", "animals", "buildings", "fishPonds", "notes",
        )
        slugs.forEachIndexed { row, slug -> assertEquals(ShellHubs.farm[row].title, "tab/Farm/$slug", ShellTab.Farm.hubRowRoute(row)) }
        assertEquals("Goal Planner", ShellHubs.farm[9].title)
        assertEquals("Crop Planner", ShellHubs.farm[10].title)
        assertEquals(ShellTab.Farm.comingSoonRoute(9), ShellTab.Farm.hubRowRoute(9))
        assertEquals(ShellTab.Farm.comingSoonRoute(10), ShellTab.Farm.hubRowRoute(10))
    }

    /**
     * ASV-500: the Explore hub's rows open their routes on the Explore tab, each asserted by route and title only (the
     * screen tickets replace the placeholders, LANES rule 14); Pro alone stays Coming soon (S8).
     */
    @Test
    fun exploreHub_rowsOpenTheirRoutes_andProStaysComingSoon() {
        val expected = listOf(
            0 to ("Map" to "tab/Explore/map"),
            1 to ("Ginger Island" to "tab/Explore/island"),
            2 to ("Cave Guide" to "tab/Explore/caveGuide"),
            3 to ("Calendar" to "tab/Explore/calendar"),
            4 to ("Shops" to "tab/Explore/shops"),
            6 to ("More" to "tab/Explore/more"),
        )
        for ((row, case) in expected) {
            val (title, route) = case
            assertEquals(title, ShellHubs.explore[row].title)
            assertEquals(title, route, ShellTab.Explore.hubRowRoute(row))
        }
        assertEquals("Pro", ShellHubs.explore[5].title)
        assertEquals(ShellTab.Explore.comingSoonRoute(5), ShellTab.Explore.hubRowRoute(5))
    }

    @Test
    fun onlyFarmSettingsShowsTheCurrentFarm() {
        // iOS line 249: Farm Settings' subtitle is `farmService.currentFarm.displayName`; no other row has one.
        val showing = ShellTab.entries.flatMap { tab -> tab.hubRows.filter { it.showsCurrentFarm }.map { tab to it.title } }
        assertEquals(listOf(ShellTab.Farm to "Farm Settings"), showing)
    }

    @Test
    fun tabs_areIosTabsInOrder_eachWithItsStripIcon() {
        // iOS line 277: `[today, villagers, checklists, farm, explore]`; keys at lines 182, 207, 217, 243, 191.
        assertEquals(listOf("Today", "Villagers", "Checklists", "Farm", "Explore"), ShellTab.entries.map { it.key })
        assertEquals(ShellTab.entries.map { it.key }, ShellTab.entries.map { it.title })
        // The strip's icons (iOS `TabBarAppearance.swift:66-72`) cover every tab.
        ShellTab.entries.forEach { assertTrue("${it.key} has a strip icon", StardewWoodTabStripMetric.iconNames.containsKey(it.key)) }
    }

    @Test
    fun everyHubIconAndTabIcon_hasAnExportedSprite() {
        val index = SpriteIndex.parse(File("src/main/assets/sprites/SPRITES.json").readText())
        val names = ShellTab.entries.flatMap { tab -> tab.hubRows.map { it.icon } } + StardewWoodTabStripMetric.iconNames.values
        val missing = names.filter { index.drawableName(it) == null }
        assertTrue("icons with no iOS sprite: $missing", missing.isEmpty())
    }

    @Test
    fun farmDisplayName_followsIos() {
        // iOS `FarmRecord+DisplayName.swift` `displayName(for:)`.
        assertEquals("Unnamed Farm", farmDisplayName(""))
        assertEquals("Unnamed Farm", farmDisplayName("Unnamed"))
        assertEquals("Sunny Farm", farmDisplayName("Sunny"))
        assertEquals("Hilltop farm", farmDisplayName("Hilltop farm"))
        assertEquals("BIGFARM", farmDisplayName("BIGFARM"))
    }

    @Test
    fun releaseBuild_cannotReachShellActivity() {
        // Decision D11: the shell's entry lives only in the debug source set. AGP merges
        // `src/debug` into debug builds only, so a release manifest and dex have no ShellActivity.
        val shellActivity = "ui/shell/ShellActivity.kt"
        val inDebug = File("src/debug/java/com/pickledgames/stardewvalleyguide/$shellActivity")
        assertTrue("ShellActivity is in src/debug", inDebug.isFile)
        val elsewhere = File("src").walkTopDown()
            .filter { it.isFile && it.name == "ShellActivity.kt" && it != inDebug }
            .filter { !it.path.startsWith("src/test") && !it.path.startsWith("src/testDebug") }
            .toList()
        assertEquals("ShellActivity only in src/debug", emptyList<File>(), elsewhere)
        val mainSources = File("src/main").walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "java" || it.extension == "xml") }
        val referencing = mainSources.filter { it.readText().contains("ShellActivity") }.toList()
        assertEquals("src/main never names ShellActivity", emptyList<File>(), referencing)
        assertTrue(File("src/debug/AndroidManifest.xml").readText().contains("ui.shell.ShellActivity"))
    }
}
