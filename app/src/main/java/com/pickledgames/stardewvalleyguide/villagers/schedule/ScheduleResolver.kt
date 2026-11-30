package com.pickledgames.stardewvalleyguide.villagers.schedule

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleCondition
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleEntry
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleRow
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleVariant
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag

/**
 * The day a schedule is resolved for: what the game reads when it picks a villager's plan. iOS `ScheduleContext`
 * (`Packages/ScheduleFeature/Sources/ScheduleFeature/ScheduleResolver.swift` at `034ccf35`).
 *
 * Public API: Sprint 2's "Where is everyone" (ASV-125) and the map read it. Keep it stable.
 */
data class ScheduleContext(
    val season: Season,
    /** Day of the season, 1…28; null when no particular date is meant, so no date-only variant applies. */
    val dayOfMonth: Int?,
    val weekday: FarmWeekday,
    val rain: Boolean = false,
    /** The world facts that hold (`busRestored`, `married` to this villager, …). */
    val flags: Set<ScheduleFlag> = emptySet(),
    val year: Int = 1,
)

/**
 * Picks the variant of a villager's schedule that applies on a day, and where the villager is at a time: iOS
 * `ScheduleResolver` at `034ccf35`. Pure: the farm facts it cannot read from the context come in as two functions
 * ([hearts] from `FriendshipProgress.storedHearts`, [eventSeen] from `HeartEventProgress`), read by the caller.
 *
 * - Every non-empty part of a condition must hold.
 * - Hearts (gate G3): [hearts] is the stored friendship; while it is null (nothing stored) any hearts bound on that
 *   villager is unmet, whether `atLeast` or `below`.
 * - [eventSeen] says whether the player has seen a Villagers heart event (the JSON's string id).
 * - Among the variants whose condition holds, the highest priority wins; an alternative group's members share one
 *   priority, and the first by id is the one returned (gate G3).
 *
 * The variants are ordered here (priority descending, then id), whatever order [schedules] lists them in.
 * Public API: ASV-125 and the map call [location]. Keep it stable.
 */
class ScheduleResolver(
    schedules: List<ScheduleRow>,
    private val hearts: (villagerId: String) -> Int? = { null },
    private val eventSeen: (eventId: String) -> Boolean = { false },
) {
    private val variantsByVillager: Map<String, List<ScheduleVariant>> = buildMap {
        for (schedule in schedules) {
            // iOS `uniquingKeysWith: { first, _ in first }`: the first row for an id wins.
            if (!containsKey(schedule.id)) put(schedule.id, schedule.variants.sortedWith(VARIANT_ORDER))
        }
    }

    /** Every variant of the villager, highest priority first; empty for a villager with no schedule. */
    fun variants(villagerId: String): List<ScheduleVariant> = variantsByVillager[villagerId].orEmpty()

    /** Whether [condition] holds for [villagerId] on [context]'s day. */
    @Suppress("UNUSED_PARAMETER")
    fun applies(condition: ScheduleCondition, villagerId: String, context: ScheduleContext): Boolean {
        if (condition.seasons.isNotEmpty() && context.season.raw !in condition.seasons) return false
        if (condition.daysOfMonth.isNotEmpty()) {
            val day = context.dayOfMonth ?: return false
            if (day !in condition.daysOfMonth) return false
        }
        if (condition.weekdays.isNotEmpty() && context.weekday.raw !in condition.weekdays) return false
        condition.rain?.let { if (it != context.rain) return false }
        // A flag the app does not know can never hold; an unknown not-flag can never be set.
        if (!condition.flags.all { raw -> ScheduleFlag.fromRaw(raw)?.let { it in context.flags } == true }) return false
        if (condition.notFlags.any { raw -> ScheduleFlag.fromRaw(raw)?.let { it in context.flags } == true }) return false
        condition.year?.let { if (it != context.year) return false }
        for (bound in condition.hearts) {
            val value = hearts(bound.villagerId) ?: return false
            bound.atLeast?.let { if (value < it) return false }
            bound.below?.let { if (value >= it) return false }
        }
        condition.eventSeen?.let { if (!eventSeen(it)) return false }
        return true
    }

    /** The variant that applies: null only for a villager with no schedule (each has an empty-condition default). */
    fun variant(villagerId: String, context: ScheduleContext): ScheduleVariant? =
        variants(villagerId).firstOrNull { applies(it.condition, villagerId, context) }

    /**
     * The chosen variant and, when it belongs to an alternative group, the group's other members that also apply:
     * the game picks one of them at random. The chosen one is first.
     */
    fun alternatives(villagerId: String, context: ScheduleContext): List<ScheduleVariant> {
        val chosen = variant(villagerId, context) ?: return emptyList()
        val group = chosen.condition.alternativeGroup ?: return listOf(chosen)
        val others = variants(villagerId).filter {
            it.id != chosen.id && it.condition.alternativeGroup == group && it.priority == chosen.priority &&
                applies(it.condition, villagerId, context)
        }
        return listOf(chosen) + others
    }

    /**
     * Where the villager is (or is heading) at game time [time] (`1030` = 10:30 AM): the applying variant's entry whose
     * time is the latest at or before [time]; null before its first entry, or for a villager with no schedule.
     * iOS `location(of:at:context:)`.
     */
    fun location(villagerId: String, time: Int, context: ScheduleContext): ScheduleEntry? =
        variant(villagerId, context)?.let { entry(it, time) }

    companion object {
        /** Priority descending, then id: iOS `ScheduleResolver.init`'s sort. */
        val VARIANT_ORDER: Comparator<ScheduleVariant> =
            compareByDescending<ScheduleVariant> { it.priority }.thenBy { it.id }

        /** The entry of [variant] in force at [time]: the latest whose time is ≤ [time]. iOS `entry(in:at:)`. */
        fun entry(variant: ScheduleVariant, time: Int): ScheduleEntry? = variant.entries.lastOrNull { it.time <= time }
    }
}
