package com.pickledgames.stardewvalleyguide.widgets

import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A port of iOS `WidgetSnapshotWriterTests` at `034ccf35`. */
class WidgetSnapshotWriterTest {

    /** Wiki "Kent": birthday Spring 4; he does not appear until Spring 1 of Year 2 (absolute day 112). */
    private val kent = Birthday("spring", 4)

    private fun villager(
        id: String,
        birthday: Birthday? = null,
        gift: String? = null,
        hearts: Int? = null,
        location: String? = "Town",
    ) = WidgetSnapshotWriter.Villager(id, id, birthday, gift, gift?.let { "id:$it" }, hearts, location, "town")

    private fun make(
        day: Int,
        villagers: List<WidgetSnapshotWriter.Villager>,
        island: Boolean = false,
        time: Int = 900,
        isPro: Boolean = false,
    ) = WidgetSnapshotWriter.make(
        WidgetSnapshotWriter.Input(day, "label", island, time, "$time", villagers, 7, isPro),
    )

    @Test
    fun spring4Year2HasKentsBirthdayWithHisLovedGift() {
        val snapshot = make(
            115,
            listOf(
                villager("Kent", kent, "Roasted Hazelnuts"),
                villager("Abigail", Birthday("fall", 13), "Amethyst"),
            ),
        )
        assertEquals(
            listOf(WidgetSnapshot.Birthday("Kent", "Roasted Hazelnuts", "Kent", "id:Roasted Hazelnuts")),
            snapshot.birthdays,
        )
        assertEquals(115, snapshot.absoluteDay)
        assertEquals(Triple("spring", 4, 2), Triple(snapshot.season, snapshot.day, snapshot.year))
        assertEquals("label", snapshot.dateLabel)
    }

    @Test
    fun spring4Year1HasNoKentBirthday() {
        assertEquals(emptyList<Any>(), make(3, listOf(villager("Kent", kent, "Roasted Hazelnuts"))).birthdays)
    }

    @Test
    fun theFarmDayNotTheRealDateDecides() {
        assertEquals(emptyList<Any>(), make(116, listOf(villager("Kent", kent))).birthdays)
    }

    @Test
    fun leoNeedsGingerIsland() {
        // Wiki "Leo": birthday Summer 26 (absolute day 28 + 25), lives on Ginger Island.
        val leo = villager("Leo", Birthday("summer", 26))
        assertEquals(emptyList<Any>(), make(53, listOf(leo)).birthdays)
        assertEquals(listOf("Leo"), make(53, listOf(leo), island = true).birthdays.map { it.name })
    }

    @Test
    fun theLocatorShowsTheFourAvailableVillagersWithTheMostHeartsTiesByName() {
        val snapshot = make(
            3,
            listOf(
                villager("Alex", hearts = 2),
                villager("Kent", hearts = 10, location = "Home"),
                villager("Emily", hearts = 8),
                villager("Sam", hearts = 5),
                villager("Haley", hearts = 5),
                villager("Abigail", hearts = 5),
                villager("Zed"),
            ),
        )
        assertEquals(listOf("Emily", "Abigail", "Haley", "Sam"), snapshot.locator.villagers.map { it.name })
    }

    @Test
    fun aFreshFarmShowsTheFirstFourAvailableVillagersAlphabetically() {
        val names = listOf("Sam", "Kent", "Abigail", "Harvey", "Emily", "Alex", "Leo")
        val snapshot = make(0, names.map { villager(it) })
        assertEquals(listOf("Abigail", "Alex", "Emily", "Harvey"), snapshot.locator.villagers.map { it.name })
    }

    @Test
    fun theLocatorCarriesTheSliderTimeAndTodaysPlaces() {
        val snapshot = make(
            0,
            listOf(villager("Abigail", location = "Not out yet"), villager("Nobody", location = null)),
            time = 1830,
        )
        assertEquals(1830, snapshot.locator.time)
        assertEquals("1830", snapshot.locator.timeLabel)
        assertEquals(
            listOf(WidgetSnapshot.VillagerLocation("Abigail", "Not out yet", "Abigail", "town")),
            snapshot.locator.villagers,
        )
    }

    @Test
    fun birthdaysAreInNameOrder() {
        val spring4 = Birthday("spring", 4)
        val snapshot = make(3, listOf("Sam", "Abigail", "Emily").map { villager(it, spring4) })
        assertEquals(listOf("Abigail", "Emily", "Sam"), snapshot.birthdays.map { it.name })
    }

    @Test
    fun proAndPerfectionAreCarried() {
        val snapshot = make(0, emptyList(), isPro = true)
        assertTrue(snapshot.isPro)
        assertEquals(7, snapshot.perfectionPercent)
    }
}
