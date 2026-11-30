package com.pickledgames.stardewvalleyguide.villagers.schedule

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * ASV-163: iOS `ScheduleContentTests` at `034ccf35`: every villager's text schedule resolves over the bundled
 * `Schedules.json` (read through `FileGuideDataSource`) on every season, weekday and weather; plus three game-fact spot
 * checks whose values are read from `Schedules.json` and cited.
 */
class ScheduleContentTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val villagers = runBlocking { guideData.villagers().rows.map { it.id } }
    private val resolver = ScheduleResolver(runBlocking { VillagerTables(guideData).schedules() })

    /** iOS `testEveryVillagerResolvesOnEveryDay`: 34 villagers × 4 seasons × 7 weekdays × dry/rain, no flags. */
    @Test
    fun everyVillagerResolvesOnEveryDay() {
        assertEquals(34, villagers.size)
        var checked = 0
        for (villager in villagers) {
            for (season in Season.entries) {
                for (weekday in FarmWeekday.entries) {
                    for (rain in listOf(false, true)) {
                        val context = ScheduleContext(season = season, dayOfMonth = null, weekday = weekday, rain = rain)
                        val variant = resolver.variant(villager, context)
                        assertNotNull("$villager $season $weekday rain $rain", variant)
                        assertFalse("$villager $season $weekday rain $rain", variant!!.entries.isEmpty())
                        checked++
                    }
                }
            }
        }
        assertEquals(34 * 4 * 7 * 2, checked)
    }

    /** iOS `testTheSixWithoutImagesHaveText`. */
    @Test
    fun theSixWithoutImagesHaveText() {
        val day = ScheduleContext(Season.SPRING, 2, FarmWeekday.TUESDAY)
        for (villager in listOf("Dwarf", "Gus", "Krobus", "Leo", "Sandy", "Wizard")) {
            assertNotNull(villager, resolver.location(villager, 1200, day))
        }
        assertEquals("Oasis", resolver.location("Sandy", 1200, day)?.locationName)
    }

    /**
     * `Schedules.json`, Abigail `abigail-wednesdays-in-spring-summer-winter` (priority 11; seasons spring, summer,
     * winter; weekday wednesday): entries 600 Pierre's General Store, 1000 Museum and library, 1800 Graveyard. On a dry
     * Summer 3 (a Wednesday) at 10:30 she is at the museum.
     */
    @Test
    fun abigailIsAtTheMuseumOnASummerWednesdayMorning() {
        val summer3 = ScheduleContext(Season.SUMMER, 3, FarmWeekday.WEDNESDAY)
        assertEquals("abigail-wednesdays-in-spring-summer-winter", resolver.variant("Abigail", summer3)?.id)
        assertEquals("Museum and library", resolver.location("Abigail", 1030, summer3)?.locationName)
    }

    /**
     * `Schedules.json`, Sandy `sandy-spring-15-16-17-bus-repaired` (priority 3; spring; days 15, 16, 17; flag
     * busRestored): entries 600 Oasis, 830 Calico Desert, 2400 Oasis. On Spring 15 with the bus repaired, at noon she
     * is in the desert; without the bus, `sandy-any-other-day` keeps her at the Oasis.
     */
    @Test
    fun sandyIsInTheDesertOnSpring15OnceTheBusIsRepaired() {
        val withBus = ScheduleContext(Season.SPRING, 15, FarmWeekday.MONDAY, flags = setOf(ScheduleFlag.BUS_RESTORED))
        assertEquals("Calico Desert", resolver.location("Sandy", 1200, withBus)?.locationName)
        assertEquals("Oasis", resolver.location("Sandy", 1200, withBus.copy(flags = emptySet()))?.locationName)
    }

    /**
     * `Schedules.json`, Abigail `abigail-spring-4` (priority 18; spring; day 4): entries 900 Pierre's General Store,
     * 1230 Harvey's Clinic, 1600 Pierre's General Store. It outranks the rain pair (priority 12), so on a rainy
     * Spring 4 at 1 PM she is at the clinic.
     */
    @Test
    fun abigailIsAtTheClinicOnSpring4EvenInRain() {
        val spring4 = ScheduleContext(Season.SPRING, 4, FarmWeekday.THURSDAY, rain = true)
        assertEquals("Harvey's Clinic", resolver.location("Abigail", 1300, spring4)?.locationName)
    }
}
