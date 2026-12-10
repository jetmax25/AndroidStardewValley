package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * "Create New Farm from Save" (ASV-485). iOS `AppShellCoordinator.createFarm(from:diff:categories:…)` at `034ccf35`
 * (`AppShellCoordinator.swift`, the `static func createFarm` after `knownCoopPlayers`): a farm named after the save, of
 * the save's type (Standard when the app does not know it), the diff written to it, then made current. The farm that
 * was current is never written. When the write throws, the added farm is deleted again and nothing switches: no empty
 * farm is left behind.
 *
 * Through S6a-401's [FarmStore] `createFarm` / `selectFarm` / `deleteFarm` and ASV-478's [SaveImportApplier]:
 * 1. [FarmStore.createFarm] with the save's farm name as stored ([SaveHeader.farmName]; the app's display rule,
 *    `farmDisplayName`, adds " Farm") and [SaveImportMappingBuilder.farmType] of the save's type, else
 *    [FarmType.Standard]. Creating does not switch.
 * 2. [SaveImportApplier.apply] of [categories] of the diff (the caller diffs against
 *    [SaveImportMappingBuilder.emptyFarm], iOS `createNewFarm`) to the new farm, in its one transaction.
 * 3. [FarmStore.selectFarm] of the new farm, only after the apply committed.
 *
 * On any throw from step 2 (a write's, or [SaveImportFarmNotFoundException]) the new farm is deleted
 * ([FarmStore.deleteFarm]) and the exception is rethrown; the current farm is unchanged. If the delete itself throws,
 * the apply's exception is still the one rethrown, with the delete's added as suppressed. [FarmStore.deleteFarm]
 * refuses the primary (lowest id) farm, so a farm created into an empty database (never the app's case:
 * `ensureFirstFarm` runs at launch) would stay, empty.
 *
 * **Cancellation** (Android only; iOS has none). A caller cancelled before the call starts writes nothing. Once
 * started, the three steps run to the end under [NonCancellable], as a checklist edit does (DECISIONS A13: leaving a
 * page never cancels a write). Without it a cancellation could land after a step's commit ([FarmStore] runs each in
 * `withContext(io)`): after the insert (an empty farm left behind) or after the apply (an imported farm that is never
 * made current). So a cancelled create ends as a finished one: the farm imported and current, the
 * [kotlinx.coroutines.CancellationException] delivered at the caller's next suspension.
 *
 * Farmhands (iOS `farmhands:`) are ASV-480's.
 */
class SaveImportFarmCreator(
    private val store: FarmStore,
    private val applier: SaveImportApplier,
) {
    /** With the app's applier over [store] and [guideData]. */
    constructor(store: FarmStore, guideData: GuideData) : this(store, SaveImportApplier(store, guideData))

    /** Creates the save's farm, applies [categories] of [diff] to it, makes it current; returns its id. See the class. */
    suspend fun createFarm(
        header: SaveHeader,
        diff: FarmImportDiff,
        categories: Set<ImportCategory>,
    ): Long {
        currentCoroutineContext().ensureActive()
        return withContext(NonCancellable) {
            val id = store.createFarm(header.farmName, farmType(header.farmType))
            try {
                applier.apply(diff, categories, id, header.uniqueMultiplayerId)
            } catch (failure: Throwable) {
                runCatching { store.deleteFarm(id) }.exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
            store.selectFarm(id)
            id
        }
    }

    companion object {
        /** The app's type of the save's [type]; [FarmType.Standard] when the reader did not recognise it (null). */
        fun farmType(type: SaveFarmType?): FarmType = type?.let(SaveImportMappingBuilder::farmType) ?: FarmType.Standard
    }
}

/**
 * A save id's name from the item table (iOS `AppShellCoordinator.saveItemName`, beside `createFarm`): the row with the
 * id itself, else, for an id starting `(`, the `(UNSOURCED)` row with the word after the `)` (`(O)Goby` →
 * `(UNSOURCED)Goby`, "Goby"); null when neither exists. Not suspending, so the import screen (ASV-486) reads
 * [GuideData.itemGraph] once and passes `{ saveItemName(it, graph) }` as the preview's `itemName`.
 */
object SaveImportItemNames {
    private const val UNSOURCED = "(UNSOURCED)"

    fun saveItemName(
        id: String,
        graph: ItemGraph,
    ): String? {
        graph.item(id)?.let { return it.name }
        if (!id.startsWith("(")) return null
        val close = id.indexOf(')')
        if (close < 0) return null
        return graph.item(UNSOURCED + id.substring(close + 1))?.name
    }
}
