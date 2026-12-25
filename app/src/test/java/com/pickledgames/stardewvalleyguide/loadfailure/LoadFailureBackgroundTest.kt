package com.pickledgames.stardewvalleyguide.loadfailure

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.database.BrokenDatabases
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.StoreHealth
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.reminders.ReminderFacts
import com.pickledgames.stardewvalleyguide.reminders.ReminderPreferences
import com.pickledgames.stardewvalleyguide.reminders.ReminderRefresher
import com.pickledgames.stardewvalleyguide.reminders.ReminderRequest
import com.pickledgames.stardewvalleyguide.reminders.ReminderScheduler
import com.pickledgames.stardewvalleyguide.reminders.ReminderSettings
import com.pickledgames.stardewvalleyguide.review.FullScreenAds
import com.pickledgames.stardewvalleyguide.review.PerfectionMilestoneWatch
import com.pickledgames.stardewvalleyguide.review.PerfectionMilestones
import com.pickledgames.stardewvalleyguide.review.ReviewPromptPolicy
import com.pickledgames.stardewvalleyguide.review.ReviewPrompter
import com.pickledgames.stardewvalleyguide.review.ReviewSuppression
import com.pickledgames.stardewvalleyguide.widgets.WidgetRefresher
import com.pickledgames.stardewvalleyguide.widgets.WidgetSnapshotStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDateTime

/**
 * ASV-700: what runs without the shell (widgets, reminders, the review prompt's watch) over a database that cannot be
 * opened: nothing crashes and nothing made from a throwaway store is written over what the player's data made.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LoadFailureBackgroundTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private val health = StoreHealth()
    private lateinit var file: File
    private lateinit var bytes: ByteArray
    private lateinit var database: StardewDatabase
    private lateinit var store: FarmStore
    private val placed = WidgetRefresher.placed
    private val redraw = WidgetRefresher.redrawWidgets

    private val planFile get() = File(context.noBackupFilesDir, "reminders/plan.json")
    private val snapshotFile get() = File(context.noBackupFilesDir, WidgetSnapshotStore.FILE_NAME)

    @Before
    fun broken() {
        file = BrokenDatabases.garbage(context, "background")
        bytes = file.readBytes()
        database = StardewDatabase.build(context, "background", health)
        store = FarmStore(database.getFarmDao(), database.getTrackerProgressDao(), preferences, health)
        WidgetRefresher.placed = { true }
        WidgetRefresher.redrawWidgets = {}
        snapshotFile.writeText("made from the player's data")
        preferences.edit().putBoolean(ProEntitlement.KEY, true).commit()
        ReminderPreferences.create(context).save(ReminderSettings(isEnabled = true))
        ReminderScheduler(context).replace(
            listOf(ReminderRequest(ReminderFacts.TravelingCart(0))), LocalDateTime.now().plusDays(1),
        )
    }

    @After
    fun close() {
        WidgetRefresher.placed = placed
        WidgetRefresher.redrawWidgets = redraw
        database.close()
    }

    /** What the screens do at a start: the throwaway store gets its first farm. */
    private fun screenOpened() = runBlocking {
        store.ensureFirstFarm()
        assertTrue(health.failed.value)
    }

    private fun refreshAll() = runBlocking {
        WidgetRefresher.create(context, store).refresh()
        ReminderRefresher.create(context, store).refresh()
        PerfectionMilestoneWatch(store, PerfectionMilestones(preferences), { 100 }).refresh()
    }

    private fun nothingIsWritten() {
        val plan = planFile.readText()
        val snapshot = snapshotFile.readText()
        val stored = preferences.all.toMap()

        refreshAll()

        assertEquals("the reminder plan", plan, planFile.readText())
        assertEquals("the widget snapshot", snapshot, snapshotFile.readText())
        assertEquals("no preference", stored, preferences.all.toMap())
        assertArrayEquals(bytes, file.readBytes())
    }

    @Test
    fun aBackgroundStartWritesNothing_andLeavesTheThrowawayToTheScreens() {
        nothingIsWritten()
        assertFalse("no fallback without a screen", health.failed.value)
    }

    @Test
    fun besideAScreenOnTheThrowaway_nothingIsWrittenEither() {
        screenOpened()
        nothingIsWritten()
        assertNull(preferences.all[FarmStore.SELECTED_FARM_ID])
    }

    @Test
    fun aCheckOffOnTheThrowawayDoesNotCountTowardsTheReviewPrompt() {
        screenOpened()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val policy = ReviewPromptPolicy(preferences, "1") { 0L }
        val prompter = ReviewPrompter(
            policy,
            PerfectionMilestones(preferences),
            requester = { null },
            ads = object : FullScreenAds {
                override val isShowing = false
                override val lastActivityAt: Long? = null
                override fun suppress(millis: Long) = Unit
            },
            isFormShowing = { false },
            suppression = ReviewSuppression { 0L },
            scope = scope,
        )
        prompter.follow(store)

        runBlocking {
            val farm = store.currentFarm().first()!!
            store.setCompleted(farm.id, "fish", "Anchovy", true)
        }

        assertEquals(0, policy.checkoffCount)
        scope.cancel()
    }

    @Test
    fun theViewedPlayerIsNotStoredWhileTheDataCannotBeOpened() {
        screenOpened()
        val preference = ActivePlayerPreference(preferences) { store.unsavedPlayers }
        preference.set(1, "farmhand")
        assertNull(preferences.getString(ActivePlayerPreference.key(1), null))
        assertEquals("kept for this run", "farmhand", preference.storedPlayerId(1))
        preference.set(1, null)
        assertNull(preference.storedPlayerId(1))
    }
}
