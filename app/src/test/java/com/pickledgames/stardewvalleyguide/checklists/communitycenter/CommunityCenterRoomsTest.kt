package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlotResolver
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-201 over the real `guidedata/` tables and an in-memory Room. Ports of iOS `CommunityCenterRemixTests` and
 * `CommunityCenterRemixCompletionTests` (`034ccf35`) name their iOS case; the iOS fixture tables are replaced by the
 * real ones, so expected values are computed from the tables.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CommunityCenterRoomsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("cc-rooms-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val cc = CommunityCenterRooms(store, guideData)

    @After
    fun close() = db.close()

    private suspend fun farm(remixed: Boolean = false): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, FarmContext(remixedBundles = remixed))
        return store.farms().first().single { it.id == id }
    }

    private suspend fun bundles(farm: StoredFarm): List<CcBundle> = cc.rooms(farm).first().flatMap { it.bundles }

    private suspend fun bundle(farm: StoredFarm, bundleId: String): CcBundle =
            bundles(farm).firstOrNull { it.bundleId == bundleId } ?: error("$bundleId is not shown")

    /**
     * Pins bulletin-board-2 to what it shows: unset, its default takes Chef's as soon as bulletin-board-1 leaves it, so
     * bulletin-board-1 could not go back (iOS `testProgressSurvivesSwitchingModeAndSlot` pins it the same way).
     */
    private suspend fun pinBulletinBoard2(farm: StoredFarm) {
        val shown = bundles(farm).single { it.slotId == "bulletin-board-2" }.bundleId
        assertTrue(cc.choose(farm, "bulletin-board-2", shown))
    }

    private suspend fun table(id: String): BundleRow = guideData.bundles().rows.single { it.id == id }

    private suspend fun slotTable() = guideData.bundleSlots().rows

    private suspend fun allWrites(farm: StoredFarm): Map<String, Map<String, *>> =
            listOf(TrackerDomains.CC_STANDARD, TrackerDomains.CC_REMIXED, CommunityCenterSlots.CC_REMIX)
                    .associateWith { store.progress(farm.id, it).first() }

    // Ticket criteria

    @Test
    fun aStandardFarmListsThe31StandardBundlesWithParsnipAndMoreWoodKeyed() = runBlocking {
        val farm = farm()
        val rooms = cc.rooms(farm).first()
        val standard = guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }
        assertEquals(31, rooms.sumOf { it.bundles.size })
        assertEquals(standard.map { it.room }.distinct().sorted(), rooms.map { it.name })
        for (room in rooms) assertEquals(standard.first { it.room == room.name }.roomReward, room.reward)

        val parsnip = bundle(farm, "spring-crops-bundle").items.single { it.name == "Parsnip" }
        assertEquals("(O)24", parsnip.itemId)
        assertEquals(CcKey(TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24"), parsnip.key)
        assertEquals("Spring Crops Bundle", bundle(farm, "spring-crops-bundle").name)

        val wood = bundle(farm, "construction-bundle").items.filter { it.itemId == "(O)388" }
        assertEquals(listOf("More Wood", "Wood"), wood.map { it.name })
        assertEquals(listOf("construction-bundle.(O)388#2", "construction-bundle.(O)388"), wood.map { it.key.entityId })
        assertEquals("Wood ×99", wood[1].displayLabel)
        assertFalse(wood[1].guide.endsWith("\n"))
        assertTrue(wood[1].guide.contains("\n"))
    }

    @Test
    fun aRemixedFarmWithNoChoicesShowsChefsInBulletinBoard1AndChoosingSpiritsEveMovesIt() = runBlocking {
        val farm = farm(remixed = true)
        val chefs = bundle(farm, "chefs-bundle")
        assertEquals("bulletin-board-1", chefs.slotId)
        val slot = slotTable().single { it.id == "bulletin-board-1" }
        assertEquals("chefs-bundle", slot.standardBundleId)
        assertEquals(11, slot.remixOptionIds.size)

        val shown = bundles(farm)
        val siblingsHold = shown.filter { it.slotId != slot.id && it.slotId in slotTable().filter { s -> s.room == slot.room }.map { s -> s.id } }
                .map { it.bundleId }.toSet()
        val expected = slot.remixOptionIds.filter { it !in siblingsHold }
        val options = cc.changeOptions(farm, "bulletin-board-1")
        assertEquals(expected, options.map { it.bundleId })
        assertEquals(listOf("chefs-bundle"), options.filter { it.isChosen }.map { it.bundleId })
        val names = guideData.bundles().rows.associate { it.id to it.name }
        assertEquals(expected.map { names.getValue(it) }, options.map { it.name })

        assertTrue(cc.choose(farm, "bulletin-board-1", "spirits-eve-bundle"))
        assertEquals("spirits-eve-bundle",
                store.slots(farm.id, CommunityCenterSlots.CC_REMIX, "slot.bulletin-board-1").textValue)
        val room = cc.rooms(farm).first().single { it.name == "Bulletin Board" }
        assertEquals("spirits-eve-bundle", room.bundles.single { it.slotId == "bulletin-board-1" }.bundleId)

        val before = allWrites(farm)
        assertFalse(cc.choose(farm, "bulletin-board-1", "spring-crops-bundle"))
        assertFalse(cc.choose(farm, "bulletin-board-1", "no-such-bundle"))
        assertEquals(before, allWrites(farm))
    }

    @Test
    fun aRemixedOnlyRowTogglesCcRemixedAndKeepsItsCheckAcrossASlotSwitch() = runBlocking {
        val farm = farm(remixed = true)
        pinBulletinBoard2(farm)
        assertTrue(cc.choose(farm, "bulletin-board-1", "spirits-eve-bundle"))
        val row = bundle(farm, "spirits-eve-bundle").items.first()
        assertEquals(CcKey(TrackerDomains.CC_REMIXED, "spirits-eve-bundle.${row.itemId}"), row.key)
        cc.toggle(farm, row)
        assertEquals(setOf(row.key.entityId), store.completedIds(farm.id, TrackerDomains.CC_REMIXED).first())
        assertTrue(bundle(farm, "spirits-eve-bundle").items.first().isCompleted)

        assertTrue(cc.choose(farm, "bulletin-board-1", "chefs-bundle"))
        assertFalse(bundles(farm).any { it.bundleId == "spirits-eve-bundle" })
        assertTrue(cc.choose(farm, "bulletin-board-1", "spirits-eve-bundle"))
        assertTrue(bundle(farm, "spirits-eve-bundle").items.first().isCompleted)
        assertEquals(setOf(row.key.entityId), store.completedIds(farm.id, TrackerDomains.CC_REMIXED).first())
    }

    @Test
    fun anAlternativeGroupCountsOnceAndRemixedAdventurersNeedsTwo() = runBlocking {
        val farm = farm(remixed = true)
        val dye = bundle(farm, "remixed-dye-bundle")
        val group = dye.items.groupBy { it.alternativeGroup!! }.entries.first().value
        assertEquals(2, group.size)
        group.forEach { cc.toggle(farm, it) }
        val after = bundle(farm, "remixed-dye-bundle")
        assertEquals(2, after.items.count { it.isCompleted })
        assertEquals(1, after.completedCount)

        val adventurers = table("remixed-adventurers-bundle")
        assertEquals(minOf(adventurers.needed, adventurers.itemPickCount!!), bundle(farm, "remixed-adventurers-bundle").needed)
        assertEquals(2, bundle(farm, "remixed-adventurers-bundle").needed)
    }

    @Test
    fun itemPickCountIsSetExactlyForBundlesWithAPickCount() = runBlocking {
        val byId = guideData.bundles().rows.associateBy { it.id }
        val withPick = byId.values.filter { it.itemPickCount != null }
        assertTrue(withPick.isNotEmpty())
        // Every pick-count bundle is remixed-only: show each (choosing it into a slot if needed), then read its pick
        // count, which the screen builds its note from (`CommunityCenterStrings.pickNote`).
        val farm = farm(remixed = true)
        for (b in withPick) {
            // Not shown means no slot of its room holds it, so the first slot offering it accepts it.
            if (bundles(farm).none { it.bundleId == b.id }) {
                val slot = slotTable().first { b.id in it.remixOptionIds }
                assertTrue(b.id, cc.choose(farm, slot.id, b.id))
            }
            assertEquals(b.id, b.itemPickCount, bundle(farm, b.id).itemPickCount)
        }
        for (shown in bundles(farm) + bundles(farm()))
            assertEquals(shown.bundleId, byId.getValue(shown.bundleId).itemPickCount != null, shown.itemPickCount != null)
    }

    // Ports of iOS CommunityCenterRemixTests

    /** iOS `testStandardModeShowsExactlyTheServicesStandardBundles`. */
    @Test
    fun standardModeShowsExactlyTheStandardBundles() = runBlocking {
        val all = bundles(farm())
        assertEquals(guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }.map { it.id }.sorted(),
                all.map { it.bundleId }.sorted())
        assertTrue(all.all { it.slotId == null && it.id == it.bundleId })
        assertTrue(all.flatMap { it.items }.all { it.key.domain == TrackerDomains.CC_STANDARD })
        val records = CommunityCenterSlots(store, guideData).standardRecords(farm()).first()
        assertEquals(records.map { it.key }, all.flatMap { it.items }.map { it.key })
    }

    /** iOS `testRemixedModeShowsOneBundlePerSlotTheDefaultWhenUnset`. */
    @Test
    fun remixedModeShowsOneBundlePerSlotTheDefaultWhenUnset() = runBlocking {
        val table = slotTable()
        val shown = bundles(farm(remixed = true))
        assertEquals(table.size, shown.size)
        assertEquals(table.map { it.id }.toSet(), shown.map { it.slotId }.toSet())
        val placement = CommunityCenterSlotResolver(table).placement { null }
        for (b in shown) assertEquals(placement[b.slotId], b.bundleId)
        assertEquals(shown.size, shown.map { it.id }.toSet().size)
    }

    /** iOS `testRemixedModeShowsTheSavedChoiceAndTheSiblingsDefaultMovesOffIt`. */
    @Test
    fun remixedModeShowsTheSavedChoiceAndTheSiblingsDefaultMovesOffIt() = runBlocking {
        val farm = farm(remixed = true)
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, "slot.bulletin-board-2", "chefs-bundle")
        val board = bundles(farm).filter { it.slotId?.startsWith("bulletin-board") == true }.associateBy { it.slotId }
        assertEquals("chefs-bundle", board.getValue("bulletin-board-2").bundleId)
        assertTrue(board.getValue("bulletin-board-1").bundleId != "chefs-bundle")
    }

    /** iOS `testAStaleOrDuplicateSavedChoiceFallsBackToTheDefault`. */
    @Test
    fun aStaleOrDuplicateSavedChoiceFallsBackToTheDefault() = runBlocking {
        val farm = farm(remixed = true)
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, "slot.bulletin-board-1", "no-such-bundle")
        assertEquals("chefs-bundle", bundles(farm).single { it.slotId == "bulletin-board-1" }.bundleId)
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, "slot.bulletin-board-1", "spirits-eve-bundle")
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, "slot.bulletin-board-2", "spirits-eve-bundle")
        val shown = bundles(farm).filter { it.bundleId == "spirits-eve-bundle" }
        assertEquals(listOf("bulletin-board-1"), shown.map { it.slotId })
    }

    /** iOS `testTheChangeMenuOffersTheSlotsOptionsLessASiblingsAndMarksItsOwn` and the menu half of `testUnsetSlotsOfARoomNeverShareABundleOnTheRealTable`. */
    @Test
    fun theChangeMenuOffersTheSlotsOptionsLessASiblingsAndMarksItsOwn() = runBlocking {
        val farm = farm(remixed = true)
        val table = slotTable()
        val shown = bundles(farm).associateBy { it.slotId!! }
        for (slot in table) {
            val menu = cc.changeOptions(farm, slot.id)
            if (slot.remixOptionIds.size <= 1) {
                assertTrue(slot.id, menu.isEmpty())
                continue
            }
            val own = shown.getValue(slot.id).bundleId
            assertEquals(slot.id, listOf(own), menu.filter { it.isChosen }.map { it.bundleId })
            val siblings = table.filter { it.room == slot.room && it.id != slot.id }.mapNotNull { shown[it.id]?.bundleId }.toSet()
            assertTrue(slot.id, menu.none { it.bundleId in siblings })
            assertEquals(slot.id, slot.remixOptionIds.filter { it !in siblings }, menu.map { it.bundleId })
        }
        assertTrue(cc.changeOptions(farm, "no-such-slot").isEmpty())
    }

    /** iOS `testStandardModeOffersNoChange`. */
    @Test
    fun standardModeOffersNoChange() = runBlocking {
        val farm = farm()
        for (slot in slotTable()) assertTrue(slot.id, cc.changeOptions(farm, slot.id).isEmpty())
        assertFalse(cc.choose(farm, "bulletin-board-1", "spirits-eve-bundle"))
        assertTrue(store.progress(farm.id, CommunityCenterSlots.CC_REMIX).first().isEmpty())
    }

    /** iOS `testAChoicePersistsPerFarmAndSurvivesANewViewModel`. */
    @Test
    fun aChoicePersistsPerFarmAndSurvivesANewModel() = runBlocking {
        val a = farm(remixed = true)
        val b = farm(remixed = true)
        assertTrue(cc.choose(a, "bulletin-board-1", "spirits-eve-bundle"))
        val fresh = CommunityCenterRooms(store, guideData)
        val first = { f: StoredFarm -> runBlocking { fresh.rooms(f).first().flatMap { it.bundles }.single { it.slotId == "bulletin-board-1" }.bundleId } }
        assertEquals("spirits-eve-bundle", first(a))
        assertEquals("chefs-bundle", first(b))
        assertNull(store.slots(b.id, CommunityCenterSlots.CC_REMIX, "slot.bulletin-board-1").textValue)
    }

    /** iOS `testChoosingABundleASiblingHoldsOrOneNotOfferedWritesNothing`. */
    @Test
    fun choosingABundleASiblingHoldsOrOneNotOfferedWritesNothing() = runBlocking {
        val farm = farm(remixed = true)
        val sibling = bundles(farm).single { it.slotId == "bulletin-board-2" }.bundleId
        val oneOption = slotTable().first { it.remixOptionIds.size == 1 }
        assertFalse(cc.choose(farm, "bulletin-board-1", sibling))
        assertFalse(cc.choose(farm, "bulletin-board-1", "winter-star-bundle-nope"))
        assertFalse(cc.choose(farm, oneOption.id, oneOption.remixOptionIds.single()))
        assertFalse(cc.choose(farm, "no-such-slot", "chefs-bundle"))
        assertTrue(store.progress(farm.id, CommunityCenterSlots.CC_REMIX).first().isEmpty())
        assertTrue("its own bundle is offered", cc.choose(farm, "bulletin-board-1", "chefs-bundle"))
        assertEquals(setOf("slot.bulletin-board-1"), store.progress(farm.id, CommunityCenterSlots.CC_REMIX).first().keys)
    }

    /** iOS `testProgressSurvivesSwitchingModeAndSlot`. */
    @Test
    fun progressSurvivesSwitchingModeAndSlot() = runBlocking {
        var farm = farm()
        val syrup = bundle(farm, "chefs-bundle").items.single { it.name == "Maple Syrup" }
        cc.toggle(farm, syrup)

        store.updateContext(farm.id, FarmContext(remixedBundles = true))
        farm = store.farms().first().single { it.id == farm.id }
        pinBulletinBoard2(farm)
        assertTrue(cc.choose(farm, "bulletin-board-1", "spirits-eve-bundle"))
        val lantern = bundle(farm, "spirits-eve-bundle").items.first()
        cc.toggle(farm, lantern)
        assertTrue(cc.choose(farm, "bulletin-board-1", "chefs-bundle"))
        assertTrue(bundle(farm, "chefs-bundle").items.single { it.name == "Maple Syrup" }.isCompleted)
        assertTrue(cc.choose(farm, "bulletin-board-1", "spirits-eve-bundle"))
        assertTrue(bundle(farm, "spirits-eve-bundle").items.first().isCompleted)

        store.updateContext(farm.id, FarmContext(remixedBundles = false))
        farm = store.farms().first().single { it.id == farm.id }
        assertTrue(bundle(farm, "chefs-bundle").items.single { it.name == "Maple Syrup" }.isCompleted)
        assertEquals(setOf(syrup.key.entityId), store.completedIds(farm.id, TrackerDomains.CC_STANDARD).first())
        assertEquals(setOf(lantern.key.entityId), store.completedIds(farm.id, TrackerDomains.CC_REMIXED).first())
    }

    /** iOS `testTheSetFollowsTheFarmsFlagAndTheModeIsNeverStored`. */
    @Test
    fun theSetFollowsTheFarmsFlagAndReadingWritesNothing() = runBlocking {
        val standard = farm()
        val remixed = farm(remixed = true)
        assertTrue(bundles(standard).all { it.slotId == null })
        assertTrue(bundles(remixed).all { it.slotId != null })
        assertTrue(allWrites(standard).values.all { it.isEmpty() })
        assertTrue(allWrites(remixed).values.all { it.isEmpty() })
        cc.changeOptions(remixed, "bulletin-board-1")
        assertTrue(allWrites(remixed).values.all { it.isEmpty() })
    }

    /** iOS `testARemixedOnlyBoxTogglesCcRemixedAndNeverTheService`. */
    @Test
    fun aRemixedOnlyBoxTogglesCcRemixedAndNeverCcStandard() = runBlocking {
        val farm = farm(remixed = true)
        val sea = bundle(farm, "remixed-dye-bundle").items.single { it.name == "Sea Urchin" }
        assertEquals(CcKey(TrackerDomains.CC_REMIXED, "remixed-dye-bundle.(O)397"), sea.key)
        cc.toggle(farm, sea)
        assertTrue(bundle(farm, "remixed-dye-bundle").items.single { it.name == "Sea Urchin" }.isCompleted)
        cc.toggle(farm, sea)
        assertFalse(bundle(farm, "remixed-dye-bundle").items.single { it.name == "Sea Urchin" }.isCompleted)
        assertTrue(store.progress(farm.id, TrackerDomains.CC_STANDARD).first().isEmpty())
    }

    /** iOS `testAStandardBoxInRemixedModeStillTogglesTheServiceByNameAndBundleName`: a standard row keeps its ccStandard key. */
    @Test
    fun aStandardBoxInRemixedModeStillTogglesCcStandard() = runBlocking {
        val farm = farm(remixed = true)
        val syrup = bundle(farm, "chefs-bundle").items.single { it.name == "Maple Syrup" }
        assertEquals(TrackerDomains.CC_STANDARD, syrup.key.domain)
        cc.toggle(farm, syrup)
        assertTrue(bundle(farm, "chefs-bundle").items.single { it.name == "Maple Syrup" }.isCompleted)
        assertTrue(bundle(farm(), "chefs-bundle").items.none { it.isCompleted })
        assertTrue(store.progress(farm.id, TrackerDomains.CC_REMIXED).first().isEmpty())
    }

    /** iOS `testARoomTheRecordsLackShowsAfterTheirs`: rooms keep the record order (the real tables share one room set). */
    @Test
    fun remixedRoomsKeepTheRecordOrder() = runBlocking {
        assertEquals(cc.rooms(farm()).first().map { it.name }, cc.rooms(farm(remixed = true)).first().map { it.name })
        for (room in cc.rooms(farm(remixed = true)).first()) {
            val order = slotTable().filter { it.room == room.name }.sortedBy { it.inGameOrder }.map { it.id }
            assertEquals(order, room.bundles.map { it.slotId })
        }
    }

    /** iOS `testABundleThatListsMoreThanTheGameUsesSaysSoAndCompletesAtN`, on Remixed Adventurer's (needs 2 of 5). */
    @Test
    fun aBundleThatListsMoreThanTheGameUsesSaysSoAndCompletesAtN() = runBlocking {
        val farm = farm(remixed = true)
        var adv = bundle(farm, "remixed-adventurers-bundle")
        assertEquals(table("remixed-adventurers-bundle").items.size, adv.items.size)
        assertEquals(4, adv.itemPickCount)
        assertNull(bundle(farm, "chefs-bundle").itemPickCount)
        cc.toggle(farm, adv.items[0])
        assertFalse(bundle(farm, "remixed-adventurers-bundle").isCompleted)
        cc.toggle(farm, adv.items[1])
        adv = bundle(farm, "remixed-adventurers-bundle")
        assertTrue(adv.isCompleted)
        cc.toggle(farm, adv.items[1])
        assertFalse(bundle(farm, "remixed-adventurers-bundle").isCompleted)
    }

    /** iOS `testEveryRemixedRowOfTheRealTableHasAnItemIDSoItsKeyIsBundleAndItem`. */
    @Test
    fun everyRemixedRowHasAnItemIdSoItsKeyIsBundleAndItem() = runBlocking {
        val remixed = guideData.bundles().rows.filter { it.variant != GuideData.STANDARD_BUNDLE_VARIANT }
        assertEquals(25, remixed.size)
        for (b in remixed) {
            assertTrue(b.id, b.items.all { it.itemId != null })
            val keys = CommunityCenterSlots.recordKeys(b)
            assertEquals(b.items.map { "${b.id}.${it.itemId}" }, keys)
        }
    }

    /** iOS `testTheMissingBundleShowsInBothModesOnTheRealTables`. */
    @Test
    fun theMissingBundleShowsInBothModes() = runBlocking {
        assertTrue(bundles(farm()).any { it.name == "The Missing Bundle" })
        val farm = farm(remixed = true)
        assertEquals(31, bundles(farm).size)
        val missing = bundle(farm, "the-missing-bundle")
        assertEquals("abandoned-jojamart-1", missing.slotId)
        assertTrue(cc.changeOptions(farm, "abandoned-jojamart-1").isEmpty())
        assertEquals(TrackerDomains.CC_STANDARD, missing.items.first().key.domain)
    }

    // Ports of iOS CommunityCenterRemixCompletionTests

    /** iOS `testRemixedQualityCropsCompletesAtNeededNotAtItsPickCount`. */
    @Test
    fun remixedQualityCropsCompletesAtNeededNotAtItsPickCount() = runBlocking {
        val farm = farm(remixed = true)
        val crops = bundle(farm, "remixed-quality-crops-bundle")
        assertEquals(3, crops.needed)
        val firstOfEach = crops.items.groupBy { it.alternativeGroup }.toSortedMap(compareBy { it }).values.map { it.first() }
        firstOfEach.take(2).forEach { cc.toggle(farm, it) }
        assertFalse(bundle(farm, "remixed-quality-crops-bundle").isCompleted)
        cc.toggle(farm, firstOfEach[2])
        val done = bundle(farm, "remixed-quality-crops-bundle")
        assertEquals(3, done.completedCount)
        assertTrue(done.isCompleted)
        assertEquals(4, done.itemPickCount)
    }

    /** iOS `testRemixedAdventurersCompletesAtNeededNotAtItsPickCount`. */
    @Test
    fun remixedAdventurersCompletesAtNeededNotAtItsPickCount() = runBlocking {
        val farm = farm(remixed = true)
        val adv = bundle(farm, "remixed-adventurers-bundle")
        assertEquals(2, adv.needed)
        cc.toggle(farm, adv.items[0])
        assertFalse(bundle(farm, "remixed-adventurers-bundle").isCompleted)
        cc.toggle(farm, adv.items[1])
        assertTrue(bundle(farm, "remixed-adventurers-bundle").isCompleted)
    }

    /** iOS `testRemixedDyeCountsBothAlternativesOfAGroupOnce`. */
    @Test
    fun remixedDyeCountsBothAlternativesOfAGroupOnce() = runBlocking {
        val farm = farm(remixed = true)
        val colours = bundle(farm, "remixed-dye-bundle").items.groupBy { it.alternativeGroup!! }.toSortedMap().values.toList()
        assertEquals(6, colours.size)
        assertTrue(colours.all { it.size == 2 })
        colours.take(3).flatten().forEach { cc.toggle(farm, it) }
        val half = bundle(farm, "remixed-dye-bundle")
        assertEquals(6, half.items.count { it.isCompleted })
        assertEquals(3, half.completedCount)
        assertFalse(half.isCompleted)
        colours.take(3).flatten().forEach { cc.toggle(farm, it) }
        colours.forEach { cc.toggle(farm, it[1]) }
        val full = bundle(farm, "remixed-dye-bundle")
        assertEquals(6, full.completedCount)
        assertTrue(full.isCompleted)
    }

    /** iOS `testARemixedRowCarriesItsAlternativeGroupAndAStandardRecordRowNone`. */
    @Test
    fun aRemixedRowCarriesItsAlternativeGroupAndAStandardRowNone() = runBlocking {
        val farm = farm(remixed = true)
        assertEquals(table("remixed-dye-bundle").items.map { it.alternativeGroup },
                bundle(farm, "remixed-dye-bundle").items.map { it.alternativeGroup })
        assertTrue(bundles(farm()).flatMap { it.items }.all { it.alternativeGroup == null })
    }

    // Resolver changeOptions (the iOS fixture, as ASV-123's placement tests port it)

    @Test
    fun theResolverMenuLeavesOutASiblingsBundleAndKeepsItsOwn() {
        val fixture = listOf(
                BundleSlotRow("bulletin-board-1", "Bulletin Board", 1, "chefs-bundle",
                        listOf("chefs-bundle", "remixed-dye-bundle", "spirits-eve-bundle")),
                BundleSlotRow("bulletin-board-2", "Bulletin Board", 2, "dye-bundle",
                        listOf("chefs-bundle", "remixed-dye-bundle", "spirits-eve-bundle")),
                BundleSlotRow("pantry-1", "Pantry", 3, "spring-crops-bundle",
                        listOf("remixed-spring-crops-bundle"))
        )
        val resolver = CommunityCenterSlotResolver(fixture)
        val placement = resolver.placement { null }
        assertEquals(listOf("chefs-bundle", "spirits-eve-bundle"), resolver.changeOptions("bulletin-board-1", placement))
        assertEquals(listOf("remixed-dye-bundle", "spirits-eve-bundle"), resolver.changeOptions("bulletin-board-2", placement))
        assertTrue(resolver.changeOptions("pantry-1", placement).isEmpty())
        assertTrue(resolver.changeOptions("no-such-slot", placement).isEmpty())
    }
}
