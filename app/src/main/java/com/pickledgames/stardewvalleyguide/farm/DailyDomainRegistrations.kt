package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.animals.AnimalsDomains
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains

/**
 * The one place daily-reset domains are registered (iOS registers in `AppShellCoordinator.init`,
 * `AppShellCoordinator.swift:141-151`). [registerAll] runs once, from `StardewApp.onCreate`, before anything can
 * advance a day. A feature whose flags clear on "Next day" adds its domain to [DOMAINS], one line.
 */
object DailyDomainRegistrations {
    val DOMAINS: List<String> = listOf(
            TrackerDomains.FRIENDSHIP_TALKED,
            AnimalsDomains.ANIMAL_CHORES,
            CaveGuideDomains.MINES_PREP,
            CaveGuideDomains.SKULL_LUCK,
    )

    fun registerAll() {
        DOMAINS.forEach(DailyDomains::register)
    }
}
