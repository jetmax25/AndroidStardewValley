package com.pickledgames.stardewvalleyguide.ui.farm

import androidx.compose.ui.test.assert
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterStrings
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.JojaChecklistMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-403: Farm Settings in the shell, opened on the Farm tab, over an in-memory Room ([RoomTestDb]). iOS
 * `FarmSettingsContentPackTests.testTheScreenShowsOneSwitchPerPackShowingTheFarmsState` and the Farm Settings half of
 * `ContentPackWiringTests.testWithFixturesShownThePackIsOfferedAndAboutListsItsAttribution` (`034ccf35`; its About half
 * is the S7 More screen's) are ported here. The fixture pack ("test", "Test Fixture Pack") is listed only by a
 * [GuideData] built with `includeFixturePacks` (ASV-408). The screen is read by what it shows; the store by what was
 * saved. ASV-406: the Co-op plank's add, row dialog and remove, over the page's own co-op service (this shell has
 * none, so the page makes one over the same store).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1400dp")
class FarmSettingsScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("farm-settings-screen-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController

    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    /** The shell on the Farm tab (its hub's farm line following the current farm, as `ShellActivity` feeds it). */
    private fun showShell(fixtures: Boolean) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, home).commit()
        val guideData = if (fixtures) {
            GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true)
        } else {
            GuideDataTestFiles.guideData()
        }
        val environment = ShellEnvironment(guideData, store, composer)
        compose.setContent {
            nav = rememberNavController()
            val farmNames = remember { store.currentFarm().map { it?.displayName } }
            val farmName by farmNames.collectAsState(null)
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = farmName, startTab = ShellTab.Farm, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    /** The shell, then Farm Settings pushed on the Farm tab, once its Date plank's Day row is drawn. */
    private fun showSettings(fixtures: Boolean = false) {
        showShell(fixtures)
        compose.runOnUiThread { ShellNavigator(nav).push(FarmRoutes.farmSettings(ShellTab.Farm)) }
        waitFor(hasTestTag(FarmSettingsMetric.DAY_TAG))
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** The farm as stored, read through the store's flow (as `FarmsScreenTest` reads it). */
    private fun stored(): FarmContext = runBlocking { store.farms().first() }.single { it.id == home }.context

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForStored(accept: (FarmContext) -> Boolean) {
        compose.waitUntil(TIMEOUT) { accept(stored()) }
    }

    private fun hasState(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun pack(id: String) = compose.onNodeWithTag(FarmSettingsMetric.packTag(id))

    private fun hubRow(description: String) =
        hasContentDescription(description) and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm)))

    // iOS FarmSettingsContentPackTests

    /**
     * With a pack installed there is a third plank, "Content Packs", whose one row is the pack's switch showing the
     * farm's state; turning it on saves the farm's list and the switch shows it on.
     */
    @Test
    fun testTheScreenShowsOneSwitchPerPackShowingTheFarmsState() {
        showSettings(fixtures = true)
        assertEquals("tab/Farm/farmSettings", route())
        compose.onNode(hasContentDescription(FarmSettingsStrings.CONTENT_PACKS) and isHeading()).performScrollTo()
        assertEquals(1, compose.onAllNodes(hasTestTag(FarmSettingsMetric.packTag("test"))).fetchSemanticsNodes().size)
        pack("test").performScrollTo().assertIsOff()
        compose.onNode(
            hasText("Test Fixture Pack") and hasAnyAncestor(hasTestTag(FarmSettingsMetric.packTag("test"))),
            useUnmergedTree = true,
        ).assertExists()

        pack("test").performClick()

        waitForStored { it.enabledPacks == listOf("test") }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(FarmSettingsMetric.packTag("test")) and SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On)).fetchSemanticsNodes().isNotEmpty()
        }
        pack("test").assertIsOn()
    }

    /** iOS `ContentPackWiringTests`, the Farm Settings half: with fixtures shown, Farm Settings offers the pack. */
    @Test
    fun testWithFixturesShownThePackIsOffered() {
        showSettings(fixtures = true)
        waitFor(hasTestTag(FarmSettingsMetric.packTag("test")))
        compose.onNode(hasContentDescription(FarmSettingsStrings.CONTENT_PACKS) and isHeading()).assertExists()
    }

    /** With fixtures hidden (the app's default) no pack is installed, so the form keeps its two planks. */
    @Test
    fun withFixturesHidden_theContentPacksPlankIsAbsent() {
        showSettings(fixtures = false)
        compose.onNode(hasContentDescription(FarmSettingsStrings.DATE) and isHeading()).assertExists()
        compose.onNode(hasContentDescription(FarmSettingsStrings.FARM) and isHeading()).performScrollTo()
        compose.onNodeWithTag(FarmSettingsMetric.PLAYERS_TAG).performScrollTo()
        compose.onNode(hasContentDescription(FarmSettingsStrings.CONTENT_PACKS)).assertDoesNotExist()
        compose.onNode(hasTestTag(FarmSettingsMetric.packTag("test"))).assertDoesNotExist()
    }

    // The ticket's other criteria

    /** The route takes effect on the Community Center screen: Joja here, then the Checklists hub opens the Joja list. */
    @Test
    fun routeJoja_thenCommunityCenterShowsTheJojaList() {
        showSettings()
        compose.onNode(hasContentDescription(routeTitle(FarmSettingsStrings.COMMUNITY_CENTER)) and hasClickAction()).performClick()
        compose.onNodeWithText(FarmSettingsStrings.JOJA).performClick()

        waitForStored { it.route == FarmRoute.JOJA }
        waitFor(hasContentDescription(routeTitle(FarmSettingsStrings.JOJA)) and hasClickAction())
        // ASV-693 18.1.5: the title says the chosen route, so the menu has no state to say it again.
        compose.onNode(hasContentDescription(routeTitle(FarmSettingsStrings.JOJA)) and hasClickAction())
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(CommunityCenterStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()

        assertEquals("tab/Checklists/communityCenter", route())
        waitFor(hasTestTag(JojaChecklistMetric.ROW_TAG))
    }

    /** iOS `AppShellCoordinator.swift:243-251`: the hub row's subtitle is the current farm's display name. */
    @Test
    fun theHubsFarmSettingsSubtitleFollowsARename() {
        showShell(fixtures = false)
        waitFor(hubRow("Farm Settings, Home Farm"))

        runBlocking { store.updateFarm(home, "Sunny", FarmType.Standard) }

        waitFor(hubRow("Farm Settings, Sunny Farm"))
        compose.onNode(hubRow("Farm Settings, Sunny Farm") and hasClickAction()).performClick()
        assertEquals("tab/Farm/farmSettings", route())
        waitFor(hasContentDescription("Farm Settings, Sunny Farm") and isHeading())
    }

    /** A stepper's tap saves a step of the stored value at once (iOS `set`), and the row redraws from the store. */
    @Test
    fun theDayStepperSavesAStep() {
        showSettings()
        compose.onNode(
            hasTestTag(StardewStepperCard.PLUS_TAG) and hasAnyAncestor(hasTestTag(FarmSettingsMetric.DAY_TAG)),
            useUnmergedTree = true,
        ).performClick()

        waitForStored { it.day == 2 }
        waitFor(hasTestTag(FarmSettingsMetric.DAY_TAG) and hasState("2"))
    }

    private fun routeTitle(value: String) = FarmSettingsStrings.menuTitle(FarmSettingsStrings.ROUTE, value)

    private fun prompt() = hasTestTag(FarmSettingsMetric.PROMPT_TAG)

    private fun waitForNo(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }
    }

    // ASV-406: the Co-op plank

    /**
     * "Add Player" `Sam` gives a "Sam" row captioned "Farmhand" and hides the Players stepper; the host's dialog offers
     * Rename and no Remove; "Remove Sam" in Sam's dialog takes the farm back to one row and the stepper at 1.
     */
    @Test
    fun addPlayerSam_thenTheHostCannotBeRemoved_thenRemoveSamShowsTheStepperAtOne() {
        showSettings()
        compose.onNode(hasContentDescription(FarmSettingsStrings.CO_OP) and isHeading()).performScrollTo()
        waitFor(hasTestTag(FarmSettingsMetric.coopPlayerTag(0)) and hasContentDescription(PlayerRecordText.HOST))
        compose.onNodeWithTag(FarmSettingsMetric.PLAYERS_TAG).assertExists()

        compose.onNodeWithTag(FarmSettingsMetric.COOP_ADD_TAG).performScrollTo().performClick()
        waitFor(hasTestTag(FarmSettingsMetric.COOP_NAME_TAG))
        compose.onNode(hasText(FarmSettingsStrings.ADD_PLAYER_MESSAGE)).assertExists()
        compose.onNodeWithTag(FarmSettingsMetric.COOP_NAME_TAG).performTextInput("Sam")
        compose.onNode(hasText(FarmSettingsStrings.ADD) and hasClickAction()).performClick()

        waitFor(hasTestTag(FarmSettingsMetric.coopPlayerTag(1)) and hasContentDescription("Sam, farmhand"))
        compose.onNode(
            hasText(FarmSettingsStrings.FARMHAND) and hasAnyAncestor(hasTestTag(FarmSettingsMetric.coopPlayerTag(1))),
            useUnmergedTree = true,
        ).assertExists()
        waitForStored { it.playerCount == 2 }
        waitForNo(hasTestTag(FarmSettingsMetric.PLAYERS_TAG))

        compose.onNodeWithTag(FarmSettingsMetric.coopPlayerTag(0)).performScrollTo().performClick()
        waitFor(prompt())
        compose.onNode(hasText(FarmSettingsStrings.HOST_MESSAGE)).assertExists()
        compose.onNode(hasText(FarmSettingsStrings.RENAME) and hasClickAction()).assertExists()
        compose.onNode(hasText("Remove", substring = true) and hasClickAction()).assertDoesNotExist()
        compose.onNode(hasText(FarmSettingsStrings.CANCEL) and hasClickAction()).performClick()
        waitForNo(prompt())

        compose.onNodeWithTag(FarmSettingsMetric.coopPlayerTag(1)).performScrollTo().performClick()
        waitFor(prompt())
        compose.onNode(hasText(FarmSettingsStrings.REMOVE_MESSAGE)).assertExists()
        compose.onNode(hasText(FarmSettingsStrings.remove("Sam")) and hasClickAction()).performClick()

        waitForStored { it.playerCount == 1 }
        waitForNo(hasTestTag(FarmSettingsMetric.coopPlayerTag(1)))
        waitFor(hasTestTag(FarmSettingsMetric.PLAYERS_TAG) and hasState("1"))
        compose.onNode(hasContentDescription("Sam, farmhand")).assertDoesNotExist()
        // ASV-531: the removal holds the process-wide co-op lock until its publish resumes on the main thread; the test
        // ends only once it is free, so no later test writing this farm's roster waits on it (as CoopChromeTest).
        compose.waitUntil(TIMEOUT) { !CoopPlayers.lockFor(home).isLocked }
    }

    private object PlayerRecordText {
        /** An unnamed host reads "Host", with no caption (iOS `spoken`). */
        const val HOST = "Host"
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
