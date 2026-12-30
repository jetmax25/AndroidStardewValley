package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackHost
import com.pickledgames.stardewvalleyguide.feedback.FeedbackResult
import com.pickledgames.stardewvalleyguide.feedback.FeedbackSender
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.ui.caveguide.CaveGuideRoutes
import com.pickledgames.stardewvalleyguide.ui.caveguide.PrepChecklistTags
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.design.useTouchMode
import com.pickledgames.stardewvalleyguide.ui.feedback.FeedbackStrings
import com.pickledgames.stardewvalleyguide.ui.feedback.FeedbackTags
import com.pickledgames.stardewvalleyguide.ui.monsters.KillGoalsTags
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.more.MoreRoutes
import com.pickledgames.stardewvalleyguide.usage.UsageFeature
import com.pickledgames.stardewvalleyguide.usage.UsageLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * ASV-687: an alert that is up when the system destroys the activity, and the link that re-creates it. The link is taken
 * right after the first composition, while the alert's page is still loading or is never composed again, so it has to
 * reach the alert when (and if) it is next composed. Without a link the alert is kept.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = DeepLinkAlertRestoreTest.App::class, sdk = [35], qualifiers = "w411dp-h1400dp")
class DeepLinkAlertRestoreTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: App = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("deep-link-alert-test", Context.MODE_PRIVATE)
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private val guideData = GuideDataTestFiles.guideData()
    private val restoreSeams = mutableListOf<() -> Unit>()
    private lateinit var controller: ActivityController<ShellActivity>

    @Before
    fun start() {
        val farmStore = ShellActivity.farmStoreProvider
        val data = ShellActivity.guideDataProvider
        val day = ShellActivity.farmDayStart
        val stopped = ShellActivity.farmDayStopped
        val warm = ShellActivity.spriteWarmUp
        val backdrop = ShellActivity.backdropPrewarm
        restoreSeams += {
            ShellActivity.farmStoreProvider = farmStore
            ShellActivity.guideDataProvider = data
            ShellActivity.farmDayStart = day
            ShellActivity.farmDayStopped = stopped
            ShellActivity.spriteWarmUp = warm
            ShellActivity.backdropPrewarm = backdrop
        }
        val id = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, id).commit()
        ShellActivity.farmStoreProvider = { store }
        ShellActivity.guideDataProvider = { guideData }
        ShellActivity.farmDayStart = { _, _, _, _, _ -> }
        ShellActivity.farmDayStopped = {}
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
    }

    @After
    fun close() {
        if (::controller.isInitialized) controller.pause().stop().destroy()
        restoreSeams.forEach { it() }
        preferences.edit().clear().commit()
    }

    @Test
    fun theAddItemPrompt_staysWithoutALink() {
        launch()
        openPrompt()

        destroyAndRecreate(link = null)

        waitForTag(PrepChecklistTags.PROMPT)
    }

    @Test
    fun theAddItemPrompt_isClosedByTheLinkThatRecreatesTheActivity() {
        launch()
        openPrompt()

        destroyAndRecreate("stardewguide://today")

        select(ShellTab.Explore)
        waitForPrepList()
        assertGone(PrepChecklistTags.PROMPT)
        compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
        waitForTag(PrepChecklistTags.PROMPT)
    }

    /** The links taken are saved too: a prompt opened after one is not closed by a later re-creation. */
    @Test
    fun aPromptOpenedAfterALink_staysWithoutAnotherOne() {
        launch()
        compose.runOnUiThread { controller.newIntent(view("stardewguide://today")) }
        compose.waitForIdle()
        openPrompt()

        destroyAndRecreate(link = null)

        waitForTag(PrepChecklistTags.PROMPT)
        settle()
        waitForTag(PrepChecklistTags.PROMPT)
    }

    @Test
    fun theAddItemPrompt_staysThroughARotation() {
        launch()
        openPrompt()

        controller.recreate()
        compose.waitForIdle()

        waitForTag(PrepChecklistTags.PROMPT)
    }

    /** ASV-714: what is written in the form outlives a rotation, the process, and a link that opens another page. */
    @Test
    fun theFeedbackFormsText_staysThroughARotationAndALink() {
        launch()
        openCropAlert()
        compose.onNodeWithTag(FeedbackTags.MESSAGE).performTextInput("Squid sells for more")

        controller.recreate()
        compose.waitForIdle()
        compose.waitUntil(TIMEOUT) { alerts() == 1 }
        compose.onNodeWithTag(FeedbackTags.MESSAGE).assert(hasText("Squid sells for more"))

        destroyAndRecreate("stardewguide://perfection")

        compose.waitUntil(TIMEOUT) { alerts() == 1 }
        compose.onNodeWithTag(FeedbackTags.MESSAGE).assert(hasText("Squid sells for more"))
    }

    /** Close asks before it throws text away, and the next form opens empty. */
    @Test
    fun closingAWrittenForm_asksFirst() {
        launch()
        openCropAlert()
        compose.onNodeWithTag(FeedbackTags.MESSAGE).performTextInput("Squid sells for more")

        compose.onNodeWithTag(FeedbackTags.CLOSE).performClick()
        compose.onNodeWithText(FeedbackStrings.KEEP_WRITING).performClick()
        compose.onNodeWithTag(FeedbackTags.MESSAGE).assert(hasText("Squid sells for more"))
        compose.onNodeWithTag(FeedbackTags.CLOSE).performClick()
        compose.onNodeWithText(FeedbackStrings.DISCARD).performClick()
        compose.waitUntil(TIMEOUT) { alerts() == 0 }

        report()
        compose.onNodeWithTag(FeedbackTags.MESSAGE).assert(hasText("Squid sells for more").not())
    }

    @Test
    fun aReportAlertOfALoadingPage_staysWithoutALink() {
        launch()
        openCropAlert()

        destroyAndRecreate(link = null)

        compose.waitUntil(TIMEOUT) { alerts() == 1 }
    }

    /** The alert belongs to the app, so it must not come up on the next page that can report, either. */
    @Test
    fun aReportAlertOfALoadingPage_isClosedByTheLink_onEveryPage() {
        launch()
        openCropAlert()

        destroyAndRecreate("stardewguide://perfection")

        select(ShellTab.Today)
        push(MoreRoutes.more(ShellTab.Today))
        waitForTag(MoreTags.ROOT)
        settle()
        assertEquals(0, alerts())
    }

    /** A link closes the alert that is up, not one the same page raises later. */
    @Test
    fun aReportAfterALink_stillRaisesTheAlert() {
        launch()
        openCropAlert()
        compose.runOnUiThread { controller.newIntent(view("stardewguide://perfection")) }
        compose.waitForIdle()
        select(ShellTab.Farm)
        waitForTag(StardewReportButtonMetric.TEST_TAG)
        settle()
        assertEquals(0, alerts())

        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).performClick()
        settle()

        assertEquals(1, alerts())
    }

    /** The page whose alert the link closed is restored with what that alert had saved: its next report still shows. */
    @Test
    fun aReportOnThePageLeftByTheLink_stillRaisesTheAlert() {
        launch()
        openCropAlert()
        destroyAndRecreate("stardewguide://perfection")
        select(ShellTab.Farm)
        waitForTag(StardewReportButtonMetric.TEST_TAG)
        settle()
        assertEquals(0, alerts())

        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).performClick()
        settle()

        assertEquals(1, alerts())
    }

    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun aReportAlertInTheDetailColumn_isClosedByTheLinkThatRecreatesTheActivity() {
        launch()
        compose.onNodeWithTag(StardewSidebarMetric.rowTag(ShellTab.Farm.key)).performClick()
        compose.waitForIdle()
        compose.runOnUiThread { controller.get().navigator!!.openItem(ShellTab.Farm, "(O)24") }
        compose.waitForIdle()
        compose.runOnUiThread {
            val columns = controller.get().detailColumns!!
            ShellNavigator(columns.controller(ShellTab.Farm), columns, ShellTab.Farm)
                .push(CropsRoutes.crop(ShellTab.Farm, "(O)24"))
        }
        compose.waitForIdle()
        assertEquals(
            "the crop page is not in the column",
            CropsRoutes.crop(ShellTab.Farm, "(O)24"),
            compose.runOnIdle { controller.get().detailColumns!!.currentRoute(ShellTab.Farm) },
        )
        report()

        destroyAndRecreate("stardewguide://perfection")

        compose.onNodeWithTag(StardewSidebarMetric.rowTag(ShellTab.Farm.key)).performClick()
        settle()
        assertEquals(0, alerts())
    }

    @Test
    fun theSetKillsPrompt_isClosedByTheLinkThatRecreatesTheActivity() {
        launch()
        select(ShellTab.Checklists)
        push(MonstersRoutes.goals)
        waitForTag(KillGoalsTags.setKills(SLIMES))
        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.PROMPT)

        destroyAndRecreate("stardewguide://today")

        select(ShellTab.Checklists)
        // The page has loaded: its card's chip, or the prompt that covers it (and clears it from the tree).
        compose.waitUntil(TIMEOUT) {
            listOf(KillGoalsTags.setKills(SLIMES), KillGoalsTags.PROMPT)
                .any { compose.onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isNotEmpty() }
        }
        settle()
        assertGone(KillGoalsTags.PROMPT)

        // The next prompt still focuses its field.
        compose.runOnUiThread { useTouchMode(controller.get()) }
        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        settle()
        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).assertIsFocused()
    }

    /**
     * ASV-712: the shell records each visit and action once, a rotation adds nothing, and no name of any registered
     * screen holds an argument, so none can say which item, villager or note was open.
     */
    @Test
    fun theUsageLog_namesScreensAndNeverTheirContent() {
        launch()
        select(ShellTab.Farm)
        push(CropsRoutes.crop(ShellTab.Farm, "(O)24"))
        waitForTag(StardewReportButtonMetric.TEST_TAG)
        controller.recreate()
        compose.waitForIdle()
        waitForTag(StardewReportButtonMetric.TEST_TAG)
        runBlocking { store.toggleCompleted(store.currentFarm().first()!!.id, "fish", "(O)151", checkOff = true) }
        compose.waitUntil("a check-off in ${context.usageLog.snapshot()}, ${controller.get().lifecycle.currentState}", TIMEOUT) {
            shadowOf(Looper.getMainLooper()).idle()
            UsageFeature.CHECK_OFF in context.usageLog.snapshot()!!.counts
        }

        val counts = context.usageLog.snapshot()!!.counts
        val crop = counts.keys.single { it.endsWith("crop") }
        assertEquals("$counts", 1, counts[crop])
        assertEquals("$counts", 1, counts[UsageFeature.screen(ShellTab.Farm.rootRoute)])
        // Each section's column graph holds what its content graph does.
        val graphs = compose.runOnIdle { ShellTab.entries.map { controller.get().detailColumns!!.controller(it).graph } }
        fun routes(node: NavDestination): List<String> =
            listOfNotNull(node.route) + ((node as? NavGraph)?.flatMap { routes(it) }).orEmpty()
        val names = graphs.flatMap(::routes).mapNotNull(UsageFeature::screen)
        assertTrue("${names.size} screens", names.size > 100)
        for (name in names + counts.keys) assertTrue(name, Regex("[A-Za-z0-9./-]+").matches(name))
    }

    /** An application with a log and a sender, as `StardewApp` is. */
    class App : Application(), FeedbackHost {
        override val usageLog = UsageLog({ true })
        override fun feedbackSender() = FeedbackSender { FeedbackResult.SENT }
    }

    private fun launch() {
        controller = Robolectric.buildActivity(ShellActivity::class.java).setup()
        compose.waitForIdle()
    }

    /** As after the system took the activity: its state saved, then a new one, handed [link] as a tap would hand it. */
    private fun destroyAndRecreate(link: String?) {
        val saved = Bundle()
        controller.pause().stop().saveInstanceState(saved)
        // Parcelled before the destroy, as the system keeps it: the bundle itself shares Navigation's maps, which the
        // destroy empties of the pages' state.
        val parcel = Parcel.obtain()
        parcel.writeBundle(saved)
        parcel.setDataPosition(0)
        val state = checkNotNull(parcel.readBundle(ShellActivity::class.java.classLoader))
        parcel.recycle()
        controller.destroy()
        controller = Robolectric.buildActivity(ShellActivity::class.java)
        controller.create(state).start().restoreInstanceState(state).postCreate(state)
        link?.let { controller.newIntent(view(it)) }
        controller.resume().visible()
        compose.waitForIdle()
    }

    private fun view(link: String) = Intent(Intent.ACTION_VIEW, Uri.parse(link))

    private fun openPrompt() {
        select(ShellTab.Explore)
        push(CaveGuideRoutes.prep(ShellTab.Explore))
        waitForPrepList()
        compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
        waitForTag(PrepChecklistTags.PROMPT)
    }

    /** The prep list, loaded and scrolled to its "Add an item" row. */
    private fun waitForPrepList() {
        waitForTag(PrepChecklistTags.LIST)
        compose.waitUntil(TIMEOUT) {
            runCatching {
                compose.onNodeWithTag(PrepChecklistTags.LIST).performScrollToNode(hasTestTag(PrepChecklistTags.ADD))
            }.isSuccess
        }
        settle()
    }

    private fun openCropAlert() {
        select(ShellTab.Farm)
        push(CropsRoutes.crop(ShellTab.Farm, "(O)24"))
        report()
    }

    private fun report() {
        waitForTag(StardewReportButtonMetric.TEST_TAG)
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).performClick()
        compose.waitUntil(TIMEOUT) { alerts() == 1 }
    }

    private fun push(route: String) {
        compose.runOnUiThread { controller.get().navigator!!.push(route) }
        compose.waitForIdle()
    }

    private fun select(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    private fun alerts() = compose.onAllNodes(hasTestTag(FeedbackTags.ROOT)).fetchSemanticsNodes().size

    private fun waitForTag(tag: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun assertGone(tag: String) = compose.onNodeWithTag(tag).assertDoesNotExist()

    /** Time for a page's load to land and draw what it restores: there is nothing to wait for where nothing comes up. */
    private fun settle() = repeat(3) {
        Thread.sleep(300)
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val SLIMES = "slimes"
    }
}
