package com.pickledgames.stardewvalleyguide.pro

/**
 * The Pro benefits, in the owner's order (ASV-602; iOS `ProBenefit`, `PurchasesFeature.swift` at `034ccf35`). The Pro
 * page lists every entry, so an entry exists only for a feature this release ships. iOS's "iCloud sync across devices"
 * has none: its replacement, Auto Backup, is free (DECISIONS D5).
 */
enum class ProBenefit(val title: String) {
    NoAds("No ads"),
    Reminders("Reminders & notifications"),
    Widgets("All widgets (one is free)"),
    GoalPlanner("Goal planner"),
    LayoutPlanner("Crop & farm layout planner"),
}
