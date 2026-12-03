package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.content.Intent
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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-351, a port of iOS `ReportAndReviewTests.testEveryDetailNamesWhatIsOnIt` (`AppShellTests/ReportAndReviewTests.swift:132-160`
 * at `034ccf35`) for the villager legs: Abigail's page, her schedule (its Schedule button) and her 2-heart event (her
 * Events list's first row), each reached in the shell the way a player reaches it, carry one bar **Report** button,
 * announced "Report incorrect info", whose tap sends a data-issue email naming the page ("Villager: Abigail",
 * "Schedule: Abigail", "Event: Abigail 2-heart") through the shell's composer, here a fake that records the intent.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ReportButtonTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("report-button-test", Context.MODE_PRIVATE),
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

    /** Disposes the shell before [RoomTestDb] closes the database under its collectors (A15). */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    @Test
    fun villagerScheduleAndEvent_eachReportNamesWhatIsOnIt() {
        // A farm, so her Events list has rows (with none it shows no rows: nowhere to store a tick).
        runBlocking {
            room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
                .also { store.updateContext(it, FarmContext(season = Season.SUMMER, day = 5)) }
        }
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
        val tab = ShellTab.Villagers
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.runOnUiThread { ShellNavigator(nav).openVillager(tab, "Abigail") }
        waitForVillager()
        checkReport("Villager: Abigail")

        compose.onNodeWithContentDescription(VillagerDetailStrings.SCHEDULE).performClick()
        waitForBar(ScheduleStrings.title("Abigail"))
        assertEquals(ShellRoutes.villagerSchedule(tab, "Abigail"), compose.runOnIdle { ShellNavigator(nav).currentRoute() })
        checkReport("Schedule: Abigail")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitForVillager()

        compose.onNodeWithText(VillagerDetailStrings.events(6)).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(HeartEventsMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
        // The list is not a reportable page (iOS: no `ReportableScreen`): no Report on its bar.
        assertEquals(0, compose.onAllNodesWithTag(StardewReportButtonMetric.TEST_TAG).fetchSemanticsNodes().size)
        // Her lowest heart event first (iOS SVG-173).
        compose.onAllNodesWithTag(HeartEventsMetric.ROW_TAG)[0].performClick()
        waitForBar("Abigail — 2♥")
        checkReport("Event: Abigail 2-heart")

        assertEquals(3, sent.size)
    }

    /** Waits for Abigail's page with its body read (her birthday under the header), so its buttons are drawn. */
    private fun waitForVillager() {
        waitForBar("Abigail")
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Fall 13").fetchSemanticsNodes().isNotEmpty() }
    }

    /** Waits for the page whose bar heading starts with [screen] (the farm line follows it). */
    private fun waitForBar(screen: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(isHeading() and SemanticsMatcher("bar $screen") { node ->
            val description = node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }
            description?.singleOrNull()?.startsWith("$screen,") == true
        }).fetchSemanticsNodes().isNotEmpty()
    }

    /** The page has one Report, a button announced in full; its tap sends [expected] as a data issue. */
    private fun checkReport(expected: String) {
        assertEquals(expected, 1, compose.onAllNodesWithTag(StardewReportButtonMetric.TEST_TAG).fetchSemanticsNodes().size)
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
        assertEquals(message.subject, sent.last().getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(message.body, sent.last().getStringExtra(Intent.EXTRA_TEXT))
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}

/** A mail app that is never opened: the villager pages' goldens draw the Report button without tapping it. */
internal object NoMail : FeedbackEnvironment {
    override fun startActivity(intent: Intent) = Unit

    override fun copyToClipboard(text: String) = Unit
}
