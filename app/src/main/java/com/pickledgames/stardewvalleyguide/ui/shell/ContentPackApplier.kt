package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * ASV-409: merges the current farm's content packs into the app's [GuideData] (iOS `AppShellContentPacks.swift` at
 * `034ccf35`, `subscribeContentPacks` / `applyActivePacks`).
 *
 * - Applied once before the shell's first frame ([applyCurrent], in the activity's first-frame step), so the first
 *   read already has the farm's packs, then on every change of the current farm's (id, `enabledPacks`) ([start]): a
 *   farm switch, the Farm Settings toggle, an edit. A day advance or a rename leaves the pair unchanged and does
 *   nothing ([packSets]).
 * - [GuideData.setActivePacks] moves [GuideData.packGeneration] only when the set really changed; the readers that keep
 *   a snapshot follow that generation (iOS `dropContentSnapshots`): Today reloads its day, Birthdays re-reads its
 *   villagers, search rebuilds its index. The calendar engine and the FarmCalc catalog are built per Today load, so a
 *   reload is their drop.
 * - With no farm, no pack is active.
 */
class ContentPackApplier(
    private val farm: Flow<StoredFarm?>,
    private val guideData: GuideData,
) {
    constructor(store: FarmStore, guideData: GuideData) : this(store.currentFarm(), guideData)

    /** The current farm's packs, merged now. Returns whether the active set changed. */
    suspend fun applyCurrent(): Boolean = apply(packsOf(farm.first()))

    /**
     * Follows the current farm on [dispatcher] in [scope] until it is cancelled. A failed apply (an unreadable pack
     * folder) is skipped: the next change tries again. Cancellation is rethrown.
     */
    fun start(scope: CoroutineScope, dispatcher: CoroutineDispatcher = Dispatchers.IO): Job = scope.launch(dispatcher) {
        packSets(farm).collect { apply(it.packs) }
    }

    private suspend fun apply(packs: List<String>): Boolean = try {
        guideData.setActivePacks(packs)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    /** One farm's pack choice: what [packSets] compares. */
    data class FarmPacks(val farmId: Long?, val packs: List<String>)

    companion object {
        /** [farm] as (id, `enabledPacks`), a repeat dropped: a day advance or a rename emits nothing. */
        fun packSets(farm: Flow<StoredFarm?>): Flow<FarmPacks> =
            farm.map { FarmPacks(it?.id, packsOf(it)) }.distinctUntilChanged()

        private fun packsOf(farm: StoredFarm?): List<String> = farm?.context?.enabledPacks.orEmpty()
    }
}
