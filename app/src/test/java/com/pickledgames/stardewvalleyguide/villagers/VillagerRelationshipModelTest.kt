package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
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
 * [VillagerRelationshipModel] (ASV-175) over a Room in-memory [FarmStore] and the bundled marriage table (read through
 * `FileGuideDataSource`): the model cases of iOS `VillagerRelationshipTests` at `034ccf35`
 * (`Packages/VillagersFeature/Tests/VillagersFeatureTests/VillagerRelationshipTests.swift`), case by case.
 *
 * Not ported here (not the model): `testAbigailsFactsNameTheBouquetThePendantAndTheKitchen` and
 * `testKrobusIsARoommateWithNoDatingAndNoChildren` (`MarriageFacts`), the composed-detail cases
 * `testTheDetailHostsTheCardsAndTheirTapsReachTheHost`, `testTheEventsCountFollowsTheRoommate`,
 * `testANonCandidateHasHeartsButNoSelectorOrFacts`, `testNoStoreAndNoMarriageRowDrawsNoCards`, and
 * `testTheChildrenScreenShowsTheWaitThenTheFourStages`: the villager detail's cards and screens (ASV-170).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class VillagerRelationshipModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()

    /** Every [FarmStore] write reads the clock once, so this counts writes. */
    private var writes = 0
    private val store = FarmStore(
            farmDao, trackerDao, context.getSharedPreferences("villager-relationship-test", Context.MODE_PRIVATE),
            Dispatchers.Unconfined
    ) { (++writes).toLong() }
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val marriages: List<MarriageRow> = runBlocking { VillagerTables(GuideDataTestFiles.guideData()).marriages() }

    @After
    fun close() = db.close()

    private fun marriage(id: String) = marriages.firstOrNull { it.villagerId == id }

    private fun model(id: String, farm: Long = farmA, store: FarmStore? = this.store) =
            VillagerRelationshipModel(id, id, marriage(id), store?.let { FriendshipProgress(it, farm) { ProgressScope.HOST } })

    private fun state(model: VillagerRelationshipModel) = runBlocking { model.state.first() }

    // Hearts stepper

    /** iOS `testTheHeartsStepperCapsAtTenForANonSpouseAndFourteenForTheSpouse`; Krobus as roommate too. */
    @Test
    fun theHeartsStepperCapsAtTenForANonSpouseAndFourteenForTheSpouse() = runBlocking {
        val abigail = model("Abigail")
        assertEquals(-1..10, state(abigail).stepperRange)
        abigail.setStepper(14)
        assertEquals(10, state(abigail).hearts)
        assertEquals("Hearts: 10 of 10", state(abigail).heartsText)

        abigail.togglePartner()
        assertEquals(-1..14, state(abigail).stepperRange)
        abigail.setStepper(14)
        assertEquals(14, state(abigail).hearts)
        assertEquals("Hearts: 14 of 14", state(abigail).heartsText)

        val krobus = model("Krobus")
        assertEquals(-1..10, state(krobus).stepperRange)
        krobus.togglePartner()
        assertEquals(-1..14, state(krobus).stepperRange)
        assertEquals("Krobus replaced Abigail", -1..10, state(abigail).stepperRange)
    }

    /** iOS `testBelowZeroIsNotSetAndZeroIsStored`. */
    @Test
    fun belowZeroIsNotSetAndZeroIsStored() = runBlocking {
        val sam = model("Sam")
        assertEquals("Hearts: not set", state(sam).heartsText)
        assertEquals(VillagerRelationshipModel.NOT_SET, state(sam).stepperValue)
        sam.setStepper(0)
        assertEquals(0, trackerDao.find(farmA, TrackerDomains.FRIENDSHIP_HEARTS, "Sam", "")!!.intValue)
        assertEquals("0 of 10", state(sam).heartsValue)
        sam.setStepper(-1)
        assertNull(trackerDao.find(farmA, TrackerDomains.FRIENDSHIP_HEARTS, "Sam", ""))
        assertEquals("not set", state(sam).heartsValue)
        assertEquals("Hearts with Sam", state(sam).heartsName)
    }

    // Spouse or roommate

    /** iOS `testSettingHaleyAfterAbigailLeavesOnlyHaley`, through the detail's selector. */
    @Test
    fun settingHaleyAfterAbigailLeavesOnlyHaley() = runBlocking {
        val abigail = model("Abigail")
        val haley = model("Haley")
        assertEquals("No spouse or roommate set on this farm.", state(haley).partnerStatus)
        abigail.togglePartner()
        assertTrue(state(abigail).isPartner)
        assertEquals("Abigail is your spouse.", state(abigail).partnerStatus)
        assertEquals(
                "Abigail is your spouse or roommate now; setting Haley replaces them.", state(haley).partnerStatus
        )
        haley.togglePartner()
        assertTrue(state(haley).isPartner)
        assertFalse(state(abigail).isPartner)
        assertEquals("Haley", FriendshipProgress.readOnly(store, farmA, ProgressScope.HOST).spouseId().first())
        assertEquals("Clear spouse", state(haley).partnerButtonTitle)
        haley.togglePartner()
        assertNull(FriendshipProgress.readOnly(store, farmA, ProgressScope.HOST).spouseId().first())
    }

    /** iOS `testTheSelectorIsTheTwelveCandidatesPlusKrobusAsRoommate`. */
    @Test
    fun theSelectorIsTheTwelveCandidatesPlusKrobusAsRoommate() = runBlocking {
        assertEquals(13, marriages.size)
        assertEquals(listOf("Krobus"), marriages.filter { it.kind == MarriageKind.ROOMMATE }.map { it.villagerId })
        val krobus = model("Krobus")
        assertEquals("roommate", state(krobus).partnerWord)
        assertEquals("Set as roommate", state(krobus).partnerButtonTitle)
        val pierre = model("Pierre")
        assertNull(pierre.marriage)
        pierre.togglePartner()
        assertFalse("a villager with no marriage row became the spouse", state(pierre).isPartner)
        assertTrue(trackerDao.allRows(farmA).isEmpty())
    }

    /** iOS `testHeartsAndSpouseOnFarmAAreAbsentOnFarmB`, through the detail's controls. */
    @Test
    fun heartsAndSpouseOnFarmAAreAbsentOnFarmB() = runBlocking {
        val onA = model("Abigail", farmA)
        onA.togglePartner()
        onA.setStepper(12)
        val onB = model("Abigail", farmB)
        assertFalse(state(onB).isPartner)
        assertNull(state(onB).hearts)
        assertTrue(state(onA).isPartner)
        assertEquals(12, state(onA).hearts)
    }

    /** iOS `testTheStepperAndTheSelectorNeverCheckOff`: the stepper writes ints, the selector text, never a flag. */
    @Test
    fun theStepperAndTheSelectorNeverCheckOff() = runBlocking {
        val abigail = model("Abigail")
        abigail.setStepper(4)
        assertEquals(4, trackerDao.find(farmA, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", "")!!.intValue)
        abigail.setStepper(-1)
        abigail.togglePartner()
        val spouse = trackerDao.find(farmA, TrackerDomains.SPOUSE, FriendshipProgress.SPOUSE_ENTRY_ID, "")!!
        assertEquals("Abigail", spouse.textValue)
        assertFalse(spouse.completed)
        abigail.togglePartner()
        assertEquals("four writes", 4, writes)
        assertTrue("a write left a check-off", trackerDao.allRows(farmA).none { it.completed })
    }

    /** No store: nothing stored, the 10 cap, and the controls write nothing. */
    @Test
    fun noStoreReadsNothingAndWritesNothing() = runBlocking {
        val abigail = model("Abigail", store = null)
        abigail.setStepper(5)
        abigail.togglePartner()
        val state = state(abigail)
        assertNull(state.hearts)
        assertEquals(-1..10, state.stepperRange)
        assertFalse(state.isPartner)
        assertEquals("Set as spouse", state.partnerButtonTitle)
        assertEquals(0, writes)
    }
}
