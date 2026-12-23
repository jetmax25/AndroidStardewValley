package com.pickledgames.stardewvalleyguide.itemdetail

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-133: "Your status" over the shipped tables and an in-memory Room farm store (iOS `itemStatus`,
 * `AppShellCoordinator.swift:2480-2520` at `034ccf35`). Community Center rows are always the standard records, keyed
 * in `ccStandard`, whatever the farm's remix setting or route. Every expected string is a literal.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ItemStatusTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("item-status-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val status = ItemStatus(store, guideData, ChecklistPlayer(coop))

    private val parsnip = "(O)24"
    private val pufferfish = "(O)128"
    private val parsnipEntity = "spring-crops-bundle.(O)24"

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        preferences.edit().clear().commit()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun farm(context: FarmContext = FarmContext.NEW_FARM_DEFAULT, name: String = "Test"): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm(name, FarmType.Standard))
        store.updateContext(id, context)
        return store.farms().first().single { it.id == id }
    }

    /** Adds farmhand [id] to [farm] and views them: the player the next toggle writes. */
    private suspend fun view(farm: StoredFarm, id: String): String {
        coop.addPlayer(farm.id, PlayerRecord(id = id, name = id))
        assertTrue(coop.setViewedPlayer(farm.id, id))
        return id
    }

    private suspend fun rows(farm: StoredFarm, id: String, playerId: String = "") = status.entries(farm, id, playerId).first()

    /** Every stored check-off row of [farm] (not the co-op roster), as "domain/entity/player completed". */
    private fun stored(farm: StoredFarm): List<String> =
        db.getTrackerProgressDao().allRows(farm.id).filter { it.domain != CoopRoster.DOMAIN }.map { "${it.domain}/${it.entityId}/${it.playerId} ${it.completed}" }

    private suspend fun assertParsnipTogglesTheStandardKey(farm: StoredFarm) {
        val before = rows(farm, parsnip)
        assertEquals(listOf("Spring Crops Bundle"), before.map { it.title })
        assertFalse(before.single().isDone)
        assertEquals(ItemStatusKey(farm.id, "ccStandard", parsnipEntity), before.single().key)

        status.toggle(before.single())

        assertEquals(listOf("ccStandard/$parsnipEntity/ true"), stored(farm))
        assertTrue(rows(farm, parsnip).single().isDone)
        assertEquals(emptySet<String>(), store.completedIds(farm.id, TrackerDomains.CC_REMIXED).first())
    }

    @Test
    fun parsnipOnANewStandardFarmHasOnlyItsSpringCropsRowAndTogglingWritesTheStandardKeyOnce() = runBlocking {
        // "Parsnip High Quality" (Quality Crops) resolves to no item, so it shows on none.
        assertParsnipTogglesTheStandardKey(farm())
    }

    @Test
    fun aRemixedFarmShowsAndTogglesTheSameStandardRecord() = runBlocking {
        assertParsnipTogglesTheStandardKey(farm(FarmContext(remixedBundles = true)))
    }

    @Test
    fun aJojaFarmShowsAndTogglesTheSameStandardRecord() = runBlocking {
        assertParsnipTogglesTheStandardKey(farm(FarmContext(route = FarmRoute.JOJA)))
        assertParsnipTogglesTheStandardKey(farm(FarmContext(route = FarmRoute.JOJA, remixedBundles = true), "Joja remixed"))
    }

    @Test
    fun pufferfishHasCaughtAndItsSpecialtyFishRow() = runBlocking {
        val farm = farm()
        val entries = rows(farm, pufferfish)
        assertEquals(listOf("Caught", "Specialty Fish Bundle"), entries.map { it.title })
        assertEquals(ItemStatusKey(farm.id, "fish", pufferfish), entries[0].key)
        assertEquals(ItemStatusKey(farm.id, "ccStandard", "specialty-fish-bundle.(O)128"), entries[1].key)
        assertTrue(entries.none { it.isDone })
    }

    @Test
    fun aFarmhandsCaughtIsStoredUnderItsPlayerIdAndItsBundleRowUnderTheHost() = runBlocking {
        val farm = farm(FarmContext(playerCount = 2))
        val farmhand = view(farm, "farmhand-1")
        val caught = rows(farm, pufferfish, farmhand).first { it.title == "Caught" }

        status.toggle(caught)

        assertEquals(listOf("fish/$pufferfish/$farmhand true"), stored(farm))
        assertTrue(rows(farm, pufferfish, farmhand).first { it.title == "Caught" }.isDone)
        assertFalse(rows(farm, pufferfish).first { it.title == "Caught" }.isDone)

        // The Community Center is the world's: a farmhand's check-off is the host's row.
        status.toggle(rows(farm, pufferfish, farmhand).first { it.title == "Specialty Fish Bundle" })
        assertTrue("ccStandard/specialty-fish-bundle.(O)128/ true" in stored(farm))
        assertTrue(rows(farm, pufferfish).first { it.title == "Specialty Fish Bundle" }.isDone)
    }

    @Test
    fun aToggleWritesThePlayerViewedWhenItRuns_notTheOneTheRowWasReadFor() = runBlocking {
        val farm = farm(FarmContext(playerCount = 2))
        val farmhand = view(farm, "farmhand-1")
        val readForFarmhand = rows(farm, pufferfish, farmhand).first { it.title == "Caught" }

        assertTrue(coop.setViewedPlayer(farm.id, PlayerRecord.hostId(farm.id)))
        status.toggle(readForFarmhand)

        assertEquals(listOf("fish/$pufferfish/ true"), stored(farm))
    }

    @Test
    fun aMuseumItemHasADonatedRowKeyedByItsMuseumRow() = runBlocking {
        val farm = farm()
        val entries = rows(farm, "(O)74")
        val donated = entries.single { it.title == "Donated" }
        assertEquals(ItemStatusKey(farm.id, "museum", "mineral:prismatic-shard"), donated.key)
        assertEquals(listOf("Donated", "The Missing Bundle"), entries.map { it.title })
    }

    // ASV-207: "Cooked", keyed `eventIds` / the Recipes row's `legacyKey`, per-player.

    private suspend fun cooked(farm: StoredFarm, playerId: String = "") =
        rows(farm, "(O)194", playerId).single { it.title == "Cooked" }

    @Test
    fun friedEggListsCookedBeforeItsBundleRowAndTogglingItFlipsEventIds28() = runBlocking {
        val farm = farm()
        assertEquals(listOf("Cooked", "Chef's Bundle"), rows(farm, "(O)194").map { it.title })
        val before = cooked(farm)
        assertEquals(ItemStatusKey(farm.id, "eventIds", "28"), before.key)
        assertFalse(before.isDone)

        status.toggle(before)
        assertEquals(listOf("eventIds/28/ true"), stored(farm))
        assertTrue(cooked(farm).isDone)

        status.toggle(cooked(farm))
        assertEquals(emptyList<String>(), stored(farm)) // a row with no slot left is removed
        assertFalse(cooked(farm).isDone)
    }

    @Test
    fun cookedIsPerPlayer() = runBlocking {
        val farm = farm(FarmContext(playerCount = 2))
        view(farm, "farmhand-1")
        status.toggle(cooked(farm, "farmhand-1"))
        assertEquals(listOf("eventIds/28/farmhand-1 true"), stored(farm))
        assertTrue(cooked(farm, "farmhand-1").isDone)
        assertFalse(cooked(farm).isDone)
    }

    @Test
    fun onlyADishHasCooked() = runBlocking {
        val farm = farm()
        // Sashimi is a dish; a fish and an ingredient (Egg) have no "Cooked".
        assertEquals("Cooked", rows(farm, "(O)227").first().title)
        assertTrue(rows(farm, pufferfish).none { it.title == "Cooked" })
        assertTrue(rows(farm, "(O)176").none { it.title == "Cooked" })
    }

    @Test
    fun anIdTheGuideDoesNotHaveHasNoRows() = runBlocking {
        assertEquals(emptyList<ItemStatusEntry>(), rows(farm(), "(O)does-not-exist"))
    }

    // The view model's wiring (iOS `reload`, `toggle`)

    @Test
    fun theScreenReReadsOnAFarmSwitchWithTheSameSeasonAndAfterAToggle() = runBlocking {
        val first = farm(name = "First")
        val second = farm(name = "Second")
        store.toggleCompleted(first.id, TrackerDomains.CC_STANDARD, parsnipEntity)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, first.id).commit()
        val model = ItemDetailViewModel(parsnip, guideData, store, ChecklistPlayer.HOST)
        suspend fun statusIs(done: Boolean) = withTimeout(10_000) {
            model.state.first { s -> s.status.singleOrNull()?.isDone == done }
        }

        statusIs(true)
        assertEquals("Crops details", model.state.value.domainDetailTitle)

        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, second.id).commit()
        val switched = statusIs(false)
        assertEquals(first.context.season, switched.season)
        assertEquals(second.id, switched.status.single().key.farmId)

        model.toggle(switched.status.single())
        statusIs(true)
        assertEquals(setOf(parsnipEntity), store.completedIds(second.id, TrackerDomains.CC_STANDARD).first())
    }
}
