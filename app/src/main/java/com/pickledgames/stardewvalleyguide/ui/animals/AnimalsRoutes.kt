package com.pickledgames.stardewvalleyguide.ui.animals

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Animals' routes (ASV-400; iOS the Farm hub's "Animals" row and `openSearchResult`'s `.animal`,
 * `AppShellCoordinator.swift:2174-2179`: the animal type, or the Animals root when the id is gone). Registered on every
 * tab's graph by `farmDestinations`. Coming soon until sprint 6b's Animals screens.
 */

/** Animals' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object AnimalsRoutes {
    const val TYPE_ID: String = "typeId"
    const val UUID: String = "uuid"

    /** The editor's `{uuid}` for a new animal. Part of a route: never change it. */
    const val NEW: String = "new"

    /** The Animals root (chores), on [tab]. */
    fun animals(tab: ShellTab): String = "${tab.route}/animals"

    /** My animals, on [tab]. */
    fun roster(tab: ShellTab): String = "${animals(tab)}/roster"

    /** The animal type [typeId] (an `Animals.json` id, a search result's id without `animal:`), on [tab]. */
    fun animal(tab: ShellTab, typeId: String): String = "${tab.route}/animal/${Uri.encode(typeId)}"

    /** The roster entry [uuid], on [tab]. */
    fun entry(tab: ShellTab, uuid: String): String = "${animals(tab)}/entry/${Uri.encode(uuid)}"

    /** The roster entry editor for [uuid] on [tab]; null ([NEW]) adds an animal. */
    fun edit(tab: ShellTab, uuid: String? = null): String = "${animals(tab)}/edit/${Uri.encode(uuid ?: NEW)}"

    internal fun animalPattern(tab: ShellTab): String = "${tab.route}/animal/{$TYPE_ID}"
    internal fun entryPattern(tab: ShellTab): String = "${animals(tab)}/entry/{$UUID}"
    internal fun editPattern(tab: ShellTab): String = "${animals(tab)}/edit/{$UUID}"
}

/** `animals`, `animals/roster`, `animal/{typeId}`, `animals/entry/{uuid}` and `animals/edit/{uuid}` on [tab]. */
fun NavGraphBuilder.animalsDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    val uuid = listOf(navArgument(AnimalsRoutes.UUID) { type = NavType.StringType })
    farmPlaceholder(AnimalsRoutes.animals(tab), FarmHubRoute.Animals)
    farmPlaceholder(AnimalsRoutes.roster(tab), FarmHubRoute.Animals)
    farmPlaceholder(
        AnimalsRoutes.animalPattern(tab),
        FarmHubRoute.Animals,
        listOf(navArgument(AnimalsRoutes.TYPE_ID) { type = NavType.StringType }),
    )
    farmPlaceholder(AnimalsRoutes.entryPattern(tab), FarmHubRoute.Animals, uuid)
    farmPlaceholder(AnimalsRoutes.editPattern(tab), FarmHubRoute.Animals, uuid)
}
