package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.guidedata.BundleSlotRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CommunityCenterSlotsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("cc-slots-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val slots = CommunityCenterSlots(store, guideData)

    @After
    fun close() = db.close()

    private suspend fun farm(context: FarmContext = FarmContext.NEW_FARM_DEFAULT): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, context)
        return store.farms().first().single { it.id == id }
    }

    private val parsnipKey = CcKey(TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24")

    @Test
    fun aNewStandardFarmHasNothingDoneAndListsParsnipUnderSpringCrops() = runBlocking {
        val farm = farm()
        val all = slots.checklistSlots(farm).first()
        assertEquals(guideData.bundles().rows.filter { it.variant == "standard" }.sumOf { it.items.size }, all.size)
        assertEquals(0, all.count { it.completed })
        assertTrue(all.all { it.key.domain == TrackerDomains.CC_STANDARD })
        val parsnip = slots.openBundleSlots(farm).first().single { it.item.id == "(O)24" }
        assertEquals("Spring Crops Bundle", parsnip.bundleName)
        assertEquals("spring-crops-bundle", parsnip.bundleId)
        assertEquals(parsnipKey, all.single { it.bundleId == "spring-crops-bundle" && it.itemId == "(O)24" }.key)
    }

    @Test
    fun checkingTheAsv008KeyRemovesTheItemAndCompletingABundleRemovesAllItsItems() = runBlocking {
        val farm = farm()
        slots.toggle(farm, parsnipKey)
        assertTrue(store.completedIds(farm.id, TrackerDomains.CC_STANDARD).first() == setOf(parsnipKey.entityId))
        assertFalse(slots.openBundleSlots(farm).first().any { it.item.id == "(O)24" })
        assertTrue(slots.checklistSlots(farm).first().single { it.key == parsnipKey }.completed)
        slots.toggle(farm, parsnipKey)
        assertTrue(slots.openBundleSlots(farm).first().any { it.item.id == "(O)24" })

        // Exotic Foraging takes 5 of its 9: checking 5 finishes it, and its 4 unchecked rows leave the open list.
        val exotic = slots.checklistSlots(farm).first().filter { it.bundleId == "exotic-foraging-bundle" }
        assertEquals(9, exotic.size)
        assertTrue(slots.openBundleSlots(farm).first().any { it.bundleId == "exotic-foraging-bundle" })
        exotic.take(4).forEach { slots.toggle(farm, it.key) }
        assertFalse(slots.checklistSlots(farm).first().first { it.bundleId == "exotic-foraging-bundle" }.bundleCompleted)
        slots.toggle(farm, exotic[4].key)
        val after = slots.checklistSlots(farm).first().filter { it.bundleId == "exotic-foraging-bundle" }
        assertTrue(after.all { it.bundleCompleted })
        assertEquals(4, after.count { !it.completed })
        assertFalse(slots.openBundleSlots(farm).first().any { it.bundleId == "exotic-foraging-bundle" })
    }

    @Test
    fun theJojaRouteGivesNoSlots() = runBlocking {
        assertEquals(emptyList<ChecklistSlot>(), slots.checklistSlots(farm(FarmContext(route = FarmRoute.JOJA))).first())
        val remixedJoja = farm(FarmContext(route = FarmRoute.JOJA, remixedBundles = true))
        assertEquals(emptyList<OpenBundleSlot>(), slots.openBundleSlots(remixedJoja).first())
    }

    @Test
    fun aRemixedFarmShowsEachSlotsStandardBundleAndAValidStoredChoice() = runBlocking {
        val farm = farm(FarmContext(remixedBundles = true))
        val table = guideData.bundleSlots().rows
        val shown = { runBlocking { slots.checklistSlots(farm).first().map { it.bundleId }.distinct() } }

        val unset = shown()
        assertEquals("one bundle per slot", table.size, unset.size)
        for (slot in table) {
            val standard = slot.standardBundleId
            if (standard != null && standard in slot.remixOptionIds) assertTrue("${slot.id} shows $standard", standard in unset)
        }
        // pantry-1's only option is the remixed Spring Crops: its rows are ccRemixed rows.
        val parsnip = slots.checklistSlots(farm).first().single { it.bundleId == "remixed-spring-crops-bundle" && it.itemId == "(O)24" }
        assertEquals(CcKey(TrackerDomains.CC_REMIXED, "remixed-spring-crops-bundle.(O)24"), parsnip.key)
        assertFalse("spring-crops-bundle" in unset)

        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, CommunityCenterSlots.slotKey("craft-room-5"), "forest-bundle")
        val chosen = shown()
        assertTrue("forest-bundle" in chosen)
        assertFalse("construction-bundle" in chosen)

        // Not one of craft-room-6's options: ignored.
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, CommunityCenterSlots.slotKey("craft-room-6"), "spring-crops-bundle")
        val invalid = shown()
        assertTrue("exotic-foraging-bundle" in invalid)
        assertFalse("spring-crops-bundle" in invalid)
        assertEquals(table.size, invalid.size)
    }

    @Test
    fun forageRecordIsTheSameStandardKeyOnStandardRemixedAndJojaFarms() = runBlocking {
        val expected = CcKey(TrackerDomains.CC_STANDARD, "spring-foraging-bundle.(O)16")
        for (context in listOf(FarmContext(), FarmContext(remixedBundles = true), FarmContext(route = FarmRoute.JOJA))) {
            val farm = farm(context)
            val record = slots.forageRecord(farm, "(O)16").first()!!
            assertEquals("$context", expected, record.key)
            assertEquals("Spring Foraging Bundle", record.bundleName)
            assertFalse(record.completed)
            slots.toggle(farm, record.key)
            assertTrue(slots.forageRecord(farm, "(O)16").first()!!.completed)
        }
        assertNull(slots.forageRecord(farm(), "(O)0-no-such-item").first())
    }

    @Test
    fun standardRecordsKeepCcStandardKeysOnRemixedAndJojaFarms() = runBlocking {
        for (context in listOf(FarmContext(remixedBundles = true), FarmContext(route = FarmRoute.JOJA, remixedBundles = true))) {
            val records = slots.standardRecords(farm(context)).first()
            val parsnip = records.single { it.bundleName == "Spring Crops Bundle" && it.itemId == "(O)24" }
            assertEquals(CcKey(TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24"), parsnip.key)
            assertTrue(records.all { it.key.domain == TrackerDomains.CC_STANDARD })
            assertEquals(31, records.map { it.bundleId }.distinct().size)
        }
    }

    /** Keys come from table position (Wood is row 1, More Wood row 2), before the records are sorted by name. */
    @Test
    fun aRepeatedRowInABundleTakesTheHashKey() = runBlocking {
        val wood = slots.standardRecords(farm()).first().filter { it.bundleId == "construction-bundle" && it.itemId == "(O)388" }
        assertEquals(listOf("More Wood", "Wood"), wood.map { it.itemName })
        assertEquals(listOf("construction-bundle.(O)388#2", "construction-bundle.(O)388"), wood.map { it.key.entityId })
    }

    /** iOS `SDCommunityCenterService.rooms()` (`:28-36` at `034ccf35`): room, then bundle, then item, by name. */
    @Test
    fun recordsAndStandardSlotsAreInIosRecordOrder() = runBlocking {
        val farm = farm()
        val records = slots.standardRecords(farm).first()
        val byIos = records.sortedWith(compareBy({ it.room }, { it.bundleName }, { it.itemName }))
        assertEquals(byIos, records)
        assertEquals(
                listOf("Abandoned JojaMart", "Boiler Room", "Bulletin Board", "Craft Room", "Fish Tank", "Pantry", "Vault"),
                records.map { it.room }.distinct()
        )
        assertEquals(records.map { it.key }, slots.checklistSlots(farm).first().map { it.key })
    }

    /** Today's bundle items: an item in two bundles shows under the first in iOS record order. */
    @Test
    fun todaysFirstBundlePerItemMatchesIos() = runBlocking {
        val open = slots.openBundleSlots(farm()).first().associateBy { it.item.name }
        assertEquals("Fodder Bundle", open.getValue("Apple").bundleName)
        assertEquals("Enchanter's Bundle", open.getValue("Pomegranate").bundleName)
        assertEquals("Field Research Bundle", open.getValue("Purple Mushroom").bundleName)
    }

    /** iOS `testTheSavedKeysAreTheFrozenLiterals`: the persisted strings never change. */
    @Test
    fun theSavedKeysAreTheFrozenLiterals() {
        assertEquals("ccRemix", CommunityCenterSlots.CC_REMIX)
        assertEquals("slot.bulletin-board-1", CommunityCenterSlots.slotKey("bulletin-board-1"))
        assertEquals("ccStandard", TrackerDomains.CC_STANDARD)
        assertEquals("ccRemixed", TrackerDomains.CC_REMIXED)
    }

    /** Remixed Dye: 6 alternative groups of 2, needed 6; both rows of one group fill one slot. */
    @Test
    fun aRemixedBundleCountsAnAlternativeGroupOnce() = runBlocking {
        val farm = farm(FarmContext(remixedBundles = true))
        val dye = { runBlocking { slots.checklistSlots(farm).first().filter { it.bundleId == "remixed-dye-bundle" } } }
        val rows = guideData.bundles().rows.single { it.id == "remixed-dye-bundle" }
        assertEquals(6, CommunityCenterSlots.neededCount(rows, remixedOnly = true))
        val groups = rows.items.zip(dye()).groupBy({ it.first.alternativeGroup!! }, { it.second })
        assertEquals(6, groups.size)
        assertTrue(dye().all { it.key.domain == TrackerDomains.CC_REMIXED })
        // Both rows of groups 1..5: ten rows checked, five slots.
        for (group in 1..5) groups.getValue(group).forEach { slots.toggle(farm, it.key) }
        assertEquals(10, dye().count { it.completed })
        assertFalse(dye().first().bundleCompleted)
        slots.toggle(farm, groups.getValue(6).first().key)
        assertTrue(dye().all { it.bundleCompleted })
        assertFalse(slots.openBundleSlots(farm).first().any { it.bundleId == "remixed-dye-bundle" })
    }

    /** Remixed Quality Crops: needed 3 of 4 picked groups; three groups finish it. The cap lowers `needed` to the pick count. */
    @Test
    fun aRemixedBundleCompletesAtNeededCappedByThePickCount() = runBlocking {
        val farm = farm(FarmContext(remixedBundles = true))
        val crops = { runBlocking { slots.checklistSlots(farm).first().filter { it.bundleId == "remixed-quality-crops-bundle" } } }
        val rows = guideData.bundles().rows.single { it.id == "remixed-quality-crops-bundle" }
        assertEquals(3, rows.needed)
        assertEquals(4, rows.itemPickCount)
        assertEquals(3, CommunityCenterSlots.neededCount(rows, remixedOnly = true))
        val firstOfGroup = rows.items.zip(crops()).groupBy({ it.first.alternativeGroup!! }, { it.second }).mapValues { it.value.first() }
        slots.toggle(farm, firstOfGroup.getValue(1).key)
        slots.toggle(farm, firstOfGroup.getValue(2).key)
        assertFalse(crops().first().bundleCompleted)
        slots.toggle(farm, firstOfGroup.getValue(3).key)
        assertTrue(crops().all { it.bundleCompleted })

        // A pick count below `needed` caps it (iOS `init(remixed:)`); a standard bundle ignores the pick count.
        val capped = rows.copy(needed = 5, itemPickCount = 2)
        assertEquals(2, CommunityCenterSlots.neededCount(capped, remixedOnly = true))
        assertEquals(5, CommunityCenterSlots.neededCount(capped, remixedOnly = false))
        assertEquals(2, CommunityCenterSlots.completedCount(rows.items.filter { it.alternativeGroup in setOf(1, 2) }))
    }

    @Test
    fun toggleFlipsTheFlagAndLeavesOtherSlots() = runBlocking {
        val farm = farm()
        store.setValue(farm.id, parsnipKey.domain, parsnipKey.entityId, 2)
        slots.toggle(farm, parsnipKey)
        assertEquals(TrackerSlots(true, 2, null), store.slots(farm.id, parsnipKey.domain, parsnipKey.entityId))
        slots.toggle(farm, parsnipKey)
        assertEquals(TrackerSlots(false, 2, null), store.slots(farm.id, parsnipKey.domain, parsnipKey.entityId))
    }

    @Test
    fun theTravelingCartCountMatchesTheTable() = runBlocking {
        val graph = guideData.itemGraph()
        val seen = HashSet<String>()
        var expected = 0
        // In iOS record order (room, bundle, item by name): the first bundle listing an item decides its flag.
        val standard = guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }
        for (bundle in standard.sortedWith(compareBy({ it.room }, { it.name }))) {
            for (item in bundle.items.sortedBy { it.name }) {
                val id = item.itemId ?: continue
                if (graph.item(id) == null || !seen.add(id)) continue
                if (item.travelingMerchant) expected++
            }
        }
        assertTrue(expected > 0)
        assertEquals(expected, slots.openBundleSlots(farm()).first().count { it.travelingMerchant })
    }

    // Ports of iOS CommunityCenterRemixTests.swift (034ccf35) that test CommunityCenterSlotResolver.placement.

    private object Fixture {
        val slots = listOf(
                BundleSlotRow("bulletin-board-1", "Bulletin Board", 1, "chefs-bundle",
                        listOf("chefs-bundle", "remixed-dye-bundle", "spirits-eve-bundle")),
                BundleSlotRow("bulletin-board-2", "Bulletin Board", 2, "dye-bundle",
                        listOf("chefs-bundle", "remixed-dye-bundle", "spirits-eve-bundle")),
                BundleSlotRow("pantry-1", "Pantry", 3, "spring-crops-bundle", listOf("remixed-spring-crops-bundle"))
        )
        val order = slots.map { it.id }
    }

    private fun placed(stored: Map<String, String>): List<String?> {
        val placement = CommunityCenterSlotResolver(Fixture.slots).placement { stored[it] }
        return Fixture.order.map { placement[it] }
    }

    /** iOS `testRemixedModeShowsOneBundlePerSlotTheDefaultWhenUnset`. */
    @Test
    fun unsetSlotsShowTheirStandardElseTheFirstFreeOption() {
        assertEquals(listOf("chefs-bundle", "remixed-dye-bundle", "remixed-spring-crops-bundle"), placed(emptyMap()))
    }

    /** iOS `testRemixedModeShowsTheSavedChoiceAndTheSiblingsDefaultMovesOffIt`. */
    @Test
    fun aSavedChoiceShowsAndTheSiblingsDefaultMovesOffIt() {
        assertEquals(listOf("remixed-dye-bundle", "chefs-bundle", "remixed-spring-crops-bundle"),
                placed(mapOf("bulletin-board-2" to "chefs-bundle")))
        assertEquals(listOf("spirits-eve-bundle", "chefs-bundle", "remixed-spring-crops-bundle"),
                placed(mapOf("bulletin-board-1" to "spirits-eve-bundle")))
    }

    /** iOS `testAStaleOrDuplicateSavedChoiceFallsBackToTheDefault`. */
    @Test
    fun aStaleOrDuplicateSavedChoiceFallsBackToTheDefault() {
        assertEquals(listOf("chefs-bundle", "remixed-dye-bundle", "remixed-spring-crops-bundle"),
                placed(mapOf("bulletin-board-1" to "winter-star-bundle")))
        assertEquals(listOf("spirits-eve-bundle", "chefs-bundle", "remixed-spring-crops-bundle"),
                placed(mapOf("bulletin-board-1" to "spirits-eve-bundle", "bulletin-board-2" to "spirits-eve-bundle")))
    }

    /** iOS `testUnsetSlotsOfARoomNeverShareABundleOnTheRealTable` (its placement half). */
    @Test
    fun unsetSlotsOfARoomNeverShareABundleOnTheRealTable() = runBlocking {
        val table = guideData.bundleSlots().rows
        assertEquals(31, table.size)
        val placement = CommunityCenterSlotResolver(table).placement { null }
        assertEquals(31, placement.size)
        assertNotEquals(placement["boiler-room-1"], placement["boiler-room-3"])
        assertNotEquals(placement["bulletin-board-1"], placement["bulletin-board-2"])
        assertEquals("blacksmiths-bundle", placement["boiler-room-1"])
        assertEquals("chefs-bundle", placement["bulletin-board-1"])
        for ((_, roomSlots) in table.groupBy { it.room }) {
            val shown = roomSlots.mapNotNull { placement[it.id] }
            assertEquals("${roomSlots.first().room} shows one bundle twice: $shown", shown.size, shown.toSet().size)
            for (slot in roomSlots) assertTrue("${slot.id} shows ${placement[slot.id]}", placement[slot.id] in slot.remixOptionIds)
        }
    }
}
