package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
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
 * "Next day" clears talked-to and keeps gifts and dating (iOS registers `friendshipTalked` as a daily domain,
 * `AppShellCoordinator.swift:151`). `StardewApp.onCreate` does not run here, so the test registers the app-start list
 * itself, exactly as the app does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class DailyResetFriendshipTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("daily-reset-friendship-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined) { 1_000L }
    private val abigail = VillagerRow("Abigail", "Abigail", Birthday("fall", 13), true, true, emptyList())

    @After
    fun close() = db.close()

    @Test
    fun theRegistrationListHoldsFriendshipTalked() {
        assertTrue("friendshipTalked" in DailyDomainRegistrations.DOMAINS)
    }

    @Test
    fun nextDayClearsTalkedAndKeepsGiftsAndDating() = runBlocking {
        DailyDomainRegistrations.registerAll()
        val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
        for (player in listOf("", "farmhand-1")) {
            val friendship = FriendshipProgress(store, farm, player) { player }
            friendship.setTalked(true, "Abigail")
            friendship.setDating(true, "Abigail")
            assertTrue(friendship.logGift(abigail, 0))
            assertTrue(friendship.talkedToday("Abigail").first())
        }

        store.advanceDay(farm)

        for (player in listOf("", "farmhand-1")) {
            assertNull("talked-to cleared for '$player'", trackerDao.find(farm, TrackerDomains.FRIENDSHIP_TALKED, "Abigail", player))
            assertEquals("0", trackerDao.find(farm, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail", player)!!.textValue)
            assertEquals("on", trackerDao.find(farm, TrackerDomains.FRIENDSHIP_DATING, "Abigail", player)!!.textValue)
            val friendship = FriendshipProgress.readOnly(store, farm, player)
            assertFalse(friendship.talkedToday("Abigail").first())
            assertTrue(friendship.isDating("Abigail").first())
        }
        assertEquals(4, trackerDao.allRows(farm).size)
    }
}
