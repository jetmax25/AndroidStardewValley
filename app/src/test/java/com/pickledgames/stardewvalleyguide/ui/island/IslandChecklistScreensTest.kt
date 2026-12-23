package com.pickledgames.stardewvalleyguide.ui.island

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.FieldOfficeModel
import com.pickledgames.stardewvalleyguide.island.FieldOfficeSlotRow
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandFixtures
import com.pickledgames.stardewvalleyguide.island.IslandSnapshot
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.JournalScrapRow
import com.pickledgames.stardewvalleyguide.island.JournalScrapsModel
import com.pickledgames.stardewvalleyguide.island.ParrotUnlocksModel
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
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
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-587: the Parrot unlocks, Field Office and Journal Scraps pages as drawn. Ports by name iOS
 * `IslandScreenTests.swift:172, 204, 219, 292, 424, 471, 489, 516` and, in halves, `IslandWiringTests.swift:132, 156`
 * (`Packages/AppShell/Tests/AppShellTests/`) at `034ccf35`; the trader's halves are ASV-588's.
 *
 * The screen cases host one page alone over ASV-580's fixture tables ([IslandFixtures], fixture total 106), as iOS hosts
 * each list over its `IslandTestBed`; the routing and wiring cases run the shell ([StardewShell]) over the bundled
 * tables (11 unlocks, 4 collections, 11 scraps) and assert every push with [ShellNavigator.currentRoute]. iOS's 44 pt
 * targets are asserted at 48 dp, the Android minimum touch target.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class IslandChecklistScreensTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("island-checklist-screens-test", Context.MODE_PRIVATE)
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

    /** A row's one TalkBack stop activated (its box is the row's only touch target). */
    private fun tick(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun list() = compose.onNodeWithTag(IslandPageTags.LIST)

    private fun scrollTo(tag: String) {
        list().performScrollToNode(hasTestTag(tag))
        compose.waitForIdle()
    }

    private fun top(matcher: SemanticsMatcher): Float = compose.onNode(matcher).fetchSemanticsNode().positionInRoot.y

    private fun field() = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(IslandPageTags.LIST)))

    private fun fieldText(): String = field().fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun plank(title: String) = hasContentDescription(title) and isHeading()

    private fun completed(domain: String, playerId: String = ProgressScope.HOST): Set<String> =
        runBlocking { withTimeout(TIMEOUT) { store.completedIds(farm, domain, playerId).first() } }

    private fun setCompleted(domain: String, id: String, playerId: String = ProgressScope.HOST) =
        runBlocking { withTimeout(TIMEOUT) { store.setCompleted(farm, domain, id, true, playerId) } }

    private fun deps(data: GuideData = guideData) = ExploreDependencies(
        guideData = data,
        farmStore = store,
        push = {},
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
    )

    // A page, hosted alone over the fixture tables (iOS `IslandScreenTests`' `IslandTestBed`)

    private fun fixtureSource() = IslandSource(
        IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get,
    )

    private lateinit var source: IslandSource

    /** Hosts [page] over a fixture source and waits for [ready]. */
    private fun showFixture(ready: String, page: @Composable (IslandSource, ExploreDependencies) -> Unit) {
        source = fixtureSource()
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { page(source, deps) }
            }
        }
        waitFor("the page did not load") { exists(ready) }
    }

    private fun showParrot(onModelBuilt: (ParrotUnlocksModel) -> Unit = {}) =
        showFixture(ISLAND_COUNTER_TAG) { s, d -> ParrotUnlocksScreen(s, d, onModelBuilt = onModelBuilt) }

    private fun showOffice(onModelBuilt: (FieldOfficeModel) -> Unit = {}) =
        showFixture(FIELD_OFFICE_REWARDS_TAG) { s, d -> FieldOfficeScreen(s, d, onModelBuilt = onModelBuilt) }

    private fun showScraps(onModelBuilt: (JournalScrapsModel) -> Unit = {}) =
        showFixture(journalScrapTag("scrap-1")) { s, d -> JournalScrapsScreen(s, d, onModelBuilt = onModelBuilt) }

    /** The model's rows over nothing found, for the views a test hosts apart from a page. */
    private val nothingFound by lazy {
        IslandSnapshot(
            farmId = farm, context = FarmContext.NEW_FARM_DEFAULT, playerId = ProgressScope.HOST,
            walnuts = emptySet(), parrotUnlocks = emptySet(), fieldOffice = emptySet(), journalScraps = emptySet(),
        )
    }

    private fun slotRows(): List<FieldOfficeSlotRow> =
        FieldOfficeModel.state(fixtureSource(), emptySet(), ListDisplayOptions(), "").rows

    // Parrot unlocks

    /**
     * iOS `testTheRenderedParrotUnlocksComposesThePinAndItsRowsAct`: the field "Search unlocks" and no pills, the counter
     * card, "Next" over the pinned unlock over "Unlocks" over the rest; activating a row ticks its box and it reads
     * "Bought".
     */
    @Test
    fun theRenderedParrotUnlocksComposesThePinAndItsRowsAct() {
        showParrot()
        compose.onNode(hasText(ParrotUnlocksModel.PLACEHOLDER) and hasAnyAncestor(hasTestTag(IslandPageTags.LIST))).assertExists()
        field().assertExists()
        assertTrue("Group by pills were drawn", !exists(hasContentDescription(WalnutTrackerModel.GROUP_SECTION_TITLE)))
        assertTrue("no counter", exists(hasText("Found 0 of 106 walnuts") and hasAnyAncestor(hasTestTag(ISLAND_COUNTER_TAG))))
        val north = parrotUnlockTag("north")
        assertEquals("Island North, Island East · 1 walnut · Needs 1 more walnut", described(north))
        assertEquals("Island West, Island South · 10 walnuts · Needs 10 more walnuts", described(parrotUnlockTag("west")))
        val next = top(plank("Next"))
        val pinned = top(hasTestTag(north))
        val rest = top(plank("Unlocks"))
        assertTrue("the pin is not under \"Next\"", next < pinned)
        assertTrue("the next unlock is not pinned above the rest", pinned < rest)
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actionNames(north))
        assertEquals(StardewComponentStrings.NOT_DONE, stateOf(north))
        tick(north)
        waitFor("the box did not reach the store") { "north" in completed(IslandDomains.PARROT_UNLOCKS) }
        waitFor("the row did not read Bought") { described(north) == "Island North, Island East · 1 walnut · Bought" }
        assertEquals(StardewComponentStrings.DONE, stateOf(north))
        assertTrue(described(parrotUnlockTag("west"))!!.startsWith("Island West,"))
    }

    /** iOS `testAffordableNowIsDrawnOnlyWhenAffordable`: drawn on the row when the farm can afford it, absent below. */
    @Test
    fun affordableNowIsDrawnOnlyWhenAffordable() {
        showParrot()
        runBlocking { withTimeout(TIMEOUT) { source.toggle(IslandDomains.WALNUTS, "shrine") } }  // 3 found
        waitFor("the counter did not follow") { shows("Found 3 of 106 walnuts") }
        val labels = listOf("north", "west", "farmhouse").map { described(parrotUnlockTag(it)) }
        assertEquals("Island North, Island East · 1 walnut · Affordable now", labels[0])
        assertEquals("Island West, Island South · 10 walnuts · Needs 7 more walnuts", labels[1])
        assertEquals(1, labels.count { it!!.endsWith("Affordable now") })
    }

    /**
     * iOS `testTheFieldOfficeHintIsDrawnOnTheWalnutCounterOnly`, the Parrot unlocks' half (the walnut counter's is
     * ASV-586's): the hint line is never on the unlocks' counter, even once a Field Office reward is earned.
     */
    @Test
    fun theFieldOfficeHintIsDrawnOnTheWalnutCounterOnly() {
        showParrot()
        setCompleted(IslandDomains.FIELD_OFFICE, "bat.(O)827")
        waitFor("the source did not read the reward") { source.snapshots.value?.fieldOffice?.contains("bat.(O)827") == true }
        compose.waitForIdle()
        assertTrue("the counter is not drawn", exists(ISLAND_COUNTER_TAG))
        assertTrue(
            "the Field Office hint is on the unlocks' counter",
            !exists(hasText("Field Office rewards", substring = true)) &&
                !exists(hasContentDescription("Field Office rewards", substring = true)),
        )
    }

    /**
     * The parrot half of iOS `testTheChipsBoxesAndRowsAre44PointTargets` (the walnut half is ASV-585's): a parrot unlock
     * row is laid out at least 44 dp each way and touches at least 48 dp each way.
     */
    @Test
    fun theChipsBoxesAndRowsAre44PointTargets() {
        val row = ParrotUnlocksModel.state(IslandFixtures.tables, nothingFound, ListDisplayOptions(), "").shownRows[0]
        hostViews(listOf { ParrotUnlockRowView(row, toggle = {}) })
        assertTargets(parrotUnlockTag(row.id))
    }

    // Field Office

    /**
     * iOS `testTheRenderedFieldOfficeComposesEveryPartAndItsRowsAct`: "Search fossils", the rewards card, a plank per
     * collection with its progress, the slots as one stop each with "Mark done" and "Open <item>"; ticking both slots of
     * Large Animal marks its reward earned; a search matching nothing draws the no-matches row, whose tap clears it.
     */
    @Test
    fun theRenderedFieldOfficeComposesEveryPartAndItsRowsAct() {
        showOffice()
        compose.onNode(hasText(FieldOfficeModel.PLACEHOLDER) and hasAnyAncestor(hasTestTag(IslandPageTags.LIST))).assertExists()
        assertTrue("Group by pills were drawn", !exists(hasContentDescription(WalnutTrackerModel.GROUP_SECTION_TITLE)))
        for (text in listOf(
            "Earned 0 of 7 walnuts", "Large Animal: 6 walnuts · 0 of 2 donated", "Bat: 1 walnut · 0 of 1 donated",
            "Large Animal, 0 of 2", "Bat, 0 of 1",
        )) {
            assertTrue("no $text", shows(text))
        }
        assertTrue("the rewards card is not tagged", exists(FIELD_OFFICE_REWARDS_TAG))
        val leg = fieldOfficeSlotTag("large.(O)823")
        assertEquals("Fossilized Leg, 2 to donate", described(leg))
        assertEquals(StardewComponentStrings.NOT_DONE, stateOf(leg))
        assertEquals(listOf(StardewComponentStrings.MARK_DONE, "Open Fossilized Leg"), actionNames(leg))
        performAction(leg, "Open Fossilized Leg")
        assertEquals(listOf(IslandFixtures.LEG), opened)
        // Activating the slots ticks them; both done marks the reward earned on the card.
        tick(leg)
        tick(fieldOfficeSlotTag("large.(O)824"))
        waitFor("the slots did not reach the store") { completed(IslandDomains.FIELD_OFFICE) == setOf("large.(O)823", "large.(O)824") }
        waitFor("the reward was not earned") { shows("Large Animal: 6 walnuts · Earned") }
        assertTrue(shows("Earned 6 of 7 walnuts"))
        assertEquals(StardewComponentStrings.DONE, stateOf(fieldOfficeSlotTag("large.(O)824")))
        field().performTextInput("zzz")
        waitFor("no no-matches row") { exists(hasText(ListEmptyState.NoMatches.message)) }
        compose.onNode(hasText(ListEmptyState.NoMatches.message) and hasClickAction()).performClick()
        waitFor("the search was not cleared") { fieldText() == "" }
    }

    /**
     * iOS `testASlotDrawsItsChipAndOnlyAQuantityAboveOne`: a slot draws its chip (a button that acts) and, only when it
     * asks for more than one, its quantity; the slot row is one stop.
     */
    @Test
    fun aSlotDrawsItsChipAndOnlyAQuantityAboveOne() {
        val rows = slotRows()
        var opens = 0
        hostViews(
            listOf(
                { FieldOfficeSlotControls(rows[1], open = { opens++ }) },
                { FieldOfficeSlotControls(rows[0], open = {}) },
                { FieldOfficeSlotRowView(rows[1], toggle = {}, open = {}) },
            ),
        )
        val leg = elements(0)
        assertEquals(listOf("Fossilized Leg", "×2"), leg.map { it.label() })
        assertEquals(Role.Button, leg[0].config.getOrNull(SemanticsProperties.Role))
        assertTrue(leg[0].config[SemanticsActions.OnClick].action?.invoke() ?: false)
        assertEquals(1, opens)
        assertEquals(listOf("Fossilized Ribs"), elements(1).map { it.label() })
        assertEquals("the slot row is not one stop", 1, elements(2).size)
    }

    // Journal Scraps

    /**
     * iOS `testTheRenderedJournalScrapsComposesItsRowsAndTheyAct`: "Search scraps", the scraps numbered in order,
     * each one stop with "Mark done"; activating one ticks its box and it reads Done.
     */
    @Test
    fun theRenderedJournalScrapsComposesItsRowsAndTheyAct() {
        showScraps()
        compose.onNode(hasText(JournalScrapsModel.PLACEHOLDER) and hasAnyAncestor(hasTestTag(IslandPageTags.LIST))).assertExists()
        val one = journalScrapTag("scrap-1")
        val ten = journalScrapTag("scrap-10")
        assertTrue(described(one)!!.startsWith("Journal Scrap 1, Opening entry"))
        assertTrue(described(ten)!!.startsWith("Journal Scrap 10, Beach rocks"))
        assertTrue("the scraps are not in number order", top(hasTestTag(one)) < top(hasTestTag(ten)))
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actionNames(ten))
        assertEquals(StardewComponentStrings.NOT_DONE, stateOf(ten))
        tick(ten)
        waitFor("the box did not reach the store") { completed(IslandDomains.JOURNAL_SCRAPS) == setOf("scrap-10") }
        waitFor("the row did not read Done") { stateOf(ten) == StardewComponentStrings.DONE }
    }

    /**
     * The slot and scrap half of iOS `testTheNewRowsAndControlsAre44PointTargets` (the trader's is ASV-588's): a slot row
     * and a scrap row are laid out at least 44 dp each way and touch at least 48 dp each way.
     */
    @Test
    fun theNewRowsAndControlsAre44PointTargets() {
        val slot = slotRows()[0]
        val scrap = JournalScrapRow(id = "s", number = 1, location = "x", isFound = false)
        hostViews(listOf({ FieldOfficeSlotRowView(slot, toggle = {}, open = {}) }, { JournalScrapRowView(scrap, toggle = {}) }))
        assertTargets(fieldOfficeSlotTag(slot.id))
        assertTargets(journalScrapTag("s"))
    }

    // Hosting the views apart from a page (WalnutRowTest's pattern)

    private fun hostViews(views: List<@Composable () -> Unit>) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    views.forEachIndexed { index, view ->
                        androidx.compose.foundation.layout.Box(Modifier.width(400.dp).testTag("$HOST$index")) { view() }
                    }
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

    /** One of the three pages, as the root's header row pushes it. */
    private enum class Page(
        val destination: WalnutTrackerModel.Destination,
        val title: String,
        val route: String,
        /** A row the bundled tables hold and the page draws first. */
        val row: String,
        val domain: String,
        val rowId: String,
    ) {
        PARROT(
            WalnutTrackerModel.Destination.PARROT_UNLOCKS, "Parrot unlocks", "tab/Explore/island/parrotUnlocks",
            parrotUnlockTag("islandNorth"), IslandDomains.PARROT_UNLOCKS, "islandNorth",
        ),
        OFFICE(
            WalnutTrackerModel.Destination.FIELD_OFFICE, "Field Office", "tab/Explore/island/fieldOffice",
            fieldOfficeSlotTag("bat.(O)827"), IslandDomains.FIELD_OFFICE, "bat.(O)827",
        ),
        SCRAPS(
            WalnutTrackerModel.Destination.JOURNAL_SCRAPS, "Journal Scraps", "tab/Explore/island/journalScraps",
            journalScrapTag("scrap-1"), IslandDomains.JOURNAL_SCRAPS, "scrap-1",
        ),
    }

    /** Pushes [page] from the root, as a tap on its header row does, and waits for its first row. */
    private fun openPage(page: Page) {
        waitFor("${page.title}'s header row is not drawn") { exists(IslandRootTags.browse(page.destination)) }
        compose.onNodeWithTag(IslandRootTags.browse(page.destination)).performClick()
        assertEquals(page.route, route())
        waitForBar(page.title)
        waitFor("${page.title} did not load") { exists(page.row) }
    }

    /**
     * The slot and scrap half of iOS `testTheSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot` (the trader's is
     * ASV-588's): ticking `bat.(O)827` writes the slot (a check-off on iOS, so a completion flag, sprint-7a LANES rule
     * 17) and the card reads "Bat: 1 walnut · Earned"; ticking `scrap-10` writes `journalScraps`; neither writes a
     * walnut or an unlock.
     */
    @Test
    fun theSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot() {
        showShell()
        openRoot()
        openPage(Page.OFFICE)
        tick(fieldOfficeSlotTag("bat.(O)827"))
        waitFor("the slot did not reach the real store") { completed(IslandDomains.FIELD_OFFICE) == setOf("bat.(O)827") }
        waitFor("the reward was not earned") { shows("Bat: 1 walnut · Earned") }
        back()
        openPage(Page.SCRAPS)
        scrollTo(journalScrapTag("scrap-10"))
        tick(journalScrapTag("scrap-10"))
        waitFor("the scrap did not reach the real store") { completed(IslandDomains.JOURNAL_SCRAPS) == setOf("scrap-10") }
        assertEquals(emptySet<String>(), completed(IslandDomains.WALNUTS))
        assertEquals(emptySet<String>(), completed(IslandDomains.PARROT_UNLOCKS))
    }

    /**
     * The slot half of iOS `testTraderAndSlotChipsOpenTheSharedItemDetail` (the trader's is ASV-588's): the
     * `snake.(O)826` slot is named by the item graph, "Snake Vertebrae"; its chip, and its "Open Snake Vertebrae"
     * action, open the shared item detail on the same tab, `tab/Explore/item/(O)826`.
     */
    @Test
    fun traderAndSlotChipsOpenTheSharedItemDetail() {
        showShell()
        openRoot()
        openPage(Page.OFFICE)
        val slot = fieldOfficeSlotTag("snake.(O)826")
        scrollTo(slot)
        assertEquals("Snake Vertebrae, 2 to donate", described(slot))
        compose.onNode(
            hasAnyDescendant(hasText("Snake Vertebrae")) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and hasAnyAncestor(hasTestTag(slot)),
            useUnmergedTree = true,
        ).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("the chip opened no item (route ${route()})") { route() == "tab/Explore/item/(O)826" }
        back()
        assertEquals(Page.OFFICE.route, route())
        scrollTo(slot)
        performAction(slot, "Open Snake Vertebrae")
        assertEquals("tab/Explore/item/(O)826", route())
    }

    /** A12 (iOS reloads in place): ticking a row keeps the page open, on each of the three. */
    @Test
    fun aTickKeepsThePageOpen() {
        showShell()
        openRoot()
        for (page in Page.entries) {
            openPage(page)
            tick(page.row)
            waitFor("${page.title}: the box did not reach the store") { page.rowId in completed(page.domain) }
            assertEquals(page.title, page.route, route())
            assertTrue("${page.title} lost its bar", barIs(page.title))
            waitFor("${page.title}: the row did not read Done") { stateOf(page.row) == StardewComponentStrings.DONE }
            back()
            assertEquals("tab/Explore/island", route())
        }
    }

    // A20 and rule 15: the pages carry the farm line and no chrome; the player is the one chosen on the root

    private fun switcherShown() = compose.onAllNodes(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true)
        .fetchSemanticsNodes().isNotEmpty()

    private fun badgeShown() = compose.onAllNodes(hasTestTag(StardewSharedBadgeMetric.TEST_TAG), useUnmergedTree = true)
        .fetchSemanticsNodes().isNotEmpty()

    /** Views [progressId]'s player on this device, as the switcher does, and waits until the farm's flow has it. */
    private fun view(progressId: String) = runBlocking {
        withTimeout(TIMEOUT) {
            val record = coop.players(farm).first().single { PlayerRecord.progressPlayerId(it.id, farm) == progressId }
            coop.setViewedPlayer(farm, record.id)
            coop.viewedPlayer(farm).first { it == progressId }
        }
    }

    private fun addSam(): String =
        runBlocking { withTimeout(TIMEOUT) { PlayerRecord.progressPlayerId(coop.addPlayer(farm, "Sam").id, farm) } }

    /**
     * On a co-op farm the three pushed pages' bars carry the farm line and neither the switcher nor the Shared badge
     * (the root draws the switcher: iOS mounts co-op chrome on the root only); no Report button either. With Sam chosen
     * on the root, a scrap ticked on the pushed page is Sam's row and the host's reads unticked.
     */
    @Test
    fun aPushedPageDrawsTheFarmLineAndNoSwitcher() {
        val sam = addSam()
        showShell(withCoop = true)
        openRoot()
        waitFor("no switcher on the co-op root") { switcherShown() }
        view(sam)
        waitFor("the root did not follow the switch") { shows("Journal Scraps, 0 of 11 found") }
        for (page in Page.entries) {
            openPage(page)
            assertTrue("${page.title}: no farm line", exists(hasContentDescription("${page.title}, Home Farm") and isHeading()))
            assertTrue("${page.title}: a switcher", !switcherShown())
            assertTrue("${page.title}: a Shared badge", !badgeShown())
            assertTrue(
                "${page.title}: a Report button",
                !exists(hasContentDescription(StardewReportButtonMetric.LABEL)) && !exists(StardewReportButtonMetric.TEST_TAG),
            )
            if (page == Page.SCRAPS) {
                tick(page.row)
                waitFor("the scrap did not reach the store") { completed(IslandDomains.JOURNAL_SCRAPS, sam) == setOf("scrap-1") }
                assertEquals("the scrap was the host's", emptySet<String>(), completed(IslandDomains.JOURNAL_SCRAPS))
                waitFor("the scrap did not read Done") { stateOf(page.row) == StardewComponentStrings.DONE }
            }
            back()
        }
        // The host's own row on the same page reads unticked.
        view(ProgressScope.HOST)
        waitFor("the root did not follow the switch back") { shows("Journal Scraps, 0 of 11 found") }
        openPage(Page.SCRAPS)
        assertEquals(StardewComponentStrings.NOT_DONE, stateOf(Page.SCRAPS.row))
    }

    /**
     * A20, on the screen: switch to the farmhand, tick a scrap, switch back, the host's row is unticked; the farmhand's
     * stays ticked when the farmhand is viewed again.
     */
    @Test
    fun aScrapTickedOnAFarmhandStaysTheFarmhands() {
        val sam = addSam()
        showShell(withCoop = true)
        openRoot()
        view(sam)
        waitFor("the root did not follow the switch") { shows("Journal Scraps, 0 of 11 found") }
        openPage(Page.SCRAPS)
        tick(Page.SCRAPS.row)
        waitFor("the scrap did not reach Sam's row") { completed(IslandDomains.JOURNAL_SCRAPS, sam) == setOf("scrap-1") }
        back()
        view(ProgressScope.HOST)
        waitFor("the root did not read the host's rows") { shows("Journal Scraps, 0 of 11 found") }
        openPage(Page.SCRAPS)
        assertEquals("the host's row read the farmhand's tick", StardewComponentStrings.NOT_DONE, stateOf(Page.SCRAPS.row))
        assertEquals(emptySet<String>(), completed(IslandDomains.JOURNAL_SCRAPS))
        back()
        view(sam)
        waitFor("the root did not read Sam's rows") { shows("Journal Scraps, 1 of 11 found") }
        openPage(Page.SCRAPS)
        assertEquals(StardewComponentStrings.DONE, stateOf(Page.SCRAPS.row))
    }

    // Beyond iOS's cases: loading, failure, the saved choices and the menu

    /** LANES rule 6: while the source loads each page draws its header alone, never a counter, plank or row. */
    @Test
    fun aPageDrawsOnlyItsHeaderWhileTheSourceLoads() {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    Column {
                        androidx.compose.foundation.layout.Box(Modifier.testTag("${HOST}0")) { ParrotUnlocksScreen(null, deps) }
                    }
                }
            }
        }
        compose.waitForIdle()
        assertTrue("no header", exists(hasText(ParrotUnlocksModel.PLACEHOLDER)))
        assertTrue("a counter while loading", !exists(ISLAND_COUNTER_TAG))
        assertTrue("a row while loading", !exists(parrotUnlockTag("north")))
        assertTrue("no bar", barIs(ParrotUnlocksModel.SCREEN_NAME))
    }

    /** Island tables that fail to load draw the failure row under each page's bar, never the list (ASV-537, 13.4.3). */
    @Test
    fun aSourceThatFailsToLoadDrawsTheFailureRowOnTheParrotUnlocks() = failureRow { ParrotUnlocksScreen(it, ShellTab.Explore) }

    @Test
    fun aSourceThatFailsToLoadDrawsTheFailureRowOnTheFieldOffice() = failureRow { FieldOfficeScreen(it, ShellTab.Explore) }

    @Test
    fun aSourceThatFailsToLoadDrawsTheFailureRowOnTheJournalScraps() = failureRow { JournalScrapsScreen(it, ShellTab.Explore) }

    private fun failureRow(page: @Composable (ExploreDependencies) -> Unit) {
        val broken = GuideData(GuideDataSource { path -> throw IOException("unreadable: $path") })
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps(broken)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { page(deps) }
            }
        }
        waitFor("no failure row") { exists(IslandRootTags.LOAD_FAILED) }
        assertEquals(IslandRootStrings.LOAD_FAILED, described(IslandRootTags.LOAD_FAILED))
        assertTrue("a list was drawn under the failure row", !exists(IslandPageTags.LIST))
        assertTrue("a counter was drawn", !exists(ISLAND_COUNTER_TAG))
    }

    /** Each time a page comes into view it re-reads its saved choices (iOS `viewWillAppear` → `menu.reload()`). */
    @Test
    fun theParrotUnlocksRereadItsSavedChoicesWhenItResumes() {
        var model: ParrotUnlocksModel? = null
        showParrot { model = it }
        rereads(ParrotUnlocksModel.LIST_ID) { model!!.menu.options.value.sort }
    }

    @Test
    fun theFieldOfficeRereadsItsSavedChoicesWhenItResumes() {
        var model: FieldOfficeModel? = null
        showOffice { model = it }
        rereads(FieldOfficeModel.LIST_ID) { model!!.menu.options.value.sort }
    }

    @Test
    fun theJournalScrapsRereadItsSavedChoicesWhenItResumes() {
        var model: JournalScrapsModel? = null
        showScraps { model = it }
        rereads(JournalScrapsModel.LIST_ID) { model!!.menu.options.value.sort }
    }

    private fun rereads(listId: String, sort: () -> ListSort) {
        val scenario = compose.activityRule.scenario
        assertEquals(ListSort.IN_GAME, sort())
        scenario.moveToState(Lifecycle.State.STARTED)
        ListDisplayOptionsStore(listPreferences).save(ListDisplayOptions(sort = ListSort.ALPHABETICAL), listId)
        compose.waitForIdle()
        assertEquals("a covered page read the store", ListSort.IN_GAME, sort())
        scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("the page did not re-read its saved sort") { sort() == ListSort.ALPHABETICAL }
    }

    /** "Sort & filter" opens the sheet, and the search narrows the list (the page's own field, A13). */
    @Test
    fun sortAndFilterOpensTheSheetAndTheSearchNarrowsTheScraps() {
        showScraps()
        field().performTextInput("beach")
        waitFor("the search did not narrow the list") { !exists(journalScrapTag("scrap-1")) && exists(journalScrapTag("scrap-10")) }
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true) and hasClickAction()).performClick()
        waitFor("Sort & filter opened no sheet") { exists(StardewFilterSheetMetric.TEST_TAG) }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val HOST = "island_checklist_host_"

        /** iOS's 44 pt target, the laid-out size. */
        const val IOS_TARGET = 44f

        /** iOS's 44 pt, asserted at the Android minimum touch target. */
        const val ANDROID_TARGET = 48f
    }
}
