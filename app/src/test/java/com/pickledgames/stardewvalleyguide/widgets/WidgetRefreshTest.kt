package com.pickledgames.stardewvalleyguide.widgets

import com.pickledgames.stardewvalleyguide.l10n.L10n
import org.junit.Assert.assertThrows
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.withTimeoutOrNull
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.NoAdSdk
import com.pickledgames.stardewvalleyguide.day.FarmDayFollow
import com.pickledgames.stardewvalleyguide.day.FarmDayHook
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSource
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.today.loadTodayDay
import com.pickledgames.stardewvalleyguide.ui.today.todayPreferences
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBroadcastPendingResult
import org.robolectric.util.ReflectionHelpers

/**
 * The refresh over real Room stores and the bundled tables: a port of iOS `WidgetSnapshotWiringTests` at `034ccf35`.
 * Game facts cite their wiki page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WidgetRefreshTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("widget-refresh-test", Context.MODE_PRIVATE)
    private val snapshots = WidgetSnapshotStore.create(context)
    private lateinit var store: FarmStore
    private var farmId = 0L

    private var pro = false
    private var placed = true
    private val redraws = AtomicInteger()
    private val reads = AtomicInteger()
    private val onMain = CopyOnWriteArrayList<Boolean>()

    private val defaultPlaced = WidgetRefresher.placed
    private val defaultRedraw = WidgetRefresher.redrawWidgets
    private val defaultAdded = WidgetRefresher.onWidgetAdded
    private val defaultHook = FarmDayHook.create
    private val defaultGuideSource = WidgetRefresher.guideSource

    private fun refresher(
        guideData: GuideData = GuideDataTestFiles.guideData(),
        isPro: () -> Boolean = { pro },
        isPlaced: () -> Boolean = { placed },
        redraw: () -> Unit = {},
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) = WidgetRefresher(
        store = store,
        guideData = guideData,
        coop = CoopPlayers(store, ActivePlayerPreference(prefs), room.scope()),
        sliderPreferences = {
            reads.incrementAndGet()
            prefs
        },
        isPro = {
            reads.incrementAndGet()
            onMain += Looper.myLooper() == Looper.getMainLooper()
            isPro()
        },
        snapshots = snapshots,
        // The first call of a refresh: nothing has suspended yet.
        isPlaced = {
            onMain += Looper.myLooper() == Looper.getMainLooper()
            isPlaced()
        },
        redraw = {
            redraws.incrementAndGet()
            redraw()
        },
        dispatcher = dispatcher,
    )

    @Before
    fun setUp() {
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), prefs, room.io)
        farmId = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        prefs.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()
    }

    @After
    fun restoreSeams() {
        WidgetRefresher.placed = defaultPlaced
        WidgetRefresher.redrawWidgets = defaultRedraw
        WidgetRefresher.onWidgetAdded = defaultAdded
        FarmDayHook.create = defaultHook
        WidgetRefresher.guideSource = defaultGuideSource
    }

    private fun setFarm(season: Season, day: Int, year: Int = 1) = runBlocking {
        store.updateContext(farmId, FarmContext(day = day, season = season, year = year))
    }

    private fun refresh(refresher: WidgetRefresher = refresher()): WidgetSnapshot = runBlocking {
        refresher.refresh()
        snapshots.read()!!
    }

    /** Idles the main looper until [done]; fails after a generous bound rather than hanging. */
    private fun await(what: String, done: () -> Boolean) {
        val deadline = System.nanoTime() + 60_000_000_000L
        while (!done()) {
            check(System.nanoTime() < deadline) { "timed out waiting for $what" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun eachHookReasonRewritesTheSnapshotOnce() {
        val hook = FarmDayHook(room.scope(Dispatchers.Default))
        val refresher = refresher()
        hook.subscribe { refresher.refresh() }
        FarmDayHook.Reason.entries.forEachIndexed { index, reason ->
            snapshots.file.delete()
            hook.fire(reason)
            await("$reason") { redraws.get() == index + 1 }
            assertNotNull("$reason", snapshots.read())
        }
        assertEquals(FarmDayHook.Reason.entries.size, redraws.get())
    }

    /** The real wiring: the debug shell's follow feeds the hook, and a farm or Pro change reaches the file. */
    @Test
    fun aFarmChangeAndAProChangeReachTheSnapshot() {
        FarmDayHook.create = { FarmDayHook(room.scope(Dispatchers.Default)) }
        WidgetRefresher.placed = { true }
        WidgetRefresher.redrawWidgets = { redraws.incrementAndGet() }
        val isPro = MutableStateFlow(false)
        val entitlement = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        val coop = CoopPlayers(store, ActivePlayerPreference(prefs), room.scope())
        FarmDayFollow.start(room.scope(Dispatchers.Unconfined), store, coop, isPro, context)
        await("the launch write") { snapshots.read()?.dateLabel == "Spring 1, Year 1" }

        setFarm(Season.SPRING, 4, year = 2)
        await("the date change") { snapshots.read()?.dateLabel == "Spring 4, Year 2" }

        for (bought in listOf(true, false)) {
            // The refresher reads ProEntitlement; the follow hears the flow.
            entitlement.edit().putBoolean("is_pro", bought).commit()
            isPro.value = bought
            await("isPro $bought") { snapshots.read()?.isPro == bought }
        }
    }

    /** Wiki "Kent": birthday Spring 4; he is away until Spring 1, Year 2. */
    @Test
    fun theFarmsDayDecidesTheBirthdaysKentInYear2NotYear1() {
        setFarm(Season.SPRING, 3, year = 2)
        runBlocking { store.advanceDay(farmId) }
        val year2 = refresh()
        assertEquals("Spring 4, Year 2", year2.dateLabel)
        val kent = year2.birthdays.single { it.name == "Kent" }
        assertNotNull(kent.lovedGift)
        assertNotNull(kent.lovedGiftId)
        assertEquals("Kent", kent.villagerId)

        setFarm(Season.SPRING, 3, year = 1)
        runBlocking { store.advanceDay(farmId) }
        val year1 = refresh()
        assertEquals("Spring 4, Year 1", year1.dateLabel)
        assertFalse(year1.birthdays.any { it.name == "Kent" })
    }

    @Test
    fun theLocatorUsesTodaysSliderTimeAndTheMostHeartsAndEqualsTodaysRows() {
        prefs.edit().putInt(TodayViewModel.SLIDER_TIME_KEY, 1830).commit()
        val friendship = FriendshipProgress(store, farmId) { "" }
        runBlocking {
            friendship.setHearts(6, "Sam")
            friendship.setHearts(6, "Abigail")
            friendship.setHearts(8, "Penny")
            friendship.setHearts(2, "Haley")
            friendship.setHearts(10, "Kent") // away in Year 1
        }
        val snapshot = refresh()
        assertEquals(1830, snapshot.locator.time)
        assertEquals("6:30 PM", snapshot.locator.timeLabel)
        assertEquals(listOf("Penny", "Abigail", "Sam", "Haley"), snapshot.locator.villagers.map { it.name })

        val today = runBlocking {
            val data = GuideDataTestFiles.guideData()
            val date = com.pickledgames.stardewvalleyguide.farm.FarmDate(absoluteDay = 0)
            loadTodayDay(store, data, date).snapshot(1830)
        }
        for (row in snapshot.locator.villagers) {
            val shown = today.locations!!.villagers.single { it.name == row.name }
            assertEquals(shown.locationText, row.location)
            assertEquals(shown.location == null, row.locationId == null)
        }
        assertTrue("some are out at 6:30 PM", snapshot.locator.villagers.any { it.locationId != null })
    }

    @Test
    fun aFreshFarmLocatesTheFirstFourVillagersAlphabeticallyAtNine() {
        val snapshot = refresh()
        val available = runBlocking { GuideDataTestFiles.guideData().villagers().rows }
            .filter { FriendshipRules.isAvailable(it.id, 0, false) }
            .map { it.name }.sorted()
        assertEquals(available.take(4), snapshot.locator.villagers.map { it.name })
        assertEquals(900, snapshot.locator.time)
        assertEquals("9:00 AM", snapshot.locator.timeLabel)
    }

    @Test
    fun thePerfectionFigureIsTheScreens() {
        runBlocking {
            val friendship = FriendshipProgress(store, farmId) { "" }
            for (name in listOf("Sam", "Abigail", "Penny", "Haley", "Alex", "Emily", "Leah", "Maru")) {
                friendship.setHearts(10, name)
            }
            for (i in 1..20) store.setCompleted(farmId, IslandDomains.WALNUTS, "walnut-$i", true)
        }
        val snapshot = refresh()
        val screen = runBlocking {
            PerfectionSource.load(GuideDataTestFiles.guideData(), store, room.scope(Dispatchers.Default))
                .summary.filterNotNull().first().overallTrackedWholePercent
        }
        assertEquals(screen, snapshot.perfectionPercent)
        assertTrue("$screen", screen!! > 0)
    }

    @Test
    fun aRefreshWritesNoProgressAndRunsOffTheMainThread() {
        runBlocking { store.setCompleted(farmId, TrackerDomains.FRIENDSHIP_TALKED, "Sam", true) }
        fun rows() = room.db.openHelper.readableDatabase
            .query("SELECT * FROM tracker_progress").use { it.count } to
            runBlocking { store.farms().first() }
        val before = rows()
        refresh()
        assertEquals(before, rows())
        // Asked twice: at the start, and at the last read before the write.
        assertEquals(listOf(false, false), onMain.toList())
    }

    @Test
    fun withNoWidgetPlacedNothingIsReadOrWritten() {
        placed = false
        snapshots.file.delete()
        val untouchable = GuideData(GuideDataSource { error("read $it") })
        runBlocking { refresher(untouchable).refresh() }
        assertFalse(snapshots.file.exists())
        assertEquals(0, reads.get())
        assertEquals(0, redraws.get())
    }

    @Test
    fun aFailedReadKeepsTheLastSnapshotAndDoesNotThrow() {
        val good = refresh()
        runBlocking { refresher(GuideData(GuideDataSource { throw java.io.IOException("gone") })).refresh() }
        assertEquals(good, snapshots.read())
        assertEquals(1, redraws.get())
    }

    @Test
    fun withNoFarmNothingIsWritten() {
        room.db.openHelper.writableDatabase.execSQL("DELETE FROM Farm")
        snapshots.file.delete()
        runBlocking { refresher().refresh() }
        assertFalse(snapshots.file.exists())
    }

    @Test
    fun theViewedPlayersRowsAreReadNotTheHosts() {
        val coop = CoopPlayers(store, ActivePlayerPreference(prefs), room.scope())
        runBlocking {
            val farmhand = coop.addPlayer(farmId, "Robin").id
            assertTrue(coop.setViewedPlayer(farmId, farmhand))
            FriendshipProgress(store, farmId) { "" }.setHearts(9, "Sam")
            FriendshipProgress(store, farmId, farmhand) { farmhand }.setHearts(9, "Penny")
        }
        assertEquals("Penny", refresh().locator.villagers.first().name)
    }

    @Test
    fun theCurrentFarmIsReadNotTheFirst() {
        val second = room.db.getFarmDao().insertFarm(Farm("Rainy", FarmType.Standard))
        runBlocking {
            store.updateContext(second, FarmContext(day = 5, season = Season.SUMMER, year = 2))
        }
        prefs.edit().putLong(FarmRepository.SELECTED_FARM_ID, second).commit()
        assertEquals("Summer 5, Year 2", refresh().dateLabel)
    }

    /** A birthday villager whose first listed loved gift is out of season on the day, with a later one in season. */
    @Test
    fun aLovedGiftInSeasonComesFirst() {
        val data = GuideDataTestFiles.guideData()
        val (villager, season, expected) = runBlocking {
            val graph = data.itemGraph()
            data.villagers().rows.firstNotNullOf { row ->
                val birthday = row.birthday ?: return@firstNotNullOf null
                val season = Season.entries.firstOrNull { it.raw == birthday.season } ?: return@firstNotNullOf null
                val gifts = graph.lovedGiftItems(row.id)
                fun inSeason(item: ItemRow) = item.sources.any { ItemGraph.isAvailable(it, season) }
                val later = gifts.firstOrNull(::inSeason)
                if (later == null || later == gifts.first()) null else Triple(row, season, later)
            }
        }
        setFarm(season, villager.birthday!!.day, year = 2)
        val shown = refresh().birthdays.single { it.villagerId == villager.id }
        assertEquals(expected.name, shown.lovedGift)
        assertEquals(expected.id, shown.lovedGiftId)
    }

    /**
     * Without the process lock the newer refresh finishes while the older one is still reading, and the older read
     * lands last. The newer refresh starts undispatched, so when `launch` returns it has either called `isPlaced`
     * (nothing held it) or is waiting for the lock: the order never depends on timing.
     */
    @Test
    fun anOlderReadNeverLandsAfterANewerOne() = runBlocking {
        val inside = CountDownLatch(1)
        val release = CountDownLatch(1)
        val older = launch(Dispatchers.IO) {
            refresher(
                isPro = {
                    inside.countDown()
                    // Never timed out: a wait that ran out would let the older read land first and pass with no lock.
                    release.await()
                    false
                },
            ).refresh()
        }
        // A bound on a failure, not a wait the pass depends on: the gate is reached on another thread.
        if (!inside.await(60, TimeUnit.SECONDS)) {
            release.countDown()
            throw AssertionError("the older refresh never reached its gate")
        }
        var newerStarted = false
        val newer = launch(Dispatchers.Unconfined) {
            refresher(
                isPro = { true },
                isPlaced = {
                    newerStarted = true
                    true
                },
                redraw = { release.countDown() },
                dispatcher = Dispatchers.Unconfined,
            ).refresh()
        }
        // Held by the lock: only the older refresh can go on, so let it.
        if (!newerStarted) release.countDown()
        newer.join()
        older.join()
        assertTrue("the newer read is the one kept", snapshots.read()!!.isPro)
    }

    /** ASV-693 18.1.8: a redraw draws the last write, so a slow one holds no newer write back. */
    @Test
    fun aRedrawStillUnderWayDoesNotHoldTheNextWrite() = runBlocking {
        val redrawing = CountDownLatch(1)
        val release = CountDownLatch(1)
        setFarm(Season.SPRING, 1)
        val first = launch(Dispatchers.IO) {
            refresher(
                redraw = {
                    redrawing.countDown()
                    release.await()
                },
            ).refresh()
        }
        try {
            assertTrue(redrawing.await(60, TimeUnit.SECONDS))
            setFarm(Season.SPRING, 2)
            val second = launch(Dispatchers.IO) { refresher().refresh() }
            withTimeoutOrNull(20_000) { second.join() }
            assertEquals("Spring 2, Year 1", snapshots.read()!!.dateLabel)
        } finally {
            release.countDown()
        }
        first.join()
    }

    /** ASV-693 18.1.8: the three widgets' start-up refreshes share one set of guide tables. */
    @Test
    fun theAppsRefreshersLoadTheGuideTablesOnce() {
        val opened = CopyOnWriteArrayList<String>()
        val files = defaultFiles()
        WidgetRefresher.guideSource = {
            GuideDataSource { path ->
                opened += path
                files.open(path)
            }
        }
        WidgetRefresher.placed = { true }
        WidgetRefresher.redrawWidgets = {}
        repeat(3) { runBlocking { WidgetRefresher.create(context, store).refresh() } }
        assertTrue("nothing was read", opened.isNotEmpty())
        assertEquals(opened.distinct(), opened.toList())
    }

    private fun defaultFiles(): GuideDataSource = FileGuideDataSource(GuideDataTestFiles.assetsDir)

    /** ASV-693 18.2.6: the app's own refresher is given the co-op service, so it reads the viewed player. */
    @Test
    fun theAppsRefresherReadsTheViewedPlayer() {
        val app = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        val coop = CoopPlayers(store, ActivePlayerPreference(app), room.scope())
        runBlocking {
            val farmhand = coop.addPlayer(farmId, "Robin").id
            assertTrue(coop.setViewedPlayer(farmId, farmhand))
            FriendshipProgress(store, farmId) { "" }.setHearts(9, "Sam")
            FriendshipProgress(store, farmId, farmhand) { farmhand }.setHearts(9, "Penny")
        }
        WidgetRefresher.placed = { true }
        WidgetRefresher.redrawWidgets = {}
        runBlocking { WidgetRefresher.create(context, store).refresh() }
        assertEquals("Penny", snapshots.read()!!.locator.villagers.first().name)
    }

    /** ASV-693 E1: a session outlives its widget, so it follows the language with none placed. */
    @Test
    fun withNoWidgetPlacedTheRunningSessionsStillFollowTheLanguage() {
        val before = SnapshotWidget.language.value
        WidgetRefresher.placed = { false }
        WidgetRefresher.redrawWidgets = { redraws.incrementAndGet() }
        try {
            SnapshotWidget.language.value = "stale"
            runBlocking { WidgetRefresher.onLanguageChanged(context) }
            assertEquals(L10n.language, SnapshotWidget.language.value)
            assertEquals(0, redraws.get())
        } finally {
            SnapshotWidget.language.value = before
        }
    }

    @Test
    fun theReceiverHoldsItsBroadcastUntilTheRefreshEnds() {
        val gate = CompletableDeferred<Unit>()
        WidgetRefresher.onWidgetAdded = { gate.await() }
        val receiver = BirthdaysWidgetReceiver()
        val pending = givePendingResult(receiver)
        receiver.onReceive(context, Intent(SnapshotWidgetReceiver.ACTION_REFRESH))
        val finished = Shadow.extract<ShadowBroadcastPendingResult>(pending).future
        // Held while the refresh runs: a receiver that did not join it would finish within this time.
        assertThrows(TimeoutException::class.java) { finished.get(500, TimeUnit.MILLISECONDS) }
        gate.complete(Unit)
        await("the broadcast to be finished") { finished.isDone }
    }

    /** Gives [receiver] what the framework gives one in a broadcast, for its `goAsync`. */
    private fun givePendingResult(receiver: BroadcastReceiver): BroadcastReceiver.PendingResult {
        // Robolectric's factory is package-private.
        val pending = ReflectionHelpers.callStaticMethod<BroadcastReceiver.PendingResult>(
            ShadowBroadcastPendingResult::class.java, "create",
            ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType!!, 0),
            ReflectionHelpers.ClassParameter.from(String::class.java, null),
            ReflectionHelpers.ClassParameter.from(Bundle::class.java, null),
            ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType!!, false),
        )
        ReflectionHelpers.callInstanceMethod<Unit>(
            receiver, "setPendingResult",
            ReflectionHelpers.ClassParameter.from(BroadcastReceiver.PendingResult::class.java, pending),
        )
        return pending
    }

    // A widget added (no activity is ever started)

    /**
     * The update broadcast, handed to [receiver] alone, as the framework does. Not `sendBroadcast`: Robolectric gives a
     * broadcast naming one component to every manifest receiver whose filter has its action, so all three would answer.
     */
    private fun update(receiver: SnapshotWidgetReceiver) {
        givePendingResult(receiver)
        receiver.onReceive(
            context,
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(ComponentName(context, receiver.javaClass))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(7)),
        )
    }

    /** The receivers asked to refresh the snapshot so far, one entry per request. */
    private fun refreshRequests(): List<String> = shadowOf(context as Application).broadcastIntents
        .filter { it.action == SnapshotWidgetReceiver.ACTION_REFRESH }
        .map { it.component!!.className }

    @Test
    fun eachReceiversUpdateRefreshesTheSnapshotWithNoActivity() {
        val refresher = refresher()
        val runs = AtomicInteger()
        WidgetRefresher.onWidgetAdded = {
            refresher.refresh()
            runs.incrementAndGet()
        }
        val receivers = listOf(BirthdaysWidgetReceiver(), LocatorWidgetReceiver(), PerfectionWidgetReceiver())
        // The manifest is what brings each of them the update.
        val declared = context.packageManager
            .queryBroadcastReceivers(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(context.packageName), 0)
            .map { it.activityInfo.name }
        receivers.forEachIndexed { index, receiver ->
            val name = receiver.javaClass.name
            assertTrue("$name is not declared for updates", name in declared)
            snapshots.file.delete()
            update(receiver)
            // One update is one refresh: a spare one could finish during a later wait and pass for its refresh.
            assertEquals(receivers.take(index + 1).map { it.javaClass.name }, refreshRequests())
            await(receiver.javaClass.simpleName) { runs.get() == index + 1 }
            assertNotNull(name, snapshots.read())
        }
    }

    /** The default path: the process has only the application, and its own store. */
    @Test
    @Config(application = NoAdsStardewApp::class)
    fun aWidgetAddedReadsTheAppsOwnStore() {
        val app = context as StardewApp
        runBlocking { app.component.farmStore().ensureFirstFarm() }
        WidgetRefresher.placed = { true }
        WidgetRefresher.redrawWidgets = { redraws.incrementAndGet() }
        snapshots.file.delete()
        update(BirthdaysWidgetReceiver())
        await("the write") { redraws.get() >= 1 }
        assertEquals("Spring 1, Year 1", snapshots.read()!!.dateLabel)
    }

    @Test
    fun aPlacedWidgetIsOneOfTheThreeReceivers() {
        assertFalse(WidgetRefresher.anyPlaced(context))
        shadowOf(AppWidgetManager.getInstance(context))
            .bindAppWidgetId(3, ComponentName(context, PerfectionWidgetReceiver::class.java))
        assertTrue(WidgetRefresher.anyPlaced(context))
    }

    class NoAdsStardewApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        override fun initializeAds() = Unit

        override fun adSdk(): AdSdk = NoAdSdk
    }
}
