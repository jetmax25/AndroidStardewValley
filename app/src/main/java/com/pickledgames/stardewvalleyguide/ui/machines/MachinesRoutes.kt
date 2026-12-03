package com.pickledgames.stardewvalleyguide.ui.machines

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Machines' routes (ASV-400; iOS the Farm hub's "Machines" row and `openSearchResult`'s `.machine`,
 * `AppShellCoordinator.swift:2168-2173`: the machine, or the Machines root when the id is gone). Registered on every
 * tab's graph by `farmDestinations`. Coming soon until sprint 6b's Machines screens.
 */

/** Machines' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object MachinesRoutes {
    const val ID: String = "id"
    /** The calculator's query key. Part of a route: never change it. */
    const val INPUT_KEY: String = "input"

    /** The calculator's optional argument, read from [INPUT_KEY]. */
    const val INPUT_ITEM_ID: String = "itemId"

    /** The Machines root, on [tab]. */
    fun machines(tab: ShellTab): String = "${tab.route}/machines"

    /** The machine list, on [tab]. */
    fun list(tab: ShellTab): String = "${machines(tab)}/list"

    /** The machine [id] (`(BC)12`, a search result's id without `machine:`), on [tab]. */
    fun machine(tab: ShellTab, id: String): String = "${tab.route}/machine/${Uri.encode(id)}"

    /** The profit calculator on [tab], its input item [input] chosen when given. */
    fun calculator(tab: ShellTab, input: String? = null): String =
        "${machines(tab)}/calculator" + (input?.let { "?$INPUT_KEY=${Uri.encode(it)}" } ?: "")

    internal fun machinePattern(tab: ShellTab): String = "${tab.route}/machine/{$ID}"
    internal fun calculatorPattern(tab: ShellTab): String = "${machines(tab)}/calculator?$INPUT_KEY={$INPUT_ITEM_ID}"
}

/** `machines`, `machines/list`, `machine/{id}` and `machines/calculator?input={itemId}` on [tab]. */
fun NavGraphBuilder.machinesDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    farmPlaceholder(MachinesRoutes.machines(tab), FarmHubRoute.Machines)
    farmPlaceholder(MachinesRoutes.list(tab), FarmHubRoute.Machines)
    farmPlaceholder(
        MachinesRoutes.machinePattern(tab),
        FarmHubRoute.Machines,
        listOf(navArgument(MachinesRoutes.ID) { type = NavType.StringType }),
    )
    farmPlaceholder(
        MachinesRoutes.calculatorPattern(tab),
        FarmHubRoute.Machines,
        listOf(
            navArgument(MachinesRoutes.INPUT_ITEM_ID) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    )
}
