package com.pickledgames.stardewvalleyguide.villagers.schedule

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday.FRIDAY
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday.MONDAY
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday.SUNDAY
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday.THURSDAY
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday.TUESDAY
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday.WEDNESDAY
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.Season.SPRING
import com.pickledgames.stardewvalleyguide.farm.Season.SUMMER
import com.pickledgames.stardewvalleyguide.guidedata.HeartsCondition
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleCondition
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleEntry
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleRow
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleVariant
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ASV-163: iOS `ScheduleResolverTests` (`Packages/ScheduleFeature/Tests/ScheduleFeatureTests/ScheduleResolverTests.swift`
 * at `034ccf35`), case by case, over the same hand-built fixture: priority among the variants that apply, rain, a date,
 * an alternative group, hearts (unknown → unmet, gate G3), a seen event, world facts, the year, and the place at a time.
 * Plus the resolver's own order (priority descending, then id) over variants fed unsorted.
 */
class ScheduleResolverTest {

    private fun resolver(hearts: Map<String, Int> = emptyMap(), seen: Set<String> = emptySet()) =
        ScheduleResolver(listOf(FIXTURE), hearts = { hearts[it] }, eventSeen = { it in seen })

    private fun day(
        season: Season = SPRING,
        dayOfMonth: Int? = 2,
        weekday: FarmWeekday = TUESDAY,
        rain: Boolean = false,
        flags: Set<ScheduleFlag> = emptySet(),
        year: Int = 1,
    ) = ScheduleContext(season, dayOfMonth, weekday, rain, flags, year)

    private fun ScheduleResolver.id(context: ScheduleContext) = variant("Abigail", context)?.id

    // Acceptance

    /** iOS `testARainVariantWinsOverTheWeekdayDefaultWhenRainIsOn`. */
    @Test
    fun aRainVariantWinsOverTheWeekdayDefaultWhenRainIsOn() {
        assertEquals("default", resolver().id(day(rain = false)))
        assertEquals("rain-1", resolver().id(day(rain = true)))
        assertEquals("wednesday", resolver().id(day(SUMMER, 3, WEDNESDAY, rain = false)))
        assertEquals("rain outranks a weekday", "rain-1", resolver().id(day(SUMMER, 3, WEDNESDAY, rain = true)))
    }

    /** iOS `testASpecificDateWinsOverTheRainVariant`. */
    @Test
    fun aSpecificDateWinsOverTheRainVariant() {
        assertEquals("spring-4", resolver().id(day(SPRING, 4, THURSDAY, rain = true)))
        assertEquals("with no date meant, a date variant cannot apply", "rain-1", resolver().id(day(SPRING, null, THURSDAY, rain = true)))
        assertEquals("the date is Spring 4 only", "rain-1", resolver().id(day(SUMMER, 4, THURSDAY, rain = true)))
    }

    /** iOS `testTheLocationAtATimeIsTheLatestEntryAtOrBeforeIt`. */
    @Test
    fun theLocationAtATimeIsTheLatestEntryAtOrBeforeIt() {
        val resolver = resolver()
        assertEquals(900, resolver.location("Abigail", 1030, day())?.time)
        assertEquals("Shop", resolver.location("Abigail", 1030, day())?.locationName)
        assertEquals("a start time is in force", "Saloon", resolver.location("Abigail", 1100, day())?.locationName)
        assertNull("before the first entry", resolver.location("Abigail", 859, day()))
        assertNull(resolver.location("Abigail", 600, day()))
        assertEquals("after the last", 1700, resolver.location("Abigail", 2600, day())?.time)
        assertNull("a villager with no schedule", resolver.location("Nobody", 1030, day()))
    }

    // The rest of the condition model

    /** iOS `testAnAlternativeGroupReturnsItsFirstMember` (gate G3). */
    @Test
    fun anAlternativeGroupReturnsItsFirstMember() {
        val rain = day(rain = true)
        assertEquals("rain-1", resolver().id(rain))
        assertEquals(listOf("rain-1", "rain-2"), resolver().alternatives("Abigail", rain).map { it.id })
        assertEquals(listOf("default"), resolver().alternatives("Abigail", day()).map { it.id })
    }

    /** iOS `testHeartsAreUnmetUntilStored` (gate G3). */
    @Test
    fun heartsAreUnmetUntilStored() {
        assertEquals("below 6 with nothing stored must not apply", "default", resolver().id(day(SPRING, 11, THURSDAY)))
        assertEquals("not-cc", resolver().id(day(SPRING, 12, FRIDAY)))
        assertEquals("hearts-below", resolver(hearts = mapOf("Sebastian" to 3)).id(day(SPRING, 11, THURSDAY)))
        assertEquals("6 is not below 6", "default", resolver(hearts = mapOf("Sebastian" to 6)).id(day(SPRING, 11, THURSDAY)))
        assertEquals("hearts-at-least", resolver(hearts = mapOf("Abigail" to 6)).id(day(SPRING, 12, FRIDAY)))
        assertEquals("not-cc", resolver(hearts = mapOf("Abigail" to 5)).id(day(SPRING, 12, FRIDAY)))
    }

    /** iOS `testASeenEventIsReadThroughTheClosure`. */
    @Test
    fun aSeenEventIsReadThroughTheFunction() {
        val sunday = day(SPRING, 7, SUNDAY)
        assertEquals("default", resolver().id(sunday))
        assertEquals("event", resolver(seen = setOf("155")).id(sunday))
    }

    /** iOS `testFlagsMustHoldAndNotFlagsMustNot`. */
    @Test
    fun flagsMustHoldAndNotFlagsMustNot() {
        assertEquals("default", resolver().id(day(SPRING, 15, MONDAY)))
        assertEquals("bus", resolver().id(day(SPRING, 15, MONDAY, flags = setOf(ScheduleFlag.BUS_RESTORED))))
        assertEquals("not-cc", resolver().id(day(SPRING, 5, FRIDAY)))
        assertEquals("default", resolver().id(day(SPRING, 5, FRIDAY, flags = setOf(ScheduleFlag.COMMUNITY_CENTER_RESTORED))))
    }

    /** iOS `testTheYearMustMatch`. */
    @Test
    fun theYearMustMatch() {
        assertEquals("green-rain", resolver().id(day(flags = setOf(ScheduleFlag.GREEN_RAIN), year = 1)))
        assertEquals("default", resolver().id(day(flags = setOf(ScheduleFlag.GREEN_RAIN), year = 2)))
    }

    /** iOS `testAnUnknownVillagerHasNoVariant`. */
    @Test
    fun anUnknownVillagerHasNoVariant() {
        assertNull(resolver().variant("Nobody", day()))
        assertEquals(emptyList<ScheduleVariant>(), resolver().alternatives("Nobody", day()))
        assertEquals(emptyList<ScheduleVariant>(), resolver().variants("Nobody"))
    }

    // Android-only: the order is the resolver's own, not the data's

    /**
     * ASV-163: variants fed in shuffled orders come out priority descending, then id. ASV-160's `schedules()` already
     * sorts, so this feeds rows that never went through it; a fixed shuffle seed keeps the test repeatable.
     */
    @Test
    fun theResolverOrdersUnsortedVariantsByPriorityDescendingThenId() {
        val expected = listOf(
            "green-rain", "spring-4", "bus", "hearts-at-least", "hearts-below", "rain-1", "rain-2", "wednesday",
            "not-cc", "event", "default",
        )
        val reversed = ScheduleRow("Abigail", FIXTURE.variants.sortedWith(ScheduleResolver.VARIANT_ORDER).reversed())
        assertEquals(expected, ScheduleResolver(listOf(reversed)).variants("Abigail").map { it.id })
        val random = java.util.Random(163)
        repeat(20) {
            val shuffled = ScheduleRow("Abigail", FIXTURE.variants.shuffled(random))
            assertEquals(expected, ScheduleResolver(listOf(shuffled)).variants("Abigail").map { it.id })
        }
        // Equal priority: the id decides, whichever comes first in the input.
        val tie = ScheduleRow("Abigail", listOf(variant("rain-2", 12, cond(rain = true)), variant("rain-1", 12, cond(rain = true))))
        assertEquals(listOf("rain-1", "rain-2"), ScheduleResolver(listOf(tie)).variants("Abigail").map { it.id })
        assertEquals("rain-1", ScheduleResolver(listOf(tie)).variant("Abigail", day(rain = true))?.id)
    }

    companion object {
        fun entry(time: Int, name: String) = ScheduleEntry(time, name.lowercase().replace(" ", "-"), name, null)

        fun cond(
            seasons: List<Season> = emptyList(),
            daysOfMonth: List<Int> = emptyList(),
            weekdays: List<FarmWeekday> = emptyList(),
            rain: Boolean? = null,
            flags: List<ScheduleFlag> = emptyList(),
            notFlags: List<ScheduleFlag> = emptyList(),
            year: Int? = null,
            hearts: List<HeartsCondition> = emptyList(),
            eventSeen: String? = null,
            alternativeGroup: String? = null,
        ) = ScheduleCondition(
            seasons = seasons.map { it.raw }, weekdays = weekdays.map { it.raw }, daysOfMonth = daysOfMonth, year = year,
            rain = rain, flags = flags.map { it.raw }, notFlags = notFlags.map { it.raw }, eventSeen = eventSeen,
            hearts = hearts, alternativeGroup = alternativeGroup,
        )

        fun variant(id: String, priority: Int, condition: ScheduleCondition, entries: List<ScheduleEntry> = emptyList()) =
            ScheduleVariant(id = id, label = id, priority = priority, condition = condition, entries = entries)

        /** iOS `ScheduleResolverTests.fixture`: listed out of priority order on purpose; the resolver orders them. */
        val FIXTURE = ScheduleRow(
            "Abigail",
            listOf(
                variant("default", 0, cond(), listOf(entry(900, "Shop"), entry(1100, "Saloon"), entry(1700, "Shop"))),
                variant("rain-1", 12, cond(rain = true, alternativeGroup = "rain"), listOf(entry(900, "Shop"))),
                variant("rain-2", 12, cond(rain = true, alternativeGroup = "rain"), listOf(entry(900, "Saloon"))),
                variant("spring-4", 18, cond(seasons = listOf(SPRING), daysOfMonth = listOf(4)), listOf(entry(1230, "Clinic"))),
                variant("wednesday", 11, cond(weekdays = listOf(WEDNESDAY)), listOf(entry(1000, "Museum"))),
                variant(
                    "hearts-below", 15,
                    cond(daysOfMonth = listOf(11), hearts = listOf(HeartsCondition("Sebastian", atLeast = null, below = 6))),
                    listOf(entry(1200, "Carpenter")),
                ),
                variant(
                    "hearts-at-least", 16,
                    cond(daysOfMonth = listOf(12), hearts = listOf(HeartsCondition("Abigail", atLeast = 6, below = null))),
                    listOf(entry(1200, "Mountain")),
                ),
                variant("event", 5, cond(weekdays = listOf(SUNDAY), eventSeen = "155"), listOf(entry(800, "Beach"))),
                variant(
                    "bus", 17,
                    cond(seasons = listOf(SPRING), daysOfMonth = listOf(15), flags = listOf(ScheduleFlag.BUS_RESTORED)),
                    listOf(entry(1000, "Desert")),
                ),
                variant(
                    "not-cc", 9,
                    cond(weekdays = listOf(FRIDAY), notFlags = listOf(ScheduleFlag.COMMUNITY_CENTER_RESTORED)),
                    listOf(entry(1000, "Joja")),
                ),
                variant("green-rain", 20, cond(flags = listOf(ScheduleFlag.GREEN_RAIN), year = 1), listOf(entry(600, "Home"))),
            ),
        )
    }
}
