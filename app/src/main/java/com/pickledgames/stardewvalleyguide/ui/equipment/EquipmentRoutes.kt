package com.pickledgames.stardewvalleyguide.ui.equipment

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Equipment's routes (ASV-300; iOS the Checklists hub's "Equipment" row `AppShellCoordinator.swift:241`, its builders
 * `987-1013`, the item screen's "Equipment details" `domainDetail` `2400-2405` with
 * `EquipmentFeature.swift:127-134`). The Equipment screen tickets (ASV-315, ASV-316) edit only this file to put their
 * screens on these routes; until then each shows Coming soon "Equipment".
 */

/** Equipment's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object EquipmentRoutes {
    const val COLLECTION: String = "collection"
    const val ROW_ID: String = "rowId"
    const val ITEM_ID: String = "itemId"

    /** The Equipment hub row's screen (the root), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Equipment.route

    /** The list of one collection ([collection] names it: weapons, rings, …), on the Checklists tab. */
    fun list(collection: String): String = "${ChecklistsHubRoute.Equipment.route}/list/${Uri.encode(collection)}"

    /** The page of the equipment row [rowId] (a row id of its collection's table), on the Checklists tab. */
    fun row(rowId: String): String = "${ChecklistsHubRoute.Equipment.route}/row/${Uri.encode(rowId)}"

    /** The weapon comparison, on the Checklists tab. */
    val compare: String get() = "${ChecklistsHubRoute.Equipment.route}/compare"

    /**
     * The equipment page of the item [itemId] (`(W)4`), on [tab]: the item screen's "Equipment details". The page
     * resolves the item to its row, as iOS `rowID(forItem:)` (`EquipmentFeature.swift:127-134`).
     */
    fun item(tab: ShellTab, itemId: String): String = "${tab.route}/equipment/item/${Uri.encode(itemId)}"

    internal val listPattern: String get() = "${ChecklistsHubRoute.Equipment.route}/list/{$COLLECTION}"
    internal val rowPattern: String get() = "${ChecklistsHubRoute.Equipment.route}/row/{$ROW_ID}"
    internal fun itemPattern(tab: ShellTab): String = "${tab.route}/equipment/item/{$ITEM_ID}"
}

/** Equipment's routes on the Checklists tab only: its hub row, a collection's list, a row's page and the comparison. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.equipmentTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(EquipmentRoutes.hub) { ComingSoonScreen(feature = ChecklistsHubRoute.Equipment.title) }
    composable(
        EquipmentRoutes.listPattern,
        arguments = listOf(navArgument(EquipmentRoutes.COLLECTION) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ChecklistsHubRoute.Equipment.title)
    }
    composable(
        EquipmentRoutes.rowPattern,
        arguments = listOf(navArgument(EquipmentRoutes.ROW_ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ChecklistsHubRoute.Equipment.title)
    }
    composable(EquipmentRoutes.compare) { ComingSoonScreen(feature = ChecklistsHubRoute.Equipment.title) }
}

/** Equipment's routes on every tab: `equipment/item/{itemId}`, Coming soon "Equipment". Registered once per graph. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.equipmentDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        EquipmentRoutes.itemPattern(tab),
        arguments = listOf(navArgument(EquipmentRoutes.ITEM_ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ChecklistsHubRoute.Equipment.title)
    }
}
