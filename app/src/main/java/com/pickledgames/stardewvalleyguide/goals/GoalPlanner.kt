package com.pickledgames.stardewvalleyguide.goals

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * The goal planner: deterministic earliest-season assignment (iOS `GoalPlanner.swift` at `034ccf35`). No I/O, no
 * weekday rule, no device clock.
 *
 * The plan's window is the seasons from today's through the deadline's, both included; with no deadline, the four
 * starting with today's. Complete requirements are dropped. An open one goes, in this order: a `lockedReason` to
 * `locked`; no seasons to `noKnownSource`; else to the earliest season of the window it has; else At risk.
 */
object GoalPlanner {
    /** One season of the plan's window. */
    private data class Slot(val season: Season, val year: Int)

    /** The plan for [goal] from [today], over [requirements] in the order given (each bucket keeps it). */
    fun plan(
            goal: Goal, today: FarmDate, requirements: List<GoalRequirement>, milestones: List<GoalMilestone>
    ): GoalPlan {
        val slots = window(today, goal.deadline)
        val planned = HashMap<Slot, MutableList<GoalRequirement>>()
        val atRisk = ArrayList<AtRiskRequirement>()
        val noKnownSource = ArrayList<GoalRequirement>()
        val locked = ArrayList<GoalRequirement>()

        for (requirement in requirements) {
            if (requirement.isComplete) continue
            if (requirement.lockedReason != null) {
                locked += requirement
                continue
            }
            if (!requirement.hasKnownSource) {
                noKnownSource += requirement
                continue
            }
            val slot = slots.firstOrNull { it.season in requirement.seasons }
            if (slot != null) {
                planned.getOrPut(slot) { ArrayList() } += requirement
            } else {
                val seasons = Season.entries.filter { it in requirement.seasons }
                atRisk += AtRiskRequirement(requirement, seasons, reason(seasons, goal.deadline, slots))
            }
        }

        val buckets = slots.mapNotNull { slot -> planned[slot]?.let { SeasonBucket(slot.season, slot.year, it) } }
        return GoalPlan(goal, buckets, atRisk, noKnownSource, locked, milestones)
    }

    /** The bucket of [date]'s season and year, for Today; empty when there is none. */
    fun todayItems(plan: GoalPlan, date: FarmDate): List<GoalRequirement> =
            plan.seasons.firstOrNull { it.season == date.season && it.year == date.year }?.items.orEmpty()

    /** The seasons from [today]'s through [deadline]'s (empty when it has passed); with no deadline, four. */
    private fun window(today: FarmDate, deadline: GoalDeadline?): List<Slot> {
        val perYear = Season.entries.size
        val start = index(today.season, today.year)
        val end = deadline?.let { index(it.season, it.year) } ?: (start + perYear - 1)
        return (start..end).map { Slot(Season.entries[it % perYear], it / perYear + 1) }
    }

    private fun index(season: Season, year: Int): Int = (year - 1) * Season.entries.size + season.ordinal

    private fun reason(seasons: List<Season>, deadline: GoalDeadline?, window: List<Slot>): String = when {
        deadline == null -> GoalText.onlyIn(seasons)
        window.isEmpty() -> GoalText.deadlinePassed(deadline)
        else -> GoalText.onlyIn(seasons, deadline)
    }
}
