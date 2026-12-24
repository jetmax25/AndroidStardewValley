package com.pickledgames.stardewvalleyguide.goals

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * The goal planner's app-written words (iOS `GoalPlannerViewModel` and `AppShellGoalPlanner.swift` at `034ccf35`),
 * translated on each read. A section's stable key is its English `…_KEY`.
 */
object GoalStrings {
    val FEATURE_NAME: String get() = tr("Goal planner")
    val LOADING: String get() = tr("Loading plan…")
    val GOAL: String get() = tr("Goal")
    val DEADLINE_SEASON: String get() = tr("Deadline season")
    val DEADLINE_YEAR: String get() = tr("Deadline year")
    val PLAN_IT: String get() = tr("Plan it")
    val REMOVE_GOAL: String get() = tr("Remove goal")
    val EVERYTHING_DONE: String get() = tr("Everything on this goal is done.")
    val NOT_PLANNED_YET: String get() = tr("Not planned yet: choose a deadline and tap Plan it.")
    val NO_DEADLINE: String get() = tr("No deadline: planned over the next four seasons.")

    val AT_RISK_KEY: String = L("At risk")
    val AT_RISK: String get() = tr(AT_RISK_KEY)
    val NO_KNOWN_SOURCE_KEY: String = L("No known source")
    val NO_KNOWN_SOURCE: String get() = tr(NO_KNOWN_SOURCE_KEY)
    val LOCKED_KEY: String = L("Locked")
    val LOCKED: String get() = tr(LOCKED_KEY)
    val MILESTONES_KEY: String = L("Milestones")
    val MILESTONES: String get() = tr(MILESTONES_KEY)
    val NO_SOURCE_NOTE: String get() = tr("no known source in the guide")
    val NOT_YET_NOTE: String get() = tr("not in season yet")

    val NEEDS_ISLAND: String get() = tr("Needs: Ginger Island")
    val NEEDS_COMMUNITY_CENTER: String get() = tr("Needs: Community Center complete")
    val PERFECTION: String get() = tr("Perfection")
    val GOLDEN_WALNUTS: String get() = tr("Golden Walnuts")
    val WALNUTS_FOUND: String get() = tr("Walnuts found")

    fun by(deadline: String): String = tr("By %@", deadline)

    fun needs(unlock: String): String = tr("Needs: %@", unlock)

    fun anyOf(needed: Int, slots: Int): String = tr("any %lld of %lld", needed, slots)

    /** A milestone's row, "3 of 4". */
    fun progress(completed: Int, total: Int): String = tr("%@ of %@", completed, total)
}
