package com.pickledgames.stardewvalleyguide.ui.saveimport

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportApplier
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportDependencies
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportFarmCreator
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.first

/*
 * Import from Save's route (ASV-400; iOS the Farm hub's "Import from Save" row, `AppShellCoordinator.swift:253-256`,
 * the screen 1397-1411 and its dependencies `saveImportDeps` 1446-1478 at `034ccf35`). Registered on every tab's graph
 * by `farmDestinations` (sprint-6a README decision 3). ASV-486 puts [SaveImportScreen] here.
 */

/** Import from Save's routes, each built with the tab it is pushed on. */
object SaveImportRoutes {
    /** Import from Save, on [tab]. */
    fun saveImport(tab: ShellTab): String = "${tab.route}/saveImport"
}

/** `saveImport` on [tab]: the screen, over a model owned by the screen's own scope. */
fun NavGraphBuilder.saveImportDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    composable(SaveImportRoutes.saveImport(tab)) {
        val farm = deps(tab)
        val model = rememberSaveImportModel(farm.farmStore, farm.guideData, onFinished = rememberGoBack())
        SaveImportScreen(model, farmName = rememberShellFarmName())
    }
}

/**
 * The screen's [SaveImportModel], built once per screen with the screen's `rememberCoroutineScope()` (a page model,
 * A14) over [saveImportDependencies]. Not rebuilt when the current farm changes: "Create New Farm from Save" makes the
 * new farm current while its "Created “…”" summary is up, and a rebuilt model would wipe it.
 */
@Composable
fun rememberSaveImportModel(store: FarmStore, guideData: GuideData, onFinished: () -> Unit): SaveImportModel {
    val scope = rememberCoroutineScope()
    val finish by rememberUpdatedState(onFinished)
    return remember(store, guideData, scope) {
        SaveImportModel(saveImportDependencies(store, guideData) { finish() }, scope)
    }
}

/**
 * The app's wiring (iOS `saveImportDeps`): [SaveImportDependencies.forFarm] for the farm that is current **at each
 * call**, as iOS reads `farmService.currentFarm` in `currentFarm` and `applyToCurrent` on every call
 * (`AppShellCoordinator.swift:1456-1467`). So after "Create New Farm from Save" made the new farm current, a later
 * Choose → Apply on the same screen reads and writes the new farm, and the model (with its "Created" summary) is never
 * rebuilt. Apply goes to ASV-478's [SaveImportApplier], a new farm to ASV-485's [SaveImportFarmCreator] (which makes
 * it current; the shell's farm-switch handling, S6a-402, pops the other tabs). The farmhands the model hands over
 * (ASV-480's) go to both writes. Cancel and Done call [onFinished] (iOS `onFinished`, the pop).
 */
fun saveImportDependencies(store: FarmStore, guideData: GuideData, onFinished: () -> Unit): SaveImportDependencies {
    val creator = SaveImportFarmCreator(store, guideData)
    fun forFarm(farmId: Long): SaveImportDependencies = SaveImportDependencies.forFarm(
        farmId = farmId,
        store = store,
        guideData = guideData,
        applyToCurrent = { diff, categories, uniqueMultiplayerId, farmhands ->
            SaveImportApplier(store, guideData).apply(diff, categories, farmId, uniqueMultiplayerId, farmhands)
        },
        createFarm = { header, diff, categories, farmhands -> creator.createFarm(header, diff, categories, farmhands) },
        onFinished = onFinished,
    )

    suspend fun current(): SaveImportDependencies? = store.currentFarm().first()?.let { forFarm(it.id) }

    // The empty farm, the mapping, the item names and the new farm do not depend on the current farm.
    return forFarm(NO_FARM).copy(
        currentFarm = { current()?.currentFarm?.invoke() },
        applyToCurrent = { diff, categories, uniqueMultiplayerId, farmhands ->
            val now = current() ?: error("No current farm to import into")
            now.applyToCurrent(diff, categories, uniqueMultiplayerId, farmhands)
        },
    )
}

/** The id the farm-independent dependencies are built with; never read as a farm. */
private const val NO_FARM: Long = -1L

/** Pops the screen (iOS `popViewController`), through the activity's Back, as every pushed screen goes back. */
@Composable
private fun rememberGoBack(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) { { dispatcher?.onBackPressed() } }
}
