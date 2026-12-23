package com.pickledgames.stardewvalleyguide.ui.reminders

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.more.MoreStrings
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.reminders.NotificationAccess
import com.pickledgames.stardewvalleyguide.reminders.ProSettingsModel
import com.pickledgames.stardewvalleyguide.reminders.ReminderCategory
import com.pickledgames.stardewvalleyguide.reminders.ReminderPreferences
import com.pickledgames.stardewvalleyguide.reminders.ReminderScheduler
import com.pickledgames.stardewvalleyguide.reminders.ReminderSettings
import com.pickledgames.stardewvalleyguide.reminders.SystemNotificationAccess
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.more.MoreRoutes
import com.pickledgames.stardewvalleyguide.ui.more.moreDestinations
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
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

/** A port of iOS `ProSettingsViewTests` and the permission cases of `RemindersWiringTests` at `034ccf35`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class ProSettingsScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("pro-settings-test", Context.MODE_PRIVATE)
    private val preferences = ReminderPreferences(prefs)
    private val isPro = MutableStateFlow(true)
    private var refreshes = 0
    private var paywalls = 0

    /** A device that asks (API 33+ without the permission) until [answer] is given. */
    private class FakeAccess : NotificationAccess {
        var asks = true
        var isAllowed = false
        override fun needsRequest() = asks
        override fun allowed() = isAllowed
    }

    private val access = FakeAccess()

    /** Counts the permission dialogs; [answer] is the player's reply to the last. */
    private class Dialogs : ActivityResultRegistry(), ActivityResultRegistryOwner {
        val asked = mutableListOf<Any?>()
        private var code = 0
        override val activityResultRegistry: ActivityResultRegistry get() = this

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            asked += input
            code = requestCode
        }

        fun answer(granted: Boolean) {
            dispatchResult(code, granted)
        }
    }

    private val dialogs = Dialogs()

    @Before
    fun clear() {
        prefs.edit().clear().commit()
    }

    private fun model(access: NotificationAccess = this.access) =
            ProSettingsModel(preferences, isPro, access) { refreshes++ }

    private val shownModel = mutableStateOf<ProSettingsModel?>(null)

    private fun show(model: ProSettingsModel = model()): ProSettingsModel {
        shownModel.value = model
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides dialogs) {
                StardewTheme(darkTheme = false, language = "en") {
                    ProSettingsScreen(shownModel.value!!, onShowPaywall = { paywalls++ })
                }
            }
        }
        compose.waitForIdle()
        return model
    }

    private fun node(tag: String): SemanticsNodeInteraction = compose.onNodeWithTag(tag)

    private fun tap(tag: String) {
        node(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun answer(granted: Boolean) {
        compose.runOnUiThread { dialogs.answer(granted) }
        compose.waitForIdle()
    }

    private fun savedOn(minutes: Int = 19 * 60) =
            preferences.save(ReminderSettings(isEnabled = true, minutesAfterMidnight = minutes))

    private fun time(minutes: Int) = ProSettingsStrings.time(reminderTimeText(context, minutes))

    private fun assertTimeShown(minutes: Int) {
        val spoken = node(ProSettingsTags.TIME).fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertEquals(reminderTimeText(context, minutes), spoken)
    }

    // More's row.

    @Test
    fun moreListsAProSectionWhoseRowPushesTheScreen() {
        lateinit var nav: NavHostController
        val dependencies = ExploreDependencies(
                guideData = GuideDataTestFiles.guideData(),
                farmStore = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), prefs, room.io),
                push = { nav.navigate(it) },
                openItem = {},
                openVillager = {},
                listDisplayOptions = ListDisplayOptionsStore.create(context),
                sprite = { 0 },
        )
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                NavHost(nav, startDestination = MoreRoutes.more(ShellTab.Today)) {
                    moreDestinations(ShellTab.Today, { dependencies })
                }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription(MoreStrings.PRO_SETTINGS)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(isHeading() and hasContentDescription(MoreStrings.HEADER_PRO)).assertExists()

        tap(MoreTags.PRO_SETTINGS)

        assertEquals("tab/Today/proSettings", compose.runOnIdle { nav.currentDestination?.route })
        node(ProSettingsTags.ROOT).assertIsDisplayed()
    }

    @Test
    fun theScreenIsTitledProSettings() {
        show()
        compose.onNode(isHeading() and hasContentDescription("Pro settings")).assertIsDisplayed()
    }

    // The model and the rendered screen.

    @Test
    fun proFollowsTheEntitlementWithoutANewScreen() {
        isPro.value = false
        show()
        node(ProSettingsTags.REMINDERS).assertDoesNotExist()

        isPro.value = true
        compose.waitForIdle()

        node(ProSettingsTags.REMINDERS).assertIsDisplayed()
        compose.onNodeWithContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true).assertDoesNotExist()
    }

    @Test
    fun turningRemindersOnAsksAndADeclineLeavesThemOffWithTheNote() {
        show()
        tap(ProSettingsTags.REMINDERS)
        assertEquals(listOf<Any?>(Manifest.permission.POST_NOTIFICATIONS), dialogs.asked)

        answer(granted = false)

        node(ProSettingsTags.REMINDERS).assertIsOff()
        assertFalse(prefs.getBoolean(ReminderPreferences.ENABLED, true))
        node(ProSettingsTags.NOTE).assertIsDisplayed()
        node(ProSettingsTags.TIME).assertDoesNotExist()

        access.isAllowed = true
        tap(ProSettingsTags.REMINDERS)
        answer(granted = true)

        node(ProSettingsTags.REMINDERS).assertIsOn()
        assertTrue(preferences.load().isEnabled)
        node(ProSettingsTags.NOTE).assertDoesNotExist()
    }

    @Test
    fun switchingOnAndOffEachRunTheRefresher() {
        access.asks = false
        access.isAllowed = true
        show()
        tap(ProSettingsTags.REMINDERS)
        assertEquals("on", 1, refreshes)
        tap(ProSettingsTags.REMINDERS)
        assertEquals("off", 2, refreshes)
    }

    /** Granted, but the channel is blocked: still refused. */
    @Test
    fun aGrantThatStillCannotPostLeavesThemOff() {
        show()
        tap(ProSettingsTags.REMINDERS)
        answer(granted = true)
        node(ProSettingsTags.REMINDERS).assertIsOff()
        node(ProSettingsTags.NOTE).assertIsDisplayed()
    }

    @Test
    fun categoryAndTimeWritesGoToTheStore() {
        access.isAllowed = true
        savedOn(minutes = 23 * 60 + 45)
        show()

        tap(ProSettingsTags.TIME_PLUS)
        assertEquals("past midnight wraps to 0:00", 0, preferences.load().minutesAfterMidnight)
        assertTimeShown(0)
        tap(ProSettingsTags.TIME_MINUS)
        assertEquals("and back", 23 * 60 + 45, preferences.load().minutesAfterMidnight)
        assertEquals(2, refreshes)

        tap(ProSettingsTags.category(ReminderCategory.TRAVELING_CART))
        assertEquals(setOf(ReminderCategory.TRAVELING_CART), preferences.load().disabled)
        node(ProSettingsTags.category(ReminderCategory.TRAVELING_CART)).assertIsOff()
        tap(ProSettingsTags.category(ReminderCategory.TRAVELING_CART))
        assertTrue(preferences.load().disabled.isEmpty())
        assertEquals(4, refreshes)
    }

    /** TalkBack's one stop adjusts a step at a time and wraps at both ends. */
    @Test
    fun theTimeCardIsOneAdjustableStop() {
        access.isAllowed = true
        savedOn(minutes = 0)
        show()
        node(ProSettingsTags.TIME).performSemanticsAction(SemanticsActions.SetProgress) { it(-1f) }
        compose.waitForIdle()
        assertEquals(23 * 60 + 45, preferences.load().minutesAfterMidnight)
        node(ProSettingsTags.TIME).performSemanticsAction(SemanticsActions.SetProgress) { it(96f) }
        compose.waitForIdle()
        assertEquals(0, preferences.load().minutesAfterMidnight)
        compose.onNode(hasContentDescription("Reminder time")).assertExists()
    }

    @Test
    fun withoutProTheRemindersAreLockedAndUnlockProOpensThePaywall() {
        isPro.value = false
        savedOn()
        show()
        node(ProSettingsTags.REMINDERS).assertDoesNotExist()
        node(ProSettingsTags.category(ReminderCategory.BIRTHDAYS)).assertDoesNotExist()

        compose.onNodeWithContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true).performClick()

        assertEquals(1, paywalls)
        assertTrue(dialogs.asked.isEmpty())
    }

    @Test
    fun withProAndRemindersOnTheScreenHoldsTheToggleTheTimeAndOneRowPerCategory() {
        access.isAllowed = true
        savedOn()
        show()
        assertTimeShown(19 * 60)
        assertTrue(time(19 * 60), time(19 * 60).startsWith("Time: 7:00"))
        val switches = listOf(ProSettingsTags.REMINDERS) + ReminderCategory.entries.map(ProSettingsTags::category)
        for (tag in switches) node(tag).performScrollTo().assertIsOn().assertHeightIsAtLeast(48.dp)
        node(ProSettingsTags.TIME).assertHeightIsAtLeast(48.dp)
        for (tag in listOf(ProSettingsTags.TIME_MINUS, ProSettingsTags.TIME_PLUS)) {
            compose.onNodeWithTag(tag, useUnmergedTree = true).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        for (title in listOf("Birthdays", "Festivals", "Traveling Cart", "Queen of Sauce", "To-dos due")) {
            compose.onNode(hasContentDescription(title) or androidx.compose.ui.test.hasText(title)).assertExists()
        }
    }

    @Test
    fun withRemindersOffTheCategoryRowsWait() {
        show()
        node(ProSettingsTags.REMINDERS).assertIsOff()
        node(ProSettingsTags.TIME).assertDoesNotExist()
        for (category in ReminderCategory.entries) node(ProSettingsTags.category(category)).assertDoesNotExist()
        node(ProSettingsTags.NOTE).assertDoesNotExist()
    }

    @Test
    fun permissionIsAskedOnlyWhenRemindersAreTurnedOn() {
        savedOn()
        val model = show()
        tap(ProSettingsTags.category(ReminderCategory.FESTIVALS))
        tap(ProSettingsTags.TIME_PLUS)
        compose.runOnUiThread { model.resume() }
        tap(ProSettingsTags.REMINDERS) // off
        assertTrue(dialogs.asked.isEmpty())
        assertFalse(preferences.load().isEnabled)

        tap(ProSettingsTags.REMINDERS) // on
        assertEquals(1, dialogs.asked.size)
    }

    /** A restored backup, or notifications revoked in Settings. */
    @Test
    fun savedOnWithoutPermissionShowsOnWithTheNoteUntilAllowed() {
        savedOn()
        val model = show()
        node(ProSettingsTags.REMINDERS).assertIsOn()
        node(ProSettingsTags.NOTE).assertIsDisplayed()
        assertTrue(preferences.load().isEnabled)

        access.isAllowed = true
        compose.runOnUiThread { model.resume() }
        compose.waitForIdle()

        node(ProSettingsTags.NOTE).assertDoesNotExist()
        node(ProSettingsTags.REMINDERS).assertIsOn()
        assertEquals("a resume writes nothing", 0, refreshes)
    }

    @Test
    fun theScreenResumesTheModel() {
        savedOn()
        show()
        access.isAllowed = true
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.waitForIdle()
        node(ProSettingsTags.NOTE).assertDoesNotExist()
    }

    @Test
    fun theRowsWriteTheRemindersKeys() {
        access.asks = false
        access.isAllowed = true
        show()
        tap(ProSettingsTags.REMINDERS)
        tap(ProSettingsTags.TIME_PLUS)
        tap(ProSettingsTags.category(ReminderCategory.QUEEN_OF_SAUCE))

        assertTrue(prefs.getBoolean("reminders.enabled", false))
        assertEquals(19 * 60 + 15, prefs.getInt("reminders.time", -1))
        assertFalse(prefs.getBoolean("reminders.queenOfSauce", true))
        assertTrue(prefs.getBoolean("reminders.birthdays", false))
        assertTrue("no dialog", dialogs.asked.isEmpty())
    }

    // The device's access. API 32 is injected: only the SDK 35 Robolectric jar is on the build.

    private fun permission(granted: Boolean) {
        val app = shadowOf(context as Application)
        if (granted) app.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        else app.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun notifications(enabled: Boolean) =
            shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(enabled)

    @Test
    fun belowAndroid13NoDialogIsLaunched() {
        permission(granted = false)
        notifications(enabled = false)
        val model = show(model(SystemNotificationAccess(context, sdk = 32)))
        tap(ProSettingsTags.REMINDERS)
        assertTrue(dialogs.asked.isEmpty())
        node(ProSettingsTags.REMINDERS).assertIsOff()
        node(ProSettingsTags.NOTE).assertIsDisplayed()

        notifications(enabled = true)
        compose.runOnUiThread { model.resume() }
        tap(ProSettingsTags.REMINDERS)
        assertTrue(dialogs.asked.isEmpty())
        node(ProSettingsTags.REMINDERS).assertIsOn()
    }

    @Test
    fun theDeviceAccessAsksOnlyFrom33WithoutThePermissionAndHonoursABlockedChannel() {
        permission(granted = false)
        assertTrue(SystemNotificationAccess(context, sdk = 33).needsRequest())
        assertFalse(SystemNotificationAccess(context, sdk = 32).needsRequest())
        permission(granted = true)
        assertFalse(SystemNotificationAccess(context, sdk = 33).needsRequest())

        notifications(enabled = true)
        val access = SystemNotificationAccess(context)
        assertTrue("no channel yet", access.allowed())
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(ReminderScheduler.CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_NONE))
        assertFalse(access.allowed())
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
