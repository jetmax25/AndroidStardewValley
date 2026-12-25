package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.MinePrepCategory
import com.pickledgames.stardewvalleyguide.caveguide.MinePrepKind
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.caveguide.MinesPrepChecklist
import com.pickledgames.stardewvalleyguide.caveguide.MinesPrepSnapshot
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.PrepChecklistModel
import com.pickledgames.stardewvalleyguide.caveguide.ResourceFinderModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.MonsterDrop
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.useTouchMode
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.pickledgames.stardewvalleyguide.ui.design.tapOutsideTheDialog
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused

/**
 * ASV-571: the resource finder and the prep checklist screens over [MinesFixtures] (and the bundled tables where a
 * figure is the shipped content's). Ports by name iOS `MinesFinderPrepScreenTests.swift` (at `034ccf35`) `:379`
 * `testAPrepRowIsOneElementWithItsNamedActions`, `:411` `testAChipAndTheRemoveButtonAre44PointTargets` and `:424`
 * `testThePrepViewsListIsItsPlaceholderMenuAndRows`; `MinesScreenTests.swift:495`
 * `testTheMinesHomeAndTheResourceFinderBarsCarryTheFarmLine` and `:522` `testAtTheLargestTextSizeAFinderChipRowFitsTheScreen`;
 * and the write half of `CaveGuideWiringTests.swift:174` `testAPrepBoxIsACheckOffAndRemovingALineIsNot` as
 * [addResetAndRemoveWriteTheStore] (its ad-hook counts are not counted here). iOS has no `ReportableScreen`
 * for either screen ([neitherScreenHasAReportButton]). The loading state (LANES rule 6), the openers cleared when a
 * screen leaves (A22), the saved choices taken on resume, the saved field and pick, whitespace-only searches and the
 * Dangerous mode a switch elsewhere changes are Android's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class FinderAndPrepScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("finder-prep-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private var farm = 0L

    /** What the hosted screens asked to push and to open. */
    private val pushed = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    private val finderModels = mutableListOf<ResourceFinderModel>()
    private val prepModels = mutableListOf<PrepChecklistModel>()

    /** Runs as each model is built: see [holdRoomOnceBuilt]. */
    private var onBuilt: () -> Unit = {}

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Pelican", FarmType.Standard))
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, farm).commit()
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

    private fun deps() = ExploreDependencies(
        guideData = guideData,
        farmStore = store,
        push = { pushed += it },
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
    )

    /** The fixture tables with items named for the finder and prep (iOS `MinesFinderPrepScreenTests.names`/`monsters`/`prep`). */
    private fun tables(): CaveGuideTables {
        val base = MinesFixtures.tables(MinesFixtures.NAMES + EXTRA_NAMES)
        return base.copy(
            mines = base.mines.copy(prep = PREP),
            // Slime drops from the normal frozen monster (20%) and, in Dangerous mode, from the dangerous earth one (50%).
            monsters = MinesFixtures.MONSTERS.map {
                when (it.id) {
                    "normal-frozen" -> it.copy(drops = listOf(MonsterDrop(itemId = SLIME, chancePercent = 20.0)))
                    "dangerous-earth" -> it.copy(drops = listOf(MonsterDrop(itemId = SLIME, chancePercent = 50.0)))
                    else -> it
                }
            },
        )
    }

    private fun hostFinder(tables: CaveGuideTables? = tables(), tester: StateRestorationTester? = null) {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    ResourceFinderScreen(tables, deps, ShellTab.Explore, onModelBuilt = { finderModels += it })
                }
            }
        }
        if (tester != null) tester.setContent(content) else compose.setContent(content)
    }

    private fun hostPrep(tables: CaveGuideTables? = tables(), tester: StateRestorationTester? = null) {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { PrepChecklistScreen(tables, deps, onModelBuilt = { prepModels += it; onBuilt() }) }
            }
        }
        if (tester != null) tester.setContent(content) else compose.setContent(content)
    }

    /** Both screens, shown while [visible] holds. */
    private fun hostBoth(visible: MutableState<Boolean>) {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        val tables = tables()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    if (visible.value) {
                        Column {
                            ResourceFinderScreen(tables, deps, ShellTab.Explore, Modifier.weight(1f), onModelBuilt = { finderModels += it })
                            PrepChecklistScreen(tables, deps, Modifier.weight(1f), onModelBuilt = { prepModels += it })
                        }
                    }
                }
            }
        }
    }

    private fun field(placeholder: String) = compose.onNode(hasSetTextAction() and hasContentDescription(placeholder))

    private fun fieldText(placeholder: String): String =
        field(placeholder).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun saved(listId: String) = ListDisplayOptionsStore(listPreferences).options(listId)

    private fun description(tag: String): String = compose.onNodeWithTag(tag).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

    private fun textOf(tag: String): String = compose.onNodeWithTag(tag).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()

    private fun actionNames(tag: String): List<String> = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun runAction(tag: String, name: String) {
        val action = compose.onNodeWithTag(tag).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().first { it.label == name }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
    }

    private fun prep(): MinesPrepSnapshot =
        runBlocking { withTimeout(TIMEOUT) { MinesPrepChecklist(store, farm, PREP).observe().first() } }

    /** Adds [line] through the screen's "Add an item" alert. */
    private fun addThroughTheAlert(line: String) {
        compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
        waitFor("the alert did not open") { exists(PrepChecklistTags.PROMPT_FIELD) }
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_FIELD).performTextInput(line)
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_ADD).performClick()
        waitFor("the alert did not close") { !exists(PrepChecklistTags.PROMPT) }
    }

    /** Taps the node tagged [tag] once it is drawn (a list redraws a moment after the write that changed it). */
    private fun tap(tag: String) {
        waitFor("no node $tag to tap") { exists(tag) }
        compose.onNodeWithTag(tag).performClick()
    }

    private fun typeInFinder(text: String) {
        field(ResourceFinderModel.PLACEHOLDER).performTextReplacement(text)
        compose.waitForIdle()
    }

    // The prep checklist: rows and actions

    /**
     * iOS `testAPrepRowIsOneElementWithItsNamedActions`: a custom "Torch" row is one merged node whose custom actions are
     * the box's "Mark done" and "Remove Torch" (running it removes the line); its remove button takes a touch but is no
     * node of its own for TalkBack. The suggested "Bread" row has only the box's action. (Voice Control's input labels are
     * not ported: no Android API.)
     */
    @Test
    fun aPrepRowIsOneElementWithItsNamedActions() {
        hostPrep()
        waitFor("no prep rows") { exists(PrepChecklistTags.ADD) }
        addThroughTheAlert("Torch")
        val torch = PrepChecklistTags.row("custom.Torch")
        waitFor("no Torch row") { exists(torch) }
        assertEquals(listOf("Remove Torch"), prepModels.single().state.value.sections.last().rows.single().extraActionNames)

        assertEquals(1, compose.onAllNodes(hasContentDescription("Torch", substring = true)).fetchSemanticsNodes().size)
        assertEquals(listOf("Mark done", "Remove Torch"), actionNames(torch).sorted())
        val remove = compose.onNodeWithTag(PrepChecklistTags.remove("custom.Torch")).fetchSemanticsNode().config
        assertFalse("the remove button is a node of its own for TalkBack", SemanticsActions.OnClick in remove)
        assertNull(remove.getOrNull(SemanticsProperties.ContentDescription))

        val bread = PrepChecklistTags.row("item.(O)1")
        waitFor("no Bread row") { exists(bread) }
        assertEquals(listOf("Mark done"), actionNames(bread))

        runAction(torch, "Remove Torch")
        waitFor("the custom action did not remove the line") { prep().customItems.isEmpty() }
        waitFor("the row stayed after its line was removed") { !exists(torch) }
    }

    /** Conformance row 1: the chip and the remove button are at least 44 dp each way. */
    @Test
    fun aChipAndTheRemoveButtonAre44dpTargets() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    FinderChip("Gold Ore", {}, Modifier.testTag("chip"))
                    PrepRemoveButton({}, Modifier.testTag("remove"))
                }
            }
        }
        for (tag in listOf("chip", "remove")) {
            compose.onNodeWithTag(tag).assertWidthIsAtLeast(44.dp)
            compose.onNodeWithTag(tag).assertHeightIsAtLeast(44.dp)
        }
    }

    /**
     * iOS `testThePrepViewsListIsItsPlaceholderMenuAndRows`: the list's placeholder "Search prep items", the model's own
     * menu (the sheet's choice writes to it), **Reset** and every shown row, a purpose line for each category, and the
     * sections in the model's order with "Your items" and its "Add an item" row last.
     */
    @Test
    fun thePrepListIsItsPlaceholderMenuAndRows() {
        hostPrep()
        waitFor("no Reset") { exists(PrepChecklistTags.RESET) }
        field(PrepChecklistModel.PLACEHOLDER).assertExists()
        assertEquals("Search prep items", PrepChecklistModel.PLACEHOLDER)
        val model = prepModels.single()
        assertEquals(listOf("Bread", "Cherry Bomb", "Salad"), model.state.value.shownTitles.sorted())
        assertTrue(shows("Reset"))
        for (title in model.state.value.shownTitles) {
            val tag = PrepChecklistTags.row(model.state.value.sections.flatMap { it.rows }.first { it.title == title }.id)
            assertTrue("no $title: ${description(tag)}", description(tag).startsWith(title))
        }
        assertEquals(listOf("Food", "Bombs", "Your items"), model.state.value.sections.map { it.title })
        assertTrue(shows("Restores energy.") && shows("Clears rocks."))
        assertTrue(shows(PrepChecklistStrings.ADD_AN_ITEM))
        // The sheet's "Hide completed" is the model's own menu: it saves under the list's id and moves the model.
        compose.onNode(hasContentDescription("Sort & filter", substring = true)).performClick()
        waitFor("the sheet did not open") {
            compose.onAllNodes(hasText("Hide completed"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("Hide completed"), useUnmergedTree = true).performClick()
        waitFor("the menu is not the model's") { !model.menu.options.value.showCompleted }
        assertFalse(saved(PrepChecklistModel.LIST_ID).showCompleted)
    }

    /**
     * The write half of iOS `testAPrepBoxIsACheckOffAndRemovingALineIsNot`: adding "Torch" through the alert, ticking it,
     * removing it (its check goes with it), adding and ticking it again, then **Reset**, leaves `custom.Torch` unchecked
     * and the line kept; a ticked suggested item is cleared too.
     */
    @Test
    fun addResetAndRemoveWriteTheStore() {
        hostPrep()
        waitFor("no prep rows") { exists(PrepChecklistTags.ADD) }
        addThroughTheAlert("Torch")
        waitFor("the line was not added") { prep().customItems == listOf("Torch") }
        assertFalse(prep().isCustomChecked("Torch"))
        tap(PrepChecklistTags.row("custom.Torch"))
        waitFor("the box did not write") { prep().isCustomChecked("Torch") }

        tap(PrepChecklistTags.remove("custom.Torch"))
        waitFor("the removal did not write") { prep().customItems.isEmpty() }
        waitFor("the removed line kept its check") { !prep().isCustomChecked("Torch") }
        assertTrue("the removed line's flag is still stored", "custom.Torch" !in prep().checkedIds)

        addThroughTheAlert("Torch")
        waitFor("the line was not added again") { prep().customItems == listOf("Torch") }
        assertFalse("a line added again came back checked", prep().isCustomChecked("Torch"))
        tap(PrepChecklistTags.row("custom.Torch"))
        // A suggested row's tap opens its item; its box is the check-off.
        runAction(PrepChecklistTags.row("item.(O)1"), "Mark done")
        waitFor("the boxes did not write") { prep().isCustomChecked("Torch") && prep().isChecked("(O)1") }

        tap(PrepChecklistTags.RESET)
        waitFor("Reset did not clear the checks") { !prep().isCustomChecked("Torch") && !prep().isChecked("(O)1") }
        assertEquals("Reset dropped the line", listOf("Torch"), prep().customItems)
        assertEquals(emptySet<String>(), prep().checkedIds)
    }

    /** The alert: **Cancel** adds nothing, an empty or duplicate line adds nothing, and the line is trimmed. */
    @Test
    fun theAddAlertTakesATrimmedNewLineOnly() {
        hostPrep()
        waitFor("no prep rows") { exists(PrepChecklistTags.ADD) }
        compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
        waitFor("the alert did not open") { exists(PrepChecklistTags.PROMPT_FIELD) }
        assertTrue("no Item placeholder", shows(PrepChecklistStrings.ITEM))
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_FIELD).performTextInput("Torch")
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_CANCEL).performClick()
        waitFor("Cancel did not close the alert") { !exists(PrepChecklistTags.PROMPT) }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), prep().customItems)

        compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
        waitFor("the alert did not open again") { exists(PrepChecklistTags.PROMPT_FIELD) }
        assertEquals("the alert kept the cancelled text", "", fieldValue(PrepChecklistTags.PROMPT_FIELD))
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_FIELD).performTextInput("   ")
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_ADD).performClick()
        waitFor("Add did not close the alert") { !exists(PrepChecklistTags.PROMPT) }
        compose.waitForIdle()
        assertEquals("a blank line was added", emptyList<String>(), prep().customItems)

        addThroughTheAlert("  Torch ")
        waitFor("the trimmed line was not added") { prep().customItems == listOf("Torch") }
        addThroughTheAlert("Torch")
        // An add asks Room for the farm before it takes the lock, and resumes on the screen's scope, which stops with
        // the test: one still under way then kept the lock (seen in CI). Adds run in the order asked, so once a later
        // line is stored and the lock is free, the duplicate has run too.
        addThroughTheAlert("Rope")
        waitFor("the later line was not added") { "Rope" in prep().customItems }
        waitFor("the last add did not finish") { !MinesPrepChecklist.lockFor(farm).isLocked }
        assertEquals("a duplicate or a blank line was added", listOf("Torch", "Rope"), prep().customItems)
    }

    /** ASV-687 (BACKLOG 15.7, 11.2.1): the alert's field has the focus on open, and a tap outside keeps it open. */
    @Test
    fun theAddAlertFocusesItsFieldAndATapOutsideKeepsIt() {
        useTouchMode()
        hostPrep()
        waitFor("no prep rows") { exists(PrepChecklistTags.ADD) }
        compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
        waitFor("the alert did not open") { exists(PrepChecklistTags.PROMPT_FIELD) }
        compose.waitForIdle()
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_FIELD).assertIsFocused()

        compose.runOnUiThread { tapOutsideTheDialog() }
        compose.waitForIdle()

        assertTrue("a tap outside closed the alert", exists(PrepChecklistTags.PROMPT))
    }

    /** ASV-687: a restore keeps the alert but does not take the focus, and so the keyboard, again. */
    @Test
    fun aRestoredAddAlertDoesNotFocusItsFieldAgain() {
        useTouchMode()
        val restoration = StateRestorationTester(compose)
        hostPrep(tester = restoration)
        waitFor("no prep rows") { exists(PrepChecklistTags.ADD) }
        tap(PrepChecklistTags.ADD)
        waitFor("the alert did not open") { exists(PrepChecklistTags.PROMPT_FIELD) }
        compose.waitForIdle()
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_FIELD).assertIsFocused()

        restoration.emulateSavedInstanceStateRestore()
        waitFor("the alert was lost") { exists(PrepChecklistTags.PROMPT_FIELD) }
        compose.waitForIdle()

        compose.onNodeWithTag(PrepChecklistTags.PROMPT_FIELD).assertIsNotFocused()
    }

    private fun fieldValue(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    /** A suggested row's box checks it and the row opens its item through the host; a custom row's own tap checks it. */
    @Test
    fun aSuggestedRowChecksAndOpensItsItem() {
        hostPrep()
        val bread = PrepChecklistTags.row("item.(O)1")
        waitFor("no Bread row") { exists(bread) }
        compose.onNodeWithTag(bread).performClick()
        waitFor("the row did not open its item") { opened == listOf("(O)1") }
        assertFalse("the row's tap checked it", prep().isChecked("(O)1"))
        runAction(bread, "Mark done")
        waitFor("the box did not check it") { prep().isChecked("(O)1") }
        assertEquals(listOf("(O)1"), opened.toList())
        waitFor("the list did not follow the write") {
            prepModels.single().state.value.sections.flatMap { it.rows }.first { it.title == "Bread" }.isChecked
        }
        assertEquals(emptyList<String>(), pushed.toList())
    }

    /**
     * The search field filters rows by title as `StardewListSearch` does (trimmed, case and accents ignored); a
     * whitespace-only field filters nothing, and the shared no-matches row's tap clears the field.
     */
    @Test
    fun theSearchFiltersRowsAndAWhitespaceOnlyFieldDoesNot() {
        hostPrep()
        waitFor("no prep rows") { exists(PrepChecklistTags.RESET) }
        field(PrepChecklistModel.PLACEHOLDER).performTextInput("  ")
        compose.waitForIdle()
        assertEquals(listOf("Bread", "Cherry Bomb", "Salad"), prepModels.single().state.value.shownTitles.sorted())
        assertTrue("a blank field hid Reset", exists(PrepChecklistTags.RESET))
        assertFalse(shows(ListEmptyState.NoMatches.message))

        field(PrepChecklistModel.PLACEHOLDER).performTextReplacement(" BRÉ ")
        waitFor("the search did not filter") { prepModels.single().state.value.shownTitles == listOf("Bread") }
        assertTrue(exists(PrepChecklistTags.row("item.(O)1")))
        assertFalse(exists(PrepChecklistTags.row("item.(O)2")))

        field(PrepChecklistModel.PLACEHOLDER).performTextReplacement("zzz")
        waitFor("the no-matches row did not show") { shows(ListEmptyState.NoMatches.message) }
        assertFalse("Reset is drawn over the empty state", exists(PrepChecklistTags.RESET))
        compose.onNode(hasText(ListEmptyState.NoMatches.message)).performClick()
        waitFor("the no-matches row did not go") { !shows(ListEmptyState.NoMatches.message) }
        assertEquals("", fieldText(PrepChecklistModel.PLACEHOLDER))
        assertEquals(3, prepModels.single().state.value.shownTitles.size)
    }

    /** With every box checked and "Hide completed" on, the all-done row stands in and its tap shows completed again. */
    @Test
    fun theAllDoneRowShowsCompletedAgain() {
        hostPrep()
        waitFor("no prep rows") { exists(PrepChecklistTags.RESET) }
        val model = prepModels.single()
        for (row in model.state.value.sections.flatMap { it.rows }) runBlocking { withTimeout(TIMEOUT) { model.toggle(row) } }
        compose.runOnIdle { model.menu.update { it.copy(showCompleted = false) } }
        waitFor("the all-done row did not show") { shows(ListEmptyState.AllDone.message) }
        assertEquals(ListEmptyState.AllDone, model.state.value.emptyState)
        compose.onNode(hasText(ListEmptyState.AllDone.message)).performClick()
        waitFor("the all-done row did not go") { !shows(ListEmptyState.AllDone.message) }
        assertTrue("the all-done row did not show completed", saved(PrepChecklistModel.LIST_ID).showCompleted)
        assertEquals(3, model.state.value.shownTitles.size)
    }

    /** While the tables load, only the list's header draws: the field, no Reset, no plank, no row (LANES rule 6). */
    @Test
    fun whileTheTablesLoadOnlyThePrepHeaderDraws() {
        hostPrep(tables = null)
        waitFor("no search field") { exists(hasSetTextAction() and hasContentDescription(PrepChecklistModel.PLACEHOLDER)) }
        assertFalse(exists(PrepChecklistTags.RESET))
        assertFalse(shows("Food"))
        assertFalse(exists(PrepChecklistTags.ADD))
        assertTrue(prepModels.isEmpty())
    }

    // The resource finder

    /**
     * While the field is empty the finder draws the quick chips, the eight of the shipped data in order; a chip picks its
     * item, which draws its header (a tap opens the item through the host), "Best floors" lines and no "Monster drops"
     * for an ore no monster drops.
     */
    @Test
    fun aChipPicksItsItemAndTheHeaderOpensIt() {
        hostFinder(tables = MinesFixtures.REAL)
        waitFor("no chips") { exists(ResourceFinderTags.chip("(O)378")) }
        val names = ResourceFinderModel.CHIP_ITEM_IDS.map { id -> textOf(ResourceFinderTags.chip(id)) }
        assertEquals(
            listOf("Copper Ore", "Iron Ore", "Gold Ore", "Coal", "Quartz", "Amethyst", "Frozen Tear", "Diamond"),
            names,
        )
        field(ResourceFinderModel.PLACEHOLDER).assertExists()
        assertFalse(exists(ResourceFinderTags.HEADER))
        compose.onNodeWithTag(ResourceFinderTags.chip("(O)384")).performClick()
        waitFor("the pick did not draw its header") { exists(ResourceFinderTags.HEADER) }
        assertEquals("Gold Ore", description(ResourceFinderTags.HEADER))
        assertTrue("no Best floors plank", shows(ResourceFinderStrings.BEST_FLOORS))
        assertTrue("the chips went", exists(ResourceFinderTags.chip("(O)384")))
        val lines = finderModels.single().state.value.selection!!.floors
        assertTrue("Gold Ore has no floor line", lines.isNotEmpty())
        for (line in lines) {
            assertTrue("no line for ${line.title}", exists(ResourceFinderTags.floors(line.kind)))
            assertTrue(description(ResourceFinderTags.floors(line.kind)).startsWith("${line.title}, ${line.floorsText}"))
        }
        compose.onNodeWithTag(ResourceFinderTags.HEADER).performClick()
        assertEquals(listOf("(O)384"), opened.toList())
        assertEquals(emptyList<String>(), pushed.toList())
    }

    /**
     * While the field holds text and no item is picked the finder lists the matching items instead of the chips; a row
     * picks its item; text that matches nothing is the "No results for …" row; an item no floor holds says so, and its
     * monster drops are rows whose names push the monster's page on the same tab.
     */
    @Test
    fun typingListsItemsAndAPickShowsItsFloorsAndDrops() {
        hostFinder()
        waitFor("no chips") { exists(ResourceFinderTags.chip(MinesFixtures.COPPER)) }
        typeInFinder("ore")
        waitFor("no results") { exists(ResourceFinderTags.result(MinesFixtures.COPPER)) }
        assertTrue(exists(ResourceFinderTags.result(MinesFixtures.IRON)))
        assertFalse("the chips stayed while typing", exists(ResourceFinderTags.chip(MinesFixtures.COPPER)))
        assertEquals("Copper Ore", description(ResourceFinderTags.result(MinesFixtures.COPPER)))

        typeInFinder("zzz")
        waitFor("no no-results row") { exists(ResourceFinderTags.NO_RESULTS) }
        assertEquals("No results for “zzz”", description(ResourceFinderTags.NO_RESULTS))
        assertFalse(exists(ResourceFinderTags.result(MinesFixtures.COPPER)))

        typeInFinder("slime")
        waitFor("no Slime row") { exists(ResourceFinderTags.result(SLIME)) }
        compose.onNodeWithTag(ResourceFinderTags.result(SLIME)).performClick()
        waitFor("the pick did not draw") { exists(ResourceFinderTags.HEADER) }
        assertEquals("Slime", description(ResourceFinderTags.HEADER))
        assertTrue("no no-floor row", shows(ResourceFinderStrings.NO_FLOOR))
        assertTrue("no Monster drops plank", shows(ResourceFinderStrings.MONSTER_DROPS))
        val drop = ResourceFinderTags.drop("normal-frozen")
        waitFor("no drop row") { exists(drop) }
        assertTrue(description(drop).startsWith("Normal Frozen, Floors "))
        assertTrue(description(drop).contains("20%"))
        compose.onNodeWithTag(drop).performClick()
        assertEquals(listOf(MonstersRoutes.monster(ShellTab.Explore, "normal-frozen")), pushed.toList())
        assertEquals(emptyList<String>(), opened.toList())
    }

    /**
     * A whitespace-only field with no pick shows the chips and no results or no-results row; with a pick, replacing the
     * field's text by whitespace keeps the pick (iOS `search` `didSet` compares the trimmed text), and typing a new
     * search clears it.
     */
    @Test
    fun aWhitespaceOnlySearchShowsTheChipsAndKeepsAPick() {
        hostFinder()
        waitFor("no chips") { exists(ResourceFinderTags.chip(MinesFixtures.COPPER)) }
        typeInFinder("  ")
        assertTrue("whitespace hid the chips", exists(ResourceFinderTags.chip(MinesFixtures.COPPER)))
        assertFalse("whitespace drew a no-results row", exists(ResourceFinderTags.NO_RESULTS))
        assertFalse("whitespace drew results", exists(ResourceFinderTags.result(MinesFixtures.COPPER)))
        assertFalse(finderModels.single().state.value.showsResults)

        typeInFinder("ore")
        waitFor("no results") { exists(ResourceFinderTags.result(MinesFixtures.IRON)) }
        compose.onNodeWithTag(ResourceFinderTags.result(MinesFixtures.IRON)).performClick()
        waitFor("no header") { exists(ResourceFinderTags.HEADER) }
        typeInFinder("  ")
        assertTrue("whitespace dropped the pick", exists(ResourceFinderTags.HEADER))
        assertEquals("Iron Ore", description(ResourceFinderTags.HEADER))
        assertFalse(exists(ResourceFinderTags.NO_RESULTS))
        typeInFinder("quartz")
        waitFor("a new search kept the pick") { !exists(ResourceFinderTags.HEADER) }
        waitFor("no Quartz row") { exists(ResourceFinderTags.result(MinesFixtures.QUARTZ)) }
    }

    /**
     * The finder follows the farm's Dangerous mode with no re-read (iOS re-reads it in `viewWillAppear`): Slime's drops
     * are the normal monster's while it is off and the dangerous one's once it is switched on elsewhere.
     */
    @Test
    fun aDangerousModeSwitchedElsewhereShowsInTheFinder() {
        hostFinder()
        waitFor("no chips") { exists(ResourceFinderTags.chip(MinesFixtures.COPPER)) }
        typeInFinder("slime")
        waitFor("no Slime row") { exists(ResourceFinderTags.result(SLIME)) }
        compose.onNodeWithTag(ResourceFinderTags.result(SLIME)).performClick()
        waitFor("no normal drop") { exists(ResourceFinderTags.drop("normal-frozen")) }
        assertFalse(exists(ResourceFinderTags.drop("dangerous-earth")))
        runBlocking { withTimeout(TIMEOUT) { MinesProgress(store, farm).setDangerousMode(true) } }
        waitFor("the dangerous drop did not show") { exists(ResourceFinderTags.drop("dangerous-earth")) }
        assertFalse(exists(ResourceFinderTags.drop("normal-frozen")))
        assertTrue(description(ResourceFinderTags.drop("dangerous-earth")).contains("50%"))
    }

    /** Back keeps the page: after a restore the field's text and the pick are as left. */
    @Test
    fun aRestoredFinderKeepsItsFieldAndPick() {
        val restoration = StateRestorationTester(compose)
        hostFinder(tester = restoration)
        waitFor("no chips") { exists(ResourceFinderTags.chip(MinesFixtures.COPPER)) }
        typeInFinder("ore")
        waitFor("no results") { exists(ResourceFinderTags.result(MinesFixtures.IRON)) }
        compose.onNodeWithTag(ResourceFinderTags.result(MinesFixtures.IRON)).performClick()
        waitFor("no header") { exists(ResourceFinderTags.HEADER) }
        waitFor("the pick was not mirrored") { finderModels.single().state.value.selectedItemId == MinesFixtures.IRON }
        compose.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { finderModels.size == 2 }
        waitFor("the restored page lost its pick") { exists(ResourceFinderTags.HEADER) }
        assertEquals("Iron Ore", description(ResourceFinderTags.HEADER))
        assertEquals("ore", fieldText(ResourceFinderModel.PLACEHOLDER))
        assertEquals(MinesFixtures.IRON, finderModels.last().state.value.selectedItemId)
    }

    /**
     * Back keeps the page's scroll (iOS keeps the controller): with a long result list scrolled to its last row, a restore
     * puts the list back there although the rows arrive after the first measure (header only).
     */
    @Test
    fun aRestoredFinderKeepsItsScroll() {
        val restoration = StateRestorationTester(compose)
        hostFinder(tables = MinesFixtures.REAL, tester = restoration)
        waitFor("no chips") { exists(ResourceFinderTags.chip("(O)378")) }
        typeInFinder("e")
        waitFor("no results") { finderModels.single().state.value.results.size > 20 }
        val last = finderModels.single().state.value.results.last()
        compose.onNodeWithTag(ResourceFinderTags.LIST).performScrollToNode(hasTestTag(ResourceFinderTags.result(last.id)))
        compose.waitForIdle()
        val first = finderModels.single().state.value.results.first()
        assertFalse("the list did not scroll", exists(ResourceFinderTags.result(first.id)))

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { finderModels.size == 2 }
        waitFor("the restored list lost its scroll") { exists(ResourceFinderTags.result(last.id)) }
        assertFalse("the restored list went back to the top", exists(ResourceFinderTags.result(first.id)))
    }

    // ASV-690: the result list and the picked item's page keep separate scroll positions.

    /** Scrolls the "e" results down to Solar Essence, past the field, and picks it: its page runs past a short screen. */
    private fun pickFromFarDown() {
        typeInFinder("e")
        waitFor("no results") { finderModels.last().state.value.results.size > 20 }
        compose.onNodeWithTag(ResourceFinderTags.LIST).performScrollToNode(hasTestTag(ResourceFinderTags.result(SOLAR_ESSENCE)))
        compose.waitForIdle()
        // The focused field stays composed off screen, so ask whether it shows.
        compose.onNodeWithTag(ResourceFinderTags.SEARCH).assertIsNotDisplayed()
        compose.onNodeWithTag(ResourceFinderTags.result(SOLAR_ESSENCE)).performClick()
        waitFor("no page") { finderModels.last().state.value.selection?.itemId == SOLAR_ESSENCE }
        compose.waitForIdle()
    }

    private fun displayed(tag: String): Boolean = exists(tag) && compose.onNodeWithTag(tag).isDisplayed()

    private fun assertPageAtTheTop() {
        compose.onNodeWithTag(ResourceFinderTags.SEARCH).assertIsDisplayed()
        compose.onNodeWithTag(ResourceFinderTags.HEADER).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h400dp")
    fun aPickFromFarDownTheResultsOpensItsPageAtTheTop() {
        hostFinder(tables = MinesFixtures.REAL)
        waitFor("no chips") { exists(ResourceFinderTags.chip("(O)378")) }
        pickFromFarDown()
        assertPageAtTheTop()
    }

    /** The same on a wide window, where the shell lays out side by side. */
    @Test
    @Config(qualifiers = "w1280dp-h400dp-land")
    fun aPickFromFarDownTheResultsOpensItsPageAtTheTopOnAWideWindow() {
        hostFinder(tables = MinesFixtures.REAL)
        waitFor("no chips") { exists(ResourceFinderTags.chip("(O)378")) }
        pickFromFarDown()
        assertPageAtTheTop()
    }

    /** A restore (a rotation) keeps the page's own place, not the result list's and not the top. */
    @Test
    @Config(qualifiers = "w411dp-h400dp")
    fun aRestoredPageKeepsItsOwnScroll() {
        val restoration = StateRestorationTester(compose)
        hostFinder(tables = MinesFixtures.REAL, tester = restoration)
        waitFor("no chips") { exists(ResourceFinderTags.chip("(O)378")) }
        pickFromFarDown()
        val last = finderModels.single().state.value.selection!!.drops.last()
        compose.onNodeWithTag(ResourceFinderTags.LIST).performScrollToNode(hasTestTag(ResourceFinderTags.drop(last.monsterId)))
        compose.waitForIdle()
        assertFalse("the page did not scroll", displayed(ResourceFinderTags.SEARCH))
        fun top() = compose.onNodeWithTag(ResourceFinderTags.drop(last.monsterId)).fetchSemanticsNode().boundsInRoot.top
        val before = top()

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { finderModels.size == 2 }
        waitFor("the restored page lost its place") { exists(ResourceFinderTags.drop(last.monsterId)) }
        compose.waitForIdle()
        assertEquals("the restored page is elsewhere", before, top(), 1f)
        assertFalse("the restored page went back to the top", displayed(ResourceFinderTags.SEARCH))
    }

    /** A second pick opens its own page at the top, not where the page before it was left. */
    @Test
    @Config(qualifiers = "w411dp-h400dp")
    fun aNewPickAfterAScrolledPageOpensAtTheTop() {
        hostFinder(tables = MinesFixtures.REAL)
        waitFor("no chips") { exists(ResourceFinderTags.chip("(O)378")) }
        pickFromFarDown()
        val last = finderModels.single().state.value.selection!!.drops.last()
        compose.onNodeWithTag(ResourceFinderTags.LIST).performScrollToNode(hasTestTag(ResourceFinderTags.drop(last.monsterId)))
        compose.waitForIdle()
        assertFalse("the page did not scroll", displayed(ResourceFinderTags.SEARCH))
        typeInFinder("copper ore")
        waitFor("no results") { finderModels.single().state.value.showsResults }
        compose.onNodeWithTag(ResourceFinderTags.result("(O)378")).performClick()
        waitFor("no page") { finderModels.single().state.value.selection?.itemId == "(O)378" }
        compose.waitForIdle()
        assertPageAtTheTop()
    }

    /** A new search typed on a page shows its results from the top, with the field still there to type in. */
    @Test
    @Config(qualifiers = "w411dp-h400dp")
    fun aNewSearchTypedOnAPageStartsTheResultsAtTheTop() {
        hostFinder(tables = MinesFixtures.REAL)
        waitFor("no chips") { exists(ResourceFinderTags.chip("(O)378")) }
        pickFromFarDown()
        typeInFinder("o")
        waitFor("no results") { finderModels.single().state.value.showsResults }
        compose.waitForIdle()
        compose.onNodeWithTag(ResourceFinderTags.SEARCH).assertIsDisplayed()
        val first = finderModels.single().state.value.results.first()
        assertTrue("the results did not start at the top", exists(ResourceFinderTags.result(first.id)))
    }

    /**
     * LANES rule 6: with the tables read but the farm's rows not yet (the model built, not loaded), only the list's header
     * draws: no Reset, no plank, no "Add an item" row.
     */
    @Test
    fun thePrepListDrawsOnlyItsHeaderUntilTheFarmsRowsAreRead() {
        compose.mainClock.autoAdvance = false
        val release = holdRoomOnceBuilt()
        try {
            hostPrep()
            compose.mainClock.advanceTimeByFrame()
            assertTrue("the model was not built", prepModels.isNotEmpty())
            assertFalse("the model was already loaded", prepModels.single().state.value.isLoaded)
            assertFalse("Reset drew before the rows were read", exists(PrepChecklistTags.RESET))
            assertFalse(exists(PrepChecklistTags.ADD))
            assertFalse(shows("Food"))
            field(PrepChecklistModel.PLACEHOLDER).assertExists()
        } finally {
            release.countDown()
        }
        compose.mainClock.autoAdvance = true
        waitFor("the rows never drew") { exists(PrepChecklistTags.RESET) }
    }

    /** Holds Room's thread from the moment a model is built until the latch is counted down: its rows stay unread. */
    private fun holdRoomOnceBuilt(): CountDownLatch {
        val release = CountDownLatch(1)
        onBuilt = { room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) } }
        return release
    }

    /** A restore keeps the prep list's search text, the open alert and its text. */
    @Test
    fun aRestoredPrepListKeepsItsSearchAndItsOpenAlert() {
        val restoration = StateRestorationTester(compose)
        hostPrep(tester = restoration)
        waitFor("no prep rows") { exists(PrepChecklistTags.ADD) }
        field(PrepChecklistModel.PLACEHOLDER).performTextInput("a")
        waitFor("the search did not filter") { prepModels.single().state.value.search == "a" }
        tap(PrepChecklistTags.ADD)
        waitFor("the alert did not open") { exists(PrepChecklistTags.PROMPT_FIELD) }
        compose.onNodeWithTag(PrepChecklistTags.PROMPT_FIELD).performTextInput("Tor")
        compose.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { prepModels.size == 2 }
        waitFor("the alert was lost") { exists(PrepChecklistTags.PROMPT_FIELD) }
        assertEquals("Tor", fieldValue(PrepChecklistTags.PROMPT_FIELD))
        assertEquals("a", fieldText(PrepChecklistModel.PLACEHOLDER))
        assertEquals("a", prepModels.last().search.value)
    }

    /** The open "Sort & filter" sheet is saved too. */
    @Test
    fun aRestoredPrepListKeepsItsOpenSheet() {
        val restoration = StateRestorationTester(compose)
        hostPrep(tester = restoration)
        waitFor("no prep rows") { exists(PrepChecklistTags.RESET) }
        compose.onNode(hasContentDescription("Sort & filter", substring = true)).performClick()
        val hide = hasText("Hide completed")
        waitFor("the sheet did not open") { compose.onAllNodes(hide, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the sheet was lost") { compose.onAllNodes(hide, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    /** While the tables load, only the field draws: no chip, no plank (LANES rule 6). */
    @Test
    fun whileTheTablesLoadOnlyTheFinderFieldDraws() {
        hostFinder(tables = null)
        waitFor("no search field") { exists(hasSetTextAction() and hasContentDescription(ResourceFinderModel.PLACEHOLDER)) }
        assertFalse(exists(ResourceFinderTags.chip(MinesFixtures.COPPER)))
        assertFalse(shows(ResourceFinderStrings.BEST_FLOORS))
        assertTrue(finderModels.isEmpty())
    }

    // Both screens

    /**
     * iOS `testTheMinesHomeAndTheResourceFinderBarsCarryTheFarmLine`: each bar reads its title and the farm's name, and
     * both read the new name once the farm is renamed to "Second Farm" (Android's farm line is live, not re-read on
     * appearing). The prep checklist's bar carries it too.
     */
    @Test
    fun theMinesHomeAndTheResourceFinderBarsCarryTheFarmLine() {
        val farmName = MutableStateFlow<String?>("Pelican Farm")
        val environment = buildTestShellEnvironment(
            guideData, store, FeedbackComposer(NoMail), farmName, null, MutableStateFlow(com.pickledgames.stardewvalleyguide.farm.ProgressScope.HOST),
        )
        val deps = deps()
        val screen = mutableStateOf(0)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    when (screen.value) {
                        0 -> MinesHomeScreen(deps, ShellTab.Explore)
                        1 -> ResourceFinderScreen(deps, ShellTab.Explore)
                        else -> PrepChecklistScreen(deps)
                    }
                }
            }
        }
        val titles = listOf("The Mines", ResourceFinderModel.SCREEN_NAME, PrepChecklistModel.SCREEN_NAME)
        fun bar(title: String, farm: String) = hasContentDescription("$title, $farm") and isHeading()
        for ((index, title) in titles.withIndex()) {
            compose.runOnIdle { screen.value = index; farmName.value = "Pelican Farm" }
            waitFor("$title has no farm line") { exists(bar(title, "Pelican Farm")) }
            compose.runOnIdle { farmName.value = "Second Farm" }
            waitFor("$title did not read the renamed farm") { exists(bar(title, "Second Farm")) }
        }
    }

    /**
     * iOS has no `ReportableScreen` for the Cave Guide (`AppShellCoordinator.swift:2823` is the one conformance check):
     * neither screen draws the bar's Report button.
     */
    @Test
    fun neitherScreenHasAReportButton() {
        val visible = mutableStateOf(true)
        hostBoth(visible)
        waitFor("the screens are not drawn") { exists(PrepChecklistTags.RESET) && exists(ResourceFinderTags.chip(MinesFixtures.COPPER)) }
        assertFalse(exists(hasContentDescription(ItemDetailStrings.REPORT_INCORRECT_INFO, substring = true)))
    }

    /**
     * iOS `testAtTheLargestTextSizeAFinderChipRowFitsTheScreen`: the eight chip names and "Dwarvish Translation Guide"
     * laid out at font scale 2.0 on a 402 dp screen reach no further than it, and the long name wraps to its line
     * instead of keeping its one-line width. At the default size the short chips share a line. Native graphics: text is
     * measured for real, so the size reaches the layout.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun atTheLargestFontScaleAFinderChipRowFitsTheScreen() {
        val names = listOf(
            "Copper Ore", "Iron Ore", "Gold Ore", "Coal", "Quartz", "Amethyst", "Frozen Tear", "Diamond",
            "Dwarvish Translation Guide",
        )
        val chips = names.mapIndexed { index, name -> ResourceFinderModel.Chip("id$index", name) }
        val scale = mutableStateOf(1f)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = scale.value)) {
                StardewTheme(darkTheme = false, language = "en") {
                    Box(Modifier.width(SCREEN_WIDTH.dp).testTag("flow")) { FinderChipFlow(chips, onSelect = {}) }
                }
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val screen = compose.onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot
        val widthPx = screen.width
        val normalHeight = screen.height
        val chipHeightNormal = bounds(ResourceFinderTags.chip(chips[0].itemId)).height
        val firstLine = chips.take(2).map { bounds(ResourceFinderTags.chip(it.itemId)) }
        assertEquals("the first two chips do not share a line at the default size", firstLine[0].top, firstLine[1].top, 0.5f)
        assertTrue("a chip fills its line at the default size", firstLine[0].width < widthPx / 2)

        compose.runOnIdle { scale.value = 2f }
        compose.waitForIdle()
        val largest = compose.onNodeWithTag("flow").fetchSemanticsNode().boundsInRoot
        assertTrue("the text scale did not reach the chips: ${largest.height} vs $normalHeight, chip ${bounds(ResourceFinderTags.chip(chips[0].itemId)).height} vs $chipHeightNormal", largest.height > normalHeight)
        assertEquals("the row is wider than the screen at 2.0", widthPx, largest.width, 0.5f)
        for (chip in chips) {
            val box = bounds(ResourceFinderTags.chip(chip.itemId))
            assertTrue("${chip.name} runs off the screen: ${box.right} > ${largest.right}", box.right <= largest.right + 0.5f)
            assertTrue("${chip.name} starts left of the screen", box.left >= largest.left - 0.5f)
        }
        val long = bounds(ResourceFinderTags.chip(chips.last().itemId))
        val short = bounds(ResourceFinderTags.chip(chips[3].itemId))
        assertTrue("the long chip did not wrap: ${long.height} vs ${short.height}", long.height > short.height)
    }

    /** iOS `viewWillAppear`: a choice saved while the list is covered shows when it resumes (the prep list's `menu.reload()`). */
    @Test
    fun aListTakesTheSavedChoicesWhenItResumes() {
        hostBoth(mutableStateOf(true))
        waitFor("the models are not built") { prepModels.isNotEmpty() && finderModels.isNotEmpty() }
        val model = prepModels.single()
        assertTrue(model.menu.options.value.showCompleted)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        val saveStore = ListDisplayOptionsStore(listPreferences)
        saveStore.save(saved(PrepChecklistModel.LIST_ID).copy(showCompleted = false), PrepChecklistModel.LIST_ID)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("the prep list did not take the saved choice") { !model.menu.options.value.showCompleted }
    }

    /**
     * A screen that leaves clears its openers by identity (A22): once off the screen, the models open nothing. Pins the
     * `onDispose` of each screen's `DisposableEffect`.
     */
    @Test
    fun aScreenThatLeavesOpensNothing() {
        val visible = mutableStateOf(true)
        hostBoth(visible)
        waitFor("the models are not built") { prepModels.isNotEmpty() && finderModels.isNotEmpty() }
        val finder = finderModels.single()
        val prep = prepModels.single()
        compose.runOnIdle {
            finder.openItem("a")
            finder.showMonster("normal-frozen")
            prep.openItem("b")
        }
        assertEquals("the screens did not open while shown", listOf("a", "b"), opened.toList())
        assertEquals(listOf(MonstersRoutes.monster(ShellTab.Explore, "normal-frozen")), pushed.toList())
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        compose.runOnIdle {
            finder.openItem("c")
            finder.showMonster("normal-frozen")
            prep.openItem("d")
        }
        assertEquals("a screen that left still opened", listOf("a", "b"), opened.toList())
        assertEquals("a screen that left still pushed", 1, pushed.size)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SCREEN_WIDTH = 402
        const val SLIME = "(O)766"

        /** The bundled tables' Solar Essence: no floor holds it, several monsters drop it. */
        const val SOLAR_ESSENCE = "(O)768"

        /** iOS `MinesFinderPrepScreenTests.names` beyond [MinesFixtures.NAMES]. */
        val EXTRA_NAMES: List<Pair<String, String>> = listOf(
            "(O)384" to "Gold Ore", "(O)382" to "Coal", "(O)66" to "Amethyst", "(O)84" to "Frozen Tear",
            "(O)72" to "Diamond", SLIME to "Slime", "(O)1" to "Bread", "(O)2" to "Salad", "(O)3" to "Cherry Bomb",
        )

        /** iOS `MinesFinderPrepScreenTests.prep`: Bombs before Food in the data, Food first by `inGameOrder`. */
        val PREP: List<MinePrepCategory> = listOf(
            MinePrepCategory(MinePrepKind.BOMBS, "Bombs", inGameOrder = 3, itemIds = listOf("(O)3"), purpose = "Clears rocks."),
            MinePrepCategory(MinePrepKind.FOOD, "Food", inGameOrder = 1, itemIds = listOf("(O)2", "(O)1"), purpose = "Restores energy."),
        )
    }
}
