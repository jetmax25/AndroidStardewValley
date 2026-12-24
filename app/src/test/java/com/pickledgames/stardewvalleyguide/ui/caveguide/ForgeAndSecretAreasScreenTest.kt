package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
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
import com.pickledgames.stardewvalleyguide.caveguide.ForgeModel
import com.pickledgames.stardewvalleyguide.caveguide.ForgeTarget
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.caveguide.SecretAreasModel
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
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-579: the Forge and secret-area screens over the shipped tables and a Room [FarmStore]. Ports by name iOS
 * `CaveAreasScreenTests.swift` (at `034ccf35`) `:372` `testAForgeRowAndASecretAreaRowAreOneStopWithTheirChips`, `:524`
 * `testTheRenderedForgeScreenDrawsThePillsAndAPillNarrowsTheList` and `:550`
 * `testTheRenderedSecretAreasScreenListsEveryAreaAndChecksOne`, the two rows' half of `:396`
 * `testEveryDrawnChipKindIsAButtonThatActs`, and the write half of `CaveGuideWiringTests.swift:98`
 * ([theVolcanoAndSecretAreaBoxesWriteTheStore]; its ad-hook counts are not counted here). The loading state (LANES rule 6), the
 * saved search, sheet, scroll and pill, whitespace-only searches, the farm switch, the openers cleared when a screen
 * leaves (A22), the saved choices taken on resume, the empty states and "no Report button" are Android's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class ForgeAndSecretAreasScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("forge-areas-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private var farm = 0L

    /** What a hosted screen asked to open, and the models it built. */
    private val opened = mutableListOf<String>()
    private val forgeModels = mutableListOf<ForgeModel>()

    /** Each Forge model's search as it was built, before any effect could push the field's text into it. */
    private val builtSearches = mutableListOf<String>()
    private val areaModels = mutableListOf<SecretAreasModel>()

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
        push = { fail("the screen pushed $it") },
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
    )

    private fun themed(content: @Composable () -> Unit): @Composable () -> Unit {
        val environment = shellTestEnvironment(guideData, store)
        return { StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { content() } } }
    }

    private fun forgeContent(tables: CaveGuideTables?, modifier: Modifier = Modifier): @Composable () -> Unit {
        val deps = deps()
        return themed { ForgeScreen(tables, deps, modifier, onModelBuilt = { forgeModels += it; builtSearches += it.state.value.search }) }
    }

    private fun areasContent(tables: CaveGuideTables?, modifier: Modifier = Modifier): @Composable () -> Unit {
        val deps = deps()
        return themed { SecretAreasScreen(tables, deps, modifier, onModelBuilt = { areaModels += it; onBuilt() }) }
    }

    /** As the route loads them: no tables for the first frame, then the shipped ones. */
    private fun lateForgeContent(modifier: Modifier): @Composable () -> Unit {
        val deps = deps()
        return themed {
            var tables by remember { mutableStateOf<CaveGuideTables?>(null) }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                withFrameNanos { }
                tables = REAL
            }
            ForgeScreen(tables, deps, modifier, onModelBuilt = { forgeModels += it; builtSearches += it.state.value.search })
        }
    }

    private fun host(body: @Composable () -> Unit, tester: StateRestorationTester? = null) {
        if (tester != null) tester.setContent(body) else compose.setContent(body)
    }

    private fun waitForForge() = waitFor("the Forge's rows are not drawn") { exists(forgeRows()) }

    private fun waitForAreas() = waitFor("the areas are not drawn") { exists(areaRows()) }

    private fun forgeRows() = tagged("caveGuide.forge.") { it != ForgeTags.LIST }

    private fun areaRows() = tagged("caveGuide.secretArea.") { true }

    private fun tagged(prefix: String, keep: (String) -> Boolean) = SemanticsMatcher("a $prefix row") {
        val tag = it.config.getOrNull(SemanticsProperties.TestTag)
        tag != null && tag.startsWith(prefix) && keep(tag) && ".chip." !in tag && !tag.endsWith(".box")
    }

    private fun drawnRows(matcher: SemanticsMatcher): List<String> = compose.onAllNodes(matcher).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.TestTag] }

    private fun field(placeholder: String) = compose.onNode(hasSetTextAction() and hasContentDescription(placeholder))

    private fun fieldText(placeholder: String): String =
        field(placeholder).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun pill(title: String) = compose.onNode(hasContentDescription(title))

    private fun selected(title: String): Boolean? =
        pill(title).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected)

    private fun stateOf(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun descriptionOf(tag: String): String = compose.onNodeWithTag(tag).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

    private fun actions(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config.getOrNull(SemanticsActions.CustomActions).orEmpty()

    private fun clickRow(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun child(tag: String): SemanticsNodeInteraction = compose.onNodeWithTag(tag, useUnmergedTree = true)

    private fun stored(domain: String, farmId: Long = farm): Set<String> =
        runBlocking { withTimeout(TIMEOUT) { store.completedIds(farmId, domain).first() } }

    private fun scrollTo(list: String, tag: String) {
        var last: Throwable? = null
        try {
            compose.waitUntil(TIMEOUT) {
                last = runCatching { compose.onNodeWithTag(list).performScrollToNode(hasTestTag(tag)) }.exceptionOrNull()
                last == null && exists(tag)
            }
        } catch (e: Throwable) {
            // Built after the wait, so it carries the last scroll's failure.
            fail("the list did not scroll to $tag (${e::class.simpleName}; last failure: ${last?.message?.take(300)})")
        }
        compose.waitForIdle()
    }

    private fun saved(listId: String): ListDisplayOptions = ListDisplayOptionsStore(listPreferences).options(listId)

    private fun forgeRowModels() = ForgeModel(
        tables = REAL,
        displayOptions = ListDisplayOptionsStore(listPreferences),
        scope = room.scope(Dispatchers.Default),
        openItem = {},
    ).state.value.rows

    private fun areaRowModels() = SecretAreasModel(
        tables = REAL,
        store = store,
        farmId = farm,
        displayOptions = ListDisplayOptionsStore(listPreferences),
        scope = room.scope(Dispatchers.Default),
        openItem = {},
    ).let { model ->
        val end = System.currentTimeMillis() + TIMEOUT
        while (!model.state.value.isLoaded && System.currentTimeMillis() < end) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue("the rows model never loaded", model.state.value.isLoaded)
        model.state.value.rows
    }

    // The rows

    /**
     * iOS `testAForgeRowAndASecretAreaRowAreOneStopWithTheirChips`: Artful is one node with its label and custom actions
     * "Open Prismatic Shard", "Open Cinder Shard" (the second opens `(O)848`), with no click, state or selection; the
     * Sewers is one node, state "Not done", custom action "Open Rusty Key" (opens `(UNSOURCED)RustyKey`; iOS's "Mark
     * done" is the node's click here), and its click toggles once. The state words are spoken only, never drawn.
     */
    @Test
    fun aForgeRowAndASecretAreaRowAreOneStopWithTheirChips() {
        val artful = forgeRowModels().first { it.name == "Artful" }
        val sewers = areaRowModels().first { it.id == "sewers" }
        val performed = mutableListOf<CaveAreaAction>()
        var toggles = 0
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    ForgeRowView(artful, perform = { performed += it })
                    SecretAreaRowView(sewers, toggle = { toggles++ }, perform = { performed += it })
                }
            }
        }
        val forge = ForgeTags.row(artful.id)
        val area = SecretAreasTags.row("sewers")
        for (tag in listOf(forge, area)) {
            assertEquals("$tag is not one stop", 1, compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)
            assertTrue("$tag has child nodes", compose.onNodeWithTag(tag).fetchSemanticsNode().children.isEmpty())
        }
        assertEquals(
            "Artful, Special moves recharge twice as fast., For: Weapons, Cost: Prismatic Shard ×1, Cinder Shard ×20",
            descriptionOf(forge),
        )
        assertEquals(listOf("Open Prismatic Shard", "Open Cinder Shard"), actions(forge).map { it.label })
        compose.runOnIdle { actions(forge)[1].action() }
        assertEquals(listOf<CaveAreaAction.Target>(CaveAreaAction.Target.Item("(O)848")), performed.map { it.target })
        val config = compose.onNodeWithTag(forge).fetchSemanticsNode().config
        assertNull("a Forge row has a click", config.getOrNull(SemanticsActions.OnClick))
        assertNull("a Forge row has a state", config.getOrNull(SemanticsProperties.StateDescription))
        assertNull("a Forge row is selectable", config.getOrNull(SemanticsProperties.Selected))
        assertNull("a Forge row has a role", config.getOrNull(SemanticsProperties.Role))

        assertEquals(sewers.accessibilityLabel, descriptionOf(area))
        assertEquals("Not done", stateOf(area))
        assertEquals(false, compose.onNodeWithTag(area).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        assertEquals(listOf("Open Rusty Key"), actions(area).map { it.label })
        compose.runOnIdle { actions(area)[0].action() }
        assertEquals(CaveAreaAction.Target.Item("(UNSOURCED)RustyKey"), performed.last().target)
        clickRow(area)
        assertEquals("the click did not toggle once", 1, toggles)
        assertFalse("the state is drawn as text", drawn("Not done"))
        assertTrue("the name is drawn", drawn("The Sewers"))
        assertTrue("the Forge's lines are drawn", drawn("For: Weapons"))
    }

    /** The chips and the box are touch targets of at least 44 dp, measured on their own tagged nodes. */
    @Test
    fun theChipsAndTheBoxAre44dpTargets() {
        val artful = forgeRowModels().first { it.name == "Artful" }
        val sewers = areaRowModels().first { it.id == "sewers" }
        val performed = mutableListOf<String>()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    ForgeRowView(artful, perform = { performed += it.name })
                    SecretAreaRowView(sewers, toggle = {}, perform = { performed += it.name })
                }
            }
        }
        val forge = ForgeTags.row(artful.id)
        val area = SecretAreasTags.row("sewers")
        val targets = listOf(
            CaveAreaTags.itemChip(forge, 0),
            CaveAreaTags.itemChip(forge, 1),
            CaveAreaTags.itemChip(area, 0),
            CaveAreaTags.box(area),
        )
        for (tag in targets) {
            child(tag).assertWidthIsAtLeast(44.dp)
            child(tag).assertHeightIsAtLeast(44.dp)
        }
        for (tag in targets.take(3)) child(tag).performClick()
        assertEquals(listOf("Open Prismatic Shard", "Open Cinder Shard", "Open Rusty Key"), performed)
    }

    // The Forge

    /**
     * iOS `testTheRenderedForgeScreenDrawsThePillsAndAPillNarrowsTheList`: the placeholder "Search enchantments", the
     * "Applies to" pills ("All" on), 26 rows; "Rings" leaves only "Combined Rings" and saves `ring-combine`.
     */
    @Test
    @Config(qualifiers = "w411dp-h9000dp")
    fun theRenderedForgeScreenDrawsThePillsAndAPillNarrowsTheList() {
        host(forgeContent(REAL))
        waitForForge()
        assertEquals("Search enchantments", ForgeModel.PLACEHOLDER)
        field(ForgeModel.PLACEHOLDER).assertExists()
        assertTrue("no Applies to row", described("Applies to"))
        for (title in PILL_TITLES) {
            assertTrue("no $title pill", described(title))
            assertEquals("$title selected", title == "All", selected(title))
            // Height only: Robolectric measures text too narrow for a short word's pill width to mean anything.
            pill(title).assertHeightIsAtLeast(44.dp)
        }
        assertEquals(26, drawnRows(forgeRows()).size)
        assertEquals(26, forgeModels.single().state.value.rows.size)

        pill("Rings").performClick()
        waitFor("the pill did not narrow the list") { drawnRows(forgeRows()).size == 1 }
        assertEquals(true, selected("Rings"))
        assertEquals(false, selected("All"))
        assertEquals(
            "Combined Rings, Joins two different rings into one that keeps both effects., For: Rings, Cost: Cinder Shard ×20",
            descriptionOf(drawnRows(forgeRows()).single()),
        )
        assertEquals("ring-combine", saved(ForgeModel.LIST_ID).extras[ForgeModel.APPLIES_TO_EXTRA])
    }

    /** Each row's chips open their items through the screen (touch), and the Forge pushes nothing. */
    @Test
    fun aForgeChipOnTheScreenOpensItsItem() {
        host(forgeContent(REAL))
        waitForForge()
        val artful = forgeModels.single().state.value.rows.first { it.name == "Artful" }
        scrollTo(ForgeTags.LIST, ForgeTags.row(artful.id))
        child(CaveAreaTags.itemChip(ForgeTags.row(artful.id), 1)).performClick()
        assertEquals(listOf("(O)848"), opened.toList())
    }

    /** "Sort & filter" holds "By item" and A-Z, not the pills the header already shows. */
    @Test
    fun theForgesSheetHoldsTheSortAndNotThePills() {
        host(forgeContent(REAL))
        waitForForge()
        compose.onNode(hasContentDescription("Sort & filter", substring = true)).performClick()
        waitFor("the sheet did not open") { described("By item") }
        assertTrue(described("A–Z"))
        assertEquals("the pills repeat in the sheet", 1, compose.onAllNodes(hasContentDescription("Rings")).fetchSemanticsNodes().size)
        pill("A–Z").performClick()
        waitFor("A-Z did not reach the model") { forgeModels.single().state.value.options.sort == ListSort.ALPHABETICAL }
    }

    /** A search with no match draws the no-matches row, whose click clears the search and the pill. */
    @Test
    fun theForgesNoMatchesRowClearsTheSearchAndThePill() {
        host(forgeContent(REAL))
        waitForForge()
        pill("Axe").performClick()
        field(ForgeModel.PLACEHOLDER).performTextInput("zzz")
        waitFor("no no-matches row") { exists(hasText(ListEmptyState.NoMatches.message)) }
        assertFalse(exists(forgeRows()))
        compose.onNode(hasText(ListEmptyState.NoMatches.message)).performClick()
        waitFor("the no-matches row stayed") { !exists(hasText(ListEmptyState.NoMatches.message)) }
        waitForForge()
        assertEquals("", fieldText(ForgeModel.PLACEHOLDER))
        waitFor("the pill stayed") { selected("All") == true }
        assertNull(saved(ForgeModel.LIST_ID).extras[ForgeModel.APPLIES_TO_EXTRA])
    }

    /** A whitespace-only search is trimmed (ASV-241): every enchantment stays. */
    @Test
    fun aWhitespaceOnlySearchFiltersNoEnchantment() {
        host(forgeContent(REAL))
        waitForForge()
        field(ForgeModel.PLACEHOLDER).performTextInput("  ")
        waitFor("the model did not take the search") { forgeModels.single().state.value.search == "  " }
        assertEquals("  ", fieldText(ForgeModel.PLACEHOLDER))
        assertEquals(26, forgeModels.single().state.value.rows.size)
        assertNull(forgeModels.single().state.value.emptyState)
        assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
    }

    /**
     * LANES rule 6: while the tables load only the header draws, with the field and the "Applies to" pills already there
     * (the saved one on), no row and no model.
     */
    @Test
    fun whileTheTablesLoadOnlyTheForgesHeaderDraws() {
        ListDisplayOptionsStore(listPreferences).save(
            ListDisplayOptions().withExtra(ForgeModel.APPLIES_TO_EXTRA, ForgeTarget.HOE.raw), ForgeModel.LIST_ID,
        )
        host(forgeContent(tables = null))
        compose.waitForIdle()
        field(ForgeModel.PLACEHOLDER).assertExists()
        assertTrue("no pill row", described("Applies to"))
        for (title in PILL_TITLES) assertEquals("$title selected", title == "Hoe", selected(title))
        assertFalse("a row drew before the tables", exists(forgeRows()))
        assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
        assertTrue(forgeModels.isEmpty())
    }

    /** The loading pills are the model's own: the same words in the same order, the same one on. */
    @Test
    fun theLoadingPillsMatchTheModelsPills() {
        for (target in listOf<ForgeTarget?>(null) + ForgeTarget.entries) {
            val model = ForgeModel(
                REAL, ListDisplayOptionsStore(listPreferences), room.scope(Dispatchers.Default), openItem = {},
            )
            model.setAppliesTo(target)
            assertEquals(model.menu.layout(listOf(ForgeModel.APPLIES_TO_SECTION_KEY)).pillSections(), loadingPills(target?.raw))
        }
    }

    /** The B1 fix at the model: its first state already has the passed search and the saved "Applies to" pick. */
    @Test
    fun theForgesFirstStateHasTheSearchAndTheSavedPill() {
        ListDisplayOptionsStore(listPreferences).save(
            ListDisplayOptions().withExtra(ForgeModel.APPLIES_TO_EXTRA, ForgeTarget.AXE.raw), ForgeModel.LIST_ID,
        )
        // A scope that never runs: only the value made in the constructor is read.
        val idle = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined + kotlinx.coroutines.Job().apply { cancel() })
        val state = ForgeModel(REAL, ListDisplayOptionsStore(listPreferences), idle, initialSearch = "er", openItem = {}).state.value
        assertEquals("er", state.search)
        assertEquals(ForgeTarget.AXE, state.appliesTo)
        assertTrue(state.rows.size < 26)
    }

    /** The count the "Sort & filter" button speaks; null while nothing is off its default. */
    private fun sheetCount(): String? = compose.onNode(hasContentDescription("Sort & filter"))
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    /** "Sort & filter · n" counts the Forge's sheet sections off their default: the sort, never the inline pills. */
    @Test
    fun theForgesSheetButtonCountsTheSortAndNotThePills() {
        host(forgeContent(REAL))
        waitForForge()
        pill("Axe").performClick()
        waitFor("the pill was not picked") { selected("Axe") == true }
        assertNull(sheetCount())
        assertTrue(drawn("Sort & filter"))
        compose.runOnIdle { forgeModels.single().menu.update { it.copy(sort = ListSort.ALPHABETICAL) } }
        waitFor("the button did not count the sort") { sheetCount() == "1" }
        assertTrue(drawn("Sort & filter · 1"))
    }

    /** The areas' button counts a section off its default. */
    @Test
    fun theSecretAreasSheetButtonCountsAChangedSection() {
        host(areasContent(REAL))
        waitForAreas()
        assertNull(sheetCount())
        assertTrue(drawn("Sort & filter"))
        compose.runOnIdle { areaModels.single().menu.update { it.copy(sort = ListSort.ALPHABETICAL) } }
        waitFor("the button did not count the sort") { sheetCount() == "1" }
        assertTrue(drawn("Sort & filter · 1"))
    }

    /**
     * The box's write survives the screen leaving at once ([com.pickledgames.stardewvalleyguide.ui.design.launchEdit],
     * A13): with Room's thread held so the write is still under way, the box is clicked and the screen removed. A plain
     * `launch` is cancelled with the screen and stores nothing.
     */
    @Test
    fun leavingAtOnceCannotCancelASecretAreasWrite() {
        val visible = mutableStateOf(true)
        val body = areasContent(REAL)
        compose.setContent { if (visible.value) body() }
        waitForAreas()
        val click = compose.onNodeWithTag(SecretAreasTags.row("quarry-mine"))
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action
        compose.waitForIdle()
        val release = CountDownLatch(1)
        room.db.queryExecutor.execute { release.await(GATE_SECONDS, TimeUnit.SECONDS) }
        try {
            compose.runOnUiThread { click?.invoke() }
            compose.runOnUiThread { visible.value = false }
            compose.waitForIdle()
            assertFalse(exists(areaRows()))
        } finally {
            release.countDown()
        }
        waitFor("leaving cancelled the write") { stored(CaveGuideDomains.CAVE_AREAS) == setOf("quarry-mine") }
    }

    /**
     * The model's scope is keyed as the model is (A14): after a farm switch the old farm's model is cancelled, so a new
     * search on it no longer reaches its state.
     */
    @Test
    fun aFarmSwitchCancelsTheOldAreasModel() {
        val other = runBlocking { withTimeout(TIMEOUT) { store.createFarm("Second", FarmType.Standard) } }
        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(farm) } }
        host(areasContent(REAL))
        waitForAreas()
        val old = areaModels.last()
        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(other) } }
        waitFor("no second model for the other farm") {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            areaModels.last().farmId == other && areaModels.last().state.value.isLoaded
        }
        val new = areaModels.last()
        compose.runOnIdle {
            old.search.value = "Krobus"
            new.search.value = "Krobus"
        }
        // The live model taking the search shows the flows have run.
        waitFor("the new model did not take the search") { new.state.value.search == "Krobus" }
        compose.waitForIdle()
        assertEquals("the old farm's model still collects", "", old.state.value.search)
    }

    // The secret areas

    /**
     * iOS `testTheRenderedSecretAreasScreenListsEveryAreaAndChecksOne`: the placeholder "Search areas", no pills, every
     * area's row; clicking "Quarry Mine" stores `quarry-mine` in `caveAreas` and the row reads "Done".
     */
    @Test
    fun theRenderedSecretAreasScreenListsEveryAreaAndChecksOne() {
        host(areasContent(REAL))
        waitForAreas()
        assertEquals("Search areas", SecretAreasModel.PLACEHOLDER)
        field(SecretAreasModel.PLACEHOLDER).assertExists()
        assertFalse(described("Applies to"))
        val rows = areaModels.single().state.value.rows
        assertEquals(REAL.caveAreas.caveSecretAreas.size, rows.size)
        for (row in rows) {
            scrollTo(SecretAreasTags.LIST, SecretAreasTags.row(row.id))
            assertEquals(row.accessibilityLabel, descriptionOf(SecretAreasTags.row(row.id)))
        }
        val quarry = SecretAreasTags.row("quarry-mine")
        scrollTo(SecretAreasTags.LIST, quarry)
        assertEquals("Not done", stateOf(quarry))
        clickRow(quarry)
        waitFor("Quarry Mine did not read Done") { stateOf(quarry) == "Done" }
        assertEquals(setOf("quarry-mine"), stored(CaveGuideDomains.CAVE_AREAS))
        assertFalse("the state is drawn as text", drawn("Done"))
        // The visible box unchecks it.
        child(CaveAreaTags.box(quarry)).performClick()
        waitFor("the box did not clear") { stored(CaveGuideDomains.CAVE_AREAS).isEmpty() }
    }

    /** A chip on the screen opens its item. */
    @Test
    fun aSecretAreasChipOnTheScreenOpensItsItem() {
        host(areasContent(REAL))
        waitForAreas()
        val sewers = SecretAreasTags.row("sewers")
        scrollTo(SecretAreasTags.LIST, sewers)
        child(CaveAreaTags.itemChip(sewers, 0)).performClick()
        assertEquals(listOf("(UNSOURCED)RustyKey"), opened.toList())
        assertEquals("the chip checked the box", emptySet<String>(), stored(CaveGuideDomains.CAVE_AREAS))
    }

    /**
     * The write half of iOS `CaveGuideWiringTests.swift:98` (its ad-hook counts are not counted here): a Forge pill and search write
     * nothing to the tracker; the Volcano floor 10 box stores `volcano-10` and the Forge line reads "Forge reached"; the
     * Sewers box stores `sewers`.
     */
    @Test
    fun theVolcanoAndSecretAreaBoxesWriteTheStore() {
        var screen by mutableStateOf(0)
        val deps = deps()
        val volcanoModels = mutableListOf<VolcanoModel>()
        host(
            themed {
                when (screen) {
                    0 -> ForgeScreen(REAL, deps, onModelBuilt = { forgeModels += it })
                    1 -> VolcanoScreen(REAL, deps, ShellTab.Explore, onModelBuilt = { volcanoModels += it })
                    else -> SecretAreasScreen(REAL, deps)
                }
            },
        )
        waitForForge()
        pill("Axe").performClick()
        field(ForgeModel.PLACEHOLDER).performTextInput("swift")
        waitFor("the search did not narrow") { forgeModels.single().state.value.search == "swift" }
        assertEquals("axe", saved(ForgeModel.LIST_ID).extras[ForgeModel.APPLIES_TO_EXTRA])
        for (domain in CaveGuideDomains.ALL) assertEquals("$domain was written", emptySet<String>(), stored(domain))

        compose.runOnIdle { screen = 1 }
        waitFor("no Volcano rows") { exists(VolcanoTags.floor(1)) }
        scrollTo(VolcanoTags.LIST, VolcanoTags.floor(10))
        child(CaveAreaTags.box(VolcanoTags.floor(10))).performClick()
        waitFor("volcano-10 did not reach the store") { stored(CaveGuideDomains.VOLCANO) == setOf("volcano-10") }
        scrollTo(VolcanoTags.LIST, VolcanoTags.FORGE_STATE)
        waitFor("the Forge line did not follow") { exists(VolcanoTags.FORGE_STATE) && descriptionOf(VolcanoTags.FORGE_STATE) == "Forge reached" }

        compose.runOnIdle { screen = 2 }
        waitForAreas()
        clickRow(SecretAreasTags.row("sewers"))
        waitFor("sewers did not reach the store") { stored(CaveGuideDomains.CAVE_AREAS) == setOf("sewers") }
    }

    /** A whitespace-only search is trimmed (ASV-241): every area stays. */
    @Test
    fun aWhitespaceOnlySearchFiltersNoArea() {
        host(areasContent(REAL))
        waitForAreas()
        field(SecretAreasModel.PLACEHOLDER).performTextInput("  ")
        waitFor("the model did not take the search") { areaModels.single().state.value.search == "  " }
        assertEquals("  ", fieldText(SecretAreasModel.PLACEHOLDER))
        assertEquals(7, areaModels.single().state.value.rows.size)
        assertNull(areaModels.single().state.value.emptyState)
        assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
    }

    /** The no-matches row clears the search; with every area done and hidden, the all-done row shows them again. */
    @Test
    fun theSecretAreasEmptyRowsLeadOut() {
        host(areasContent(REAL))
        waitForAreas()
        field(SecretAreasModel.PLACEHOLDER).performTextInput("zzz")
        waitFor("no no-matches row") { exists(hasText(ListEmptyState.NoMatches.message)) }
        compose.onNode(hasText(ListEmptyState.NoMatches.message)).performClick()
        waitForAreas()
        assertEquals("", fieldText(SecretAreasModel.PLACEHOLDER))

        val model = areaModels.single()
        runBlocking { withTimeout(TIMEOUT) { for (area in REAL.caveAreas.caveSecretAreas) model.toggle(area.id) } }
        compose.runOnIdle { model.menu.update { it.copy(showCompleted = false) } }
        waitFor("no all-done row") { exists(hasText(ListEmptyState.AllDone.message)) }
        compose.onNode(hasText(ListEmptyState.AllDone.message)).performClick()
        waitForAreas()
        assertTrue(model.menu.options.value.showCompleted)
    }

    /**
     * LANES rule 6: with the tables read but the farm's flags not yet (the model built, not loaded), only the header
     * draws: no row and no empty-state row.
     */
    @Test
    fun theSecretAreasDrawOnlyTheirHeaderUntilTheFarmsFlagsAreRead() {
        compose.mainClock.autoAdvance = false
        val release = holdRoomOnceBuilt()
        try {
            host(areasContent(REAL))
            val end = System.currentTimeMillis() + TIMEOUT
            while (areaModels.isEmpty() && System.currentTimeMillis() < end) {
                compose.mainClock.advanceTimeByFrame()
                Thread.sleep(10)
            }
            assertTrue("the model was not built", areaModels.isNotEmpty())
            assertFalse("the model was already loaded", areaModels.single().state.value.isLoaded)
            assertFalse("a row drew before the flags were read", exists(areaRows()))
            assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
            assertFalse(exists(hasText(ListEmptyState.AllDone.message)))
            field(SecretAreasModel.PLACEHOLDER).assertExists()
        } finally {
            release.countDown()
        }
        compose.mainClock.autoAdvance = true
        waitForAreas()
    }

    /** Holds Room's thread from the moment a model is built until the latch is counted down: its rows stay unread. */
    private fun holdRoomOnceBuilt(): CountDownLatch {
        val release = CountDownLatch(1)
        onBuilt = { room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) } }
        return release
    }

    /** While the tables load only the header draws and no model is built. */
    @Test
    fun whileTheTablesLoadOnlyTheAreasHeaderDraws() {
        host(areasContent(tables = null))
        compose.waitForIdle()
        field(SecretAreasModel.PLACEHOLDER).assertExists()
        assertFalse(exists(areaRows()))
        assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
        assertTrue(areaModels.isEmpty())
    }

    // The bar and Report

    /** Each bar reads its title and the farm's name, and the new name once the farm is renamed. */
    @Test
    fun theBarsCarryTheFarmLine() {
        val farmName = MutableStateFlow<String?>("Pelican Farm")
        val environment = buildTestShellEnvironment(
            guideData, store, FeedbackComposer(NoMail), farmName, null, MutableStateFlow(ProgressScope.HOST),
        )
        val deps = deps()
        var areas by mutableStateOf(false)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    if (areas) SecretAreasScreen(REAL, deps) else ForgeScreen(REAL, deps)
                }
            }
        }
        fun bar(title: String, farm: String) = hasContentDescription("$title, $farm") and isHeading()
        waitFor("no Forge farm line") { exists(bar("Forge", "Pelican Farm")) }
        compose.runOnIdle { farmName.value = "Second Farm" }
        waitFor("the Forge bar did not read the renamed farm") { exists(bar("Forge", "Second Farm")) }
        compose.runOnIdle { areas = true }
        waitFor("no areas farm line") { exists(bar("Secret areas", "Second Farm")) }
    }

    /** iOS has no `ReportableScreen` for the Cave Guide (`AppShellCoordinator.swift:2823`): no Report button. */
    @Test
    fun theForgeHasNoReportButton() {
        host(forgeContent(REAL))
        waitForForge()
        assertFalse(exists(hasContentDescription(ItemDetailStrings.REPORT_INCORRECT_INFO, substring = true)))
    }

    @Test
    fun theSecretAreasHaveNoReportButton() {
        host(areasContent(REAL))
        waitForAreas()
        assertFalse(exists(hasContentDescription(ItemDetailStrings.REPORT_INCORRECT_INFO, substring = true)))
    }

    // Restore

    /** Back keeps the page: the search text, the model's search and the saved pill are as left. */
    @Test
    fun aRestoredForgeKeepsItsSearchAndPill() {
        val restoration = StateRestorationTester(compose)
        host(forgeContent(REAL), restoration)
        waitForForge()
        pill("Axe").performClick()
        field(ForgeModel.PLACEHOLDER).performTextInput("swift")
        waitFor("the search did not narrow") { forgeModels.single().state.value.search == "swift" }
        val shown = forgeModels.single().state.value.shownNames

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { forgeModels.size == 2 }
        waitForForge()
        assertEquals("swift", fieldText(ForgeModel.PLACEHOLDER))
        assertEquals("swift", forgeModels.last().search.value)
        assertEquals(true, selected("Axe"))
        waitFor("the restored list lost its filter") { forgeModels.last().state.value.shownNames == shown }
    }

    @Test
    fun aRestoredSecretAreasScreenKeepsItsSearch() {
        val restoration = StateRestorationTester(compose)
        host(areasContent(REAL), restoration)
        waitForAreas()
        field(SecretAreasModel.PLACEHOLDER).performTextInput("Krobus")
        waitFor("the search did not narrow") { areaModels.single().state.value.shownNames == listOf("Mutant Bug Lair") }

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { areaModels.size == 2 }
        waitForAreas()
        assertEquals("Krobus", fieldText(SecretAreasModel.PLACEHOLDER))
        assertEquals("Krobus", areaModels.last().search.value)
        waitFor("the restored list lost its filter") { areaModels.last().state.value.shownNames == listOf("Mutant Bug Lair") }
    }

    @Test
    fun aRestoredForgeKeepsItsOpenSheet() {
        val restoration = StateRestorationTester(compose)
        host(forgeContent(REAL), restoration)
        waitForForge()
        compose.onNode(hasContentDescription("Sort & filter", substring = true)).performClick()
        waitFor("the sheet did not open") { described("By item") }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the sheet was lost") { described("By item") }
    }

    @Test
    fun aRestoredSecretAreasScreenKeepsItsOpenSheet() {
        val restoration = StateRestorationTester(compose)
        host(areasContent(REAL), restoration)
        waitForAreas()
        compose.onNode(hasContentDescription("Sort & filter", substring = true)).performClick()
        waitFor("the sheet did not open") { exists(hasText("Hide completed"), unmerged = true) }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the sheet was lost") { exists(hasText("Hide completed"), unmerged = true) }
    }

    /**
     * Back keeps the page's scroll, past the "Applies to" header: in a short window scrolled to the last enchantment, a
     * restore whose rows arrive after a header-only first frame (as the route's do) puts the list back there.
     */
    @Test
    fun aRestoredForgeKeepsItsScroll() {
        val restoration = StateRestorationTester(compose)
        host(lateForgeContent(Modifier.height(500.dp)), restoration)
        waitForForge()
        val rows = forgeModels.single().state.value.rows
        val first = ForgeTags.row(rows.first().id)
        val last = ForgeTags.row(rows.last().id)
        scrollTo(ForgeTags.LIST, last)
        assertFalse("the list did not scroll", exists(first))

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { forgeModels.size == 2 }
        waitFor("the restored list lost its scroll") { exists(last) }
        assertFalse("the restored list went back to the top", exists(first))
    }

    /** The drawn enchantment rows, top to bottom, each with where it sits: the list's place. */
    private fun forgePlace(): List<Pair<String, Float>> = compose.onAllNodes(forgeRows()).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.TestTag] to it.positionInRoot.y }

    /**
     * A searched Forge keeps its place across a restore: the rebuilt model's first state is already filtered, so the
     * saved scroll settles on the filtered list and not on all 26 rows.
     */
    private fun assertASearchedForgeKeepsItsPlace(query: String) {
        val restoration = StateRestorationTester(compose)
        host(lateForgeContent(Modifier.height(500.dp)), restoration)
        waitForForge()
        field(ForgeModel.PLACEHOLDER).performTextInput(query)
        waitFor("the search did not narrow") {
            forgeModels.single().state.value.let { it.search == query && it.rows.size < 26 }
        }
        val rows = forgeModels.single().state.value.rows
        // Mid-list, not the end: a list clamped at its end comes back to the same place whatever it was first measured on.
        compose.onNodeWithTag(ForgeTags.LIST).performScrollToIndex(SCROLLED_TO)
        compose.waitForIdle()
        val before = forgePlace()
        assertFalse("the list did not scroll", exists(ForgeTags.row(rows.first().id)))

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { forgeModels.size == 2 }
        waitForForge()
        assertEquals("the rebuilt model did not start from the saved search", query, builtSearches.last())
        waitFor("the restored list lost its filter") { forgeModels.last().state.value.rows.size == rows.size }
        compose.waitForIdle()
        assertEquals("\"$query\": the list moved", before, forgePlace())
    }

    @Test
    fun aRestoredForgeSearchedForAKeepsItsScroll() = assertASearchedForgeKeepsItsPlace("a")

    @Test
    fun aRestoredForgeSearchedForErKeepsItsScroll() = assertASearchedForgeKeepsItsPlace("er")

    @Test
    fun aRestoredSecretAreasScreenKeepsItsScroll() {
        val restoration = StateRestorationTester(compose)
        host(areasContent(REAL, Modifier.height(300.dp)), restoration)
        waitForAreas()
        val rows = areaModels.single().state.value.rows
        val first = SecretAreasTags.row(rows.first().id)
        val last = SecretAreasTags.row(rows.last().id)
        scrollTo(SecretAreasTags.LIST, last)
        assertFalse("the list did not scroll", exists(first))

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { areaModels.size == 2 }
        waitFor("the restored list lost its scroll") { exists(last) }
        assertFalse("the restored list went back to the top", exists(first))
    }

    // Model lifetime

    /** iOS `viewWillAppear`: a choice saved while the list is covered shows when it resumes (`menu.reload()`). */
    @Test
    fun theForgeTakesTheSavedChoicesWhenItResumes() {
        host(forgeContent(REAL))
        waitForForge()
        val model = forgeModels.single()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ListDisplayOptionsStore(listPreferences).save(
            model.menu.options.value.withExtra(ForgeModel.APPLIES_TO_EXTRA, ForgeTarget.PAN.raw), ForgeModel.LIST_ID,
        )
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("the Forge did not take the saved pill") { model.state.value.appliesTo == ForgeTarget.PAN }
    }

    @Test
    fun theSecretAreasTakeTheSavedChoicesWhenTheyResume() {
        host(areasContent(REAL))
        waitForAreas()
        val model = areaModels.single()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ListDisplayOptionsStore(listPreferences).save(model.menu.options.value.copy(showCompleted = false), SecretAreasModel.LIST_ID)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("the list did not take the saved choice") { !model.menu.options.value.showCompleted }
    }

    /** A screen that leaves clears its opener by identity (A22): the model then opens nothing. */
    @Test
    fun aForgeThatLeavesOpensNothing() {
        val visible = mutableStateOf(true)
        val body = forgeContent(REAL)
        compose.setContent { if (visible.value) body() }
        waitForForge()
        val model = forgeModels.single()
        compose.runOnIdle { model.perform(open("a")) }
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        compose.runOnIdle { model.perform(open("b")) }
        assertEquals(listOf("a"), opened.toList())
    }

    @Test
    fun secretAreasThatLeaveOpenNothing() {
        val visible = mutableStateOf(true)
        val body = areasContent(REAL)
        compose.setContent { if (visible.value) body() }
        waitForAreas()
        val model = areaModels.single()
        compose.runOnIdle { model.perform(open("a")) }
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        compose.runOnIdle { model.perform(open("b")) }
        assertEquals(listOf("a"), opened.toList())
    }

    private fun open(id: String) = CaveAreaAction("Open $id", CaveAreaAction.Target.Item(id))

    /** A farm switch builds a new model on a new scope (A13, A14): the other farm's opened areas are shown. */
    @Test
    fun aFarmSwitchShowsTheOtherFarmsAreas() {
        val other = runBlocking { withTimeout(TIMEOUT) { store.createFarm("Second", FarmType.Standard) } }
        runBlocking {
            withTimeout(TIMEOUT) {
                store.setCompleted(other, CaveGuideDomains.CAVE_AREAS, "sewers", true)
                store.selectFarm(farm)
            }
        }
        host(areasContent(REAL))
        waitForAreas()
        assertEquals(farm, areaModels.last().farmId)
        assertEquals("Not done", stateOf(SecretAreasTags.row("sewers")))
        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(other) } }
        waitFor("no second model for the other farm") {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            areaModels.last().farmId == other
        }
        waitFor("the other farm's Sewers is not Done") {
            exists(SecretAreasTags.row("sewers")) && stateOf(SecretAreasTags.row("sewers")) == "Done"
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** The list item (the header is 0) the searched Forge is scrolled to. */
        const val SCROLLED_TO = 4

        /** How long Room's thread is held at most. */
        const val GATE_SECONDS = 3L
        val PILL_TITLES = listOf("All", "Weapons", "Innate", "Rings", "Axe", "Fishing rod", "Hoe", "Pickaxe", "Watering can", "Pan")
        val REAL: CaveGuideTables get() = MinesFixtures.REAL
    }
}
