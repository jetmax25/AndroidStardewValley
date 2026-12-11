package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.content.Context
import androidx.room.InvalidationTracker
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * [FriendshipListModel] (ASV-175) over a Room in-memory [FarmStore] and a real [ListDisplayOptionsStore]: a
 * case-by-case port of iOS `FriendshipViewModelTests` at `034ccf35`
 * (`Packages/FriendshipFeature/Tests/FriendshipFeatureTests/FriendshipViewModelTests.swift`), on the villagers of iOS
 * `FriendshipTestBed.swift`'s `FriendshipFixture` (local rows: table order differs from the birthday calendar on
 * purpose). Each test names the iOS case it ports. The row tags are [FriendshipText.tags], the model half of iOS
 * `FriendshipRowView.tags`; a tag's [FriendshipTag.spoken] is iOS `accessibilityLabel ?? text`.
 *
 * Not ported here: `FriendshipFeatureFactory.title` (in `testTheListIDPlaceholderAndExtrasKeysArePinned`) is the
 * screen's bar title, ASV-176's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FriendshipListModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val store = FarmStore(
            farmDao, trackerDao, context.getSharedPreferences("friendship-list-farm", Context.MODE_PRIVATE),
            Dispatchers.Unconfined
    )
    private val displayOptions = ListDisplayOptionsStore(
            context.getSharedPreferences("friendship-list-options", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    )
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val friendship = FriendshipProgress(store, farmA) { ProgressScope.HOST }

    @After
    fun close() = db.close()

    // The bed (iOS FriendshipTestBed)

    private fun model(farm: Long = farmA): FriendshipListModel {
        val progress = FriendshipProgress(store, farm) { ProgressScope.HOST }
        return FriendshipListModel(
                villagers = flowOf(Fixture.villagers),
                marriages = flowOf(Fixture.marriages),
                context = store.farms().map { farms -> farms.firstOrNull { it.id == farm }?.context }.filterNotNull(),
                friendship = FriendshipSnapshot.observe(store, farm),
                displayOptions = displayOptions,
                flipTalked = { id -> progress.toggleTalked(id) }
        )
    }

    private fun state(model: FriendshipListModel) = runBlocking { model.state.first() }
    private fun row(model: FriendshipListModel, id: String) = state(model).row(id)!!
    private fun shown(model: FriendshipListModel) = state(model).shownNames
    private fun tags(row: FriendshipRow) = FriendshipText.tags(row).map { it.spoken }

    /** iOS `LocalFarmContext.set(day:season:year:gingerIsland:)`. */
    private fun setDate(day: Int, season: Season, year: Int = 1, gingerIsland: Boolean? = null, farm: Long = farmA) =
            runBlocking {
                val current = store.farms().first().first { it.id == farm }.context
                store.updateContext(
                        farm,
                        current.copy(
                                day = day, season = season, year = year,
                                gingerIslandUnlocked = gingerIsland ?: current.gingerIslandUnlocked
                        )
                )
            }

    private fun showAll(model: FriendshipListModel) =
            model.menu.update { it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF) }

    private fun setGifts(id: String, text: String) =
            runBlocking { store.setText(farmA, TrackerDomains.FRIENDSHIP_GIFTS, id, text) }

    private fun checkOffs(farm: Long = farmA) =
            trackerDao.allRows(farm).filter { it.completed }.map { "${it.domain}/${it.entityId}" }

    // Frozen ids

    /** iOS `testTheListIDPlaceholderAndExtrasKeysArePinned`. */
    @Test
    fun theListIdPlaceholderAndExtrasKeysArePinned() {
        assertEquals("friendship", FriendshipListModel.LIST_ID)
        assertEquals("Search villagers", FriendshipListModel.PLACEHOLDER)
        assertEquals("relevantNow", TrackerListState.RELEVANT_NOW_EXTRA)
        assertEquals("off", TrackerListState.RELEVANT_NOW_OFF)
        assertEquals("needsAttention", FriendshipListModel.NEEDS_ATTENTION_EXTRA)
        assertEquals("on", FriendshipListModel.NEEDS_ATTENTION_ON)
    }

    // The gift button's enabled state

    /**
     * iOS `testTheGiftEnabledStateForNotGiftedGiftedTodayTwoThisWeekAndTwoThisWeekOnTheBirthday`. Abigail's birthday is
     * Fall 13 (absolute day 68, week 9 = days 62–68).
     */
    @Test
    fun theGiftEnabledStateForNotGiftedGiftedTodayTwoThisWeekAndTwoThisWeekOnTheBirthday() = runBlocking {
        setDate(11, Season.FALL) // day 66, week 9
        val model = model()
        assertTrue("not gifted", row(model, "Abigail").canGiftToday)

        assertTrue(friendship.logGift(Fixture.abigail, 66))
        assertFalse("gifted today", row(model, "Abigail").canGiftToday)
        assertTrue(row(model, "Abigail").giftedToday)

        setDate(12, Season.FALL) // day 67: two gifts earlier this week, none today
        setGifts("Abigail", "62,63")
        assertEquals(2, row(model, "Abigail").giftsThisWeek)
        assertFalse("two this week", row(model, "Abigail").canGiftToday)

        setDate(13, Season.FALL) // day 68, the birthday, same week
        assertTrue(row(model, "Abigail").isBirthday)
        assertEquals(2, row(model, "Abigail").giftsThisWeek)
        assertTrue("two this week on the birthday", row(model, "Abigail").canGiftToday)
    }

    // Birthday ×8

    /** iOS `testTheBirthdayBadgeShowsOnTheBirthdayOnlyAndClaimsNoTimesEightForThePartner`. */
    @Test
    fun theBirthdayBadgeShowsOnTheBirthdayOnlyAndClaimsNoTimesEightForThePartner() = runBlocking {
        setDate(13, Season.FALL)
        val model = model()
        assertTrue(tags(row(model, "Abigail")).toString(), "Birthday, gifts count ×8" in tags(row(model, "Abigail")))
        assertTrue("×8" in FriendshipText.tags(row(model, "Abigail")).map { it.text })
        assertFalse(tags(row(model, "Pierre")).any { it.startsWith("Birthday") })

        setDate(14, Season.FALL)
        assertFalse("the badge stays the day after", tags(row(model, "Abigail")).any { it.startsWith("Birthday") })

        setDate(13, Season.FALL)
        friendship.setSpouse("Abigail")
        val partner = tags(row(model, "Abigail"))
        assertTrue("Birthday" in partner)
        assertFalse("a ×8 claim for the spouse: $partner", partner.any { it.contains("×8") })
        assertFalse("×8" in FriendshipText.tags(row(model, "Abigail")).map { it.text })
    }

    // Sort and needs attention

    /** iOS `testTheSortSwitchesBetweenTheBirthdayCalendarAndAToZ`. */
    @Test
    fun theSortSwitchesBetweenTheBirthdayCalendarAndAToZ() {
        val model = model()
        showAll(model)
        assertEquals(listOf("Kent", "Pierre", "Alex", "Leo", "Abigail", "Krobus"), shown(model))
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals(listOf("Abigail", "Alex", "Kent", "Krobus", "Leo", "Pierre"), shown(model))
        assertEquals("the choice is not saved", ListSort.ALPHABETICAL, displayOptions.options("friendship").sort)
        model.menu.update { it.copy(sort = ListSort.IN_GAME) }
        assertEquals("Kent", shown(model).first())
    }

    /**
     * iOS `testNeedsAttentionHidesVillagersAlreadyTalkedToAndGiftedToday`: hides a villager already talked to and
     * gifted today, keeps one who can still be talked to or gifted, saved as extras `needsAttention` = "on".
     */
    @Test
    fun needsAttentionHidesVillagersAlreadyTalkedToAndGiftedToday() = runBlocking {
        setDate(3, Season.SPRING) // day 2
        val model = model()
        model.menu.update { it.withExtra(FriendshipListModel.NEEDS_ATTENTION_EXTRA, FriendshipListModel.NEEDS_ATTENTION_ON) }
        assertEquals("on", displayOptions.options("friendship").extras["needsAttention"])
        assertTrue("Abigail" in shown(model))

        assertTrue(model.toggleTalked("Abigail"))
        assertTrue("talked to but still giftable today", "Abigail" in shown(model))
        assertTrue(friendship.logGift(Fixture.abigail, 2))
        assertFalse("talked to and gifted today, still shown", "Abigail" in shown(model))

        assertTrue(friendship.logGift(Fixture.pierre, 2))
        assertTrue("gifted but not talked to", "Pierre" in shown(model))

        model.menu.update { it.withExtra(FriendshipListModel.NEEDS_ATTENTION_EXTRA, null) }
        assertTrue("Abigail" in shown(model))
    }

    /** iOS `testHideCompletedHidesAFullMeter`: Pierre at 10, Abigail at 8 as a friend, but not at 8 dating. */
    @Test
    fun hideCompletedHidesAFullMeter() = runBlocking {
        val model = model()
        friendship.setHearts(10, "Pierre")
        friendship.setHearts(8, "Abigail")
        model.menu.update { it.copy(showCompleted = false) }
        assertFalse("Pierre" in shown(model))
        assertFalse("a dateable friend's meter is full at 8", "Abigail" in shown(model))
        friendship.setDating(true, "Abigail")
        assertTrue("dating, 8 of 10 is not full", "Abigail" in shown(model))
        assertTrue("no hearts stored is not full", "Alex" in shown(model))
    }

    // Doable-now classes: one test per class

    /** iOS `testKentIsAwayInYearOneAndBackInYearTwo`. */
    @Test
    fun kentIsAwayInYearOneAndBackInYearTwo() = runBlocking {
        val model = model()
        showAll(model)
        val away = row(model, "Kent")
        assertFalse(away.isAvailable)
        assertFalse(away.canGiftToday)
        assertEquals("an away row shows gift or heart facts", listOf("Away until Year 2"), tags(away))
        assertNull("Kent has a talked box in Year 1", away.isChecked)
        assertFalse(model.toggleTalked("Kent"))
        assertTrue("the away row wrote a check-off", checkOffs().isEmpty())
        assertTrue(trackerDao.allRows(farmA).isEmpty())

        model.menu.update { it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, null) }
        assertFalse("Relevant now shows Kent in Year 1", "Kent" in shown(model))

        setDate(1, Season.SPRING, year = 2)
        val back = row(model, "Kent")
        assertTrue(back.isAvailable)
        assertEquals(false, back.isChecked)
        assertTrue("Kent" in shown(model))
    }

    /** iOS `testLeoNeedsGingerIsland`. */
    @Test
    fun leoNeedsGingerIsland() {
        setDate(1, Season.SPRING, year = 3, gingerIsland = false)
        val model = model()
        assertEquals(listOf("Needs Ginger Island"), tags(row(model, "Leo")))
        assertFalse("Relevant now shows Leo without the island", "Leo" in shown(model))
        setDate(1, Season.SPRING, year = 3, gingerIsland = true)
        assertTrue(row(model, "Leo").isAvailable)
        assertTrue("Leo" in shown(model))
        assertTrue("0 of 2 gifts this week" in tags(row(model, "Leo")))
    }

    /** iOS `testEveryoneElseIsAlwaysAvailable`. */
    @Test
    fun everyoneElseIsAlwaysAvailable() {
        val model = model()
        for (id in listOf("Abigail", "Pierre", "Alex", "Krobus")) {
            val row = row(model, id)
            assertTrue(id, row.isAvailable)
            assertEquals(id, false, row.isChecked)
        }
    }

    // The meter label, the partner

    /** iOS `testTheMeterReadsHeartsOfCapAndGiftsThisWeek`: "6 of 10 hearts, 1 of 2 gifts this week". */
    @Test
    fun theMeterReadsHeartsOfCapAndGiftsThisWeek() = runBlocking {
        setDate(3, Season.SPRING)
        friendship.setHearts(6, "Abigail")
        assertTrue(friendship.logGift(Fixture.abigail, 1))
        val model = model()
        val row = row(model, "Abigail")
        assertEquals(listOf("6 of 10 hearts", "1 of 2 gifts this week"), tags(row).take(2))
        assertEquals(listOf("6/10", "1/2"), FriendshipText.tags(row).take(2).map { it.text })
        assertEquals("Hearts not set", tags(row(model, "Pierre")).first())
    }

    /** iOS `testThePartnerHasNoWeeklyCounterAndTakesAGiftEveryDay`: the spouse or roommate shows no "n/2". */
    @Test
    fun thePartnerHasNoWeeklyCounterAndTakesAGiftEveryDay() = runBlocking {
        friendship.setSpouse("Krobus")
        setDate(3, Season.SPRING)
        setGifts("Krobus", "0,1")
        val model = model()
        val row = row(model, "Krobus")
        assertTrue("a third gift in the week to the roommate", row.canGiftToday)
        assertFalse(tags(row).toString(), tags(row).any { it.contains("gifts this week") })
        assertFalse(FriendshipText.tags(row).any { it.text.endsWith("/2") })
        assertEquals("Hearts not set", tags(row).first())
        assertEquals(14, row.cap)
    }

    /**
     * iOS `testTheDecayWarningShowsUntilTalkedToAndNeverForAVillagerAway`: hearts 4, not talked to, meter not full →
     * the warning; none once talked to; never for Kent in Year 1.
     */
    @Test
    fun theDecayWarningShowsUntilTalkedToAndNeverForAVillagerAway() = runBlocking {
        friendship.setHearts(4, "Pierre")
        friendship.setHearts(4, "Kent")
        val model = model()
        assertTrue(row(model, "Pierre").decays)
        assertTrue("Loses points tonight" in tags(row(model, "Pierre")))
        assertFalse("Kent warns in Year 1", row(model, "Kent").decays)
        assertTrue(model.toggleTalked("Pierre"))
        assertFalse("Loses points tonight" in tags(row(model, "Pierre")))
        assertTrue(tags(row(model, "Pierre")).any { it.startsWith("4 of 10") })
    }

    // Store, farms, day

    /** iOS `testTheTalkedBoxIsPerFarmAndClearsOnNextDay`: one check-off, farm B clean, Next day clears it. */
    @Test
    fun theTalkedBoxIsPerFarmAndClearsOnNextDay() = runBlocking {
        DailyDomainRegistrations.registerAll()
        val modelA = model(farmA)
        val modelB = model(farmB)
        assertTrue(modelA.toggleTalked("Abigail"))
        assertTrue(friendship.talkedToday("Abigail").first())
        assertEquals(listOf("friendshipTalked/Abigail"), checkOffs(farmA))
        assertTrue(row(modelA, "Abigail").talkedToday)

        assertFalse("farm B shows farm A's talk", row(modelB, "Abigail").talkedToday)
        assertTrue("farm A lost its talk", row(modelA, "Abigail").talkedToday)

        store.advanceDay(farmA)
        assertFalse("Next day kept the talk", row(modelA, "Abigail").talkedToday)
    }

    /** iOS `testGiftsThisWeekResetOnSunday`: a gift logged elsewhere shows; the counter resets on Sunday. */
    @Test
    fun giftsThisWeekResetOnSunday() = runBlocking {
        setDate(3, Season.SPRING)
        assertTrue(friendship.logGift(Fixture.abigail, 2))
        setGifts("Abigail", "2,3")
        val model = model()
        setDate(5, Season.SPRING)
        assertEquals(2, row(model, "Abigail").giftsThisWeek)
        assertFalse(row(model, "Abigail").canGiftToday)
        setDate(7, Season.SPRING) // Sunday, a new week
        assertEquals(0, row(model, "Abigail").giftsThisWeek)
        assertTrue(row(model, "Abigail").canGiftToday)
    }

    /** iOS `testTheSearchMatchesNamesAndTheEmptyStateClearsIt`. */
    @Test
    fun theSearchMatchesNamesAndTheEmptyStateClearsIt() {
        val model = model()
        model.search.value = "abi"
        assertEquals(listOf("Abigail"), shown(model))
        model.search.value = "zzzz"
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        assertNull(state(model).emptyState)
    }

    // Beyond the iOS cases

    /** With no search, "No matches" turns Needs attention off and Relevant now off (iOS `resolve(.noMatches)`). */
    @Test
    fun noMatchesWithNoSearchTurnsTheFiltersOff() = runBlocking {
        val model = model()
        model.menu.update { it.withExtra(FriendshipListModel.NEEDS_ATTENTION_EXTRA, FriendshipListModel.NEEDS_ATTENTION_ON) }
        for (id in listOf("Abigail", "Pierre", "Alex", "Leo", "Krobus")) model.toggleTalked(id)
        for (v in Fixture.villagers) friendship.logGift(v, 0)
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState)
        model.resolve(ListEmptyState.NoMatches)
        val extras = displayOptions.options("friendship").extras
        assertNull(extras["needsAttention"])
        assertEquals("off", extras["relevantNow"])
        assertEquals(6, shown(model).size)
    }

    /** Hide-completed hiding every row says "All done", and its way out shows completed again. */
    @Test
    fun allDoneShowsCompletedAgain() = runBlocking {
        val model = model()
        showAll(model)
        for (v in Fixture.villagers) friendship.setHearts(10, v.id)
        model.menu.update { it.copy(showCompleted = false) }
        assertEquals(ListEmptyState.AllDone, state(model).emptyState)
        model.resolve(ListEmptyState.AllDone)
        assertTrue(displayOptions.options("friendship").showCompleted)
        assertEquals(6, shown(model).size)
    }

    /** [FriendshipListModel.forFarm] over the bundled tables (read through `FileGuideDataSource`): one row a villager. */
    @Test
    fun forFarmBuildsARowPerBundledVillager() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val model = FriendshipListModel.forFarm(guideData, store, farmA, displayOptions, writePlayer = { ProgressScope.HOST })
        friendship.setSpouse("Krobus")
        val all = model.state.first().allRows
        assertEquals(guideData.villagers().rows.size, all.size)
        assertEquals(14, all.first { it.id == "Krobus" }.cap)
        assertNotNull(all.firstOrNull { it.id == "Abigail" })
        assertTrue(model.toggleTalked("Abigail"))
        assertTrue(friendship.talkedToday("Abigail").first())
    }

    // ASV-411 (BACKLOG 10.2.8): one store read for the whole list

    /**
     * The open list (the bundled villagers, every friendship domain written) holds one Room observer of
     * `tracker_progress`, counted through Room's [InvalidationTracker]: [FriendshipSnapshot.observe] reads the five
     * domains in one [FarmStore.progressByDomain] query. Reading them one flow per domain held five (and per villager,
     * one per villager per domain).
     */
    @Test
    fun theOpenListHoldsOneProgressObserver() = runBlocking {
        friendship.setSpouse("Abigail")
        friendship.setHearts(6, "Sam")
        friendship.setDating(true, "Alex")
        friendship.setTalked(true, "Abigail")
        setGifts("Sam", "3")
        val model = FriendshipListModel.forFarm(GuideDataTestFiles.guideData(), store, farmA, displayOptions, writePlayer = { ProgressScope.HOST })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val latest = MutableStateFlow<FriendshipListState?>(null)
            scope.launch { model.state.collect { latest.value = it } }
            val state = withTimeout(10_000) { latest.filterNotNull().first() }
            assertEquals(6, state.row("Sam")?.hearts)
            assertEquals("tracker_progress observers", 1L, observers("tracker_progress"))
        } finally {
            scope.cancel()
        }
    }

    /** Room's live observer count for [table], read from its [InvalidationTracker] (no public accessor; as ASV-347's). */
    private fun observers(table: String): Long {
        val tracker = db.invalidationTracker
        val implementation = field(InvalidationTracker::class.java, "implementation").get(tracker)!!
        val states = field(implementation.javaClass, "observedTableStates").get(implementation)!!
        val counts = field(states.javaClass, "tableObserversCount").get(states) as LongArray

        @Suppress("UNCHECKED_CAST")
        val ids = field(implementation.javaClass, "tableIdLookup").get(implementation) as Map<String, Int>
        return synchronized(counts) { counts[ids.getValue(table.lowercase())] }
    }

    private fun field(type: Class<*>, name: String) = type.getDeclaredField(name).apply { isAccessible = true }

    /**
     * ASV-533 (BACKLOG 13.3.2): two [FriendshipListModel]s of one farm toggle Abigail's talked-to box once each, on
     * two real threads, over a [FarmStore] on a two-thread `io` and a database this test opens (never `RoomTestDb.io`,
     * one thread). A query callback holds each talked-to row read until both have read (or a second). With the
     * screen's per-model talked-to lock deleted, the lock is the Room transaction under
     * [FriendshipProgress.toggleTalked] (`FarmStore.toggleCompleted`): the second read waits for the first write, so
     * the box ends unticked.
     */
    @Test
    fun twoTalkedTogglesOnTwoThreads_endWhereTheyBegan() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryCallback({ sql, args ->
                    if (sql.startsWith(ROW_READ) && args.getOrNull(1) == TrackerDomains.FRIENDSHIP_TALKED && reads.count > 0) {
                        reads.countDown()
                        reads.await(1, TimeUnit.SECONDS)
                    }
                }, Runnable::run)
                .build()
        val io = Executors.newFixedThreadPool(2)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingStore = FarmStore(
                    racing.getFarmDao(), racing.getTrackerProgressDao(),
                    context.getSharedPreferences("friendship-list-race", Context.MODE_PRIVATE), io.asCoroutineDispatcher()
            )
            val farm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            val models = List(2) {
                val progress = FriendshipProgress(racingStore, farm) { ProgressScope.HOST }
                FriendshipListModel(
                        villagers = flowOf(Fixture.villagers),
                        marriages = flowOf(Fixture.marriages),
                        context = racingStore.farms().map { farms -> farms.firstOrNull { it.id == farm }?.context }
                                .filterNotNull(),
                        friendship = FriendshipSnapshot.observe(racingStore, farm),
                        displayOptions = displayOptions,
                        flipTalked = { id -> progress.toggleTalked(id) }
                )
            }
            val start = CountDownLatch(1)
            val calls = models.map { model ->
                pool.submit<Boolean> {
                    start.await()
                    runBlocking { model.toggleTalked("Abigail") }
                }
            }
            start.countDown()
            assertEquals(listOf(true, true), calls.map { it.get(10, TimeUnit.SECONDS) })
            assertFalse(
                    "two toggles left the box ticked",
                    racing.getTrackerProgressDao().allRows(farm)
                            .any { it.domain == TrackerDomains.FRIENDSHIP_TALKED && it.completed }
            )
        } finally {
            pool.shutdownNow()
            io.shutdownNow()
            racing.close()
        }
    }

    private companion object {
        /** `TrackerProgressDao.find`: the row read inside `writeSlots`. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"
    }

    /** iOS `FriendshipFixture`: two dateable, one not, Kent and Leo (the away classes), Krobus (the roommate). */
    private object Fixture {
        val abigail = VillagerRow("Abigail", "Abigail", Birthday("fall", 13), true, true, emptyList())
        val pierre = VillagerRow("Pierre", "Pierre", Birthday("spring", 26), false, true, emptyList())
        val kent = VillagerRow("Kent", "Kent", Birthday("spring", 4), false, true, emptyList())
        val leo = VillagerRow("Leo", "Leo", Birthday("summer", 26), false, true, emptyList())
        val krobus = VillagerRow("Krobus", "Krobus", Birthday("winter", 1), false, true, emptyList())
        val alex = VillagerRow("Alex", "Alex", Birthday("summer", 13), true, true, emptyList())

        val villagers = listOf(abigail, pierre, kent, leo, krobus, alex)

        fun marriage(id: String, kind: MarriageKind) = MarriageRow(
                id = id, villagerId = id, kind = kind, datingHearts = if (kind == MarriageKind.SPOUSE) 8 else null,
                datingItemId = null, proposalHearts = 10, proposalItemId = "(O)460", requiresBuildingId = null,
                moveInDays = 3, spouseRoom = true, patio = null, dailyBehaviour = "",
                children = kind == MarriageKind.SPOUSE, inGameOrder = 0
        )

        val marriages = listOf(
                marriage("Abigail", MarriageKind.SPOUSE), marriage("Alex", MarriageKind.SPOUSE),
                marriage("Krobus", MarriageKind.ROOMMATE)
        )
    }
}
