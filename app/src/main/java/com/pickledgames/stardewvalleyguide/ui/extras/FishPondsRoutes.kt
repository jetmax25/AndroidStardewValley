package com.pickledgames.stardewvalleyguide.ui.extras

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Fish Ponds' routes (ASV-240; iOS the Farm hub's "Fish Ponds" row `AppShellCoordinator.swift:264`, `extrasDeps`
 * `962-979`). Registered on every tab's graph (so the Farm tab has them without a shell edit), once per graph. The
 * Fish Ponds screen ticket edits only this file to put its screens on these routes; until then each shows Coming
 * soon "Fish Ponds".
 */

/** Fish Ponds' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object FishPondsRoutes {
    const val ID: String = "id"
    const val KIND: String = "kind"

    /** The Fish Ponds screen, on [tab]: the Farm hub's "Fish Ponds" row opens it on the Farm tab. */
    fun hub(tab: ShellTab): String = "${tab.route}/fishPonds"

    /** One list of the Fish Ponds screen ([kind] names it), on [tab]. */
    fun list(tab: ShellTab, kind: String): String = "${hub(tab)}/list/${Uri.encode(kind)}"

    /** The pond of the fish [id] (a `FishPonds.json` id: `goby`), on [tab]. */
    fun pond(tab: ShellTab, id: String): String = "${hub(tab)}/pond/${Uri.encode(id)}"

    internal fun listPattern(tab: ShellTab): String = "${hub(tab)}/list/{$KIND}"
    internal fun pondPattern(tab: ShellTab): String = "${hub(tab)}/pond/{$ID}"
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object FishPondsStrings {
    /** The Farm hub row's title. */
    const val TITLE: String = "Fish Ponds"
}

/** Fish Ponds' routes on every tab: `fishPonds`, `fishPonds/list/{kind}`, `fishPonds/pond/{id}`, Coming soon "Fish Ponds". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.fishPondsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(FishPondsRoutes.hub(tab)) { ComingSoonScreen(feature = FishPondsStrings.TITLE) }
    composable(
        FishPondsRoutes.listPattern(tab),
        arguments = listOf(navArgument(FishPondsRoutes.KIND) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = FishPondsStrings.TITLE)
    }
    composable(
        FishPondsRoutes.pondPattern(tab),
        arguments = listOf(navArgument(FishPondsRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = FishPondsStrings.TITLE)
    }
}
