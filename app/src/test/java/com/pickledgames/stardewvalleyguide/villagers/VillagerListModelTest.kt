package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.HeartEvent
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-164: the Villagers grid's model. Each case names the iOS test it ports (`034ccf35`,
 * `Packages/VillagersFeature/Tests/VillagersFeatureTests/`).
 */
class VillagerListModelTest {

    /** iOS `VillagersDisplayOptionsTests.SortLoader`: Sam shares Alex's birthday and comes first in the source. */
    private val sortRows = listOf(
        row("Gunther", null, false),
        row("Abigail", Birthday("fall", 13), true),
        row("Sam", Birthday("summer", 13), true),
        row("Alex", Birthday("summer", 13), true),
        row("Kent", Birthday("spring", 4), false),
    )

    private val guideData = GuideDataTestFiles.guideData()
    private val realRows = runBlocking { guideData.villagers().rows }

    /** `VillagersFeatureTests.testTranslator`. */
    @Test
    fun translator() {
        val event = HeartEvent(1, 2, "", "", emptyList(), spouseOnly = false)
        val spouseOnly = HeartEvent(2, 14, "", "", emptyList(), spouseOnly = true)
        val villager = Villager.of(
            VillagerRow("Abigail", "Abigail", Birthday("fall", 13), true, true, listOf(event, spouseOnly)),
        )
        assertEquals("Abigail", villager.name)
        assertEquals("Abigail", villager.id)
        assertEquals(2, villager.heartEventCount)
        assertEquals(1, villager.spouseOnlyEventCount)
        assertEquals(true, villager.canMarry)
        assertEquals("Fall 13", villager.birthdayDisplay)
        assertEquals("—", Villager.of(row("Gunther", null, false)).birthdayDisplay)
        assertEquals("—", Villager.of(row("Nobody", Birthday(null, 3), false)).birthdayDisplay)
    }

    /** `VillagersDisplayOptionsTests.testInGameOrderIsTheBirthdayCalendar`: Abigail, Fall 13, after Alex, Summer 13. */
    @Test
    fun inGameOrderIsTheBirthdayCalendar() {
        assertEquals(
            listOf("Kent", "Sam", "Alex", "Abigail", "Gunther"),
            VillagerListModel.villagers(sortRows, ListSort.IN_GAME, VillagerRomanceFilter.ALL).map { it.name },
        )
    }

    /** `VillagersDisplayOptionsTests.testAToZPutsAbigailFirst`. */
    @Test
    fun aToZPutsAbigailFirst() {
        assertEquals(
            listOf("Abigail", "Alex", "Gunther", "Kent", "Sam"),
            VillagerListModel.villagers(sortRows, ListSort.ALPHABETICAL, VillagerRomanceFilter.ALL).map { it.name },
        )
    }

    /** `VillagersDisplayOptionsTests.testAPillRepaintsAndSurvivesANewScreen` (the model half): A–Z and Romanceable. */
    @Test
    fun aToZRomanceable() {
        assertEquals(
            listOf("Abigail", "Alex", "Sam"),
            VillagerListModel.villagers(sortRows, ListSort.ALPHABETICAL, VillagerRomanceFilter.ROMANCEABLE).map { it.name },
        )
    }

    /** `VillagersDisplayOptionsTests.testNoMatchesWithAnEmptyFieldSetsRomanceToAll` (the model half): nobody can marry. */
    @Test
    fun romanceableWithNoSpousesLeavesNobody() {
        assertEquals(
            emptyList<Villager>(),
            VillagerListModel.villagers(listOf(row("Kent", null, false)), ListSort.IN_GAME, VillagerRomanceFilter.ROMANCEABLE),
        )
    }

    /** `testAnUnknownStoredRomanceFallsBackToAll` and `testChoicesSavedBeforeThePillsShowAsSelectedPills` (raw values). */
    @Test
    fun romanceRawValues() {
        assertEquals("romance", VillagerRomanceFilter.EXTRA_KEY)
        assertEquals(VillagerRomanceFilter.ROMANCEABLE, VillagerRomanceFilter.fromRaw("romanceable"))
        assertEquals(VillagerRomanceFilter.ALL, VillagerRomanceFilter.fromRaw("all"))
        assertEquals(VillagerRomanceFilter.ALL, VillagerRomanceFilter.fromRaw("soulmates"))
        assertEquals(VillagerRomanceFilter.ALL, VillagerRomanceFilter.fromRaw(null))
        assertEquals(listOf("All", "Romanceable"), VillagerRomanceFilter.entries.map { it.title })
        assertEquals(listOf("inGame", "alphabetical"), ListSort.entries.map { it.raw })
    }

    /**
     * `VillagersDisplayOptionsTests.testTheRealVillagersRunTheCalendar`: in-game order begins with the earliest Spring
     * birthday in `Villagers.json` (worked out here from the rows, then pinned as iOS pins it).
     */
    @Test
    fun theRealVillagersRunTheCalendar() {
        val names = VillagerListModel.villagers(realRows, ListSort.IN_GAME, VillagerRomanceFilter.ALL).map { it.name }
        assertEquals(34, names.size)
        val earliestSpring = realRows.filter { it.birthday?.season == "spring" }.minBy { it.birthday!!.day }
        assertEquals(earliestSpring.name, names.first())
        assertEquals(listOf("Kent", "Lewis", "Vincent", "Haley"), names.take(4))
        assertEquals(listOf("Evelyn", "Leah", "Clint"), names.takeLast(3))
        assertTrue(names.indexOf("Alex") < names.indexOf("Abigail"))
    }

    /**
     * `VillagersDisplayOptionsTests.testRomanceableKeepsTheRealTwelveInTheChosenOrder`, checked against the 12 spouse
     * rows of `Marriage.json` (ASV-160).
     */
    @Test
    fun romanceableKeepsTheRealTwelveInTheChosenOrder() = runBlocking {
        val names = VillagerListModel.villagers(guideData, ListSort.IN_GAME, VillagerRomanceFilter.ROMANCEABLE).map { it.name }
        assertEquals(
            listOf("Haley", "Shane", "Emily", "Maru", "Alex", "Sam", "Penny", "Elliott", "Abigail", "Sebastian", "Harvey", "Leah"),
            names,
        )
        val spouses = VillagerTables(guideData).marriages().filter { it.kind == MarriageKind.SPOUSE }.map { it.villagerId }
        assertEquals(12, spouses.size)
        assertEquals(spouses.toSet(), names.toSet())
    }

    private fun row(name: String, birthday: Birthday?, marriageable: Boolean) =
        VillagerRow(name, name, birthday, marriageable, true, emptyList())
}
