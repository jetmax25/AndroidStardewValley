package com.pickledgames.stardewvalleyguide.shops

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.calendar.assertEventually
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-511: [ShopsCenter] over a Room `FarmStore` and the real bundle tables. Ports iOS
 * `ShopsWiringTests.testCCRestoredIsTheCommunityCenterServices` (`AppShellTests/ShopsWiringTests.swift:47-66` at
 * `034ccf35`) over the farm's real standard bundles instead of a stubbed service (Android has none to stub).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShopsCenterTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("shops-center-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val rooms = CommunityCenterRooms(store, GuideDataTestFiles.guideData())
    private val center = ShopsCenter(rooms)

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun farm(remixed: Boolean = false, season: Season = Season.SPRING, day: Int = 1): StoredFarm = timed {
        val id = store.createFarm("A", FarmType.Standard)
        store.updateContext(id) { it.copy(remixedBundles = remixed, season = season, day = day) }
        store.farms().first().single { it.id == id }
    }

    private fun standard(farm: StoredFarm): List<CcRoom> = timed { center.standardRooms(farm).first() }

    private fun restored(farm: StoredFarm): Boolean = timed { center.restored(farm).first() }

    /** Checks off every row of [bundles] on [farm]. */
    private fun check(farm: StoredFarm, bundles: List<CcBundle>) = timed {
        for (item in bundles.flatMap { it.items }) store.setCompleted(farm.id, item.key.domain, item.key.entityId, true)
    }

    /** Gate G1: restored once every stored bundle is complete; one open bundle is not; no bundles is not. */
    @Test
    fun ccRestoredIsTheCommunityCenterServices() {
        val farm = farm()
        val bundles = standard(farm).flatMap { it.bundles }
        assertEquals("the farm's real standard bundles", 31, bundles.size)
        assertFalse("a new farm read as restored", restored(farm))

        val open = bundles.single { it.bundleId == "spring-crops-bundle" }
        check(farm, bundles - open)
        val read = standard(farm).flatMap { it.bundles }
        assertEquals("only the open bundle is incomplete", listOf(open.id), read.filter { !it.isCompleted }.map { it.id })
        assertFalse("one open bundle read as restored", ShopsCenter.isRestored(standard(farm)))
        assertFalse(restored(farm))

        check(farm, listOf(open))
        assertTrue("every bundle complete is not read as restored", ShopsCenter.isRestored(standard(farm)))
        assertTrue(restored(farm))

        // iOS completes a bundle at `numItemsNeeded` (`Records.swift:45-46`), not at every row: on a second farm check
        // only the first `needed` rows of each bundle, one bundle a row short.
        val second = farm()
        val short = standard(second).flatMap { it.bundles }
        val partial = short.filter { it.needed < it.items.size }
        assertTrue("some standard bundles need fewer rows than they list: $partial", partial.size >= 2)
        val lastShort = partial.first()
        timed {
            for (bundle in short) {
                val rows = bundle.items.take(if (bundle == lastShort) bundle.needed - 1 else bundle.needed)
                for (item in rows) store.setCompleted(second.id, item.key.domain, item.key.entityId, true)
            }
        }
        assertFalse("a bundle one row short of needed read as restored", restored(second))
        timed {
            val row = lastShort.items[lastShort.needed - 1]
            store.setCompleted(second.id, row.key.domain, row.key.entityId, true)
        }
        val atNeeded = standard(second)
        assertTrue("unchecked rows remain", atNeeded.flatMap { it.bundles }.flatMap { it.items }.any { !it.isCompleted })
        assertTrue("every bundle at its needed count is not read as restored", ShopsCenter.isRestored(atNeeded))
        assertTrue(restored(second))

        assertFalse("no bundles read as restored", ShopsCenter.isRestored(emptyList()))
        assertFalse(ShopsCenter.isRestored(listOf(CcRoom("Pantry", "", emptyList()))))
        assertFalse("the fake rooms have an open bundle", ShopsCenter.isRestored(ShopsFixtures.rooms))
    }

    /**
     * iOS's service holds the standard records whatever the setting, so a Remixed Bundles farm still reads its 31
     * standard bundles (no slot), and its standard check-offs restore it while the Community Center screen shows slots.
     */
    @Test
    fun aRemixedFarmStillReadsTheStandardBundles() {
        val remixed = farm(remixed = true)
        val shown = timed { rooms.rooms(remixed).first() }.flatMap { it.bundles }
        assertTrue("the contrast: the screen shows the remixed slots", shown.all { it.slotId != null })

        val bundles = standard(remixed).flatMap { it.bundles }
        assertEquals(31, bundles.size)
        assertTrue(bundles.all { it.slotId == null && it.id == it.bundleId })
        assertTrue(bundles.flatMap { it.items }.all { it.key.domain == TrackerDomains.CC_STANDARD })
        assertEquals("the same rooms as the farm read standard", standard(farm()).map { it.name }, standard(remixed).map { it.name })

        check(remixed, bundles)
        assertTrue("standard check-offs restore a remixed farm", restored(remixed))
    }

    /** The page over the store's current farm and this Center: Pierre's on a Wednesday opens once it is restored. */
    @Test
    fun theStockPageReadsTheCurrentFarmsCenter() {
        val farm = farm(day = 3)
        val displayOptions = ListDisplayOptionsStore(
            context.getSharedPreferences("shops-center-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        )
        val model = checkNotNull(
            ShopStockModel.of(
                "pierres-general-store", 1000, ShopsFixtures.bundled, ShopsFixtures.itemName, store, center,
                displayOptions, room.scope(),
            ),
        )
        model.state.assertEventually(farm.id to "Closed on Wednesdays") { it.farmId to it.status?.text }
        check(farm, standard(farm).flatMap { it.bundles })
        model.state.assertEventually(farm.id to "Open until 5:00 PM", "the check-offs reach the page") {
            it.farmId to it.status?.text
        }
    }

    companion object {
        const val TIMEOUT = 10_000L
    }
}
