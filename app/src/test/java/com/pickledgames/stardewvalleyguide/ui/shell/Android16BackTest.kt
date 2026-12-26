package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.view.inspector.WindowInspector
import android.window.OnBackInvokedCallback
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmRoutes
import com.pickledgames.stardewvalleyguide.ui.farm.FarmsMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridMetric
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/**
 * ASV-706: on Android 16 an app of this target gets no `KEYCODE_BACK` and no `onBackPressed`; Back reaches it only
 * through the window's `OnBackInvokedDispatcher`. These run the real [ShellActivity] on Robolectric's SDK 36 and press
 * Back that way ([systemBack]), in whichever window is on top: each surface must have a callback there that does its
 * job.
 *
 * Robolectric does not apply Android 16's default by target ([optInAsAndroid16Does] does). The system's gesture, its
 * animations and its own handling of Back at the first screen are not run: they need an Android 16 system.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [36], qualifiers = "w411dp-h900dp")
class Android16BackTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences: SharedPreferences =
        context.getSharedPreferences("android-16-back-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)

    private var scenario: ActivityScenario<out ComponentActivity>? = null
    private val restore = mutableListOf<() -> Unit>()

    /** What an Android 16 system does at install for a target of 36 or more, with no manifest attribute. */
    @Before
    fun optInAsAndroid16Does() {
        val info = context.applicationInfo
        if (info.targetSdkVersion >= 36) {
            val flags = ReflectionHelpers.getField<Int>(info, "privateFlagsExt")
            ReflectionHelpers.setField(info, "privateFlagsExt", flags or ENABLE_ON_BACK_INVOKED)
        }
    }

    @After
    fun close() {
        scenario?.close()
        restore.forEach { it() }
    }

    private fun launchShell(): ActivityScenario<ShellActivity> {
        val store = ShellActivity.farmStoreProvider
        val guideData = ShellActivity.guideDataProvider
        val dayStart = ShellActivity.farmDayStart
        val dayStopped = ShellActivity.farmDayStopped
        val warmUp = ShellActivity.spriteWarmUp
        val prewarm = ShellActivity.backdropPrewarm
        restore += {
            ShellActivity.farmStoreProvider = store
            ShellActivity.guideDataProvider = guideData
            ShellActivity.farmDayStart = dayStart
            ShellActivity.farmDayStopped = dayStopped
            ShellActivity.spriteWarmUp = warmUp
            ShellActivity.backdropPrewarm = prewarm
        }
        val data = GuideDataTestFiles.guideData()
        ShellActivity.farmStoreProvider = { this.store }
        ShellActivity.guideDataProvider = { data }
        ShellActivity.farmDayStart = { _, _, _, _, _ -> }
        ShellActivity.farmDayStopped = {}
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
        val launched = ActivityScenario.launch(ShellActivity::class.java)
        scenario = launched
        compose.waitForIdle()
        return launched
    }

    /** The system's Back: the callback on top of the top window's dispatcher, which is what a swipe invokes. */
    private fun systemBack() {
        compose.runOnUiThread {
            val view = WindowInspector.getGlobalWindowViews().last()
            val optedIn = ReflectionHelpers.callStaticMethod<Boolean>(
                Class.forName("android.window.WindowOnBackInvokedDispatcher"),
                "isOnBackInvokedCallbackEnabled",
                ReflectionHelpers.ClassParameter.from(Context::class.java, view.context),
            )
            assertTrue("the system would send this window no Back callback", optedIn)
            val root = view.parent
            val dispatcher = ReflectionHelpers.callInstanceMethod<Any>(root, "getOnBackInvokedDispatcher")
            val top = ReflectionHelpers.callInstanceMethod<OnBackInvokedCallback?>(dispatcher, "getTopCallback")
            assertNotNull("nothing hears the system's Back", top)
            top!!.onBackInvoked()
        }
        compose.waitForIdle()
    }

    private fun ActivityScenario<ShellActivity>.run(block: (ShellActivity) -> Unit) {
        onActivity(block)
        compose.waitForIdle()
    }

    private fun ActivityScenario<ShellActivity>.route(): String? {
        var route: String? = null
        run { route = it.navigator?.currentRoute() }
        return route
    }

    private fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) { exists(matcher) }

    @Test
    fun thisAppTargetsAndroid16() = assertTrue(context.applicationInfo.targetSdkVersion >= 36)

    @Test
    fun backPopsAPushedPage() {
        val shell = launchShell()
        val today = shell.route()
        shell.run { it.navigator!!.push(ShellRoutes.comingSoon(ShellTab.Today, "Locked")) }
        assertEquals("tab/Today/soon/named/Locked", shell.route())
        systemBack()
        assertEquals(today, shell.route())
    }

    @Test
    fun backCancelsAHubsSearch() {
        val shell = launchShell()
        compose.onNodeWithTag(com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric.testTag(ShellTab.Farm.key))
            .performClick()
        compose.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        waitFor(hasText(ShellStrings.CANCEL_SEARCH))
        systemBack()
        assertTrue("the search closed", !exists(hasText(ShellStrings.CANCEL_SEARCH)))
        assertEquals(ShellTab.Farm.rootRoute, shell.route())
    }

    /** The farm switch's confirmation is a dialog: Back is its window's, and the page under it stays. */
    @Test
    fun backClosesAConfirmationAndKeepsThePage() {
        val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        room.db.getFarmDao().insertFarm(Farm("Beach", FarmType.Beach))
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, home).commit()
        val shell = launchShell()
        shell.run { it.navigator!!.push(FarmRoutes.farms(ShellTab.Today)) }
        val farms = shell.route()
        val other = hasContentDescription("Beach Farm, Beach Farm")
        waitFor(other)
        compose.onNode(other).performClick()
        compose.onNodeWithTag(FarmsMetric.SHEET_TAG).assertExists()
        systemBack()
        compose.onNodeWithTag(FarmsMetric.SHEET_TAG).assertDoesNotExist()
        assertEquals(farms, shell.route())
    }

    /** A menu is a popup window with its own registration. */
    @Test
    fun backClosesAMenu() {
        val launched = ActivityScenario.launch(ComponentActivity::class.java)
        scenario = launched
        launched.onActivity {
            it.setContent {
                StardewTheme(darkTheme = false, language = "en") {
                    StardewMenuButton("Menu", listOf(StardewMenuOption("a", "First choice", false)), value = null, onChoose = {})
                }
            }
        }
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("First choice").assertExists()
        systemBack()
        compose.onNodeWithText("First choice").assertDoesNotExist()
    }

    /** The two columns of a wide window: Back closes the detail first and keeps the list. */
    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun backClosesTheDetailColumnAndKeepsTheList() {
        val shell = launchShell()
        compose.onNodeWithTag(StardewSidebarMetric.rowTag(ShellTab.Villagers.key)).performClick()
        shell.run { it.navigator!!.push(ShellRoutes.villagerList(ShellTab.Villagers)) }
        val tiles = hasTestTag(VillagersGridMetric.TILE_TAG)
        waitFor(tiles)
        val list = shell.route()
        compose.onAllNodes(tiles)[0].performClick()
        compose.waitForIdle()
        fun detail(): String? {
            var route: String? = null
            shell.run { route = it.detailColumns?.currentRoute(ShellTab.Villagers) }
            return route
        }
        assertNotNull("nothing beside the list", detail())
        systemBack()
        assertNull("the column is closed", detail())
        assertEquals(list, shell.route())
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** `ApplicationInfo.PRIVATE_FLAG_EXT_ENABLE_ON_BACK_INVOKED_CALLBACK`, hidden. */
        const val ENABLE_ON_BACK_INVOKED = 1 shl 3
    }
}
