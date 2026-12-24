package com.pickledgames.stardewvalleyguide.ui.farm

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmsListModel
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The farms' routes (ASV-400; iOS the Farm hub's "Farm Settings" and "Farms" rows, `AppShellCoordinator.swift:243-252`).
 * Registered on every tab's graph by [farmDestinations]. ASV-402 puts the Farms list ([FarmsScreen]) on `farms` and the
 * farm editor ([FarmEditorScreen]) on `farms/edit/{farmId}`, in one nested graph whose entry holds their one
 * [FarmsListModel]. ASV-403 puts Farm Settings ([FarmSettingsScreen]) on `farmSettings`, a page of its own that holds
 * its own model (A18).
 */

/** The farms' routes, each built with the tab it is pushed on. */
object FarmRoutes {
    const val FARM_ID: String = "farmId"

    /** The editor's `{farmId}` for a new farm. Part of a route: never change it. */
    const val NEW_FARM_ID: Long = -1L

    /** The Farms list, on [tab]. */
    fun farms(tab: ShellTab): String = "${tab.route}/farms"

    /** The farm editor for [farmId] on [tab]; null (or [NEW_FARM_ID]) adds a farm. */
    fun editFarm(tab: ShellTab, farmId: Long? = null): String = "${farms(tab)}/edit/${farmId ?: NEW_FARM_ID}"

    /** Farm Settings, on [tab]. */
    fun farmSettings(tab: ShellTab): String = "${tab.route}/farmSettings"

    internal fun editFarmPattern(tab: ShellTab): String = "${farms(tab)}/edit/{$FARM_ID}"

    /**
     * The nested graph holding the Farms list and the editor on [tab]; its entry holds their one model
     * ([rememberFarmsModel]). `farmsGroup`, a sibling of `farms`, never a child of it, so no `{id}` pattern matches it.
     */
    internal fun group(tab: ShellTab): String = "${tab.route}/farmsGroup"
}

/**
 * `farms` and `farms/edit/{farmId}` on [tab] in the nested graph [FarmRoutes.group] (the list is its start, the
 * editor is pushed over it, both reading the group's one [FarmsListModel]), and `farmSettings` ([FarmSettingsScreen]).
 * Each route is registered once per graph.
 */
fun NavGraphBuilder.farmRoutesDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    navigation(route = FarmRoutes.group(tab), startDestination = FarmRoutes.farms(tab)) {
        composable(FarmRoutes.farms(tab)) { FarmsScreen(deps(tab), tab) }
        composable(
            FarmRoutes.editFarmPattern(tab),
            arguments = listOf(navArgument(FarmRoutes.FARM_ID) { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong(FarmRoutes.FARM_ID) ?: FarmRoutes.NEW_FARM_ID
            FarmEditorScreen(deps(tab), tab, farmId = id.takeIf { it != FarmRoutes.NEW_FARM_ID })
        }
    }
    composable(FarmRoutes.farmSettings(tab)) { FarmSettingsScreen(deps(tab)) }
}

/** The words the Farms list and the editor say. English only until the languages ticket (S9, D9). */
object FarmsStrings {
    /** The list's bar title (iOS `title = "Farms"`). */
    val TITLE: String get() = tr("Farms")

    /** The list's plank (iOS `listTitle`). */
    val YOUR_FARMS: String get() = tr("Your Farms")

    /** The button under the list (iOS `addFarmTitle`). */
    val ADD_NEW_FARM: String get() = tr("Add New Farm")

    /** Another farm's sheet (iOS `presentActions`). */
    val SWITCH_TO_THIS_FARM: String get() = tr("Switch to This Farm")
    val EDIT_FARM: String get() = tr("Edit Farm")
    val CANCEL: String get() = tr("Cancel")

    /** A deletable row's action (iOS the swipe's "Delete"). */
    val DELETE: String get() = tr("Delete")

    /** The editor's bar titles (iOS `FarmCreatorViewController.init`). */
    val NEW_FARM: String get() = tr("New Farm")

    /** The editor's two headings, the field's placeholder and Submit. */
    val FARM_NAME: String get() = tr("Farm Name")
    val FARM_TYPE: String get() = tr("Farm Type")
    val FARM_NAME_PLACEHOLDER: String get() = tr("Farm name")
    val SUBMIT: String get() = tr("Submit")

    /** The type menu button's title (iOS `showSelectedType`). */
    fun farmType(name: String): String = tr("Farm type: %@", name)
}

/**
 * Where the Farms group keeps its one [FarmsListModel]: a [ViewModel] whose [viewModelScope] is the model's scope. The
 * model lists every farm and marks the current one from `FarmStore.currentFarmId()` (the current farm's id, emitted
 * only when it changes, A14), so a day change or another farm's edit never rebuilds it.
 */
internal class FarmsModelHolder(store: FarmStore) : ViewModel() {
    val model: FarmsListModel = FarmsListModel(store, viewModelScope)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "farms/model"
    }
}

/**
 * The Farms group's one [FarmsListModel] (A14, as `rememberMonstersSource`): the holder lives in the back-stack entry of
 * the nested graph [FarmRoutes.group] on [tab], so the list and the editor pushed over it share it, and popping the
 * group clears it. A screen outside the group (a test hosting it alone) keeps it in its own entry. The **holder
 * itself** is remembered, once per screen, so a screen fading out after its group was popped never reads that
 * destroyed entry.
 */
@Composable
internal fun rememberFarmsModel(deps: FarmDependencies, tab: ShellTab): FarmsListModel {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Farms screen needs a ViewModelStoreOwner" }
    val holder = remember(deps, tab, local) {
        val owner = deps.backStackEntry(FarmRoutes.group(tab)) ?: local
        val factory = viewModelFactory { initializer { FarmsModelHolder(deps.farmStore) } }
        ViewModelProvider.create(owner, factory)[FarmsModelHolder.KEY, FarmsModelHolder::class]
    }
    return holder.model
}
