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
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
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
 * [FriendshipEditorModel] (ASV-175) over a Room in-memory [FarmStore], on the bundled villagers (read through
 * `FileGuideDataSource`). Ports the model half of iOS `FriendshipScreenTests.testTheHeartsStepperAndDatingToggleWriteTheStoreAndNeverACheckOff`
 * and the "Gifts" row of `testTheRenderedPageComposesTheStepperDatingAndGiftsAndTheyAct` at `034ccf35`
 * (`Packages/FriendshipFeature/Tests/FriendshipFeatureTests/FriendshipScreenTests.swift`); the rendered page is ASV-176's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FriendshipEditorModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val store = FarmStore(
            farmDao, trackerDao, context.getSharedPreferences("friendship-editor-test", Context.MODE_PRIVATE),
            Dispatchers.Unconfined
    )
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val friendship = FriendshipProgress(store, farm) { ProgressScope.HOST }
    private val villagers: Map<String, VillagerRow> =
            runBlocking { GuideDataTestFiles.guideData().villagers().rows.associateBy { it.id } }
    private val shown = mutableListOf<String>()

    @After
    fun close() = db.close()

    private fun editor(id: String) = FriendshipEditorModel(villagers.getValue(id), friendship) { shown += it }
    private fun state(model: FriendshipEditorModel) = runBlocking { model.state.first() }
    private fun row(domain: String, id: String) = trackerDao.find(farm, domain, id, "")

    /** Ticket AC: dating offered for Abigail, not for Lewis, and not once Abigail is the spouse. */
    @Test
    fun datingIsOfferedForAbigailNotForLewisAndNotOnceAbigailIsSpouse() = runBlocking {
        assertTrue(state(editor("Abigail")).offersDating)
        assertFalse(state(editor("Lewis")).offersDating)
        assertFalse("Lewis wrote dating", editor("Lewis").setDating(true))
        assertNull(row(TrackerDomains.FRIENDSHIP_DATING, "Lewis"))

        friendship.setSpouse("Abigail")
        assertFalse("the spouse offers dating", state(editor("Abigail")).offersDating)
        assertFalse(editor("Abigail").setDating(true))
        assertNull(row(TrackerDomains.FRIENDSHIP_DATING, "Abigail"))
    }

    /** Ticket AC: toggling writes `friendshipDating/Abigail` = `on`, then clears it (the row goes). */
    @Test
    fun togglingDatingWritesOnThenClearsIt() = runBlocking {
        val model = editor("Abigail")
        assertTrue(model.setDating(true))
        val written = row(TrackerDomains.FRIENDSHIP_DATING, "Abigail")!!
        assertEquals("on", written.textValue)
        assertFalse("dating is an edit, not a check-off", written.completed)
        assertTrue(state(model).isDating)

        assertTrue(model.setDating(false))
        assertNull(row(TrackerDomains.FRIENDSHIP_DATING, "Abigail"))
        assertFalse(state(model).isDating)
    }

    /** iOS `testTheHeartsStepperAndDatingToggleWriteTheStoreAndNeverACheckOff` (model half). */
    @Test
    fun theHeartsStepperAndDatingToggleWriteTheStoreAndNeverACheckOff() = runBlocking {
        val model = editor("Abigail")
        assertEquals("Hearts not set", state(model).heartsText)
        assertEquals(FriendshipEditorModel.NOT_SET, state(model).stepperValue)
        assertEquals(-1..10, state(model).stepperRange)
        assertEquals("Hearts with Abigail", state(model).heartsName)
        assertEquals("not set", state(model).heartsValue)
        model.setStepper(0)
        model.setStepper(5)
        assertEquals(5, row(TrackerDomains.FRIENDSHIP_HEARTS, "Abigail")!!.intValue)
        assertEquals("5 of 10 hearts", state(model).heartsText)
        assertEquals("5 of 10", state(model).heartsValue)
        model.setStepper(99)
        assertEquals("the stepper passed the cap", 10, row(TrackerDomains.FRIENDSHIP_HEARTS, "Abigail")!!.intValue)
        model.setStepper(FriendshipEditorModel.NOT_SET)
        assertNull(row(TrackerDomains.FRIENDSHIP_HEARTS, "Abigail"))

        assertTrue(state(model).offersDating)
        model.setDating(true)
        assertEquals("on", row(TrackerDomains.FRIENDSHIP_DATING, "Abigail")!!.textValue)
        model.setDating(false)
        assertNull(row(TrackerDomains.FRIENDSHIP_DATING, "Abigail"))
        assertTrue("an edit fired a check-off", trackerDao.allRows(farm).none { it.completed })

        assertFalse(state(editor("Pierre")).offersDating)
    }

    /** The spouse's stepper runs to 14. */
    @Test
    fun theSpousesStepperRunsToFourteen() = runBlocking {
        friendship.setSpouse("Abigail")
        val model = editor("Abigail")
        assertEquals(-1..14, state(model).stepperRange)
        model.setStepper(14)
        assertEquals("14 of 14 hearts", state(model).heartsText)
    }

    /** The "Gifts" row opens that villager's detail through the host, by Villagers id; no host, no row. */
    @Test
    fun theGiftsRowOpensTheVillagersDetail() {
        val model = editor("Abigail")
        assertTrue(model.offersGifts)
        assertEquals("Abigail", model.giftsTargetId)
        model.openGifts()
        assertEquals(listOf("Abigail"), shown)
        assertFalse(FriendshipEditorModel(villagers.getValue("Abigail"), friendship).offersGifts)
        assertEquals("Dating", FriendshipEditorModel.DATING_TITLE)
        assertEquals("Gifts", FriendshipEditorModel.GIFTS_TITLE)
    }
}
