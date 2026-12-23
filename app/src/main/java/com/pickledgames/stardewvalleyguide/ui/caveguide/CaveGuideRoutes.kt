package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Cave Guide's routes (ASV-500; iOS the Explore hub's "Cave Guide" row, `makeCaveGuideScreen`,
 * `AppShellCoordinator.swift:474-477`, and the monster page's floor push, `:559-569`). Registered on every tab's graph
 * by `exploreDestinations`, so the monster page pushes a floor on its own tab (S7b-ASV-570). ASV-569 put the root
 * ([CaveGuideRootScreen]) and the Mines home ([MinesHomeScreen]) here and registered every screen their rows push as a
 * Coming soon placeholder; the chain of tickets replaced them one at a time (ASV-570 the floor browser, the treasure list
 * and the floor, ASV-571 the resource finder and the prep checklist, ASV-574 the Skull Cavern, ASV-578 the Volcano
 * Dungeon, ASV-579 the Forge and the secret areas, the last). Every route registered here is now a real screen.
 */

/** The Cave Guide's routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object CaveGuideRoutes {
    const val AREA: String = "area"
    const val FLOOR: String = "floor"

    /** The Cave Guide's root, on [tab]. */
    fun caveGuide(tab: ShellTab): String = "${tab.route}/caveGuide"

    /** The Mines home, on [tab]. */
    fun mines(tab: ShellTab): String = "${caveGuide(tab)}/mines"

    /** The floor browser, on [tab]. */
    fun floors(tab: ShellTab): String = "${caveGuide(tab)}/floors"

    /** The treasure list, on [tab]. */
    fun treasure(tab: ShellTab): String = "${caveGuide(tab)}/treasure"

    /** The resource finder, on [tab]. */
    fun finder(tab: ShellTab): String = "${caveGuide(tab)}/finder"

    /** The prep checklist, on [tab]. */
    fun prep(tab: ShellTab): String = "${caveGuide(tab)}/prep"

    /** The Skull Cavern planner, on [tab]. */
    fun skull(tab: ShellTab): String = "${caveGuide(tab)}/skull"

    /** The Volcano Dungeon, on [tab]. */
    fun volcano(tab: ShellTab): String = "${caveGuide(tab)}/volcano"

    /** The Forge, on [tab]. */
    fun forge(tab: ShellTab): String = "${caveGuide(tab)}/forge"

    /** The secret areas, on [tab]. */
    fun secretAreas(tab: ShellTab): String = "${caveGuide(tab)}/secretAreas"

    /** Floor [floor] of [area] (`mines`, iOS `makeFloor(area:floor:)`), on [tab]. */
    fun floor(tab: ShellTab, area: String, floor: Int): String = "${caveGuide(tab)}/floor/${Uri.encode(area)}/$floor"

    /**
     * [floor] of [area] as a monster's spawn row opens it, on [tab] (iOS `CaveGuideFeatureFactory.makeFloor(area:floor:)`
     * returns nil for any area but the Mines): the route for `mines`, null for every other area (`volcano`,
     * `skullCavern`, ...), so the caller pushes nothing. [area] is a monster location's raw area (`MonsterArea.raw`).
     */
    fun floorFor(tab: ShellTab, area: String, floor: Int): String? =
        if (area == MINES_AREA) floor(tab, area, floor) else null

    /** The one area with floors to show (iOS `GDMonster.Area.mines`' raw value). */
    const val MINES_AREA: String = "mines"

    internal fun floorPattern(tab: ShellTab): String = "${caveGuide(tab)}/floor/{$AREA}/{$FLOOR}"
}

/**
 * `caveGuide`, its screens and `caveGuide/floor/{area}/{floor}` on [tab]: the root ([CaveGuideRootScreen]), the Mines
 * home ([MinesHomeScreen]), the floor browser, the treasure list and a floor (ASV-570), the resource finder and the prep
 * checklist (ASV-571), the Skull Cavern planner (ASV-574), the Volcano Dungeon (ASV-578), the Forge and the secret areas
 * (ASV-579). No route is a placeholder.
 */
fun NavGraphBuilder.caveGuideDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    composable(CaveGuideRoutes.caveGuide(tab)) { CaveGuideRootScreen(deps(tab), tab) }
    composable(CaveGuideRoutes.mines(tab)) { MinesHomeScreen(deps(tab), tab) }
    composable(CaveGuideRoutes.floors(tab)) { FloorBrowserScreen(deps(tab), tab) }
    composable(CaveGuideRoutes.treasure(tab)) { TreasureScreen(deps(tab), tab) }
    composable(CaveGuideRoutes.finder(tab)) { ResourceFinderScreen(deps(tab), tab) }
    composable(CaveGuideRoutes.prep(tab)) { PrepChecklistScreen(deps(tab)) }
    composable(CaveGuideRoutes.skull(tab)) { SkullCavernScreen(deps(tab)) }
    composable(CaveGuideRoutes.volcano(tab)) { VolcanoScreen(deps(tab), tab) }
    composable(CaveGuideRoutes.forge(tab)) { ForgeScreen(deps(tab)) }
    composable(CaveGuideRoutes.secretAreas(tab)) { SecretAreasScreen(deps(tab)) }
    composable(
        CaveGuideRoutes.floorPattern(tab),
        arguments = listOf(
            navArgument(CaveGuideRoutes.AREA) { type = NavType.StringType },
            navArgument(CaveGuideRoutes.FLOOR) { type = NavType.IntType },
        ),
    ) { entry ->
        // Only the Mines has floors (iOS `makeFloor`); nothing pushes another area, and a link to one lands on the plain
        // floor browser rather than on a floor that does not exist.
        val onMines = entry.arguments?.getString(CaveGuideRoutes.AREA) == CaveGuideRoutes.MINES_AREA
        val floor = entry.arguments?.getInt(CaveGuideRoutes.FLOOR)
        FloorBrowserScreen(deps(tab), tab, focusFloor = floor.takeIf { onMines })
    }
}
