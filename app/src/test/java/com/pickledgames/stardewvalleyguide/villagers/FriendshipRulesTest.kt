package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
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
 * A case-by-case port of iOS `FriendshipRulesTests` at `034ccf35`
 * (`Packages/FarmStorage/Tests/FarmStorageTests/FriendshipRulesTests.swift`), over a Room in-memory [FarmStore].
 * Days are `FarmDate.absoluteDay`: 0 = Spring 1, Year 1. Each test names the iOS test it ports:
 *
 * - `testTheNewDomainsArePinned`
 * - `testMeterFullByStatusAndHeartsNeverBelowZero`
 * - `testAThirdGiftInAWeekAndASecondGiftInADayAreRefused`
 * - `testABirthdayGiftIsAcceptedAfterTwoThatWeekButNotTwiceThatDay`
 * - `testTheSpouseOrRoommateTakesAGiftEveryDayOfTheWeek`
 * - `testTheGiftMultiplierIsEightOnTheBirthdayOnly`
 * - `testGiftsThisWeekReadZeroOnEverySundayAndNotOnDaySix`
 * - `testTheWeekIsDerivedForADateSetInTheStepper`
 * - `testLogGiftDropsStampsFromEarlierWeeks`
 * - `testDecayWarning`
 * - `testDecayWarningIsNeverShownForAVillagerWhoIsAway`
 * - `testKentIsAvailableFromSpringOneOfYearTwo`
 * - `testLeoIsAvailableWithGingerIsland`
 * - `testEveryoneElseIsAlwaysAvailable`
 * - `testOnlyTheTalkedBoxWritesACompletionFlag`
 * - `testTalkedGiftsAndDatingAreKeptPerFarm`
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FriendshipRulesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("friendship-rules-test", Context.MODE_PRIVATE)

    /** Every [FarmStore] write reads the clock once, so this counts writes (iOS `RecordingTrackerStore`). */
    private var writes = 0
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined) { (++writes).toLong() }
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val friendship = FriendshipProgress(store, farm) { ProgressScope.HOST }

    // Villagers as the pipeline ships them (birthday, dateable).
    private val abigail = villager("Abigail", "fall", 13, marriageable = true)
    private val pierre = villager("Pierre", "spring", 26, marriageable = false)
    private val krobus = villager("Krobus", "winter", 1, marriageable = false)

    /** Sam: Summer 17 = absolute day 44, a Wednesday. */
    private val sam = villager("Sam", "summer", 17, marriageable = true)

    @After
    fun close() = db.close()

    @Test
    fun theNewDomainsArePinned() {
        // iOS testTheNewDomainsArePinned
        assertEquals("friendshipTalked", TrackerDomains.FRIENDSHIP_TALKED)
        assertEquals("friendshipGifts", TrackerDomains.FRIENDSHIP_GIFTS)
        assertEquals("friendshipDating", TrackerDomains.FRIENDSHIP_DATING)
        assertEquals("on", FriendshipProgress.DATING_ON_VALUE)
        assertEquals(250, FriendshipRules.POINTS_PER_HEART)
        // AppShellCoordinator.swift:151 registers friendshipTalked as a daily domain.
        assertTrue(TrackerDomains.FRIENDSHIP_TALKED in DailyDomainRegistrations.DOMAINS)
    }

    @Test
    fun meterFullByStatusAndHeartsNeverBelowZero() = runBlocking {
        // iOS testMeterFullByStatusAndHeartsNeverBelowZero
        val abigailMarriage = marriage("Abigail", MarriageKind.SPOUSE)
        val krobusRoommate = marriage("Krobus", MarriageKind.ROOMMATE)

        assertEquals(8, friendship.meterFull(abigail, abigailMarriage).first())
        assertEquals(FriendshipStatus.FRIEND, friendship.status("Abigail", abigailMarriage).first())
        friendship.setDating(true, "Abigail")
        assertEquals(FriendshipStatus.DATING, friendship.status("Abigail", abigailMarriage).first())
        assertEquals(10, friendship.meterFull(abigail, abigailMarriage).first())
        assertEquals(10, friendship.meterFull(pierre, null).first())

        friendship.setSpouse("Abigail")
        assertEquals("the partner slot wins over dating", FriendshipStatus.MARRIED, friendship.status("Abigail", abigailMarriage).first())
        assertEquals(14, friendship.meterFull(abigail, abigailMarriage).first())

        friendship.setSpouse("Krobus")
        assertEquals(FriendshipStatus.ROOMMATE, friendship.status("Krobus", krobusRoommate).first())
        assertEquals(14, friendship.meterFull(krobus, krobusRoommate).first())

        friendship.setHearts(-3, "Pierre")
        assertEquals(0, store.slots(farm, TrackerDomains.FRIENDSHIP_HEARTS, "Pierre").intValue)
        assertEquals(0, friendship.storedHearts("Pierre").first())
        assertEquals(10, FriendshipProgress.MAX_HEARTS)
        assertEquals(14, FriendshipProgress.MAX_PARTNER_HEARTS)
        friendship.setSpouse(null)
        friendship.setDating(false, "Abigail")
        friendship.setHearts(9, "Abigail")
        assertEquals("meterFull 8 must not clamp a friend's hearts", 9, friendship.storedHearts("Abigail").first())
    }

    @Test
    fun aThirdGiftInAWeekAndASecondGiftInADayAreRefused() = runBlocking {
        // iOS testAThirdGiftInAWeekAndASecondGiftInADayAreRefused. Days 1, 2, 3 = Spring 2, 3, 4 (one week).
        assertTrue(friendship.logGift(abigail, 1))
        assertFalse("a second gift on the same day", friendship.logGift(abigail, 1))
        assertTrue(friendship.giftedToday("Abigail", 1).first())
        assertTrue(friendship.logGift(abigail, 2))
        assertEquals(2, friendship.giftsThisWeek("Abigail", 3).first())
        assertFalse(friendship.canGiftToday(abigail, 3).first())
        assertFalse("a third gift that week", friendship.logGift(abigail, 3))
        assertEquals("a refused gift writes nothing", "1,2", gifts("Abigail"))
    }

    @Test
    fun aBirthdayGiftIsAcceptedAfterTwoThatWeekButNotTwiceThatDay() = runBlocking {
        // iOS testABirthdayGiftIsAcceptedAfterTwoThatWeekButNotTwiceThatDay. Sam: Summer 17 = day 44; week 41–47.
        assertTrue(FriendshipRules.isBirthday(sam.birthday, 44))
        assertTrue(friendship.logGift(sam, 42))
        assertTrue(friendship.logGift(sam, 43))
        assertTrue(friendship.canGiftToday(sam, 44).first())
        assertTrue("the birthday gift bypasses the weekly limit", friendship.logGift(sam, 44))
        assertFalse("still one gift a day on a birthday", friendship.logGift(sam, 44))
        assertFalse("the day after the birthday the week is full again", friendship.canGiftToday(sam, 45).first())
    }

    @Test
    fun theSpouseOrRoommateTakesAGiftEveryDayOfTheWeek() = runBlocking {
        // iOS testTheSpouseOrRoommateTakesAGiftEveryDayOfTheWeek. Days 1–3 = Spring 2–4, one week, none a birthday.
        for (partner in listOf(abigail, krobus)) {
            friendship.setSpouse(partner.id)
            for (day in 1..3) assertTrue("${partner.id} day $day", friendship.logGift(partner, day))
            assertFalse("${partner.id}: still one gift a day", friendship.logGift(partner, 3))
        }
        assertTrue(friendship.logGift(pierre, 1))
        assertTrue(friendship.logGift(pierre, 2))
        assertFalse("a non-partner keeps the weekly limit", friendship.logGift(pierre, 3))
    }

    @Test
    fun theGiftMultiplierIsEightOnTheBirthdayOnly() {
        // iOS testTheGiftMultiplierIsEightOnTheBirthdayOnly
        assertEquals(8, FriendshipRules.giftMultiplier(abigail.birthday, 2 * 28 + 12)) // Fall 13 Y1
        assertEquals(8, FriendshipRules.giftMultiplier(abigail.birthday, 112 + 2 * 28 + 12)) // Y2
        assertEquals(1, FriendshipRules.giftMultiplier(abigail.birthday, 2 * 28 + 13))
        assertEquals(8, FriendshipRules.giftMultiplier(krobus.birthday, 3 * 28)) // Winter 1
        assertEquals(1, FriendshipRules.giftMultiplier(null, 0))
    }

    @Test
    fun giftsThisWeekReadZeroOnEverySundayAndNotOnDaySix() {
        // iOS testGiftsThisWeekReadZeroOnEverySundayAndNotOnDaySix. Absolute day 6 = Spring 7.
        for (sunday in listOf(6, 13, 20, 27)) {
            val stamps = listOf(sunday - 4, sunday - 3)
            assertTrue(FriendshipRules.isSunday(sunday))
            assertEquals("day ${sunday % 28}: the day before Sunday keeps the week's gifts",
                    2, FriendshipRules.giftsThisWeek(stamps, sunday - 1))
            assertEquals("Spring ${sunday + 1}: a Sunday starts a new gift week",
                    0, FriendshipRules.giftsThisWeek(stamps, sunday))
        }
        assertFalse(FriendshipRules.isSunday(5))
        // Spring 28 (Sunday) and Summer 1–6 are one week; Winter 28 Y1 → Spring 1 Y2 too.
        assertEquals(1, FriendshipRules.giftsThisWeek(listOf(27), 33))
        assertEquals(0, FriendshipRules.giftsThisWeek(listOf(27), 34))
        assertEquals(1, FriendshipRules.giftsThisWeek(listOf(111), 112))
    }

    @Test
    fun theWeekIsDerivedForADateSetInTheStepper() = runBlocking {
        // iOS testTheWeekIsDerivedForADateSetInTheStepper
        friendship.logGift(abigail, 2)
        friendship.logGift(abigail, 3)
        assertEquals("jumped to Spring 6", 2, friendship.giftsThisWeek("Abigail", 5).first())
        assertEquals("jumped to Spring 7", 0, friendship.giftsThisWeek("Abigail", 6).first())
        assertTrue(friendship.canGiftToday(abigail, 6).first())
        assertEquals("stepped back to Spring 6", 2, friendship.giftsThisWeek("Abigail", 5).first())
        assertEquals("a gift after the stepped-back date is not counted", 1, friendship.giftsThisWeek("Abigail", 2).first())
        assertFalse(friendship.giftedToday("Abigail", 4).first())
    }

    @Test
    fun logGiftDropsStampsFromEarlierWeeks() = runBlocking {
        // iOS testLogGiftDropsStampsFromEarlierWeeks
        friendship.logGift(abigail, 2)
        friendship.logGift(abigail, 3)
        friendship.logGift(abigail, 7)
        assertEquals("7", gifts("Abigail"))
    }

    @Test
    fun decayWarning() = runBlocking {
        // iOS testDecayWarning
        val m = marriage("Abigail", MarriageKind.SPOUSE)
        assertFalse("nothing stored", friendship.decayWarning(abigail, m, 0, false).first())

        friendship.setHearts(4, "Abigail")
        assertTrue(friendship.decayWarning(abigail, m, 0, false).first())
        friendship.setTalked(true, "Abigail")
        assertFalse("talked today", friendship.decayWarning(abigail, m, 0, false).first())
        friendship.setTalked(false, "Abigail")

        friendship.setHearts(0, "Abigail")
        assertFalse("0 hearts", friendship.decayWarning(abigail, m, 0, false).first())

        friendship.setHearts(8, "Abigail")
        assertFalse("a dateable friend's meter is full at 8", friendship.decayWarning(abigail, m, 0, false).first())
        friendship.setHearts(10, "Pierre")
        assertFalse("Pierre's meter is full at 10", friendship.decayWarning(pierre, null, 0, false).first())
        friendship.setHearts(9, "Pierre")
        assertTrue(friendship.decayWarning(pierre, null, 0, false).first())

        friendship.setSpouse("Abigail")
        friendship.setHearts(14, "Abigail")
        assertTrue("a spouse decays even at 14", friendship.decayWarning(abigail, m, 0, false).first())
    }

    @Test
    fun decayWarningIsNeverShownForAVillagerWhoIsAway() = runBlocking {
        // iOS testDecayWarningIsNeverShownForAVillagerWhoIsAway
        val kent = villager("Kent", "spring", 4, marriageable = false)
        val leo = villager("Leo", "summer", 26, marriageable = false)
        friendship.setHearts(3, "Kent")
        friendship.setHearts(3, "Leo")
        assertFalse("Kent is away in Year 1", friendship.decayWarning(kent, null, 111, true).first())
        assertTrue(friendship.decayWarning(kent, null, 112, false).first())
        assertFalse("Leo needs the island", friendship.decayWarning(leo, null, 500, false).first())
        assertTrue(friendship.decayWarning(leo, null, 0, true).first())
    }

    @Test
    fun kentIsAvailableFromSpringOneOfYearTwo() {
        // iOS testKentIsAvailableFromSpringOneOfYearTwo
        assertFalse(FriendshipRules.isAvailable("Kent", 111, true))
        assertTrue(FriendshipRules.isAvailable("Kent", 112, false))
    }

    @Test
    fun leoIsAvailableWithGingerIsland() {
        // iOS testLeoIsAvailableWithGingerIsland
        assertFalse(FriendshipRules.isAvailable("Leo", 500, false))
        assertTrue(FriendshipRules.isAvailable("Leo", 0, true))
    }

    @Test
    fun everyoneElseIsAlwaysAvailable() {
        // iOS testEveryoneElseIsAlwaysAvailable
        assertTrue(FriendshipRules.isAvailable("Abigail", 0, false))
        assertTrue(FriendshipRules.isAvailable("Krobus", 0, false))
    }

    @Test
    fun onlyTheTalkedBoxWritesACompletionFlag() = runBlocking {
        // iOS testOnlyTheTalkedBoxWritesACompletionFlag: gifts, hearts and dating are edits; only talked-to is a
        // check-off. Writes are counted by the store's clock.
        friendship.logGift(abigail, 1)
        friendship.logGift(abigail, 1) // refused
        friendship.setHearts(3, "Abigail")
        friendship.setDating(true, "Abigail")
        friendship.setDating(false, "Abigail")
        assertEquals("one gift, one hearts and two dating edits; the refused gift writes nothing", 4, writes)
        assertTrue("no completion flag written", trackerDao.allRows(farm).none { it.completed })

        friendship.setTalked(true, "Abigail")
        assertEquals(5, writes)
        val flagged = trackerDao.allRows(farm).filter { it.completed }
        assertEquals(listOf(TrackerDomains.FRIENDSHIP_TALKED), flagged.map { it.domain })
    }

    @Test
    fun talkedGiftsAndDatingAreKeptPerFarm() = runBlocking {
        // iOS testTalkedGiftsAndDatingAreKeptPerFarm
        friendship.setTalked(true, "Abigail")
        friendship.logGift(abigail, 1)
        friendship.setDating(true, "Abigail")

        val other = FriendshipProgress.readOnly(store, farmDao.insertFarm(Farm("B", FarmType.Standard)), ProgressScope.HOST)
        assertFalse(other.talkedToday("Abigail").first())
        assertEquals(0, other.giftsThisWeek("Abigail", 1).first())
        assertFalse(other.isDating("Abigail").first())

        assertTrue(friendship.talkedToday("Abigail").first())
        assertTrue(friendship.giftedToday("Abigail", 1).first())
        assertTrue(friendship.isDating("Abigail").first())
    }

    @Test
    fun stampsTextSkipsUnreadablePartsAndSorts() {
        // FriendshipRules.stamps(from:) / text(for:) as iOS: unreadable parts skipped, written sorted, empty = nil.
        assertEquals(listOf(3, 1, 7), FriendshipRules.stamps("3, x,1,,7 "))
        assertEquals(emptyList<Int>(), FriendshipRules.stamps(null))
        assertEquals("1,3,7", FriendshipRules.text(listOf(3, 1, 7)))
        assertNull(FriendshipRules.text(emptyList()))
    }

    private suspend fun gifts(villagerId: String): String? =
            store.slots(farm, TrackerDomains.FRIENDSHIP_GIFTS, villagerId).textValue

    private fun villager(id: String, season: String, day: Int, marriageable: Boolean) =
            VillagerRow(id, id, Birthday(season, day), marriageable, giftable = true, events = emptyList())

    private fun marriage(id: String, kind: MarriageKind) = MarriageRow(
            id = id, villagerId = id, kind = kind, datingHearts = if (kind == MarriageKind.SPOUSE) 8 else null,
            datingItemId = null, proposalHearts = 10, proposalItemId = "(O)460", requiresBuildingId = null,
            moveInDays = 3, spouseRoom = true, patio = null, dailyBehaviour = "",
            children = kind == MarriageKind.SPOUSE, inGameOrder = 0
    )
}
