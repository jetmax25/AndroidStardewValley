package com.pickledgames.stardewvalleyguide.goals

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * A goal the planner can plan for: iOS `GoalKind` (`GoalModels.swift` at `034ccf35`).
 *
 * [raw] is persisted ([GoalStore] stores it as the record's `kind`): never change one.
 */
enum class GoalKind(val raw: String, val title: String) {
    /** Every open bundle item of the farm's Community Center. */
    COMMUNITY_CENTER("communityCenter", "Community Center"),

    /** The item-based Perfection categories; the others are milestones. */
    PERFECTION("perfection", "Perfection"),

    /** The walnut sources not found yet. */
    WALNUT_ROOM("walnutRoom", "Qi's Walnut Room");

    /** The deadline a new goal of this kind starts with: Winter 28, Year 1 for the Community Center, else none. */
    val defaultDeadline: GoalDeadline?
        get() = if (this == COMMUNITY_CENTER) GoalDeadline(Season.WINTER, 1) else null

    /** Whether the goal has a deadline to choose. */
    val takesDeadline: Boolean get() = defaultDeadline != null

    companion object {
        /** The kind stored as [raw]; null for one this build does not know. */
        fun fromRaw(raw: String): GoalKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** The end of a goal: day 28 of [season] in [year] (at least 1). */
class GoalDeadline(val season: Season, year: Int) {
    val year: Int = maxOf(1, year)

    /** The last day the goal can be met on. */
    val lastDay: FarmDate get() = FarmDate(day = FarmDate.DAYS_PER_SEASON, season = season, year = year)

    /** "Winter 28, Year 1". */
    val text: String get() = "${GoalText.season(season)} ${FarmDate.DAYS_PER_SEASON}, Year $year"

    override fun equals(other: Any?): Boolean = other is GoalDeadline && other.season == season && other.year == year
    override fun hashCode(): Int = 31 * season.hashCode() + year
    override fun toString(): String = text
}

/** A chosen goal: its kind and its deadline (null = no deadline; the kind's default when not given). */
data class Goal(val kind: GoalKind, val deadline: GoalDeadline? = kind.defaultDeadline)

/** One thing a goal still needs: an item to get or a walnut source to find. */
data class GoalRequirement(
        /** Unique within a goal, stable across reads. */
        val id: String,
        val title: String,
        /** The item graph id, when the requirement is an item the graph has. */
        val itemId: String?,
        /** What it belongs to: a bundle, a Perfection category, a walnut area. */
        val group: String,
        /** The seasons a known source is available in (all four = no restriction). Empty = no known source. */
        val seasons: Set<Season>,
        /** Done per the farm's tracker progress; a complete requirement is in no part of a plan. */
        val isComplete: Boolean,
        /** Why it cannot be done yet in-game; a locked open requirement is in the plan's `locked` group only. */
        val lockedReason: String? = null,
        /** A note on the group, e.g. "any 5 of 9". Shown, never used to plan. */
        val groupNote: String? = null
) {
    val hasKnownSource: Boolean get() = seasons.isNotEmpty()

    /** The group with its note: "Exotic Foraging Bundle · any 5 of 9". */
    val groupText: String get() = groupNote?.let { "$group · $it" } ?: group
}

/** A part of a goal that is not an item to get, shown as progress rather than planned into a season. */
data class GoalMilestone(val id: String, val title: String, val completed: Int, val total: Int) {
    val isComplete: Boolean get() = total > 0 && completed >= total
}

/** The open requirements planned into one in-game season. */
data class SeasonBucket(val season: Season, val year: Int, val items: List<GoalRequirement>) {
    /** "Summer, Year 1". */
    val title: String get() = "${GoalText.season(season)}, Year $year"
}

/** A requirement whose sources are in no season left before the deadline. */
data class AtRiskRequirement(
        val requirement: GoalRequirement,
        /** The seasons it can be had in, in the game's order. */
        val availableIn: List<Season>,
        /** "Only in Spring; deadline is Winter 28, Year 1." */
        val reason: String
)

/** A goal's plan. */
data class GoalPlan(
        val goal: Goal,
        /** Chronological; a season with nothing planned is left out. */
        val seasons: List<SeasonBucket>,
        val atRisk: List<AtRiskRequirement>,
        /** Requirements with no known source. Never At risk, never in a season. */
        val noKnownSource: List<GoalRequirement>,
        /** Open requirements that cannot be done yet, in the source order. */
        val locked: List<GoalRequirement>,
        val milestones: List<GoalMilestone>
)

/** The planner's words. */
object GoalText {
    /** "Spring". */
    fun season(season: Season): String = season.displayName

    /** "Spring", "Spring and Summer", "Spring, Summer and Fall". */
    fun seasons(seasons: List<Season>): String {
        val names = seasons.map(::season)
        val last = names.lastOrNull() ?: return ""
        if (names.size == 1) return last
        return "${names.dropLast(1).joinToString(", ")} and $last"
    }

    /** The At-risk reason when the requirement's seasons fall outside the plan's window. */
    fun onlyIn(seasons: List<Season>, deadline: GoalDeadline): String =
            "Only in ${seasons(seasons)}; deadline is ${deadline.text}."

    /** The At-risk reason with no deadline. */
    fun onlyIn(seasons: List<Season>): String = "Only in ${seasons(seasons)}."

    /** The At-risk reason when the deadline is already behind the farm's date. */
    fun deadlinePassed(deadline: GoalDeadline): String = "The deadline, ${deadline.text}, has passed."
}
