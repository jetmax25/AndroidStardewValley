package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.database.TrackerProgressDao

/**
 * The tracker half of "Next day" (iOS `SDFarmContextService.advanceDay` -> `TrackerDailyDomains.resetAll` ->
 * `SDTrackerProgressService.resetDaily`, `SDTrackerProgressService.swift:137-150`): in one transaction, for every
 * domain in [domains], clears `completed` on every row of farm [farmId] (every player), deletes a row left with no
 * slot set, and stamps [now] on the rows it clears. The co-op roster ([TrackerDomains.COOP_PLAYER]) is never reset:
 * its completion flag is a tombstone (iOS `CoopRoster.isTombstoneDomain`).
 */
internal fun resetDailyDomains(dao: TrackerProgressDao, farmId: Long, domains: Set<String>, now: Long) {
    val resettable = domains.filter { it != TrackerDomains.COOP_PLAYER }
    if (resettable.isEmpty()) return
    dao.inTransaction {
        resettable.forEach { dao.resetDaily(farmId, it, now) }
    }
}
