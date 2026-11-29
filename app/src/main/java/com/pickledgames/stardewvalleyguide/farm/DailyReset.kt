package com.pickledgames.stardewvalleyguide.farm

import java.util.concurrent.atomic.AtomicReference

/**
 * The tracker domains whose completion flags clear when a farm's day advances: iOS `TrackerDailyDomains` at
 * `034ccf35` (`Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:120-140`). A process-wide set, filled
 * once at app start by [DailyDomainRegistrations.registerAll]; [FarmStore.advanceDay] resets every domain in it.
 * Domain names are persisted in `tracker_progress.domain` and match iOS exactly.
 */
object DailyDomains {
    private val registered = AtomicReference<Set<String>>(emptySet())

    /** Adds [domain]. Idempotent and thread-safe. */
    fun register(domain: String) {
        registered.updateAndGet { it + domain }
    }

    /** A snapshot of every registered domain. */
    val all: Set<String> get() = registered.get()
}

/**
 * The next farm day (iOS `FarmContext.advancedOneDay`, `FarmContext.swift:81-98`): day 28 rolls into day 1 of the next
 * season, and Winter 28 into Spring 1 of the next year. Every other field is kept.
 */
fun FarmContext.advancedOneDay(): FarmContext {
    if (day != 28) return copy(day = day + 1)
    return when (season) {
        Season.SPRING -> copy(day = 1, season = Season.SUMMER)
        Season.SUMMER -> copy(day = 1, season = Season.FALL)
        Season.FALL -> copy(day = 1, season = Season.WINTER)
        Season.WINTER -> copy(day = 1, season = Season.SPRING, year = year + 1)
    }
}
