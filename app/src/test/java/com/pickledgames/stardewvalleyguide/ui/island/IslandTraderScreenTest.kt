package com.pickledgames.stardewvalleyguide.ui.island

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandFixtures
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.IslandTraderModel
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-588: the Island Trader as drawn. Ports by name iOS `IslandScreenTests.swift:334, 404, 516` (the trader half of the
 * last) and, in halves, `IslandWiringTests.swift:132, 156` (`Packages/AppShell/Tests/AppShellTests/`) at `034ccf35`;
 * the slot, scrap and parrot halves are ASV-587's (`IslandChecklistScreensTest`).
 *
 * The screen cases host the page alone over ASV-580's fixture tables ([IslandFixtures]: day 1, a Monday), as iOS hosts
 * the rows over its `IslandTestBed`; the wiring cases run the shell ([StardewShell]) over the bundled tables and assert
 * every push with [ShellNavigator.currentRoute]. iOS's 44 pt targets are asserted at 48 dp, the Android minimum touch
 * target.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class IslandTraderScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("island-trader-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** The app's list options file, which the routes' dependencies read: cleared so every choice is the default. */
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private val coop by lazy { CoopPlayers(store, ActivePlayerPreference(preferences), room.scope()) }
    private var farm = 0L

    private lateinit var nav: NavHostController

    /** What a hosted page asked to open (an item's id). */
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    // Helpers

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun exists(tag: String): Boolean = exists(hasTestTag(tag))

    private fun shows(label: String): Boolean = exists(hasContentDescription(label)) || exists(hasText(label))

    private fun barIs(title: String): Boolean = exists(hasContentDescription(title, substring = true) and isHeading())

    private fun described(tag: String): String? = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    private fun stateOf(tag: String): String? = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun actionNames(tag: String): List<String> = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun performAction(tag: String, name: String) {
        val action = compose.onNodeWithTag(tag).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().first { it.label == name }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
    }

    private fun plank(title: String) = hasContentDescription(title) and isHeading()

    private fun fieldText(): String = compose.onNodeWithTag(IslandTraderTags.HAVE).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    /** The item chip named [name] inside the node tagged [tag], found in the unmerged tree by its Button role and its text. */
    private fun chip(tag: String, name: String) = compose.onNode(
        hasAnyDescendant(hasText(name)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and
            hasAnyAncestor(hasTestTag(tag)),
        useUnmergedTree = true,
    )

    private fun tapChip(tag: String, name: String) {
        chip(tag, name).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** Opens the picker tagged [tag] and picks [choice] from its drop-down. */
    private fun pick(tag: String, choice: String) {
        compose.onNodeWithTag(tag).performClick()
        waitFor("the $tag drop-down did not open") { exists(hasText(choice) and hasAnyAncestor(isPopup())) }
        compose.onNode(hasText(choice) and hasClickAction() and hasAnyAncestor(isPopup())).performClick()
        compose.waitForIdle()
    }

    private fun step(tag: String) {
        compose.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag(IslandTraderTags.WANT)), useUnmergedTree = true).performClick()
        compose.waitForIdle()
    }

    private fun completed(domain: String, playerId: String = ProgressScope.HOST): Set<String> =
        runBlocking { withTimeout(TIMEOUT) { store.completedIds(farm, domain, playerId).first() } }

    private fun deps(data: GuideData = guideData) = ExploreDependencies(
        guideData = data,
        farmStore = store,
        push = {},
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
    )

    // The page, hosted alone over the fixture tables (iOS `IslandScreenTests`' `IslandTestBed`)

    private fun fixtureSource() = IslandSource(
        IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get,
    )

    private lateinit var source: IslandSource
    private var model: IslandTraderModel? = null
    private var builds = 0

    private fun showFixture() {
        source = fixtureSource()
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    IslandTraderScreen(source, deps, onModelBuilt = { model = it; builds++ })
                }
            }
        }
        waitFor("the trader did not load") { exists(IslandTraderTags.FORWARD) }
    }

    // The trader, composed

    /**
     * iOS `testTheRenderedTraderComposesEveryPartAndItsControlsAct`: the three planks and the forward answer; the two
     * pickers as buttons named by their title with the pick as the value; Want adjustable and re-computing the card; the
     * card's chips open the given and the received item; "I have" writes the count and the answers follow, each answer
     * one stop with "Open <item>"; every trade one stop (title, detail, badge) with one action per chip, each acts.
     */
    @Test
    fun theRenderedTraderComposesEveryPartAndItsControlsAct() {
        showFixture()
        assertTrue("no bar", barIs(IslandTraderModel.SCREEN_NAME))
        for (title in listOf("What do I need?", "What can I get?", "All trades")) assertTrue("no plank $title", exists(plank(title)))
        assertTrue("no forward answer", shows("Give 30 Taro Root · 1 trade"))
        // The two pickers: buttons named by their title, the pick as the value.
        assertEquals("Trade", described(IslandTraderTags.TRADE))
        assertEquals("Banana Pudding recipe", stateOf(IslandTraderTags.TRADE))
        assertEquals(
            Role.Button,
            compose.onNodeWithTag(IslandTraderTags.TRADE).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role),
        )
        assertEquals("Item", described(IslandTraderTags.ITEM))
        assertEquals("Banana", stateOf(IslandTraderTags.ITEM))
        // Want: adjustable; stepping re-computes the card.
        assertEquals("Want", described(IslandTraderTags.WANT))
        assertEquals("1", stateOf(IslandTraderTags.WANT))
        step(StardewStepperCard.PLUS_TAG)
        waitFor("the card did not follow Want") { shows("Give 60 Taro Root · 2 trades") }
        assertEquals("2", stateOf(IslandTraderTags.WANT))
        step(StardewStepperCard.MINUS_TAG)
        waitFor("the card did not follow Want back") { shows("Give 30 Taro Root · 1 trade") }
        assertEquals("1", stateOf(IslandTraderTags.WANT))
        // The card's chips open the given and the received item.
        tapChip(IslandTraderTags.FORWARD, "Taro Root")
        tapChip(IslandTraderTags.FORWARD, "Banana Pudding")
        assertEquals(listOf(IslandFixtures.TARO, IslandFixtures.PUDDING), opened)
        // I have: the number field writes the count; the answers follow.
        assertEquals("a drawn 0 that typing would land beside", "", fieldText())
        assertTrue("no prompt", exists(hasText(HAVE_PROMPT)))
        compose.onNodeWithTag(IslandTraderTags.HAVE).performTextInput("2x")
        waitFor("the field did not write the count") { fieldText() == "2" }
        waitFor("no answer for 2") { described(IslandTraderTags.reverse("mangoes")) == "Up to 10 Mango · 2 trades" }
        assertEquals(listOf("Open Mango"), actionNames(IslandTraderTags.reverse("mangoes")))
        // Every trade row is one stop: title, detail, badge; one action per chip, each acts.
        val rows = model!!.state(model!!.initialPicks, source.snapshots.value!!.context).tradeRows
        for (row in rows) assertEquals("no ${row.id}", row.accessibilityLabel, described(IslandTraderTags.row(row.id)))
        val mask = IslandTraderTags.row("mask")
        assertEquals("Bluebird Mask, Give 30 Taro Root · Get 1, Next: Wednesday", described(mask))
        assertEquals(listOf("Open Taro Root", "Open Bluebird Mask"), actionNames(mask))
        opened.clear()
        performAction(mask, "Open Taro Root")
        performAction(mask, "Open Bluebird Mask")
        assertEquals(listOf(IslandFixtures.TARO, IslandFixtures.MASK), opened)
        // An always-stocked trade draws no badge.
        assertEquals("Banana Pudding recipe, Give 30 Taro Root · Get 1", described(IslandTraderTags.row("pudding")))
    }

    /** The Trade and Item drop-downs list every trade and every taken item, and picking one re-computes the answers. */
    @Test
    fun thePickersListTheirChoicesAndPickingOneReComputesTheAnswers() {
        showFixture()
        pick(IslandTraderTags.TRADE, "Mango")
        waitFor("the card did not follow the trade") { shows("Give 1 Banana · 1 trade") }
        assertEquals("Mango", stateOf(IslandTraderTags.TRADE))
        pick(IslandTraderTags.ITEM, "Taro Root")
        waitFor("the answers did not follow the item") { exists(IslandTraderTags.reverse("mask")) }
        assertEquals("Taro Root", stateOf(IslandTraderTags.ITEM))
        assertTrue("the old item's answer stayed", !exists(IslandTraderTags.reverse("mangoes")))
        assertEquals(
            "Banana Pudding recipe: not enough for one trade, needs 30",
            described(IslandTraderTags.reverse("pudding")),
        )
    }

    /**
     * Every part of a chip line is drawn (text, second line, badge, chips) and each chip acts; a line with no badge or
     * detail draws none (iOS `testAChipLineDrawsEachPart`).
     */
    @Test
    fun aChipLineDrawsEachPart() {
        val chips = listOf(
            IslandTraderModel.Chip(IslandFixtures.TARO, "Taro Root"),
            IslandTraderModel.Chip(IslandFixtures.MASK, "Bluebird Mask"),
        )
        hostViews(
            listOf(
                { IslandChipLineContent("Bluebird Mask", "Give 30 Taro Root · Get 1", "Next: Wednesday", chips, open = { opened += it }) },
                { IslandChipLineContent("Up to 2 Mango", null, null, emptyList(), open = {}) },
            ),
        )
        val found = elements(0)
        assertEquals(
            listOf("Bluebird Mask", "Give 30 Taro Root · Get 1", "Next: Wednesday", "Taro Root", "Bluebird Mask"),
            found.map { it.label() },
        )
        found.takeLast(2).forEach { assertTrue(it.config[SemanticsActions.OnClick].action?.invoke() ?: false) }
        assertEquals(listOf(IslandFixtures.TARO, IslandFixtures.MASK), opened)
        assertEquals(listOf("Up to 2 Mango"), elements(1).map { it.label() })
    }

    /**
     * The trader half of iOS `testTheNewRowsAndControlsAre44PointTargets` (the slot and scrap half is ASV-587's): a chip
     * line, the Want stepper, a picker and the "I have" row are laid out at least 44 dp each way and touch at least 48 dp.
     */
    @Test
    fun theNewRowsAndControlsAre44PointTargets() {
        val chip = IslandTraderModel.Chip(IslandFixtures.TARO, "Taro Root")
        hostViews(
            listOf(
                { IslandChipLineView("Mask", listOf(chip), tag = "x", open = {}) },
                { IslandStepperRow("Want", 1, onStep = {}) },
                { IslandMenuRow("Trade", "Banana Pudding recipe", tag = IslandTraderTags.TRADE, choices = emptyList()) },
                { IslandNumberRow("I have", 0, onSet = {}) },
            ),
        )
        assertTargets("x")
        assertTargets(IslandTraderTags.WANT)
        assertTargets(IslandTraderTags.TRADE)
        assertTargets(IslandTraderTags.HAVE)
    }

    /** The field's text is empty at 0, digits only and at most four, and an empty field is 0 (iOS `IslandNumberRow.text`). */
    @Test
    fun theIHaveFieldTakesDigitsOnlyAndAtMostFour() {
        assertEquals("", islandHaveText(0))
        assertEquals("60", islandHaveText(60))
        assertEquals(0, islandHaveValue(""))
        assertEquals(2, islandHaveValue("2x"))
        assertEquals(1234, islandHaveValue("12345"))
        assertEquals(1234, islandHaveValue("1a2b3c4d5"))
        assertEquals(0, islandHaveValue("abc"))
        showFixture()
        compose.onNodeWithTag(IslandTraderTags.HAVE).performTextInput("12abc345")
        waitFor("the field kept more than four digits or a letter") { fieldText() == "1234" }
        assertEquals("the count is not what the field shows", 1234, countHeld())
        compose.onNodeWithTag(IslandTraderTags.HAVE).performTextInput("9")
        compose.waitForIdle()
        assertEquals("a fifth digit was taken", "1234", fieldText())
        compose.onNodeWithTag(IslandTraderTags.HAVE).performTextInput("zz")
        compose.waitForIdle()
        assertEquals("letters were taken", "1234", fieldText())
        assertTrue("no prompt while a count is held", !exists(hasText(HAVE_PROMPT)))
    }

    /** The count held, read from an answer: Banana at 1234 buys 6170 Mango in 1234 trades. */
    private fun countHeld(): Int = Regex("Up to (\\d+) Mango · (\\d+) trades")
        .find(described(IslandTraderTags.reverse("mangoes")).orEmpty())?.groupValues?.get(2)?.toInt() ?: -1

    /** A13: the trade, the wanted count, the item and the count held survive the activity's recreation. */
    @Test
    fun thePicksSurviveARecreation() {
        val restoration = StateRestorationTester(compose)
        source = fixtureSource()
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { IslandTraderScreen(source, deps, onModelBuilt = { model = it }) }
            }
        }
        waitFor("the trader did not load") { exists(IslandTraderTags.FORWARD) }
        pick(IslandTraderTags.TRADE, "Volcano Photo")
        step(StardewStepperCard.PLUS_TAG)
        step(StardewStepperCard.PLUS_TAG)
        pick(IslandTraderTags.ITEM, "Taro Root")
        compose.onNodeWithTag(IslandTraderTags.HAVE).performTextInput("60")
        waitFor("the picks were not made") { shows("Give 15 Mango · 3 trades") && fieldText() == "60" }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the trader did not come back") { exists(IslandTraderTags.FORWARD) }
        assertEquals("Volcano Photo", stateOf(IslandTraderTags.TRADE))
        assertEquals("3", stateOf(IslandTraderTags.WANT))
        assertEquals("Taro Root", stateOf(IslandTraderTags.ITEM))
        assertEquals("60", fieldText())
        assertTrue("the card forgot the trade and the count", shows("Give 15 Mango · 3 trades"))
        assertEquals("Up to 2 Banana Pudding recipe · 2 trades", described(IslandTraderTags.reverse("pudding")))
    }

    /** The farm's day comes from the group's source: a day change on the farm re-badges the trades. */
    @Test
    fun theTradeBadgesFollowTheFarmsDay() {
        showFixture()
        assertEquals("Bluebird Mask, Give 30 Taro Root · Get 1, Next: Wednesday", described(IslandTraderTags.row("mask")))
        runBlocking { withTimeout(TIMEOUT) { store.updateContext(farm) { it.copy(day = 3) } } }
        waitFor("the badge did not follow the day") {
            described(IslandTraderTags.row("mask")) == "Bluebird Mask, Give 30 Taro Root · Get 1, Available today"
        }
    }

    /** The trader writes no island row: its controls tick nothing (the farm's context and list choices are not read here). */
    @Test
    fun noTraderControlWritesAnything() {
        showFixture()
        pick(IslandTraderTags.TRADE, "Mango")
        step(StardewStepperCard.PLUS_TAG)
        pick(IslandTraderTags.ITEM, "Taro Root")
        compose.onNodeWithTag(IslandTraderTags.HAVE).performTextInput("60")
        tapChip(IslandTraderTags.FORWARD, "Banana")
        for (domain in listOf(IslandDomains.WALNUTS, IslandDomains.PARROT_UNLOCKS, IslandDomains.FIELD_OFFICE, IslandDomains.JOURNAL_SCRAPS)) {
            assertEquals("$domain was written", emptySet<String>(), completed(domain))
        }
        assertEquals(listOf(IslandFixtures.BANANA), opened)
    }

    /** One model per visit, and its opener is dropped when the page leaves (A22). */
    @Test
    fun theModelIsBuiltOncePerVisit() {
        source = fixtureSource()
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        val visible = mutableStateOf(true)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    if (visible.value) IslandTraderScreen(source, deps, onModelBuilt = { model = it; builds++ })
                }
            }
        }
        waitFor("the trader did not load") { exists(IslandTraderTags.FORWARD) }
        pick(IslandTraderTags.TRADE, "Mango")
        step(StardewStepperCard.PLUS_TAG)
        assertEquals("the model was rebuilt on a pick", 1, builds)
        assertTrue("the page has no opener", model!!.openItem != null)
        visible.value = false
        compose.waitForIdle()
        assertNull("the opener outlived the page", model!!.openItem)
    }

    // Loading and failure

    /** LANES rule 6: while the source loads the page draws its bar alone, never a plank, a picker or a row. */
    @Test
    fun theTraderDrawsOnlyItsBarWhileTheSourceLoads() {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { IslandTraderScreen(null, deps) }
            }
        }
        compose.waitForIdle()
        assertTrue("no bar", barIs(IslandTraderModel.SCREEN_NAME))
        assertTrue("a plank while loading", !exists(plank("What do I need?")))
        assertTrue("a picker while loading", !exists(IslandTraderTags.TRADE))
        assertTrue("a search field while loading", !exists(hasSetTextAction()))
        assertTrue("a Sort & filter while loading", !exists(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true)))
    }

    /** Island tables that fail to load draw the failure row under the bar, never the planks (ASV-537, 13.4.3). */
    @Test
    fun aSourceThatFailsToLoadDrawsTheFailureRow() {
        val broken = GuideData(GuideDataSource { path -> throw IOException("unreadable: $path") })
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps(broken)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { IslandTraderScreen(deps, ShellTab.Explore) }
            }
        }
        waitFor("no failure row") { exists(IslandRootTags.LOAD_FAILED) }
        assertEquals(IslandRootStrings.LOAD_FAILED, described(IslandRootTags.LOAD_FAILED))
        assertTrue("the planks were drawn under the failure row", !exists(IslandPageTags.LIST) && !exists(IslandTraderTags.FORWARD))
    }

    // Hosting the views apart from a page (IslandChecklistScreensTest's pattern)

    private fun hostViews(views: List<@Composable () -> Unit>) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    views.forEachIndexed { index, view -> Box(Modifier.width(400.dp).testTag("$HOST$index")) { view() } }
                }
            }
        }
        compose.waitForIdle()
    }

    /** The nodes under host [index] a TalkBack user stops on or that act, in drawn order. */
    private fun elements(index: Int): List<SemanticsNode> {
        val found = mutableListOf<SemanticsNode>()
        fun walk(node: SemanticsNode) {
            val config = node.config
            val named = config.getOrNull(SemanticsProperties.ContentDescription) != null ||
                config.getOrNull(SemanticsProperties.Text) != null
            if (named || config.getOrNull(SemanticsActions.OnClick) != null) found += node
            node.children.forEach(::walk)
        }
        compose.onNodeWithTag("$HOST$index").fetchSemanticsNode().children.forEach(::walk)
        return found
    }

    private fun SemanticsNode.label(): String =
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(", ")
            ?: config.getOrNull(SemanticsProperties.Text)?.joinToString(", ") { it.text }
            ?: ""

    private fun density(): Float = compose.onNodeWithTag("${HOST}0").fetchSemanticsNode().layoutInfo.density.density

    /** [tag]'s node is laid out at least 44 dp each way (iOS's size) and touched at least 48 dp each way (Android's). */
    private fun assertTargets(tag: String) {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        val density = density()
        assertTrue("$tag is laid out ${node.size.height / density} dp tall", node.size.height / density >= IOS_TARGET)
        assertTrue("$tag is laid out ${node.size.width / density} dp wide", node.size.width / density >= IOS_TARGET)
        val bounds = node.touchBoundsInRoot
        assertTrue("$tag touches ${bounds.height / density} dp tall", bounds.height / density >= ANDROID_TARGET)
        assertTrue("$tag touches ${bounds.width / density} dp wide", bounds.width / density >= ANDROID_TARGET)
    }

    // The shell over the bundled tables (iOS `IslandWiringTests`)

    private fun showShell(withCoop: Boolean = false) {
        val environment = liveShellEnvironment(
            guideData, store, FeedbackComposer(NoMail), room.scope(), if (withCoop) coop else null,
        )
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { StardewShell(farmName = null, navController = nav) }
            }
        }
        compose.waitForIdle()
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun waitForBar(title: String) = waitFor("no bar \"$title\" (route ${route()})") { barIs(title) }

    private fun openRoot() {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.runOnUiThread { navigator().push(IslandRoutes.island(ShellTab.Explore)) }
        waitForBar(WalnutTrackerModel.SCREEN_NAME)
        waitFor("the root did not load") { exists(ISLAND_COUNTER_TAG) }
    }

    /** Pushes the trader from the root, as a tap on its header row does, and waits for its answer card. */
    private fun openTrader() {
        waitFor("the Island Trader's header row is not drawn") { exists(IslandRootTags.browse(WalnutTrackerModel.Destination.TRADER)) }
        compose.onNodeWithTag(IslandRootTags.browse(WalnutTrackerModel.Destination.TRADER)).performClick()
        assertEquals("tab/Explore/island/trader", route())
        waitForBar(IslandTraderModel.SCREEN_NAME)
        waitFor("the trader did not load") { exists(IslandTraderTags.FORWARD) }
    }

    /**
     * The trader half of iOS `testTheSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot` (the slot and scrap half
     * is ASV-587's): on the bundled tables the Trade menu set to Bluebird Mask, Want 3, the item `(O)830` and "I have"
     * 60 reads "Give 90 Taro Root · 3 trades", and no trader control writes a tracker row (iOS: no check-off reached the
     * ad hook; Android has none until S8, sprint-7a LANES rule 17, so the assertion is that no row is written).
     */
    @Test
    fun theSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot() {
        showShell()
        openRoot()
        openTrader()
        pick(IslandTraderTags.TRADE, "Bluebird Mask")
        step(StardewStepperCard.PLUS_TAG)
        step(StardewStepperCard.PLUS_TAG)
        pick(IslandTraderTags.ITEM, "Taro Root")
        compose.onNodeWithTag(IslandTraderTags.HAVE).performTextInput("60")
        waitFor("the trader did not read the bundled trades") { shows("Give 90 Taro Root · 3 trades") }
        waitFor("no answer for 60") { exists(hasContentDescription("Up to 2 Bluebird Mask · 2 trades")) }
        for (domain in listOf(IslandDomains.WALNUTS, IslandDomains.PARROT_UNLOCKS, IslandDomains.FIELD_OFFICE, IslandDomains.JOURNAL_SCRAPS)) {
            assertEquals("a trader control wrote $domain", emptySet<String>(), completed(domain))
        }
    }

    /**
     * The trader half of iOS `testTraderAndSlotChipsOpenTheSharedItemDetail` (the slot half is ASV-587's): the
     * bluebird-mask line's chips read "Taro Root" and "Bluebird Mask" (the item graph's names), and tapping "Taro Root"
     * opens the shared item detail on the same tab, `tab/Explore/item/(O)830`.
     */
    @Test
    fun traderAndSlotChipsOpenTheSharedItemDetail() {
        showShell()
        openRoot()
        openTrader()
        val mask = IslandTraderTags.row("bluebird-mask")
        assertEquals(listOf("Open Taro Root", "Open Bluebird Mask"), actionNames(mask))
        assertTrue("no Taro Root chip", chip(mask, "Taro Root").fetchSemanticsNode().id >= 0)
        assertTrue("no Bluebird Mask chip", chip(mask, "Bluebird Mask").fetchSemanticsNode().id >= 0)
        tapChip(mask, "Taro Root")
        waitFor("the chip opened no item (route ${route()})") { route() == "tab/Explore/item/(O)830" }
        back()
        assertEquals("tab/Explore/island/trader", route())
        performAction(mask, "Open Bluebird Mask")
        assertTrue("the action opened no item", route()?.startsWith("tab/Explore/item/") == true)
    }

    // Rule 15 and the player: the page carries the farm line and no chrome

    private fun switcherShown() = compose.onAllNodes(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true)
        .fetchSemanticsNodes().isNotEmpty()

    private fun badgeShown() = compose.onAllNodes(hasTestTag(StardewSharedBadgeMetric.TEST_TAG), useUnmergedTree = true)
        .fetchSemanticsNodes().isNotEmpty()

    /**
     * On a co-op farm the trader's bar carries the farm line and neither the switcher nor the Shared badge (the root
     * draws the switcher: iOS mounts co-op chrome on the root only), no Report button, no search field and no "Sort &
     * filter"; the trader reads no per-player row, so the answers are the same for either player.
     */
    @Test
    fun theTraderDrawsTheFarmLineAndNoChrome() {
        runBlocking { withTimeout(TIMEOUT) { PlayerRecord.progressPlayerId(coop.addPlayer(farm, "Sam").id, farm) } }
        showShell(withCoop = true)
        openRoot()
        waitFor("no switcher on the co-op root") { switcherShown() }
        openTrader()
        assertTrue("no farm line", exists(hasContentDescription("${IslandTraderModel.SCREEN_NAME}, Home Farm") and isHeading()))
        assertTrue("a switcher", !switcherShown())
        assertTrue("a Shared badge", !badgeShown())
        assertTrue(
            "a Report button",
            !exists(hasContentDescription(StardewReportButtonMetric.LABEL)) && !exists(StardewReportButtonMetric.TEST_TAG),
        )
        assertTrue("a Sort & filter", !exists(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true)))
        assertEquals("only the \"I have\" field takes text", 1, compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val HOST = "island_trader_host_"

        /** iOS's 44 pt target, the laid-out size. */
        const val IOS_TARGET = 44f

        /** iOS's 44 pt, asserted at the Android minimum touch target. */
        const val ANDROID_TARGET = 48f
    }
}
