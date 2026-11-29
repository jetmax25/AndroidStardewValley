package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleCondition
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-160: the marriage, children and schedule tables and the gift category, over the committed assets (iOS `034ccf35`). */
class VillagerTablesTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val tables = VillagerTables(guideData)
    private val villagers = runBlocking { guideData.villagers().rows }
    private val graph = runBlocking { guideData.itemGraph() }

    @Test
    fun thirtyFourVillagers() {
        assertEquals(34, villagers.size)
    }

    @Test
    fun thirteenMarriageRowsTwelveSpousesThenKrobusAsRoommate() = runBlocking {
        val marriages = tables.marriages()
        assertEquals(13, marriages.size)
        assertEquals(12, marriages.count { it.kind == MarriageKind.SPOUSE })
        val krobus = marriages.last()
        assertEquals("Krobus", krobus.villagerId)
        assertEquals(MarriageKind.ROOMMATE, krobus.kind)
        assertNull(krobus.datingHearts)
        assertNull(krobus.datingItemId)
        assertNull(krobus.patio)
        assertFalse(krobus.children)
        assertEquals((1..13).toList(), marriages.map { it.inGameOrder })
        val abigail = marriages.first()
        assertEquals("Abigail", abigail.villagerId)
        assertEquals(8, abigail.datingHearts)
        assertEquals("(O)458", abigail.datingItemId)
        assertEquals(10, abigail.proposalHearts)
        assertEquals("(O)460", abigail.proposalItemId)
        assertEquals("kitchen", abigail.requiresBuildingId)
    }

    @Test
    fun everyMarriageRowNamesAVillagerAndResolvesItsItems() = runBlocking {
        val villagerIds = villagers.map { it.id }.toSet()
        for (row in tables.marriages()) {
            assertTrue("${row.id}: villager ${row.villagerId}", row.villagerId in villagerIds)
            for (itemId in listOfNotNull(row.datingItemId, row.proposalItemId)) {
                assertNotNull("${row.id}: item $itemId not in Items.json", graph.item(itemId))
            }
        }
    }

    @Test
    fun fiveChildStagesInOrder() = runBlocking {
        val stages = tables.childStages()
        assertEquals(listOf("waiting", "stage1", "stage2", "stage3", "stage4"), stages.map { it.id })
        assertEquals((1..5).toList(), stages.map { it.order })
        assertEquals(
            ChildStageRow.Requirements(
                spouseHearts = 10, marriedDays = 7, buildingId = "kidsRoom", chancePercent = 5, maxChildren = 2,
            ),
            stages.first().requires,
        )
        assertTrue(stages.drop(1).all { it.requires == null })
        assertNull(stages.last().days)
    }

    @Test
    fun everyVillagerHasAScheduleAndNoVariantIsDropped() = runBlocking {
        val raw = guideData.schedules().rows.associateBy { it.id }
        val loaded = tables.schedules().associateBy { it.id }
        assertEquals(villagers.map { it.id }.toSet(), loaded.keys)
        for ((id, row) in loaded) {
            assertEquals("$id: variants dropped for an unknown season, flag or weekday", raw.getValue(id).variants.size, row.variants.size)
            // iOS order: highest priority first, ties by variant id.
            assertEquals(row.variants.sortedWith(compareBy({ -it.priority }, { it.id })), row.variants)
        }
    }

    @Test
    fun aVariantNamingAnUnknownFlagOrWeekdayIsDropped() {
        val known = condition(flags = listOf("communityCenterRestored"), notFlags = listOf("married"), weekdays = listOf("monday"))
        assertTrue(VillagerTables.isKnown(known))
        assertFalse(VillagerTables.isKnown(known.copy(flags = listOf("moonLanding"))))
        assertFalse(VillagerTables.isKnown(known.copy(notFlags = listOf("moonLanding"))))
        assertFalse(VillagerTables.isKnown(known.copy(weekdays = listOf("Monday"))))
        assertFalse(VillagerTables.isKnown(known.copy(seasons = listOf("autumn"))))
    }

    @Test
    fun scheduleFlagsAreTheSixIosRawStrings() {
        assertEquals(
            listOf("communityCenterRestored", "busRestored", "beachBridgeRepaired", "railroadOpen", "greenRain", "married"),
            ScheduleFlag.entries.map { it.raw },
        )
    }

    @Test
    fun weekdaysRunMondayToSundayAndDayOneIsMonday() {
        assertEquals(
            listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"),
            FarmWeekday.entries.map { it.raw },
        )
        assertEquals(FarmWeekday.MONDAY, FarmWeekday.ofDay(1))
        assertEquals(FarmWeekday.SUNDAY, FarmWeekday.ofDay(7))
        assertEquals(FarmWeekday.MONDAY, FarmWeekday.ofDay(8))
        assertEquals(FarmWeekday.TUESDAY, FarmWeekday.ofDay(23))
        assertEquals(FarmWeekday.SUNDAY, FarmWeekday.ofDay(28))
        assertNull(FarmWeekday.fromRaw("Monday"))
    }

    /**
     * iOS rule (`PipelineGuideDataLoader.swift:765`): `graph.byID[itemId]?.category ?? ""`. The expected strings are
     * those items' `category` in the bundled `Items.json`, i.e. what iOS shows on their gift rows.
     */
    @Test
    fun giftCategoryIsTheItemGraphCategory() = runBlocking {
        val expected = mapOf(
            "(O)74" to "Mineral", // Prismatic Shard
            "(O)24" to "Vegetable", // Parsnip
            "(O)128" to "Fish", // Pufferfish
            "(O)432" to "Artisan Good", // Truffle Oil
            "(O)613" to "Fruit", // Apple
        )
        val giftItemIds = guideData.giftTastes().rows.map { it.itemId }.toSet()
        for ((itemId, category) in expected) {
            assertTrue("$itemId has a gift row", itemId in giftItemIds)
            assertEquals(itemId, category, tables.giftCategory(itemId))
            assertEquals(itemId, category, VillagerTables.giftCategory(graph, itemId))
        }
        // Bee House is in Items.json with no category; an id outside the graph has none either.
        assertNotNull(graph.item("(BC)10"))
        assertNull(graph.item("(BC)10")?.category)
        assertEquals("", tables.giftCategory("(BC)10"))
        assertEquals("", tables.giftCategory("(O)no-such-item"))
    }

    @Test
    fun everyHeartEventIdIsUniqueAcrossVillagers() {
        val ids = villagers.flatMap { villager -> villager.events.map { it.id } }
        assertTrue(ids.isNotEmpty())
        val duplicates = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertEquals(emptySet<Int>(), duplicates)
    }

    private fun condition(
        seasons: List<String> = emptyList(),
        weekdays: List<String> = emptyList(),
        flags: List<String> = emptyList(),
        notFlags: List<String> = emptyList(),
    ) = ScheduleCondition(
        seasons = seasons, weekdays = weekdays, daysOfMonth = emptyList(), year = null, rain = null,
        flags = flags, notFlags = notFlags, eventSeen = null, hearts = emptyList(), alternativeGroup = null,
    )
}
