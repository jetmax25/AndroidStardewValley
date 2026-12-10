package com.pickledgames.stardewvalleyguide.ui.shell

import android.util.Log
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * ASV-409: merges the current farm's content packs into the app's [GuideData] (iOS `AppShellContentPacks.swift` at
 * `034ccf35`, `subscribeContentPacks` / `applyActivePacks`).
 *
 * - Applied once in the activity's start step ([applyCurrent]), after the first frame's farm name and viewed player
 *   are read (ASV-544: a slow pack discovery never costs the first frame its farm line; past the start bound only the
 *   packs land late), then on every change of the current farm's (id, `enabledPacks`) ([start]): a farm switch, the
 *   Farm Settings toggle, an edit. A day advance or a rename leaves the pair unchanged and does nothing ([packSets]).
 * - ASV-544: every apply runs under one per-applier lock and reads the farm inside it, so the applies land in the
 *   farm's order: [applyCurrent] applies the current farm's set as read under the lock; the follower applies the set
 *   its emission carries only while it is still the current farm's (an older one is skipped: the newer emission
 *   follows). iOS needs no lock: its `applyActivePacks` runs on the main actor, one at a time.
 * - [GuideData.setActivePacks] moves [GuideData.packGeneration] only when the set really changed; the readers that keep
 *   a snapshot follow that generation (iOS `dropContentSnapshots`): Today reloads its day, Birthdays re-reads its
 *   villagers, search rebuilds its index. The calendar engine and the FarmCalc catalog are built per Today load, so a
 *   reload is their drop.
 * - A failure (the farm cannot be read, an unreadable pack folder) is logged and the apply returns false: nothing
 *   changes, and the next change tries again. Cancellation is rethrown.
 * - With no farm, no pack is active.
 */
class ContentPackApplier(
    private val farm: Flow<StoredFarm?>,
    guideData: GuideData,
    /** What an apply calls: [GuideData.setActivePacks]. A test seam (ASV-544 holds one apply on a gate). */
    private val setActivePacks: suspend (List<String>) -> Boolean = guideData::setActivePacks,
) {
    constructor(store: FarmStore, guideData: GuideData) : this(store.currentFarm(), guideData)

    /** Orders every apply: one at a time, each reading the farm inside it. */
    private val lock = Mutex()

    /** The current farm's packs, read and merged under the lock. Returns whether the active set changed. */
    suspend fun applyCurrent(): Boolean = lock.withLock {
        val current = readFarm() ?: return@withLock false
        apply(packsOf(current.farm))
    }

    /** Follows the current farm on [dispatcher] in [scope] until it is cancelled. */
    fun start(scope: CoroutineScope, dispatcher: CoroutineDispatcher = Dispatchers.IO): Job = scope.launch(dispatcher) {
        packSets(farm).collect { applyIfCurrent(it) }
    }

    /**
     * [set], under the lock, if it is still the current farm's; an older set is skipped (the newer emission follows).
     * A failed read of the farm applies [set] as the follower saw it.
     */
    private suspend fun applyIfCurrent(set: FarmPacks): Boolean = lock.withLock {
        val current = readFarm()
        if (current != null && FarmPacks(current.farm?.id, packsOf(current.farm)) != set) return@withLock false
        apply(set.packs)
    }

    /** The current farm (its [CurrentFarm.farm] null: no farm), or null when it cannot be read (logged). */
    private suspend fun readFarm(): CurrentFarm? = try {
        CurrentFarm(farm.first())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Content packs: the current farm could not be read", e)
        null
    }

    private suspend fun apply(packs: List<String>): Boolean = try {
        setActivePacks(packs)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Content packs: $packs could not be applied", e)
        false
    }

    /** One read of the current farm. */
    private class CurrentFarm(val farm: StoredFarm?)

    /** One farm's pack choice: what [packSets] compares. */
    data class FarmPacks(val farmId: Long?, val packs: List<String>)

    companion object {
        private const val TAG = "ContentPackApplier"

        /** [farm] as (id, `enabledPacks`), a repeat dropped: a day advance or a rename emits nothing. */
        fun packSets(farm: Flow<StoredFarm?>): Flow<FarmPacks> =
            farm.map { FarmPacks(it?.id, packsOf(it)) }.distinctUntilChanged()

        private fun packsOf(farm: StoredFarm?): List<String> = farm?.context?.enabledPacks.orEmpty()
    }
}
