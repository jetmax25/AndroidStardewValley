package com.pickledgames.stardewvalleyguide.ui.saveimport

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.saveimport.KnownCoopPlayers
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportApplier
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportDependencies
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportFarmCreator
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.ui.design.rememberGoBackOnce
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

/**
 * Takes a hold that lasts as long as an Import from Save is on a stack, shown or not. The shell provides the review
 * prompt's (BACKLOG 18.1.1); elsewhere it holds nothing.
 */
val LocalSaveImportHold = staticCompositionLocalOf<() -> AutoCloseable> { { AutoCloseable {} } }

/** `saveImport` on [tab]: the screen, over a model held in the screen's entry (its holder's `viewModelScope`). */
fun NavGraphBuilder.saveImportDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    composable(SaveImportRoutes.saveImport(tab)) {
        val farm = deps(tab)
        // Cancel and Done pop the screen (iOS `popViewController`) through the activity's Back, once per visit (ASV-543):
        // a second tap during the exit fade does not pop past the Farm hub.
        val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        val goBack: () -> Unit = remember(dispatcher) { { dispatcher?.onBackPressed() } }
        val model = rememberSaveImportModel(farm.farmStore, farm.guideData, onFinished = rememberGoBackOnce(goBack))
        SaveImportScreen(model, farmName = rememberShellFarmName())
    }
}

/**
 * Where the screen keeps its [SaveImportModel]: a [ViewModel] in the screen's own back-stack entry (A18, as
 * `MachinePageHolder`), whose [viewModelScope] is the model's scope. So a tab switch (Farm → Explore → Farm), Back from
 * a page over it or a rotation keeps the preview, and a write started before it still ends in its summary on the same
 * model. Not rebuilt when the current farm changes: "Create New Farm from Save" makes the new farm current while its
 * "Created “…”" summary is up ([saveImportDependencies] reads the current farm at each call instead). [onFinished] is
 * set while the screen is composed and cleared when it leaves, so Cancel and Done pop only the screen that is shown.
 */
internal class SaveImportModelHolder(store: FarmStore, guideData: GuideData, hold: AutoCloseable) : ViewModel() {
    init {
        // Closed when the entry is popped, not on a tab switch or a rotation.
        addCloseable(hold)
    }

    var onFinished: () -> Unit = {}
    val model: SaveImportModel = SaveImportModel(saveImportDependencies(store, guideData) { onFinished() }, viewModelScope)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "saveImport/model"
    }
}

/**
 * The screen's [SaveImportModel], from its [SaveImportModelHolder] in [LocalViewModelStoreOwner] (the screen's entry;
 * the holder itself is remembered once per screen, A14). [onFinished] (the pop) is kept current from composition.
 */
@Composable
fun rememberSaveImportModel(store: FarmStore, guideData: GuideData, onFinished: () -> Unit): SaveImportModel {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Import from Save screen needs a ViewModelStoreOwner" }
    val hold = LocalSaveImportHold.current
    val holder = remember(store, guideData, owner) {
        val factory = viewModelFactory { initializer { SaveImportModelHolder(store, guideData, hold()) } }
        ViewModelProvider.create(owner, factory)[SaveImportModelHolder.KEY, SaveImportModelHolder::class]
    }
    val finish by rememberUpdatedState(onFinished)
    // Cleared when the screen leaves composition (a tab switch, a rotation), so the hidden holder never keeps a
    // destroyed activity's Back dispatcher, and a stale call never pops another tab.
    DisposableEffect(holder) {
        holder.onFinished = { finish() }
        onDispose { holder.onFinished = {} }
    }
    return holder.model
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

    // The empty farm, the mapping, the item names and the new farm do not depend on the current farm. Every
    // farm-dependent field of forFarm must be replaced here with a current() lookup (see NO_FARM).
    return forFarm(NO_FARM).copy(
        currentFarm = { current()?.currentFarm?.invoke() },
        // ASV-487: the co-op players of the farm current now, never NO_FARM's (every farmhand would preview as new).
        knownPlayers = { ids -> current()?.knownPlayers?.invoke(ids) ?: KnownCoopPlayers() },
        applyToCurrent = { diff, categories, uniqueMultiplayerId, farmhands ->
            val now = current() ?: error("No current farm to import into")
            now.applyToCurrent(diff, categories, uniqueMultiplayerId, farmhands)
        },
    )
}

/**
 * The id the farm-independent dependencies are built with; never read as a farm. Every farm-dependent field of
 * [SaveImportDependencies.forFarm] (`currentFarm`, `knownPlayers` and `applyToCurrent`) must be
 * replaced in [saveImportDependencies]'s `copy` with a [current] lookup, or the app reads farm -1.
 */
private const val NO_FARM: Long = -1L
