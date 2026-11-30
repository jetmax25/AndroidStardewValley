package com.pickledgames.stardewvalleyguide.quests

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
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
 * [QuestsProgress] over a Room in-memory [FarmStore] (ASV-248), porting iOS `QuestsProgressTests` at `034ccf35`
 * at the progress layer (the list, board and page view models are ASV-250's). Each test names the iOS case it ports.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class QuestsProgressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("quests-progress-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val progress = QuestsProgress(store, farmA)
    private val orders = runBlocking { GuideDataTestFiles.guideData().specialOrderRows() }.associateBy { it.id }

    /** iOS fixture date (`QuestsProgressTests.setUp`): Spring 3, year 2. */
    private val spring3Year2 = FarmDate(day = 3, season = Season.SPRING, year = 2)

    private fun order(id: String) = orders.getValue(id)

    @After
    fun close() = db.close()

    /** iOS `testTheDomainsAndListIDsAreThePersistedNames` (domains; list ids are ASV-250's). */
    @Test
    fun theDomainsAreThePersistedNamesWithTheirScopes() {
        assertEquals("quest", QuestsDomains.QUEST)
        assertEquals("specialOrder", QuestsDomains.SPECIAL_ORDER)
        assertEquals("activeSpecialOrder", QuestsDomains.ACTIVE_SPECIAL_ORDER)
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(QuestsDomains.QUEST))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(QuestsDomains.SPECIAL_ORDER))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(QuestsDomains.ACTIVE_SPECIAL_ORDER))
        assertTrue(ProgressScope.isClassified(QuestsDomains.SPECIAL_ORDER))
        assertTrue(ProgressScope.isClassified(QuestsDomains.ACTIVE_SPECIAL_ORDER))
    }

    @Test
    fun completeACuriousSubstanceTicksItAndClearsTheDueDay() = runBlocking {
        progress.start(order(CURIOUS), FarmDate(day = 2, season = Season.FALL))
        progress.complete(CURIOUS)
        val row = trackerDao.allRows(farmA).single()
        assertEquals("specialOrder", row.domain)
        assertEquals(CURIOUS, row.entityId)
        assertTrue(row.completed)
        assertEquals(ProgressScope.HOST, row.playerId)
        assertNull(store.slots(farmA, QuestsDomains.ACTIVE_SPECIAL_ORDER, CURIOUS).intValue)
        assertNull(progress.dueDay(CURIOUS))
    }

    @Test
    fun startOnFall2Year1Stores63() = runBlocking {
        progress.start(order(CURIOUS), FarmDate(day = 2, season = Season.FALL))
        val row = trackerDao.allRows(farmA).single()
        assertEquals("activeSpecialOrder", row.domain)
        assertEquals(CURIOUS, row.entityId)
        assertEquals(63, row.intValue)
        assertFalse(row.completed)
        assertEquals(63, progress.dueDay(CURIOUS))
        assertEquals(mapOf(CURIOUS to 63), progress.dueDays().first())
    }

    /** iOS `testSeveralActiveOrdersAreAllPinnedAndCompletingOneLeavesTheRest`. */
    @Test
    fun severalActiveOrdersAndCompletingOneLeavesTheRest() = runBlocking {
        progress.start(order(OMELET), spring3Year2)
        progress.start(order(CURIOUS), spring3Year2)
        progress.start(order(KINDNESS), spring3Year2)
        val days = progress.dueDays().first().mapValues { SpecialOrderCountdown.daysLeft(it.value, spring3Year2) }
        assertEquals(mapOf(OMELET to 12, CURIOUS to 5, KINDNESS to 5), days)

        progress.complete(CURIOUS)
        assertTrue(progress.isOrderDone(CURIOUS))
        assertNull(progress.dueDay(CURIOUS))
        assertEquals(setOf(OMELET, KINDNESS), progress.dueDays().first().keys)
    }

    /** iOS `testAFinishedOneOffOrderCannotBeStartedAgain` (the data it reads; `canStart` is ASV-250's). */
    @Test
    fun aFinishedOrderStaysDoneAndTheTableSaysWhichRepeat() = runBlocking {
        progress.start(order(CURIOUS), spring3Year2)
        progress.complete(CURIOUS)
        progress.start(order(OMELET), spring3Year2)
        progress.complete(OMELET)
        assertEquals(setOf(CURIOUS, OMELET), progress.doneOrderIds().first())
        assertEquals(false, order(CURIOUS).repeatable)
        assertEquals(true, order(OMELET).repeatable)
    }

    /** iOS `testStartAndRemoveFireNoCheckOff`: Start and Remove never touch the completion flag. */
    @Test
    fun startAndRemoveNeverTickTheOrder() = runBlocking {
        progress.start(order(CURIOUS), spring3Year2)
        assertFalse(progress.isOrderDone(CURIOUS))
        assertEquals(FarmDate(day = 8, season = Season.SPRING, year = 2).absoluteDay, progress.dueDay(CURIOUS))
        progress.remove(CURIOUS)
        assertNull(progress.dueDay(CURIOUS))
        assertFalse(progress.isOrderDone(CURIOUS))
        assertEquals(emptyList<Any>(), trackerDao.allRows(farmA))
    }

    /** iOS `testCompleteAndTheBoxesAreCheckOffs`. */
    @Test
    fun completeAndTheBoxesTick() = runBlocking {
        progress.start(order(CURIOUS), spring3Year2)
        progress.complete(CURIOUS)
        progress.toggleOrder(OMELET)
        progress.toggleQuest("getting-started")
        progress.toggleQuest("raising-animals")
        assertEquals(setOf(CURIOUS, OMELET), progress.doneOrderIds().first())
        assertEquals(setOf("getting-started", "raising-animals"), progress.doneQuestIds().first())
        assertTrue(progress.isQuestDone("raising-animals"))
        progress.toggleQuest("raising-animals")
        assertFalse(progress.isQuestDone("raising-animals"))
    }

    /** iOS `testCompletionAndActiveOrdersOnFarmAAreAbsentOnFarmB` (conformance row 3). */
    @Test
    fun farmAProgressIsAbsentOnFarmB() = runBlocking {
        progress.start(order(CURIOUS), spring3Year2)
        progress.toggleQuest("getting-started")
        progress.toggleOrder(PRODUCE)
        val b = QuestsProgress(store, farmB)
        assertEquals(emptyMap<String, Int>(), b.dueDays().first())
        assertFalse(b.isQuestDone("getting-started"))
        assertFalse(b.isOrderDone(PRODUCE))
        assertNull(b.dueDay(CURIOUS))
        assertEquals(setOf(CURIOUS), progress.dueDays().first().keys)
        assertTrue(progress.isQuestDone("getting-started"))
        assertTrue(progress.isOrderDone(PRODUCE))
    }

    @Test
    fun aFarmhandsQuestIsTheirOwnButOrdersAreShared() = runBlocking {
        val farmhand = QuestsProgress(store, farmA, "p2")
        farmhand.toggleQuest("getting-started")
        farmhand.start(order(CURIOUS), spring3Year2)
        farmhand.toggleOrder(PRODUCE)
        assertFalse(progress.isQuestDone("getting-started"))
        assertTrue(farmhand.isQuestDone("getting-started"))
        assertTrue(progress.isOrderDone(PRODUCE))
        assertEquals(farmhand.dueDay(CURIOUS), progress.dueDay(CURIOUS))
        val byDomain = trackerDao.allRows(farmA).associate { it.domain to it.playerId }
        assertEquals(mapOf("quest" to "p2", "activeSpecialOrder" to "", "specialOrder" to ""), byDomain)
    }

    private companion object {
        const val CURIOUS = "a-curious-substance"
        const val OMELET = "gus-famous-omelet"
        const val PRODUCE = "pierres-prime-produce"
        const val KINDNESS = "qis-kindness"
    }
}
