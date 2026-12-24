package com.pickledgames.stardewvalleyguide.pro

import com.pickledgames.stardewvalleyguide.l10n.L

/**
 * The Pro benefits, in the owner's order (ASV-602; iOS `ProBenefit`, `PurchasesFeature.swift` at `034ccf35`). The Pro
 * page lists every entry, so an entry exists only for a feature this release ships. iOS's "iCloud sync across devices"
 * has none: its replacement, Auto Backup, is free (DECISIONS D5). [title] is English: draw it with `tr`.
 */
enum class ProBenefit(val title: String) {
    NoAds(L("No ads")),
    Reminders(L("Reminders & notifications")),
    Widgets(L("All widgets (one is free)")),
    GoalPlanner(L("Goal planner")),
    LayoutPlanner(L("Crop & farm layout planner")),
}
