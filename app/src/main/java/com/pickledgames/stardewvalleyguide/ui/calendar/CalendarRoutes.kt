package com.pickledgames.stardewvalleyguide.ui.calendar

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreHubRoute
import com.pickledgames.stardewvalleyguide.ui.explore.explorePlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Calendar's routes (ASV-500; iOS the Explore hub's "Calendar" row, `makeCalendarScreen`,
 * `AppShellCoordinator.swift:579-582`, Today's `openFestival`, `:668-674`, and a festival search result, `:2161-2167`).
 * Registered on every tab's graph by `exploreDestinations`, so Today and search push a festival on their own tab.
 * Coming soon until ASV-506 (the Calendar) and ASV-508 (the Festivals list and a festival's page) put the screens here.
 */

/** The Calendar's routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object CalendarRoutes {
    const val ID: String = "id"

    /** The Calendar, on [tab]. */
    fun calendar(tab: ShellTab): String = "${tab.route}/calendar"

    /** The festival [id] (`Festivals.json`, `egg-festival`), on [tab]. */
    fun festival(tab: ShellTab, id: String): String = "${tab.route}/festival/${Uri.encode(id)}"

    /** The Festivals list, on [tab]. */
    fun festivals(tab: ShellTab): String = "${tab.route}/festivals"

    internal fun festivalPattern(tab: ShellTab): String = "${tab.route}/festival/{$ID}"
}

/** `calendar`, `festival/{id}` and `festivals` on [tab]. */
fun NavGraphBuilder.calendarDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    explorePlaceholder(CalendarRoutes.calendar(tab), ExploreHubRoute.Calendar)
    explorePlaceholder(
        CalendarRoutes.festivalPattern(tab),
        ExploreHubRoute.Calendar,
        listOf(navArgument(CalendarRoutes.ID) { type = NavType.StringType }),
    )
    explorePlaceholder(CalendarRoutes.festivals(tab), ExploreHubRoute.Calendar)
}
