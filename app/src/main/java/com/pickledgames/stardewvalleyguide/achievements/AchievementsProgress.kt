package com.pickledgames.stardewvalleyguide.achievements

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The Achievements tracker domain (ASV-310): iOS `TrackerDomain.achievement`
 * (`Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsProgress.swift:5-10` at `034ccf35`). Raw value
 * persisted in `tracker_progress.domain`: never change it. [ProgressScope] classifies it per-player.
 */
object AchievementsDomains {
    /** A completion flag per [AchievementRow.id]: ticked by hand on this farm. A computed completion is never stored. */
    const val ACHIEVEMENT = "achievement"
}

/**
 * A farm's hand-ticked achievements as [playerId] sees them (iOS `AchievementsProgress`, `AchievementsProgress.swift:
 * 31-40`). The only writer is [toggle], the row's or the page's box: a check-off. Reading the counts, reloading,
 * searching and a computed completion never write. One row per write, so no lock.
 */
class AchievementsProgress(
    private val store: FarmStore,
    val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
) {
    /** Every hand-ticked achievement id. */
    fun manualIds(): Flow<Set<String>> =
        store.completedIds(farmId, AchievementsDomains.ACHIEVEMENT, playerId).distinctUntilChanged()

    /** The box: flips the hand flag. A check-off. */
    suspend fun toggle(id: String) = store.toggleCompleted(farmId, AchievementsDomains.ACHIEVEMENT, id, playerId)
}
