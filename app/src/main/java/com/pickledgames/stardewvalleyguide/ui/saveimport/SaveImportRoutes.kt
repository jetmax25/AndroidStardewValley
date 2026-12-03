package com.pickledgames.stardewvalleyguide.ui.saveimport

import androidx.navigation.NavGraphBuilder
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Import from Save's route (ASV-400; iOS the Farm hub's "Import from Save" row, `AppShellCoordinator.swift:253-256`).
 * Registered on every tab's graph by `farmDestinations`. Coming soon until sprint 6b's save import screen.
 */

/** Import from Save's routes, each built with the tab it is pushed on. */
object SaveImportRoutes {
    /** Import from Save, on [tab]. */
    fun saveImport(tab: ShellTab): String = "${tab.route}/saveImport"
}

/** `saveImport` on [tab]. */
fun NavGraphBuilder.saveImportDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    farmPlaceholder(SaveImportRoutes.saveImport(tab), FarmHubRoute.ImportFromSave)
}
