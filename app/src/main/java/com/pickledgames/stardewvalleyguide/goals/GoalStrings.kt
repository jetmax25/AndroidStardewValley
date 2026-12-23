package com.pickledgames.stardewvalleyguide.goals

/**
 * The goal planner's app-written words, English (iOS `GoalPlannerViewModel` and `AppShellGoalPlanner.swift` at
 * `034ccf35`). The section titles are also the sections' stable keys.
 */
object GoalStrings {
    const val FEATURE_NAME = "Goal planner"
    const val LOADING = "Loading plan…"
    const val GOAL = "Goal"
    const val DEADLINE_SEASON = "Deadline season"
    const val DEADLINE_YEAR = "Deadline year"
    const val PLAN_IT = "Plan it"
    const val REMOVE_GOAL = "Remove goal"
    const val EVERYTHING_DONE = "Everything on this goal is done."
    const val NOT_PLANNED_YET = "Not planned yet: choose a deadline and tap Plan it."
    const val NO_DEADLINE = "No deadline: planned over the next four seasons."

    const val AT_RISK = "At risk"
    const val NO_KNOWN_SOURCE = "No known source"
    const val LOCKED = "Locked"
    const val MILESTONES = "Milestones"
    const val NO_SOURCE_NOTE = "no known source in the guide"
    const val NOT_YET_NOTE = "not in season yet"

    const val NEEDS_ISLAND = "Needs: Ginger Island"
    const val NEEDS_COMMUNITY_CENTER = "Needs: Community Center complete"
    const val PERFECTION = "Perfection"
    const val GOLDEN_WALNUTS = "Golden Walnuts"
    const val WALNUTS_FOUND = "Walnuts found"

    fun by(deadline: String): String = "By $deadline"

    fun needs(unlock: String): String = "Needs: $unlock"

    fun anyOf(needed: Int, slots: Int): String = "any $needed of $slots"

    /** A milestone's row, "3 of 4". */
    fun progress(completed: Int, total: Int): String = "$completed of $total"
}
