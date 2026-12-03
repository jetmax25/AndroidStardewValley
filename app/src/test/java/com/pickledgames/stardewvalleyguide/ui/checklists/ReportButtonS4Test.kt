package com.pickledgames.stardewvalleyguide.ui.checklists

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-352, a port of iOS `ReportAndReviewTests.testEveryDetailNamesWhatIsOnIt` (`AppShellTests/ReportAndReviewTests.swift:132-186`
 * at `034ccf35`) for the Sprint 4 legs: the fish, museum, dish and bundle pages, each pushed in the shell, carry one bar
 * **Report** button, announced "Report incorrect info", whose tap sends a data-issue email naming the page ("Fish:
 * Albacore", "Museum: Quartz", "Dish: Fried Egg", "Community Center: Spring Crops Bundle") through the shell's composer,
 * here a fake that records the intent; the subject and body are the composer's for that context.
 *
 * The bundle's context is iOS's `"Community Center: \(bundle.name)"` over the name a shipping farm stores, `Bundles.json`'s
 * row name (iOS `ContentFarmSeeder`), so it keeps " Bundle": iOS's own test reads "Spring Crops" only because it stubs a
 * bundle by that name (ASV-352 Decisions). A money bundle is named the same way ("Community Center: 2,500 Bundle").
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ReportButtonS4Test {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("report-button-s4-test", Context.MODE_PRIVATE),
        room.io,
    )

    /** Every intent the composer starts, in order: the fake mail app. */
    private val sent = mutableListOf<Intent>()
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) {
                sent += intent
            }

            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(guideData, store, composer)
    private lateinit var nav: NavHostController

    private var composed by mutableStateOf(true)

    @Before
    fun farm() {
        // A farm, so the museum and bundle pages draw (with none there is nowhere to store a check-off).
        runBlocking { room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)) }
    }

    /** Disposes the shell before [RoomTestDb] closes the database under its collectors (A15). */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    @Test
    fun fishMuseumDishAndBundle_eachReportNamesWhatIsOnIt() {
        showShell()
        val tab = ShellTab.Checklists
        checkReport(FishingRoutes.fish(tab, "(O)705"), "Fish: Albacore")
        checkReport(MuseumRoutes.museum(tab, "mineral:quartz"), "Museum: Quartz")
        checkReport(CookingRoutes.dish(tab, "(O)194"), "Dish: Fried Egg")
        checkReport(CommunityCenterRoutes.bundle(tab, "Spring Crops Bundle"), "Community Center: Spring Crops Bundle")
        assertEquals(4, sent.size)
    }

    @Test
    fun moneyBundle_reportsItsNameAsShown() {
        showShell()
        checkReport(CommunityCenterRoutes.bundle(ShellTab.Checklists, "2,500 Bundle"), "Community Center: 2,500 Bundle")
    }

    private fun showShell() {
        compose.setContent {
            if (composed) {
                nav = rememberNavController()
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        StardewShell(farmName = null, navController = nav)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /**
     * Pushes [route]; its page has one Report, a button announced in full, whose tap sends [expected] as a data issue
     * with iOS's subject and body. Then goes back.
     */
    private fun checkReport(route: String, expected: String) {
        compose.runOnUiThread { ShellNavigator(nav).push(route) }
        compose.waitUntil(TIMEOUT) {
            ShellNavigator(nav).currentRoute() == Uri.decode(route) &&
                compose.onAllNodesWithTag(StardewReportButtonMetric.TEST_TAG).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG)
            .assertContentDescriptionEquals("Report incorrect info")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHasClickAction()
        val before = sent.size
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).performClick()
        compose.waitForIdle()
        assertEquals(expected, before + 1, sent.size)
        val message = composer.message(FeedbackKind.DATA_ISSUE, expected)
        assertEquals(expected, message.reportedItem)
        assertEquals(expected, message.subject, sent.last().getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(expected, message.body, sent.last().getStringExtra(Intent.EXTRA_TEXT))
        // iOS `FeedbackMessage` (`MoreFeature/FeedbackComposer.swift:82-115`), spelled out.
        assertEquals("Stardew Guide: Incorrect info — $expected", sent.last().getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(
            expected,
            true,
            sent.last().getStringExtra(Intent.EXTRA_TEXT)!!.startsWith("Screen and item: $expected\n\n"),
        )
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(StardewReportButtonMetric.TEST_TAG).fetchSemanticsNodes().isEmpty() }
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
