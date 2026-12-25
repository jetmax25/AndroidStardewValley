package com.pickledgames.stardewvalleyguide.review

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.AssetGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCalculator
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Perfection going over 25, 50, 75 or 100 % for the first time on a farm is a review milestone (ASV-607; iOS
 * `PerfectionMilestones.swift` at `034ccf35`, keyed by the farm's row id). The farm day hook's pass records what a
 * percent reaches ([observe]) and leaves a new crossing pending; the next check-on that may ask takes it
 * ([consumePending]). A farm seen for the first time, and the pass after a save import ([rebaseline]), record silently.
 * A threshold never un-fires.
 *
 * Per farm: `review.perfectionMilestones.<id>` (the thresholds reached, comma-separated; missing = not seen) and
 * `review.perfectionMilestonePending.<id>` (a threshold not yet asked about; 0 = the next pass is silent).
 */
class PerfectionMilestones(private val preferences: SharedPreferences) {

    private val imports = mutableMapOf<Long, Int>()

    /**
     * Counts [rebaseline] calls for [farmId]. A pass reads it before it computes its percent and hands it to [observe],
     * so a percent read before an import is never recorded after it.
     */
    @Synchronized
    fun generation(farmId: Long): Int = imports[farmId] ?: 0

    /** Every threshold is reached on [farmId]: nothing is left to detect, so no percent is needed. */
    @Synchronized
    fun allFired(farmId: Long): Boolean = stored(farmId)?.containsAll(THRESHOLDS) == true

    /**
     * Records what [percent] reaches on [farmId] and leaves the highest new threshold pending (an earlier pending one is
     * kept if higher). Returns the threshold left pending, or null when nothing new was.
     */
    @Synchronized
    fun observe(farmId: Long, percent: Int?, generation: Int = generation(farmId)): Int? {
        if (percent == null || generation != generation(farmId)) return null
        val reached = THRESHOLDS.filter { it <= percent }
        val stored = stored(farmId)
        val pending = pending(farmId)
        if (stored == null || pending == SILENT_NEXT_PASS) {
            preferences.edit()
                .putString(key(farmId), THRESHOLDS.filter { it in stored.orEmpty() || it in reached }.joinToString(","))
                .remove(pendingKey(farmId))
                .apply()
            return null
        }
        val newly = reached.filter { it !in stored }
        val highest = newly.maxOrNull() ?: return null
        val left = maxOf(highest, pending ?: 0)
        preferences.edit()
            .putString(key(farmId), THRESHOLDS.filter { it in stored || it in newly }.joinToString(","))
            .putInt(pendingKey(farmId), left)
            .apply()
        return left
    }

    /** True, once, when [farmId] has a crossing pending; it is cleared. Reads preferences only. */
    @Synchronized
    fun consumePending(farmId: Long): Boolean {
        val pending = pending(farmId)
        if (pending == null || pending == SILENT_NEXT_PASS) return false
        preferences.edit().remove(pendingKey(farmId)).apply()
        return true
    }

    /** A save import wrote [farmId]'s progress: a pending crossing is dropped and the next pass records silently. */
    @Synchronized
    fun rebaseline(farmId: Long) {
        imports[farmId] = generation(farmId) + 1
        preferences.edit().putInt(pendingKey(farmId), SILENT_NEXT_PASS).apply()
    }

    private fun stored(farmId: Long): List<Int>? =
        preferences.getString(key(farmId), null)?.split(',')?.mapNotNull(String::toIntOrNull)

    private fun pending(farmId: Long): Int? =
        if (preferences.contains(pendingKey(farmId))) preferences.getInt(pendingKey(farmId), 0) else null

    companion object {
        val THRESHOLDS = listOf(25, 50, 75, 100)

        private const val SILENT_NEXT_PASS = 0

        // Persisted keys: never change them.
        fun key(farmId: Long): String = "review.perfectionMilestones.$farmId"

        fun pendingKey(farmId: Long): String = "review.perfectionMilestonePending.$farmId"
    }
}

/**
 * The farm day hook's subscriber (`day/FarmDayFollow.kt`): records what the current farm's Perfection percent reaches.
 * With no farm, or every threshold reached, no percent is computed.
 */
class PerfectionMilestoneWatch(
    private val store: FarmStore,
    private val milestones: PerfectionMilestones,
    private val percent: suspend (StoredFarm) -> Int?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun refresh() = withContext(dispatcher) {
        try {
            // ASV-700: a throwaway store's farm ids are not the player's.
            if (!store.isSaved()) return@withContext
            val farm = store.currentFarm().first() ?: return@withContext
            if (milestones.allFired(farm.id)) return@withContext
            val generation = milestones.generation(farm.id)
            milestones.observe(farm.id, percent(farm), generation)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PerfectionMilestones", "Perfection could not be read for the review prompt", e)
        }
    }

    companion object {
        /**
         * The app's watch over [store]: the figure the widgets show (`WidgetRefresher`), over game tables with no content
         * packs, read for the viewed player. Holds nothing of an activity.
         */
        fun create(context: Context, store: FarmStore, milestones: PerfectionMilestones): PerfectionMilestoneWatch {
            val application = context.applicationContext
            return PerfectionMilestoneWatch(store, milestones, appPercent(application, store))
        }

        /** The percent [create]'s watch records. */
        internal fun appPercent(context: Context, store: FarmStore): suspend (StoredFarm) -> Int? {
            val application = context.applicationContext
            val guideData = GuideData(AssetGuideDataSource(application.assets))
            val preferences = application.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
            // Only the viewed player is read here, which never uses the service's scope.
            val player = ChecklistPlayer(
                CoopPlayers(store, ActivePlayerPreference(preferences), CoroutineScope(SupervisorJob())),
            )
            return { farm ->
                PerfectionCalculator(store, guideData, PerfectionData.load(guideData), player.forWrite(farm.id))
                    .summary(farm).first().overallTrackedWholePercent
            }
        }
    }
}
