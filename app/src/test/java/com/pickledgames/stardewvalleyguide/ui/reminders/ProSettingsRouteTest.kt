package com.pickledgames.stardewvalleyguide.ui.reminders

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.reminders.ReminderFacts
import com.pickledgames.stardewvalleyguide.reminders.ReminderPreferences
import com.pickledgames.stardewvalleyguide.reminders.ReminderRefresher
import com.pickledgames.stardewvalleyguide.reminders.ReminderRequest
import com.pickledgames.stardewvalleyguide.reminders.ReminderScheduler
import com.pickledgames.stardewvalleyguide.reminders.ReminderSettings
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.more.MoreRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Explore → More → "Pro settings" in the shell, its paywall, and leaving the screen right after a change. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class ProSettingsRouteTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), prefs, room.io)
    private val composer = FeedbackComposer(
            object : FeedbackEnvironment {
                override fun startActivity(intent: Intent) = Unit
                override fun copyToClipboard(text: String) = Unit
            },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer)
    private lateinit var nav: NavHostController

    @Before
    fun farm() {
        val id = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard, day = 4))
        prefs.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                        LocalShellEnvironment provides environment,
                        LocalProServices provides ProServices(FakeProPurchases(), MutableStateFlow(false)),
                ) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun waitFor(tag: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(tag: String) {
        waitFor(tag)
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun openFromExplore() {
        tab(ShellTab.Explore).performClick()
        compose.onNode(
                hasContentDescription("More") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))),
        ).performScrollTo().performClick()
        tap(MoreTags.PRO_SETTINGS)
    }

    @Test
    fun moreOpensProSettingsOnTheTabItIsOn() {
        showShell()
        openFromExplore()
        assertEquals("tab/Explore/proSettings", route())
        compose.onNodeWithTag(ProSettingsTags.ROOT).assertIsDisplayed()
        tab(ShellTab.Explore).performClick()

        tab(ShellTab.Today).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(MoreRoutes.more(ShellTab.Today)) }
        tap(MoreTags.PRO_SETTINGS)
        assertEquals("tab/Today/proSettings", route())
    }

    @Test
    fun unlockProOpensTheProPage() {
        showShell()
        openFromExplore()
        compose.onNodeWithContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true).performClick()
        assertEquals("tab/Explore/pro", route())
    }

    /**
     * A refresh is under way (held in Room) when reminders are turned off and the screen is left at once: the "off"
     * refresh queued behind it must still run.
     */
    @Test
    fun turningRemindersOffAndLeavingAtOnceLeavesNothingScheduled() {
        prefs.edit().putBoolean(ProEntitlement.KEY, true).commit()
        ReminderPreferences.create(context).save(ReminderSettings(isEnabled = true))
        ReminderScheduler(context).replace(
                listOf(ReminderRequest(ReminderFacts.TravelingCart(0))), LocalDateTime.now().plusDays(1))
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        val plan = File(context.noBackupFilesDir, "reminders/plan.json")
        showShell()
        openFromExplore()
        waitFor(ProSettingsTags.TIME)

        val held = CountDownLatch(1)
        room.io.dispatch(EmptyCoroutineContext) { held.await() }
        try {
            tap(ProSettingsTags.TIME_PLUS)
            compose.waitUntil(TIMEOUT) { ReminderRefresher.lock.isLocked }
            tap(ProSettingsTags.REMINDERS)
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            assertEquals("tab/Explore/more", route())
        } finally {
            held.countDown()
        }

        compose.waitUntil(TIMEOUT) {
            !ReminderRefresher.lock.isLocked && alarms.scheduledAlarms.isEmpty() && !plan.exists()
        }
        assertFalse(ReminderPreferences.create(context).load().isEnabled)
    }

    /** The farm is on Spring 4 and Spring 5 is a Friday, so what "off" cancels above is a real reminder. */
    @Test
    fun aRefreshOnSpring4SchedulesSpring5sReminder() {
        prefs.edit().putBoolean(ProEntitlement.KEY, true).commit()
        ReminderPreferences.create(context).save(ReminderSettings(isEnabled = true))
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        val plan = File(context.noBackupFilesDir, "reminders/plan.json")
        showShell()
        openFromExplore()

        tap(ProSettingsTags.TIME_PLUS)

        compose.waitUntil(TIMEOUT) { !ReminderRefresher.lock.isLocked && plan.exists() }
        assertEquals(1, alarms.scheduledAlarms.size)
        assertTrue(plan.readText(), plan.readText().contains("travelingCart"))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
