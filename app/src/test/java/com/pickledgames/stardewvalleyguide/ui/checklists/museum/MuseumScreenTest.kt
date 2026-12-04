package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-215: the Museum list ([MuseumScreen]) over the real `Museum.json`, the item graph and an in-memory Room, opened
 * from the Checklists hub in the shell for the ticket's criteria (every route asserted with
 * [ShellNavigator.currentRoute]), and on its own for the ports of iOS `MuseumDisplayOptionsTests` (`034ccf35`) that
 * ASV-205 left to the screen. The window is tall enough that every row and plank is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class MuseumScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("museum-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var nav: NavHostController
    private var farmId: Long = 0
    private val openedItems = mutableListOf<String>()
    private val pushed = mutableListOf<String>()

    /** Bumped to recreate the screen: a new composition reads the store again, as a new screen does. */
    private var generation by mutableIntStateOf(0)

    @Before
    fun setUp() {
        // The shell's screens read the app's own options file (ListDisplayOptionsStore.create).
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell, on the Checklists tab, with the hub's "Museum" row tapped. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(MuseumStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForRows()
    }

    /** The screen alone, its openers recorded. */
    private fun show() {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = { openedItems += it },
            push = { pushed += it },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                key(generation) { WithTestShell(deps.farmStore, deps.guideData) { MuseumScreen(deps, ShellTab.Checklists) } }
            }
        }
        waitForRows()
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(MuseumListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** The donation rows' names, top to bottom. */
    private fun rows(): List<String> = compose.onAllNodesWithTag(MuseumListMetric.ROW_TAG).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single()
    }

    private fun row(name: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(MuseumListMetric.ROW_TAG) and hasContentDescription(name))

    /** The planks drawn, as TalkBack reads them ("Minerals, 0 of 53"). */
    private fun planks(): List<String> = MuseumCategory.entries.flatMap { category ->
        compose.onAllNodes(hasContentDescription("${category.sectionTitle}, ", substring = true))
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single() }
            .filter { Regex("${category.sectionTitle}, \\d+ of \\d+").matches(it) }
    }

    /** An inline pill of the header (never the sheet's), by its row's words and its own. */
    private fun pill(row: String, words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    )

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(name: String) {
        row(name).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private fun mineralIds(): List<String> = runBlocking {
        guideData.museum().rows.filter { it.kind == MuseumCategory.MINERAL.raw }.map { it.id }
    }

    // Ticket criteria

    @Test
    fun theHubsMuseumRow_opensIt_withThreePlanksOnANewFarm() {
        openFromTheHub()

        assertEquals("tab/Checklists/museum", route())
        compose.onNodeWithContentDescription("${MuseumStrings.TITLE}, Test Farm").assertExists()
        assertEquals(listOf("Minerals, 0 of 53", "Lost Books, 0 of 21", "Artifacts, 0 of 42"), planks())
        assertEquals(53 + 21 + 42, rows().size)
    }

    @Test
    fun donatingTheAmphibianFossil_storesItsRowId_andTheArtifactsPlankReadsOneOf42() {
        openFromTheHub()

        tapBox("Amphibian Fossil")
        compose.waitUntil(TIMEOUT) { planks().contains("Artifacts, 1 of 42") }

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals(TrackerDomains.MUSEUM, stored.domain)
        assertEquals("museum", stored.domain)
        assertEquals("artifact:amphibian-fossil", stored.entityId)
        assertTrue(stored.completed)
        assertEquals(listOf("Minerals, 0 of 53", "Lost Books, 0 of 21", "Artifacts, 1 of 42"), planks())
        // The box donated in place: the list is still up.
        assertEquals("tab/Checklists/museum", route())
    }

    @Test
    fun kindLostBooks_showsOnlyThatSection() {
        openFromTheHub()

        pill(MuseumModel.KIND_TITLE, "Lost Books").performClick()
        compose.waitForIdle()

        pill(MuseumModel.KIND_TITLE, "Lost Books").assertIsSelected()
        assertEquals(listOf("Lost Books, 0 of 21"), planks())
        val lostBooks = runBlocking { guideData.museum().rows.filter { it.kind == "lostBook" }.map { it.name }.toSet() }
        assertEquals(21, rows().size)
        assertEquals(lostBooks, rows().toSet())
        // Kind is never saved (iOS SVG-175).
        assertEquals(ListDisplayOptions(), listOptions.options(MuseumModel.LIST_ID))
    }

    @Test
    fun tappingAnArtifactWithAnItem_opensItsItemScreen() {
        openFromTheHub()
        val itemId = runBlocking { guideData.itemGraph().itemNamed("Amphibian Fossil")!!.id }

        row("Amphibian Fossil").performClick()

        assertEquals("tab/Checklists/item/$itemId", route())
        assertTrue(db.getTrackerProgressDao().allRows(farmId).isEmpty())
    }

    @Test
    fun tappingALostBook_opensItsMuseumDetail() {
        openFromTheHub()
        pill(MuseumModel.KIND_TITLE, "Lost Books").performClick()
        compose.waitForIdle()
        val first = rows().first()
        val rowId = runBlocking { guideData.museum().rows.single { it.name == first }.id }
        assertTrue(rowId, Regex("lostbook:\\d+").matches(rowId))

        row(first).performClick()

        assertEquals("tab/Checklists/museum/$rowId", route())
    }

    /** Review of PR #113: Kind lasts while the Museum screen stays open, as iOS's view model holds it. */
    @Test
    fun kindSurvivesBackFromALostBook_andIsNeverSaved() {
        openFromTheHub()
        pill(MuseumModel.KIND_TITLE, "Lost Books").performClick()
        compose.waitForIdle()
        row(rows().first()).performClick()
        assertTrue(route()!!.startsWith("tab/Checklists/museum/lostbook:"))

        compose.runOnUiThread { nav.popBackStack() }
        waitForRows()

        assertEquals("tab/Checklists/museum", route())
        pill(MuseumModel.KIND_TITLE, "Lost Books").assertIsSelected()
        assertEquals(listOf("Lost Books, 0 of 21"), planks())
        assertEquals(21, rows().size)
        assertEquals(ListDisplayOptions(), listOptions.options(MuseumModel.LIST_ID))
    }

    @Test
    fun aListOpenedFreshFromTheHub_startsAtAll() {
        openFromTheHub()
        pill(MuseumModel.KIND_TITLE, "Lost Books").performClick()
        compose.waitForIdle()

        compose.runOnUiThread { nav.popBackStack() }
        compose.waitForIdle()
        assertEquals(ShellTab.Checklists.rootRoute, route())
        compose.onNode(
            hasContentDescription(MuseumStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForRows()

        pill(MuseumModel.KIND_TITLE, ListDisplayOptionsMenu.ALL_PILL_TITLE).assertIsSelected()
        assertEquals(listOf("Minerals, 0 of 53", "Lost Books, 0 of 21", "Artifacts, 0 of 42"), planks())
    }

    // iOS MuseumDisplayOptionsTests ports

    /** iOS `testTheControlIsLabelledAndAChoicePersists`. */
    @Test
    fun theControlIsLabelledAndAChoicePersists() {
        show()
        val snapshot = runBlocking { MuseumModel(farmStore, guideData).snapshot(farmStore.currentFarm().first()!!).first() }
        val inGame = snapshot.rows(MuseumCategory.MINERAL, ListDisplayOptions()).map { it.name }
        val alphabetical = snapshot.rows(MuseumCategory.MINERAL, ListDisplayOptions(sort = ListSort.ALPHABETICAL)).map { it.name }
        assertTrue(inGame != alphabetical)
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).assertExists()
        assertEquals(inGame, rows().take(inGame.size))

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitForIdle()
        compose.onNode(
            hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE) and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(alphabetical, rows().take(alphabetical.size))

        generation++
        waitForRows()
        assertEquals(alphabetical, rows().take(alphabetical.size))
        assertEquals(ListSort.ALPHABETICAL, listOptions.options(MuseumModel.LIST_ID).sort)
    }

    /** iOS `testTheMessageRowShowsCompletedAndOpensNothing`. */
    @Test
    fun theMessageRowShowsCompletedAndOpensNothing() {
        val minerals = mineralIds()
        runBlocking { minerals.forEach { farmStore.setCompleted(farmId, TrackerDomains.MUSEUM, it, true) } }
        show()
        compose.waitUntil(TIMEOUT) { planks().contains("Minerals, 53 of 53") }

        pill(ListDisplayOptionsMenu.COMPLETED_TITLE, ListDisplayOptionsMenu.MISSING_PILL_TITLE).performClick()
        compose.waitForIdle()
        assertEquals(21 + 42, rows().size)

        compose.onNodeWithText(StardewComponentStrings.ALL_DONE).performClick()
        compose.waitForIdle()

        assertEquals(53 + 21 + 42, rows().size)
        assertTrue(listOptions.options(MuseumModel.LIST_ID).showCompleted)
        assertEquals(emptyList<String>(), openedItems)
        assertEquals(emptyList<String>(), pushed)
    }

    // Beyond the criteria

    @Test
    fun aSearchThatLeavesNothing_drawsOneNoMatchesRowWithNoPlank_andItsTapClearsTheSearch() {
        show()
        compose.onNode(hasSetTextAction()).performTextInput("zzzz")
        compose.waitForIdle()

        assertEquals(emptyList<String>(), rows())
        assertEquals(emptyList<String>(), planks())
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).performClick()
        compose.waitForIdle()
        assertEquals(53 + 21 + 42, rows().size)
    }

    @Test
    fun aLostBookDrawsTheLostBookArt_andAnItemItsSpriteKey() = runBlocking {
        val graph = guideData.itemGraph()
        val snapshot = MuseumModel(farmStore, guideData).snapshot(farmStore.currentFarm().first()!!).first()
        val book = snapshot.allRows(MuseumCategory.LOST_BOOK).first()
        val fossil = snapshot.current("artifact:amphibian-fossil")!!
        assertEquals("Lost Book", MuseumListMetric.sprite(book, graph))
        assertEquals(graph.item(fossil.itemId!!)!!.spriteKey, MuseumListMetric.sprite(fossil, graph))
        // A row with an item but no spriteKey found draws the blank frame, never its name (iOS `deps.sprite(id, name)`).
        assertEquals(null, MuseumListMetric.sprite(fossil, null))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
