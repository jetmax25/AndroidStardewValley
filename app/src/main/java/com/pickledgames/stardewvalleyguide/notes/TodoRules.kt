package com.pickledgames.stardewvalleyguide.notes

/**
 * How a to-do repeats (iOS `TodoRepeat`, `TodoRules.swift` at `034ccf35`). [raw] is persisted inside the `todo`
 * domain's JSON (ASV-426): never change it.
 */
enum class TodoRepeat(val raw: String) {
    NONE("none"), DAILY("daily"), WEEKLY("weekly"), SEASONAL("seasonal");

    companion object {
        /** The case whose [raw] is [raw]; null for any other text (iOS decoding fails on an unknown raw value). */
        fun fromRaw(raw: String): TodoRepeat? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * What a to-do reads as on a given day, derived from what is stored (iOS `TodoState`).
 *
 * [isOpen]: not done on that day (never ticked, or a done repeating task whose next due day has come). [dueDay]: the
 * due day it reads with (`FarmDate.absoluteDay`); a reopened task reads with its next due day.
 */
data class TodoState(val isOpen: Boolean, val dueDay: Int?)

/**
 * The to-do rules every reader shares (iOS `TodoRules`): pure functions over in-game day numbers
 * ([com.pickledgames.stardewvalleyguide.farm.FarmDate.absoluteDay]; day 0 is spring 1, year 1).
 *
 * Reopening is derived, with no day-advance hook: a done repeating task reads open, with its next due day, once that
 * day is today or earlier. Missed periods do not roll forward: a reopened task keeps the first due day after its
 * completion, as an unticked task keeps its due day.
 */
object TodoRules {

    /**
     * Days between occurrences: daily 1, weekly 7, seasonal 28 (every season has 28 days, so "the same day next
     * season" is 28 days on, winter to spring of the next year included); null for a task that does not repeat.
     */
    fun period(repeat: TodoRepeat): Int? = when (repeat) {
        TodoRepeat.NONE -> null
        TodoRepeat.DAILY -> 1
        TodoRepeat.WEEKLY -> 7
        TodoRepeat.SEASONAL -> 28
    }

    /**
     * The first occurrence strictly after [completedOn], counted in periods from [dueDay] (from [completedOn] when the
     * task has no due day). Null for a task that does not repeat or has no completion day.
     */
    fun nextDue(repeat: TodoRepeat, dueDay: Int?, completedOn: Int?): Int? {
        val period = period(repeat) ?: return null
        if (completedOn == null) return null
        if (dueDay == null) return completedOn + period
        val periods = if (completedOn < dueDay) 1 else (completedOn - dueDay) / period + 1
        return dueDay + periods * period
    }

    /**
     * The task as it reads on [today]. A task is done only when its flag is set **and** it has a completion day; any
     * other task reads open with its stored due day. A done one-off reads done; a done repeating task reads open with
     * its next due day once that day is at most [today], else done.
     */
    fun state(isDone: Boolean, repeat: TodoRepeat, dueDay: Int?, completedOn: Int?, today: Int): TodoState {
        if (!isDone || completedOn == null) return TodoState(isOpen = true, dueDay = dueDay)
        val next = nextDue(repeat, dueDay, completedOn)
        if (next != null && next <= today) return TodoState(isOpen = true, dueDay = next)
        return TodoState(isOpen = false, dueDay = dueDay)
    }

    /** Open on [today] and due before it. A task with no due day is never overdue. */
    fun isOverdue(state: TodoState, today: Int): Boolean {
        val due = state.dueDay
        return state.isOpen && due != null && due < today
    }

    /**
     * The day the task next falls due, whatever today is: an unticked task's due day, a done repeating task's next
     * due day, null for a done one-off. A flag with no completion day counts as not done, as in [state].
     */
    fun upcomingDue(isDone: Boolean, repeat: TodoRepeat, dueDay: Int?, completedOn: Int?): Int? =
            if (isDone && completedOn != null) nextDue(repeat, dueDay, completedOn) else dueDay
}
