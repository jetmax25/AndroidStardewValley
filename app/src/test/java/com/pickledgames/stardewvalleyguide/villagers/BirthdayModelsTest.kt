package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-164: the Birthdays calendar and list. Each case names the iOS test it ports (`034ccf35`,
 * `Packages/BirthdaysFeature/Tests/BirthdaysFeatureTests/`).
 */
class BirthdayModelsTest {

    /** iOS `BirthdaysDisplayOptionsTests.SortLoader`: Sam shares Alex's birthday and comes first in the source. */
    private val sortModel = BirthdaysModel(
        listOf(
            row("Gunther", null),
            row("Abigail", Birthday("fall", 13)),
            row("Sam", Birthday("summer", 13)),
            row("Alex", Birthday("summer", 13)),
            row("Leo", Birthday("summer", 2)),
            row("Kent", Birthday("spring", 4)),
        ),
    )

    /** iOS `BirthdaysCalendarTests.CalendarLoader`. */
    private val calendarModel = BirthdaysModel(
        listOf(
            row("Kent", Birthday("spring", 4)),
            row("Lewis", Birthday("spring", 7)),
            row("Abigail", Birthday("fall", 13)),
            row("Krobus", Birthday("winter", 1)),
        ),
    )

    private val realRows = runBlocking { GuideDataTestFiles.guideData().villagers().rows }

    /** `BirthdaysFeatureTests.testSkipsVillagersWithoutBirthday`. */
    @Test
    fun skipsVillagersWithoutBirthday() {
        val model = BirthdaysModel(
            listOf(row("Alex", Birthday("summer", 13)), row("Abigail", Birthday("fall", 13)), row("Gunther", null)),
        )
        val all = Season.entries.flatMap { model.birthdays(it) }
        assertEquals(listOf("Abigail", "Alex"), all.map { it.name }.sorted())
        assertEquals(listOf("Alex", "Abigail"), all.map { it.id })
        assertEquals("Summer 13", all.first().dateDisplay)
    }

    /** `BirthdaysDisplayOptionsTests.testInGameOrderIsTheSeasonByDayAndKeepsTiesInSourceOrder`. */
    @Test
    fun inGameOrderIsTheSeasonByDayAndKeepsTiesInSourceOrder() {
        assertEquals(listOf("Leo", "Sam", "Alex"), sortModel.rows(Season.SUMMER, ListSort.IN_GAME).map { it.name })
        assertEquals(emptyList<String>(), sortModel.rows(Season.WINTER, ListSort.IN_GAME).map { it.name })
    }

    /** `BirthdaysDisplayOptionsTests.testAToZOrdersTheSeasonOnShowAndLeavesNoBirthdayOut`. */
    @Test
    fun aToZOrdersTheSeasonOnShowAndLeavesNoBirthdayOut() {
        assertEquals(listOf("Alex", "Leo", "Sam"), sortModel.rows(Season.SUMMER, ListSort.ALPHABETICAL).map { it.name })
        assertEquals(listOf("Abigail"), sortModel.rows(Season.FALL, ListSort.ALPHABETICAL).map { it.name })
    }

    /** `BirthdaysDisplayOptionsTests.testTheRealSpringStartsAtKent`; Spring holds every Spring birthday in `Villagers.json`. */
    @Test
    fun theRealSpringStartsAtKent() {
        val model = BirthdaysModel(realRows)
        val names = Season.entries.flatMap { season -> model.birthdays(season).map { it.name } }
        assertEquals(34, names.size)
        assertEquals(listOf("Kent", "Lewis", "Vincent", "Haley"), names.take(4))
        assertEquals(listOf("Evelyn", "Leah", "Clint"), names.takeLast(3))
        assertEquals(listOf("Kent", "Lewis", "Vincent", "Haley"), model.rows(Season.SPRING, ListSort.IN_GAME).take(4).map { it.name })

        val spring = model.birthdays(Season.SPRING)
        val springInJson = realRows.filter { it.birthday?.season == "spring" }.map { it.name }
        assertEquals(8, spring.size)
        assertEquals(springInJson.size, spring.size)
        assertEquals(springInJson.toSet(), spring.map { it.name }.toSet())
        assertTrue(spring.all { it.season == Season.SPRING })
    }

    /** `BirthdaysCalendarTests.testItOpensOnTheFarmsSeason` (the model half): Fall lists Abigail on day 13. */
    @Test
    fun fallHasAbigailOnThirteen() {
        assertEquals(listOf("Abigail"), calendarModel.rows(Season.FALL, ListSort.IN_GAME).map { it.name })
        assertEquals(listOf("Abigail"), calendarModel.days(Season.FALL)[12].entries.map { it.name })
    }

    /** `BirthdaysCalendarTests.testTheArrowsShowTheNeighbouringSeasonsAndSayWhichWayTheyGo` (the model half): the wrap. */
    @Test
    fun seasonsWrap() {
        assertEquals(Season.WINTER, Season.SPRING.previousSeason)
        assertEquals(Season.SUMMER, Season.SPRING.nextSeason)
        assertEquals(Season.SPRING, Season.WINTER.nextSeason)
        assertEquals(Season.FALL, Season.WINTER.previousSeason)
        assertEquals(listOf("Krobus"), calendarModel.rows(Season.SPRING.previousSeason, ListSort.IN_GAME).map { it.name })
        assertEquals(
            emptyList<String>(),
            calendarModel.rows(Season.WINTER.nextSeason.nextSeason, ListSort.IN_GAME).map { it.name },
        )
        assertEquals("Winter", Season.SPRING.previousSeason.displayName)
    }

    /** `BirthdaysCalendarTests.testTheGridIsFourWeeksOfSevenAboveTheRows` and `testADayWithABirthdayReadsItsDateAndWhose`. */
    @Test
    fun daysOneToTwentyEightReadTheirDateAndWhose() {
        val days = calendarModel.days(Season.SPRING)
        assertEquals(28, days.size)
        assertEquals((1..28).toList(), days.map { it.day })
        assertEquals("Spring 4, Kent's birthday", days[3].accessibilityLabel(Season.SPRING))
        assertEquals("Spring 5", days[4].accessibilityLabel(Season.SPRING))
        assertEquals(listOf(4, 7), days.filter { it.entries.isNotEmpty() }.map { it.day })
        val shared = BirthdayDay(4, listOf(entry("Kent", 4), entry("Jodi", 4)))
        assertEquals("Spring 4, Kent and Jodi's birthday", shared.accessibilityLabel(Season.SPRING))
    }

    /** `BirthdaysCalendarTests.testTheRowUnderTheCalendarIsDayFaceAndNameAndOpensTheVillager` (the model half). */
    @Test
    fun theRowsCarryTheVillagersId() {
        val rows = calendarModel.rows(Season.SPRING, ListSort.IN_GAME)
        assertEquals(listOf("Kent", "Lewis"), rows.map { it.id })
        assertEquals(listOf(4, 7), rows.map { it.day })
        assertEquals("Spring 4", rows.first().dateDisplay)
    }

    private fun row(name: String, birthday: Birthday?) = VillagerRow(name, name, birthday, false, true, emptyList())

    private fun entry(name: String, day: Int) = BirthdayEntry(name, name, Season.SPRING, day)

    // ASV-409 (BACKLOG 8.2.5)

    /**
     * Birthdays follows the farm's packs without being reopened: [BirthdaysModel.follow] re-reads the villagers on every
     * [GuideData.packGeneration]. The fixture pack's villager "Pack Fixture" is Summer 9 (`Packs/test/Villagers.json`).
     */
    @Test
    fun aPackVillagersBirthdayFollowsThePackGeneration() = runBlocking {
        val guideData = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true)
        val models = Channel<BirthdaysModel>(Channel.UNLIMITED)
        val follower = launch(Dispatchers.IO) { BirthdaysModel.follow(guideData).collect { models.send(it) } }
        try {
            fun BirthdaysModel.summer9() = birthdays(Season.SUMMER).filter { it.day == 9 }.map { it.name }
            suspend fun next() = withTimeout(10_000) { models.receive() }

            assertFalse("Pack Fixture" in next().summer9())
            assertTrue(guideData.setActivePacks(listOf("test")))
            val on = next()
            assertTrue("Pack Fixture" in on.summer9())
            assertEquals("Summer 9", on.birthdays(Season.SUMMER).single { it.name == "Pack Fixture" }.dateDisplay)
            assertTrue(guideData.setActivePacks(emptyList()))
            assertFalse("Pack Fixture" in next().summer9())
        } finally {
            follower.cancel()
        }
    }
}
