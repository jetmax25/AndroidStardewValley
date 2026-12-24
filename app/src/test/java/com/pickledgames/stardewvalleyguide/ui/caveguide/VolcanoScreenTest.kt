package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveAreaAction
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoFeature
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoFloorRow
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-578: the Volcano Dungeon screen over the shipped tables and a Room [FarmStore]. Ports by name iOS
 * `CaveAreasScreenTests.swift` (at `034ccf35`) `:344` `testAVolcanoFloorRowIsOneStopThatChecksAndNamesEveryChip`, `:406`
 * `testEveryDrawnChipKindIsAButtonThatActs`, `:442` `testTheChipsIconsAndRowsAre44PointTargets` and `:470`
 * `testTheRenderedVolcanoScreenComposesEveryPartAndItsControlsAct`; the push half of `:179`
 * `testTheFeatureChipsOpenTheForgeAndShowTheDwarfShop` is `CaveGuideRoutesTest`'s, and the write half of
 * `CaveGuideWiringTests.swift:98` is [theBoxesWriteTheFloorsFlag]. iOS has no `ReportableScreen` for the screen
 * ([theScreenHasNoReportButton]). The loading state (LANES rule 6), the saved search, sheet and scroll, whitespace-only
 * searches, the scroll to the dwarf shop (consumed once), the farm switch, the openers cleared when the screen leaves
 * (A22), the saved choices taken on resume and the shared item chips are Android's.
 *
 * The one-stop and chip cases host the row and the chips apart from the screen, as iOS hosts them, over rows read from a
 * model of their own (the screen's `showMonster` is wired, so its rows have monsters that open).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class VolcanoScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("volcano-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private var farm = 0L

    /** What the hosted screen asked to open or push, and the models it built. */
    private val opened = mutableListOf<String>()
    private val pushed = mutableListOf<String>()
    private val models = mutableListOf<VolcanoModel>()

    /** Runs as each model is built: see [holdRoomOnceBuilt]. */
    private var onBuilt: () -> Unit = {}

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Pelican", FarmType.Standard))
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

    private fun exists(matcher: SemanticsMatcher, unmerged: Boolean = false): Boolean =
        compose.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()

    private fun exists(tag: String): Boolean = exists(hasTestTag(tag))

    private fun described(label: String): Boolean = exists(hasContentDescription(label))

    /** Whether [text] is drawn anywhere, also inside a row that clears its children from the merged tree. */
    private fun drawn(text: String): Boolean = exists(hasText(text), unmerged = true)

    private fun deps() = ExploreDependencies(
        guideData = guideData,
        farmStore = store,
        push = { pushed += it },
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
    )

    private fun content(tables: CaveGuideTables?, modifier: Modifier = Modifier): @Composable () -> Unit {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        return {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    VolcanoScreen(tables, deps, ShellTab.Explore, modifier, onModelBuilt = { models += it; onBuilt() })
                }
            }
        }
    }

    private fun host(tables: CaveGuideTables? = REAL, tester: StateRestorationTester? = null, modifier: Modifier = Modifier) {
        val body = content(tables, modifier)
        if (tester != null) tester.setContent(body) else compose.setContent(body)
    }

    /** A view of the farm: the model has read it and the "Floors" plank is drawn. */
    private fun waitForRows() = waitFor("the screen's rows are not drawn") { exists(VolcanoTags.floor(10)) || exists(VolcanoTags.floor(1)) }

    private fun waitForLoaded() = waitFor("the model never loaded") { models.isNotEmpty() && models.last().state.value.isLoaded && described(VolcanoModel.FLOORS_TITLE) }

    private fun field() = compose.onNode(hasSetTextAction() and hasContentDescription(VolcanoModel.PLACEHOLDER))

    private fun fieldText(): String =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun stateOf(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun descriptionOf(tag: String): String = compose.onNodeWithTag(tag).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

    private fun actions(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config.getOrNull(SemanticsActions.CustomActions).orEmpty()

    private fun runAction(tag: String, name: String) {
        val action = actions(tag).first { it.label == name }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
    }

    /** A part of a row that clears its children from the merged tree: found in the unmerged one. */
    private fun child(tag: String): SemanticsNodeInteraction = compose.onNodeWithTag(tag, useUnmergedTree = true)

    private fun clickRow(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun stored(): Set<String> = runBlocking { withTimeout(TIMEOUT) { store.completedIds(farm, CaveGuideDomains.VOLCANO).first() } }

    private fun scrollTo(tag: String) {
        var last: Throwable? = null
        try {
            compose.waitUntil(TIMEOUT) {
                last = runCatching { compose.onNodeWithTag(VolcanoTags.LIST).performScrollToNode(hasTestTag(tag)) }.exceptionOrNull()
                last == null && exists(tag)
            }
        } catch (e: Throwable) {
            // Built after the wait, so it carries the last scroll's failure.
            fail("the list did not scroll to $tag (${e::class.simpleName}; last failure: ${last?.message?.take(300)})")
        }
        compose.waitForIdle()
    }

    /** The floor rows as a model reads them (iOS builds its rows the same way), with the monsters opening or not. */
    private fun rows(monstersOpen: Boolean): List<VolcanoFloorRow> {
        val model = VolcanoModel(
            tables = REAL,
            store = store,
            farmId = farm,
            displayOptions = ListDisplayOptionsStore(listPreferences),
            scope = room.scope(Dispatchers.Default),
            openItem = {},
            showMonster = if (monstersOpen) ({}) else null,
        )
        val end = System.currentTimeMillis() + TIMEOUT
        while (!model.state.value.isLoaded && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue("the rows model never loaded", model.state.value.isLoaded)
        return model.state.value.rows
    }

    private fun label(node: SemanticsNode): String =
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()

    private val noSprite: (String, String) -> String? = { _, _ -> null }

    // The row

    /**
     * iOS `testAVolcanoFloorRowIsOneStopThatChecksAndNamesEveryChip`: for floors 1, 5 and 10 the row is one node with the
     * row's label and state "Not reached"; its click toggles once; its custom actions are the row's actions in order (the
     * chips only: the toggle is the click, not an action), each performing its action. Floor 1 names a resource and a
     * monster, 5 the shop, 10 the Forge.
     */
    @Test
    fun aVolcanoFloorRowIsOneStopThatChecksAndNamesEveryChip() {
        val rows = rows(monstersOpen = true)
        val toggles = mutableMapOf<Int, Int>()
        val performed = mutableMapOf<Int, MutableList<String>>()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    for (floor in FLOORS) {
                        VolcanoFloorRowView(
                            row = rows.first { it.floor == floor },
                            sprite = noSprite,
                            toggle = { toggles[floor] = (toggles[floor] ?: 0) + 1 },
                            perform = { performed.getOrPut(floor) { mutableListOf() } += it.name },
                        )
                    }
                }
            }
        }
        for (floor in FLOORS) {
            val row = rows.first { it.floor == floor }
            val tag = VolcanoTags.floor(floor)
            assertEquals("floor $floor is not one stop", 1, compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)
            assertTrue("floor $floor's node has child nodes", compose.onNodeWithTag(tag).fetchSemanticsNode().children.isEmpty())
            assertEquals(row.accessibilityLabel, descriptionOf(tag))
            assertEquals("Not reached", stateOf(tag))
            assertEquals(false, compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
            assertEquals("floor $floor's custom actions", row.actions.map { it.name }, actions(tag).map { it.label })
            clickRow(tag)
            assertEquals("activating floor $floor did not check it", 1, toggles[floor])
            for (action in actions(tag)) compose.runOnIdle { action.action() }
            assertEquals("floor $floor's custom actions", row.actions.map { it.name }, performed[floor].orEmpty())
        }
        assertTrue(rows.first { it.floor == 1 }.actions.map { it.name }.contains("Show Tiger Slime"))
        assertEquals(listOf("Show Dwarf shop"), rows.first { it.floor == 5 }.actions.map { it.name })
        assertEquals(listOf("Open Forge"), rows.first { it.floor == 10 }.actions.map { it.name })
        assertEquals("the row's click toggled more than once", FLOORS.map { 1 }, FLOORS.map { toggles[it] })
    }

    /** A reached floor is the row's selected state, spoken "Reached"; the state is spoken only, never drawn as text. */
    @Test
    fun aReachedRowSpeaksReachedAndDrawsNoStateText() {
        val rows = rows(monstersOpen = true)
        val reached = rows.first { it.floor == 3 }.copy(isReached = true)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                VolcanoFloorRowView(row = reached, sprite = noSprite, toggle = {}, perform = {})
            }
        }
        val tag = VolcanoTags.floor(3)
        assertEquals("Reached", stateOf(tag))
        assertEquals(true, compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        assertFalse("the state is drawn as text", drawn("Reached"))
        assertFalse("the state is drawn as text", drawn("Not reached"))
        assertTrue("the title is drawn", drawn("Floor 3"))
    }

    // The chips

    /**
     * iOS `testEveryDrawnChipKindIsAButtonThatActs`: hosted apart from the row, each chip, resource icon and monster name
     * is a clickable node with its label that performs its action. Floor 1 with monsters that open: 15 icons and 8 names
     * (23 nodes, iOS's `actions.count`), the last "Tiger Slime"; floor 5 "Dwarf shop"; floor 10 "Forge". Without
     * `showMonster` the monsters are one line of text: 15 icons and the text, 16 nodes, the last the monsters text.
     */
    @Test
    fun everyDrawnChipKindIsAButtonThatActs() {
        val open = rows(monstersOpen = true)
        val plain = rows(monstersOpen = false)
        val performed = mutableListOf<String>()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    Column(Modifier.testTag("host.1")) { VolcanoFloorChips(open.first { it.floor == 1 }, noSprite, perform = { performed += it.name }) }
                    Column(Modifier.testTag("host.5")) { VolcanoFloorChips(open.first { it.floor == 5 }, noSprite, perform = { performed += it.name }) }
                    Column(Modifier.testTag("host.10")) { VolcanoFloorChips(open.first { it.floor == 10 }, noSprite, perform = { performed += it.name }) }
                    Column(Modifier.testTag("host.plain")) { VolcanoFloorChips(plain.first { it.floor == 1 }, noSprite, perform = { performed += it.name }) }
                }
            }
        }
        fun nodes(host: String, matcher: SemanticsMatcher = hasClickAction()): List<SemanticsNode> =
            compose.onAllNodes(matcher and androidx.compose.ui.test.hasAnyAncestor(hasTestTag(host))).fetchSemanticsNodes()

        fun check(host: String, row: VolcanoFloorRow, labels: List<String>, what: String) {
            performed.clear()
            val found = nodes(host)
            assertEquals(what, labels, found.map(::label))
            compose.onAllNodes(hasClickAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag(host))).apply {
                for (index in found.indices) get(index).performSemanticsAction(SemanticsActions.OnClick)
            }
            assertEquals("$what: a chip did not act", row.actions.map { it.name }, performed)
        }

        val one = open.first { it.floor == 1 }
        check("host.1", one, one.resources.map { it.name } + one.monsters.map { it.name }, "floor 1")
        assertEquals(23, nodes("host.1").size)
        assertEquals("Tiger Slime", label(nodes("host.1").last()))
        check("host.5", open.first { it.floor == 5 }, listOf("Dwarf shop"), "floor 5")
        check("host.10", open.first { it.floor == 10 }, listOf("Forge"), "floor 10")

        // Without `showMonster` the monsters are one line of text, not buttons.
        val plainOne = plain.first { it.floor == 1 }
        assertEquals(plainOne.resources.map { it.name }, nodes("host.plain").map(::label))
        val textOrButton = nodes("host.plain", hasClickAction() or hasTestTag(VolcanoTags.monstersText(1)))
        assertEquals(16, textOrButton.size)
        assertEquals(plainOne.monstersText, label(textOrButton.last()))
        assertEquals(false, textOrButton.last().config.contains(SemanticsActions.OnClick))
    }

    /**
     * The shared item chips ([CaveAreaItemChips], ASV-579's Forge costs and secret-area unlock items): each is a button
     * titled with its words that performs "Open <name>", and nothing is drawn for no items.
     */
    @Test
    fun theItemChipsAreButtonsThatOpenTheirItem() {
        val performed = mutableListOf<CaveAreaAction>()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    Column(Modifier.testTag("chips")) {
                        CaveAreaItemChips(
                            items = listOf(
                                CaveAreaItemChip("(O)74", "Prismatic Shard", "Prismatic Shard ×1"),
                                CaveAreaItemChip("(O)848", "Cinder Shard", "Cinder Shard ×20"),
                            ),
                            perform = { performed += it },
                            tagFor = { "chip.$it" },
                        )
                    }
                    Column(Modifier.testTag("none")) { CaveAreaItemChips(emptyList(), perform = {}) }
                }
            }
        }
        val found = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertEquals(listOf("Prismatic Shard ×1", "Cinder Shard ×20"), found.map(::label))
        compose.onNodeWithTag("chip.0").performClick()
        compose.onNodeWithTag("chip.1").performClick()
        assertEquals(
            listOf(
                CaveAreaAction("Open Prismatic Shard", CaveAreaAction.Target.Item("(O)74")),
                CaveAreaAction("Open Cinder Shard", CaveAreaAction.Target.Item("(O)848")),
            ),
            performed,
        )
        compose.onNodeWithTag("chip.0").assertHeightIsAtLeast(44.dp)
        assertEquals("an empty list drew a chip", 0, compose.onNodeWithTag("none").fetchSemanticsNode().children.size)
    }

    /**
     * iOS `testTheChipsIconsAndRowsAre44PointTargets`: a monster-name button alone, a feature chip, a resource icon, the
     * row's box and a floor row are at least 44 dp each way, measured on the tagged node (the clickable's own bounds).
     * The monster name stands alone in its chips (no chip or icon beside it to lend the height).
     */
    @Test
    fun theChipsIconsAndRowsAre44dpTargets() {
        val open = rows(monstersOpen = true)
        val one = open.first { it.floor == 1 }
        // Floor 2's monster stands alone (floor 1's row is drawn beside it, with its own monster tags).
        val two = open.first { it.floor == 2 }
        val monsterOnly = two.copy(features = emptyList(), resources = emptyList(), monsters = listOf(two.monsters.first()))
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    Column(Modifier.testTag("alone")) { VolcanoFloorChips(monsterOnly, noSprite, perform = {}) }
                    VolcanoFloorRowView(open.first { it.floor == 5 }, noSprite, {}, {})
                    VolcanoFloorRowView(open.first { it.floor == 10 }, noSprite, {}, {})
                    VolcanoFloorRowView(one, noSprite, {}, {})
                }
            }
        }
        val targets = listOf(
            VolcanoTags.monster(2, two.monsters.first().id),
            VolcanoTags.chip(5, VolcanoFeature.DWARF_SHOP),
            VolcanoTags.chip(10, VolcanoFeature.FORGE),
            VolcanoTags.icon(1, one.resources.first().itemId),
            CaveAreaTags.box(VolcanoTags.floor(5)),
            CaveAreaTags.box(VolcanoTags.floor(1)),
        )
        for (tag in targets) {
            child(tag).assertWidthIsAtLeast(44.dp)
            child(tag).assertHeightIsAtLeast(44.dp)
        }
        // A row's node includes its 2 dp gap (1 dp above and below the glass), so its glass is at least 44 dp.
        for (floor in listOf(1, 5, 10)) compose.onNodeWithTag(VolcanoTags.floor(floor)).assertHeightIsAtLeast(46.dp)
        compose.onNodeWithTag(VolcanoTags.floor(5)).assertWidthIsAtLeast(44.dp)
    }

    // The whole screen

    /**
     * iOS `testTheRenderedVolcanoScreenComposesEveryPartAndItsControlsAct`: on a farm without Ginger Island the
     * placeholder "Search floors", the banner, the Forge line, the "Floors" plank, ten floor rows, the "Dwarf shop" plank
     * and a row per item are on screen; clicking floor 10 makes it "Reached" and the Forge line "Forge reached"; the
     * "Bomb" shop row opens `(O)287`; a search with no match shows the no-matches row, whose click clears it.
     */
    @Test
    fun theRenderedVolcanoScreenComposesEveryPartAndItsControlsAct() {
        host()
        waitForRows()
        field().assertExists()
        assertEquals("Search floors", VolcanoModel.PLACEHOLDER)
        waitForLoaded()
        val state = models.single().state.value
        assertEquals(VolcanoModel.LOCKED_BANNER_TEXT, descriptionOf(VolcanoTags.LOCKED_BANNER))
        assertEquals("Forge: not reached yet (floor 10)", descriptionOf(VolcanoTags.FORGE_STATE))
        assertTrue("no Floors plank", described("Floors"))
        assertEquals((1..10).toList(), state.rows.map { it.floor }.sorted())
        for (row in state.rows) {
            scrollTo(VolcanoTags.floor(row.floor))
            assertEquals("no floor ${row.floor}", row.accessibilityLabel, descriptionOf(VolcanoTags.floor(row.floor)))
        }
        scrollTo(VolcanoTags.shop(state.shopRows.last().id))
        assertTrue("no Dwarf shop plank", described("Dwarf shop") || drawn("Dwarf shop"))
        assertEquals(10, state.shopRows.size)
        for (row in state.shopRows) {
            scrollTo(VolcanoTags.shop(row.id))
            assertTrue("no shop row ${row.title}: ${descriptionOf(VolcanoTags.shop(row.id))}", descriptionOf(VolcanoTags.shop(row.id)).startsWith("${row.title}, ${row.subtitle}"))
        }

        // Acting: floor 10's click checks it; the Forge line follows.
        scrollTo(VolcanoTags.floor(10))
        clickRow(VolcanoTags.floor(10))
        waitFor("floor 10 did not read Reached") { stateOf(VolcanoTags.floor(10)) == "Reached" }
        assertTrue("floor 10 did not reach the store", "volcano-10" in stored())
        scrollTo(VolcanoTags.FORGE_STATE)
        waitFor("the Forge line did not follow") { descriptionOf(VolcanoTags.FORGE_STATE) == "Forge reached" }

        // A shop row opens its item.
        scrollTo(VolcanoTags.shop("bomb"))
        compose.onNodeWithTag(VolcanoTags.shop("bomb")).performClick()
        assertEquals(listOf("(O)287"), opened.toList())

        // A search with no floor shows the shared no-matches row; its click clears it.
        compose.onNodeWithTag(VolcanoTags.LIST).performScrollToIndex(0)
        field().performTextReplacement("zzz")
        waitFor("no no-matches row") { exists(hasText(ListEmptyState.NoMatches.message)) }
        assertFalse(exists(VolcanoTags.floor(10)))
        assertTrue("the shop is not part of the list: it stays under a search", exists(VolcanoTags.shop("bomb")))
        compose.onNode(hasText(ListEmptyState.NoMatches.message)).performClick()
        waitFor("the no-matches row stayed") { !exists(hasText(ListEmptyState.NoMatches.message)) }
        assertEquals("", fieldText())
        waitFor("the floors did not come back") { models.single().state.value.rows.size == 10 }
    }

    /** The banner goes once the farm unlocks Ginger Island, and the Forge line is gone with no forge floor to name. */
    @Test
    fun theBannerFollowsTheFarmsGingerIslandFlag() {
        host()
        waitForLoaded()
        waitFor("no banner") { exists(VolcanoTags.LOCKED_BANNER) }
        runBlocking { withTimeout(TIMEOUT) { store.updateContext(farm) { it.copy(gingerIslandUnlocked = true) } } }
        waitFor("the banner stayed") { !exists(VolcanoTags.LOCKED_BANNER) }
        assertTrue("the Forge line went with the banner", exists(VolcanoTags.FORGE_STATE))
        assertFalse(drawn(VolcanoModel.LOCKED_BANNER_TEXT))
    }

    /**
     * The write half of iOS `CaveGuideWiringTests.swift:98` (its ad-hook counts, the store's
     * check-off reports since ASV-603, are not counted here): the
     * floor box is a check-off that writes `volcano-<n>`, and a second click clears it; a search writes nothing to the
     * tracker; and the click does not go back (iOS reloads in place).
     */
    @Test
    fun theBoxesWriteTheFloorsFlag() {
        host()
        waitForLoaded()
        field().performTextReplacement("floor 3")
        waitFor("the search did not narrow") { models.single().state.value.shownFloors == listOf(3) }
        assertEquals("a search wrote to the tracker", emptySet<String>(), stored())
        child(CaveAreaTags.box(VolcanoTags.floor(3))).performClick()
        waitFor("the box did not reach the store") { stored() == setOf("volcano-3") }
        waitFor("the row did not read Reached") { stateOf(VolcanoTags.floor(3)) == "Reached" }
        child(CaveAreaTags.box(VolcanoTags.floor(3))).performClick()
        waitFor("the box did not clear") { stored().isEmpty() }
        assertEquals("the screen went back", 1, models.size)
        assertTrue(exists(VolcanoTags.floor(3)))
    }

    // Search

    /** A whitespace-only search is trimmed (ASV-241): every floor stays and no no-matches row shows. */
    @Test
    fun aWhitespaceOnlySearchFiltersNothing() {
        host()
        waitForLoaded()
        field().performTextInput("  ")
        compose.waitForIdle()
        assertEquals("  ", fieldText())
        waitFor("the model did not take the search") { models.single().state.value.search == "  " }
        assertEquals((1..10).toList(), models.single().state.value.shownFloors.sorted())
        assertNull(models.single().state.value.emptyState)
        assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
    }

    // Loading

    /**
     * LANES rule 6: with the tables read but the farm's rows not yet (the model built, not loaded), only the list's
     * header draws: no banner, no Forge line, no "Floors" plank, no floor row, no shop.
     */
    @Test
    fun theListDrawsOnlyItsHeaderUntilTheFarmsRowsAreRead() {
        compose.mainClock.autoAdvance = false
        val release = holdRoomOnceBuilt()
        try {
            host()
            // The farm's id arrives off the main thread: frames pass until the model is built, and no further.
            val end = System.currentTimeMillis() + TIMEOUT
            while (models.isEmpty() && System.currentTimeMillis() < end) {
                compose.mainClock.advanceTimeByFrame()
                Thread.sleep(10)
            }
            assertTrue("the model was not built", models.isNotEmpty())
            assertFalse("the model was already loaded", models.single().state.value.isLoaded)
            assertFalse("a floor drew before the rows were read", exists(VolcanoTags.floor(1)) || exists(VolcanoTags.floor(10)))
            assertFalse(described(VolcanoModel.FLOORS_TITLE))
            assertFalse(exists(VolcanoTags.LOCKED_BANNER))
            assertFalse(exists(VolcanoTags.FORGE_STATE))
            assertFalse(exists(VolcanoTags.shop("bomb")))
            field().assertExists()
        } finally {
            release.countDown()
        }
        compose.mainClock.autoAdvance = true
        waitForRows()
    }

    /** Holds Room's thread from the moment a model is built until the latch is counted down: its rows stay unread. */
    private fun holdRoomOnceBuilt(): CountDownLatch {
        val release = CountDownLatch(1)
        onBuilt = { room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) } }
        return release
    }

    /** While the tables load only the list's header draws and no model is built. */
    @Test
    fun whileTheTablesLoadOnlyTheHeaderDraws() {
        host(tables = null)
        waitFor("no search field") { exists(hasSetTextAction() and hasContentDescription(VolcanoModel.PLACEHOLDER)) }
        assertFalse(exists(VolcanoTags.floor(1)))
        assertFalse(described(VolcanoModel.FLOORS_TITLE))
        assertTrue(models.isEmpty())
    }

    // The bar

    /** The bar reads "Volcano Dungeon" and the farm's name, and the new name once the farm is renamed. */
    @Test
    fun theBarCarriesTheFarmLine() {
        val farmName = MutableStateFlow<String?>("Pelican Farm")
        val environment = buildTestShellEnvironment(
            guideData, store, FeedbackComposer(NoMail), farmName, null, MutableStateFlow(ProgressScope.HOST),
        )
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { VolcanoScreen(REAL, deps, ShellTab.Explore) }
            }
        }
        fun bar(farm: String) = hasContentDescription("Volcano Dungeon, $farm") and isHeading()
        waitFor("no farm line") { exists(bar("Pelican Farm")) }
        compose.runOnIdle { farmName.value = "Second Farm" }
        waitFor("the bar did not read the renamed farm") { exists(bar("Second Farm")) }
    }

    /** iOS has no `ReportableScreen` for the Cave Guide (`AppShellCoordinator.swift:2823`): no Report button. */
    @Test
    fun theScreenHasNoReportButton() {
        host()
        waitForLoaded()
        assertFalse(exists(hasContentDescription(ItemDetailStrings.REPORT_INCORRECT_INFO, substring = true)))
    }

    // The scroll to the dwarf shop

    /**
     * "Show Dwarf shop" on floor 5 pushes nothing and brings the "Dwarf shop" plank to the top of a short list; the model's
     * target is cleared once it has scrolled, so scrolling away afterwards is not undone.
     */
    @Test
    fun showDwarfShopScrollsToTheShopOnceAndPushesNothing() {
        host(modifier = Modifier.height(500.dp))
        waitForLoaded()
        assertFalse("the shop is already in view", exists(VolcanoTags.shop("bomb")))
        scrollTo(VolcanoTags.floor(5))
        runAction(VolcanoTags.floor(5), "Show Dwarf shop")
        waitFor("the list did not go to the shop") { exists(VolcanoTags.shop("bomb")) }
        waitFor("the target was not consumed") { models.single().state.value.scrollTarget == null }
        assertEquals("Show Dwarf shop pushed something", emptyList<String>(), pushed.toList())
        assertEquals("Show Dwarf shop opened an item", emptyList<String>(), opened.toList())
        assertFalse("the floors stayed in view above the plank", exists(VolcanoTags.floor(1)))
        // The plank itself is at the top of the list: it is drawn, and the floor row above it is not.
        assertTrue("the Dwarf shop plank is not on screen", exists(hasText(VolcanoModel.DWARF_SHOP_TITLE), unmerged = true))
        assertFalse("floor 10 is still in view above the plank", exists(VolcanoTags.floor(10)))
        // Scrolling away is not undone: the target was consumed.
        compose.onNodeWithTag(VolcanoTags.LIST).performScrollToNode(hasTestTag(VolcanoTags.floor(10)))
        compose.waitForIdle()
        assertTrue(exists(VolcanoTags.floor(10)))
        assertFalse("the list jumped back to the shop", exists(VolcanoTags.shop("bomb")))
    }

    /**
     * ASV-672: in columns the floors share lines, so the plank's lazy item is not its one-column index; the scroll still
     * brings the plank to the top of the list.
     */
    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun showDwarfShopScrollsToTheShopInColumns() {
        host(modifier = Modifier.height(300.dp))
        waitForLoaded()
        scrollTo(VolcanoTags.floor(5))
        assertEquals("floors in columns", left(VolcanoTags.floor(1)) != left(VolcanoTags.floor(5)), true)
        runAction(VolcanoTags.floor(5), "Show Dwarf shop")
        waitFor("the target was not consumed") { models.single().state.value.scrollTarget == null }
        compose.waitForIdle()
        val plank = compose.onNodeWithContentDescription(VolcanoModel.DWARF_SHOP_TITLE).getUnclippedBoundsInRoot()
        val list = compose.onNodeWithTag(VolcanoTags.LIST).getUnclippedBoundsInRoot()
        assertTrue("the plank is ${plank.top - list.top} from the top", plank.top - list.top in 0.dp..2.dp)
    }

    private fun left(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().left

    /** The index the scroll goes to is the plank's: the header, the banner and Forge item, "Floors" and the rows. */
    @Test
    fun theShopPlankIndexCountsEveryItemAbove() {
        val rows = rows(monstersOpen = true)
        val base = com.pickledgames.stardewvalleyguide.caveguide.VolcanoState(
            isLoaded = true,
            lockedBanner = "b",
            forgeText = "f",
            rows = rows,
            shopRows = listOf(com.pickledgames.stardewvalleyguide.caveguide.VolcanoShopRow("a", "(O)1", "A", "1g", "s")),
        )
        assertEquals("header, lines, plank, 10 floors", 13, shopPlankIndex(base))
        assertEquals("no lines item", 12, shopPlankIndex(base.copy(lockedBanner = null, forgeText = null)))
        assertEquals("the forge line alone is an item", 13, shopPlankIndex(base.copy(lockedBanner = null)))
        assertEquals("one empty-state row for the floors", 4, shopPlankIndex(base.copy(rows = emptyList(), emptyState = ListEmptyState.NoMatches)))
        assertNull("no shop, no plank", shopPlankIndex(base.copy(shopRows = emptyList())))
    }

    // Restore

    /** Back keeps the page: after a restore the search text and the model's search are as left. */
    @Test
    fun aRestoredScreenKeepsItsSearch() {
        val restoration = StateRestorationTester(compose)
        host(tester = restoration)
        waitForLoaded()
        field().performTextInput("forge")
        waitFor("the search did not narrow") { models.single().state.value.search == "forge" }
        compose.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { models.size == 2 }
        waitForRows()
        assertEquals("forge", fieldText())
        assertEquals("forge", models.last().search.value)
        waitFor("the restored list lost its filter") { models.last().state.value.shownFloors == listOf(10) }
    }

    /** The open "Sort & filter" sheet is saved too. */
    @Test
    fun aRestoredScreenKeepsItsOpenSheet() {
        val restoration = StateRestorationTester(compose)
        host(tester = restoration)
        waitForLoaded()
        compose.onNode(hasContentDescription("Sort & filter", substring = true)).performClick()
        val completed = hasText("Hide completed")
        waitFor("the sheet did not open") { exists(completed, unmerged = true) }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the sheet was lost") { exists(completed, unmerged = true) }
    }

    /**
     * Back keeps the page's scroll (iOS keeps the controller): in a short window scrolled to the last shop row, a
     * restore puts the list back there although the rows arrive after the first measure (header only).
     */
    @Test
    fun aRestoredScreenKeepsItsScroll() {
        val restoration = StateRestorationTester(compose)
        host(tester = restoration, modifier = Modifier.height(500.dp))
        waitForLoaded()
        val last = models.single().state.value.shopRows.last().id
        scrollTo(VolcanoTags.shop(last))
        assertFalse("the list did not scroll", exists(VolcanoTags.floor(10)))

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { models.size == 2 }
        waitFor("the restored list lost its scroll") { exists(VolcanoTags.shop(last)) }
        assertFalse("the restored list went back to the top", exists(VolcanoTags.floor(10)))
        assertNull("a rebuilt model scrolled to the shop again", models.last().state.value.scrollTarget)
    }

    // Model lifetime

    /** iOS `viewWillAppear`: a choice saved while the list is covered shows when it resumes (`menu.reload()`). */
    @Test
    fun aListTakesTheSavedChoicesWhenItResumes() {
        host()
        waitForLoaded()
        val model = models.single()
        assertEquals(ListSort.IN_GAME, model.menu.options.value.sort)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ListDisplayOptionsStore(listPreferences).save(model.menu.options.value.copy(showCompleted = false), VolcanoModel.LIST_ID)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("the list did not take the saved choice") { !model.menu.options.value.showCompleted }
    }

    /**
     * A screen that leaves clears its openers by identity (A22): once off the screen, the model opens no item, shows no
     * monster and opens no Forge; while shown, each pushes its route on the screen's tab.
     */
    @Test
    fun aScreenThatLeavesOpensNothing() {
        val visible = mutableStateOf(true)
        val body = content(REAL)
        compose.setContent { if (visible.value) body() }
        waitForLoaded()
        val model = models.single()
        val monster = CaveAreaAction("Show Magma Sprite", CaveAreaAction.Target.Monster("magma-sprite"))
        compose.runOnIdle {
            model.openItem("a")
            model.perform(monster)
            model.perform(CaveAreaAction("Open Forge", CaveAreaAction.Target.Forge))
        }
        assertEquals(listOf("a"), opened.toList())
        assertEquals(listOf("tab/Explore/monster/magma-sprite", CaveGuideRoutes.forge(ShellTab.Explore)), pushed.toList())
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        assertNull("openForge outlived the screen", model.openForge)
        compose.runOnIdle {
            model.openItem("b")
            model.perform(monster)
            model.perform(CaveAreaAction("Open Forge", CaveAreaAction.Target.Forge))
        }
        assertEquals("a screen that left still opened", listOf("a"), opened.toList())
        assertEquals("a screen that left still pushed", 2, pushed.size)
    }

    /** A monster name's id the table does not hold pushes nothing (iOS `pushMonsterDetail`). */
    @Test
    fun anUnknownMonsterPushesNothing() {
        host()
        waitForLoaded()
        compose.runOnIdle { models.single().perform(CaveAreaAction("Show Nobody", CaveAreaAction.Target.Monster("not-a-monster"))) }
        assertEquals(emptyList<String>(), pushed.toList())
    }

    /** A farm switch builds a new model on a new scope (A13, A14): the other farm's reached floors are shown. */
    @Test
    fun aFarmSwitchShowsTheOtherFarmsFloors() {
        val other = runBlocking { withTimeout(TIMEOUT) { store.createFarm("Second", FarmType.Standard) } }
        runBlocking {
            withTimeout(TIMEOUT) {
                com.pickledgames.stardewvalleyguide.caveguide.VolcanoProgress(
                    REAL.caveAreas.volcanoFloors, REAL.caveAreas.volcanoDwarfShop, store, other,
                ).toggle(REAL.caveAreas.volcanoFloors.first { it.floor == 7 })
                store.selectFarm(farm)
            }
        }
        host()
        waitFor("the first farm's floors are not drawn") { exists(VolcanoTags.floor(1)) }
        assertEquals(farm, models.last().farmId)
        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(other) } }
        waitFor("no second model for the other farm") {
            shadowOf(Looper.getMainLooper()).idle()
            models.last().farmId == other
        }
        scrollTo(VolcanoTags.floor(7))
        waitFor("the other farm's floor 7 is not Reached") {
            exists(VolcanoTags.floor(7)) && stateOf(VolcanoTags.floor(7)) == "Reached"
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val FLOORS = listOf(1, 5, 10)
        val REAL: CaveGuideTables get() = MinesFixtures.REAL
    }
}
