package com.pickledgames.stardewvalleyguide.caveguide

/**
 * The Cave Guide's tracker domains (ASV-562): iOS `TrackerDomain.mines`, `.minesPrep`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesProgress.swift:6-12` at `034ccf35`), `.skullCavern`,
 * `.skullLuck` (`SkullCavernProgress.swift:8, 11`), `.volcano` (`VolcanoProgress.swift:9`) and `.caveAreas`
 * (`CaveSecretAreasChecklist.swift:9`). Raw values are persisted in `tracker_progress.domain`: never change one. All six
 * are shared in [com.pickledgames.stardewvalleyguide.farm.ProgressScope], so every row is the host's (`playerId = ""`).
 *
 * [MINES_PREP] and [SKULL_LUCK] are daily: [com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations] lists
 * them, so "Next day" clears their flags (iOS `CaveGuideDomains.registerDaily`, `MinesProgress.swift:15-24`). The other
 * four are deliberately not daily.
 */
object CaveGuideDomains {
    /** Deepest floor, Dangerous mode and collected treasure chests ([MinesProgress]). */
    const val MINES = "mines"

    /** The Mines prep checklist. Daily: its checks clear when the farm's day advances. */
    const val MINES_PREP = "minesPrep"

    /** The Skull Cavern planner's last kit. */
    const val SKULL_CAVERN = "skullCavern"

    /** Today's Skull Cavern luck. Daily: cleared when the farm's day advances. */
    const val SKULL_LUCK = "skullLuck"

    /** Volcano Dungeon floors reached. */
    const val VOLCANO = "volcano"

    /** Secret cave areas opened. */
    const val CAVE_AREAS = "caveAreas"

    /** Every Cave Guide domain, in iOS's order. */
    val ALL: List<String> = listOf(MINES, MINES_PREP, SKULL_CAVERN, SKULL_LUCK, VOLCANO, CAVE_AREAS)
}
