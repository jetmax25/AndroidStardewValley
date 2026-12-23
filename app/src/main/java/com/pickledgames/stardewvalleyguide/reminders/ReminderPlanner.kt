package com.pickledgames.stardewvalleyguide.reminders

import com.pickledgames.stardewvalleyguide.today.TodayCart
import com.pickledgames.stardewvalleyguide.today.TodayFestival
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import com.pickledgames.stardewvalleyguide.today.TodaySnapshot
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

// Pro reminders about the farm's next in-game day: a port of iOS `ReminderPlanner.swift` at `034ccf35`
// (`Packages/TodayFeature/Sources/TodayFeature/ReminderPlanner.swift`). Pure: no Context, no Pro check, no clock.

/**
 * A reminder kind, one notification each, in notification order. [raw] is persisted (the `reminders.<raw>` preference
 * and the `reminder.<raw>` request id): never change it.
 */
enum class ReminderCategory(val raw: String) {
    BIRTHDAYS("birthdays"),
    FESTIVALS("festivals"),
    TRAVELING_CART("travelingCart"),
    QUEEN_OF_SAUCE("queenOfSauce"),
    TODOS("todos");

    /** The settings row's title. */
    val title: String
        get() = ReminderStrings.categoryTitle(this)

    /** The notification's id (iOS `requestID`). */
    val requestId: String
        get() = "reminder.$raw"
}

/**
 * The user's reminder choices: off until turned on, every category on unless disabled, delivered at
 * [minutesAfterMidnight] local time (clamped to 0…1439, default 19:00).
 */
class ReminderSettings(
        val isEnabled: Boolean = false,
        val disabled: Set<ReminderCategory> = emptySet(),
        minutesAfterMidnight: Int = DEFAULT_MINUTES_AFTER_MIDNIGHT,
) {
    val minutesAfterMidnight: Int = clampedMinutes(minutesAfterMidnight)

    fun isOn(category: ReminderCategory): Boolean = category !in disabled

    fun copy(
            isEnabled: Boolean = this.isEnabled,
            disabled: Set<ReminderCategory> = this.disabled,
            minutesAfterMidnight: Int = this.minutesAfterMidnight,
    ) = ReminderSettings(isEnabled, disabled, minutesAfterMidnight)

    override fun equals(other: Any?): Boolean = other is ReminderSettings && isEnabled == other.isEnabled &&
            disabled == other.disabled && minutesAfterMidnight == other.minutesAfterMidnight

    override fun hashCode(): Int = listOf(isEnabled, disabled, minutesAfterMidnight).hashCode()

    override fun toString(): String =
            "ReminderSettings(isEnabled=$isEnabled, disabled=$disabled, minutesAfterMidnight=$minutesAfterMidnight)"

    companion object {
        /** 19:00, local time. */
        const val DEFAULT_MINUTES_AFTER_MIDNIGHT = 19 * 60

        fun clampedMinutes(minutes: Int): Int = minutes.coerceIn(0, 24 * 60 - 1)
    }
}

/** A villager with a birthday tomorrow, and the loved gift to name (null: none). */
data class ReminderBirthday(val villagerId: String, val name: String, val gift: TodayItemRef?)

/**
 * What one reminder is about, as plain values with no wording: a plan is stored before it is shown, so the text is
 * rendered from these ([ReminderStrings.render]) and can follow the language at delivery (S9).
 */
sealed interface ReminderFacts {
    val category: ReminderCategory

    data class Birthdays(val rows: List<ReminderBirthday>) : ReminderFacts {
        override val category get() = ReminderCategory.BIRTHDAYS
    }

    data class Festivals(val rows: List<TodayFestival>) : ReminderFacts {
        override val category get() = ReminderCategory.FESTIVALS
    }

    data class TravelingCart(val stillNeededItemCount: Int) : ReminderFacts {
        override val category get() = ReminderCategory.TRAVELING_CART
    }

    /** [recipe] is null for a rerun or an unnamed new recipe. */
    data class QueenOfSauce(val recipe: TodayItemRef?, val isRerun: Boolean) : ReminderFacts {
        override val category get() = ReminderCategory.QUEEN_OF_SAUCE
    }

    /** [count] to-dos fall due; the first is named. */
    data class Todos(val count: Int, val firstTodoId: String, val firstTitle: String) : ReminderFacts {
        override val category get() = ReminderCategory.TODOS
    }
}

/** A notification's words. */
data class ReminderText(val title: String, val body: String)

/** One notification to post. Its trigger is the delivery time, the same for every reminder of a plan. */
data class ReminderRequest(val facts: ReminderFacts) {
    val category: ReminderCategory
        get() = facts.category
    val id: String
        get() = category.requestId
    val title: String
        get() = ReminderStrings.render(facts).title
    val body: String
        get() = ReminderStrings.render(facts).body
}

/** The reminders' words. English constants for now: S9 moves them to string resources (decision D9). */
object ReminderStrings {

    fun categoryTitle(category: ReminderCategory): String = when (category) {
        ReminderCategory.BIRTHDAYS -> "Birthdays"
        ReminderCategory.FESTIVALS -> "Festivals"
        ReminderCategory.TRAVELING_CART -> "Traveling Cart"
        ReminderCategory.QUEEN_OF_SAUCE -> "Queen of Sauce"
        ReminderCategory.TODOS -> "To-dos due"
    }

    /** The one place a reminder's title and body are written. */
    fun render(facts: ReminderFacts): ReminderText = when (facts) {
        is ReminderFacts.Birthdays -> ReminderText(
                title = if (facts.rows.size == 1) "Birthday" else "Birthdays",
                body = "Tomorrow: " + facts.rows.joinToString("; ") { birthday ->
                    val name = "${birthday.name}'s birthday"
                    birthday.gift?.let { "$name — loves ${it.name}" } ?: name
                },
        )
        is ReminderFacts.Festivals ->
            ReminderText("Festival", "Tomorrow: " + facts.rows.joinToString(" and ") { it.name })
        is ReminderFacts.TravelingCart -> ReminderText("Traveling Cart", cartBody(facts.stillNeededItemCount))
        is ReminderFacts.QueenOfSauce -> {
            val what = facts.recipe?.name ?: if (facts.isRerun) "a rerun" else "a new recipe"
            ReminderText("Queen of Sauce", "Queen of Sauce tomorrow: $what")
        }
        is ReminderFacts.Todos -> ReminderText(
                "To-dos",
                if (facts.count == 1) "To-do due tomorrow: ${facts.firstTitle}"
                else "${facts.count} to-dos due tomorrow: ${facts.firstTitle}, and more",
        )
    }

    /** The cart's stock is random, so still-needed items "may be in stock", never that the cart has them. */
    private fun cartBody(count: Int): String = when (count) {
        0 -> "Traveling Cart tomorrow"
        1 -> "Traveling Cart tomorrow — 1 bundle item you still need ${TodayCart.STOCK_LABEL}"
        else -> "Traveling Cart tomorrow — $count bundle items you still need ${TodayCart.STOCK_LABEL}"
    }
}

/** What to remind the user of about tomorrow. */
object ReminderPlanner {

    /**
     * Tomorrow's reminders: one per enabled category with something to say, in [ReminderCategory] order; none when
     * reminders are off. [tomorrow] is the aggregator's snapshot of the next farm day.
     */
    fun plan(tomorrow: TodaySnapshot, settings: ReminderSettings): List<ReminderRequest> {
        if (!settings.isEnabled) return emptyList()
        return ReminderCategory.entries
                .filter(settings::isOn)
                .mapNotNull { facts(it, tomorrow) }
                .map(::ReminderRequest)
    }

    /** The next time the clock reads [minutesAfterMidnight] strictly after [now]. */
    fun deliveryTime(now: LocalDateTime, minutesAfterMidnight: Int): LocalDateTime {
        val minutes = ReminderSettings.clampedMinutes(minutesAfterMidnight)
        val today = now.toLocalDate().atTime(minutes / 60, minutes % 60)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /**
     * The delivery to schedule at the instant [now]: today's while its moment in [zone] is still ahead, else tomorrow's.
     * A time the clocks skip is due later by the gap, so it stays today's until then; a time they repeat is due at its
     * first occurrence only, so it is not scheduled again for the second.
     */
    fun deliveryTime(now: Instant, zone: ZoneId, minutesAfterMidnight: Int): LocalDateTime {
        val minutes = ReminderSettings.clampedMinutes(minutesAfterMidnight)
        val today = now.atZone(zone).toLocalDate().atTime(minutes / 60, minutes % 60)
        return if (today.atZone(zone).toInstant().isAfter(now)) today else today.plusDays(1)
    }

    private fun facts(category: ReminderCategory, tomorrow: TodaySnapshot): ReminderFacts? = when (category) {
        ReminderCategory.BIRTHDAYS -> tomorrow.birthdays.takeIf { it.isNotEmpty() }?.let { rows ->
            ReminderFacts.Birthdays(rows.map { ReminderBirthday(it.villagerId, it.name, it.lovedGifts.firstOrNull()?.item) })
        }
        ReminderCategory.FESTIVALS ->
            tomorrow.festivals.takeIf { it.isNotEmpty() }?.let { ReminderFacts.Festivals(it) }
        ReminderCategory.TRAVELING_CART ->
            tomorrow.travelingCart?.let { ReminderFacts.TravelingCart(it.stillNeededItemCount) }
        ReminderCategory.QUEEN_OF_SAUCE ->
            tomorrow.queenOfSauce.firstOrNull()?.let { ReminderFacts.QueenOfSauce(it.recipe, it.isRerun) }
        ReminderCategory.TODOS -> {
            // Due tomorrow only: one overdue by then is not "due tomorrow".
            val due = tomorrow.todos.filter { it.isDueToday && !it.isOverdue }
            due.firstOrNull()?.let { ReminderFacts.Todos(due.size, it.id, it.title) }
        }
    }
}
