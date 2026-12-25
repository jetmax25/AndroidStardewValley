package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumSnapshot
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.robolectric.annotation.GraphicsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-216: the museum detail ([MuseumDetailScreen]) over the real `Museum.json`, the item graph and an in-memory Room,
 * on its own for its content and button, and in the shell for the item screen's "Museum details" and a lost book's
 * search result (every route asserted with [ShellNavigator.currentRoute]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h3000dp")
class MuseumDetailScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    // ASV-263: closed only after the screen and every reader stopped; the store's writes run on its thread.
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("museum-detail-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** How many times the detail asked to go back (the standalone host's [MuseumDetailScreen] `onDone`). */
    private var wentBack = 0

    /** The detail for [id] alone, on the Checklists tab, its going back counted in [wentBack]. */
    private fun show(id: String) {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(
                context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
            ),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { MuseumDetailScreen(deps, ShellTab.Checklists, id, onDone = { wentBack++ }) }
            }
        }
        compose.waitForIdle()
    }

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    // Reading the screen

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun waitForText(text: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    /** The centred rows of the detail, top to bottom, as TalkBack reads them. */
    private fun centredRows(): List<String> = compose.onAllNodes(
        hasAnyAncestor(hasTestTag(MuseumDetailTags.SCREEN)) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription),
    ).fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription].single() }

    /** The detail's one clickable node, the donated button, whatever its title reads. */
    private fun detailButton() = compose.onNode(hasClickAction() and hasAnyAncestor(hasTestTag(MuseumDetailTags.SCREEN)))

    /** The donated button, by its title. */
    private fun donatedButton(title: String) = compose.onNode(hasText(title) and hasClickAction())

    private fun hasStateDescription(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun snapshot(): MuseumSnapshot = runBlocking {
        MuseumModel(farmStore, guideData).snapshot(farmStore.currentFarm().first()!!).first()
    }

    // Ticket criteria

    /** ASV-693 E2: a restore draws the page empty until it is read again; the scroll comes back with the page. */
    @Test
    @Config(qualifiers = "w411dp-h240dp")
    fun theScrollSurvivesARestoreWhoseContentArrivesLate() {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(
                context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
            ),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { MuseumDetailScreen(deps, ShellTab.Checklists, "lostbook:1", onDone = {}) }
            }
        }
        fun scrollers() = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes()
        fun offset() = scrollers().firstOrNull()?.config?.get(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke() ?: 0f
        fun range() = scrollers().firstOrNull()?.config?.get(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() ?: 0f
        compose.waitUntil(TIMEOUT) { range() > 0f && range() > 0f }
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.waitForIdle()
        val before = offset()
        assertTrue("the page did not scroll", before > 0f)

        val release = CountDownLatch(1)
        try {
            room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
            restoration.emulateSavedInstanceStateRestore()
            compose.waitForIdle()
            assertTrue("the page was not held back", !(range() > 0f))
        } finally {
            release.countDown()
        }
        compose.waitUntil(TIMEOUT) { range() > 0f }
        compose.waitForIdle()

        assertEquals(before, offset())
    }

    @Test
    fun lostBook1_showsTheBook_withNoPrice_andItsLocationsFromMuseumJson() {
        val row = runBlocking { guideData.museum().rows.single { it.id == "lostbook:1" } }
        show("lostbook:1")
        waitForText(row.name)

        compose.onNodeWithText(row.name).assertExists()
        // No price: the kind alone, never "· …g".
        compose.onNodeWithText("Lost Book").assertExists()
        assertEquals(0, compose.onAllNodesWithText("g", substring = true).fetchSemanticsNodes().count {
            it.config[SemanticsProperties.Text].any { text -> Regex("· \\d+g").containsMatchIn(text.text) }
        })
        // The book's places from Museum.json, "—" when it lists none, then its description.
        val expectedLocations = row.locations.ifEmpty { listOf(MuseumSnapshot.NO_LOCATIONS) }
        assertEquals(expectedLocations + row.description, centredRows().filter {
            it in expectedLocations || it == row.description
        })
        compose.onNodeWithText(MuseumStrings.MARK_DONATED).assertExists()
    }

    /**
     * iOS `MuseumDetailViewController.swift:84-88`: the button writes, then goes back to the opener; reopened, the
     * detail reads its state afresh.
     */
    @Test
    fun markDonated_storesMuseumLostbook1_goesBack_andReopenedTheButtonReadsMarkNotDonated() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.runOnUiThread { SearchRouting.open(LOST_BOOK_1, ShellTab.Farm, navigator()) }
        waitForText(MuseumStrings.MARK_DONATED)
        assertEquals("tab/Farm/museum/lostbook:1", route())
        donatedButton(MuseumStrings.MARK_DONATED).assert(hasStateDescription(MuseumStrings.NOT_DONATED))

        compose.onNodeWithText(MuseumStrings.MARK_DONATED).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { navigator().currentRoute() == ShellTab.Farm.rootRoute }
        // The write runs on the store's IO dispatcher: wait for it before reading the table.
        compose.waitUntil(TIMEOUT) { db.getTrackerProgressDao().allRows(farmId).isNotEmpty() }

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals(TrackerDomains.MUSEUM, stored.domain)
        assertEquals("museum", stored.domain)
        assertEquals("lostbook:1", stored.entityId)
        assertTrue(stored.completed)

        compose.runOnUiThread { SearchRouting.open(LOST_BOOK_1, ShellTab.Farm, navigator()) }
        waitForText(MuseumStrings.MARK_NOT_DONATED)
        assertEquals("tab/Farm/museum/lostbook:1", route())
        assertEquals(0, compose.onAllNodesWithText(MuseumStrings.MARK_DONATED).fetchSemanticsNodes().size)
        donatedButton(MuseumStrings.MARK_NOT_DONATED).assert(hasStateDescription(MuseumStrings.DONATED))

        // And back: un-donating goes back too, and clears the row.
        compose.onNodeWithText(MuseumStrings.MARK_NOT_DONATED).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { navigator().currentRoute() == ShellTab.Farm.rootRoute }
        compose.waitUntil(TIMEOUT) { runBlocking { "lostbook:1" !in farmStoreCompleted() } }
    }

    /** `rememberToggleThenGoBack`: the button writes and asks to go back once per visit, however often it is tapped. */
    @Test
    fun theButton_actsOncePerVisit() {
        show("lostbook:1")
        waitForText(MuseumStrings.MARK_DONATED)

        detailButton().performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { runBlocking { "lostbook:1" in farmStoreCompleted() } }
        detailButton().performClick()
        compose.waitForIdle()

        assertEquals(1, wentBack)
        assertEquals(setOf("lostbook:1"), runBlocking { farmStoreCompleted() })
    }

    /**
     * Review of PR #122: the popped detail stays composed and tappable through Navigation's exit fade. A second tap
     * about 200 ms after the first neither undoes the donation nor goes back past the opener (the Farm hub, whose
     * Back would switch to Today).
     */
    @Test
    fun aSecondTapDuringTheExitFade_neitherUndoesTheDonationNorGoesBackPastTheOpener() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.runOnUiThread { SearchRouting.open(LOST_BOOK_1, ShellTab.Farm, navigator()) }
        waitForText(MuseumStrings.MARK_DONATED)
        detailButton().performScrollTo()

        compose.mainClock.autoAdvance = false
        detailButton().performClick()
        compose.mainClock.advanceTimeBy(200)
        // Still composed while it fades out: the same button takes the second tap.
        detailButton().performClick()
        compose.mainClock.autoAdvance = true
        compose.waitUntil(TIMEOUT) { navigator().currentRoute() == ShellTab.Farm.rootRoute }
        compose.waitUntil(TIMEOUT) { db.getTrackerProgressDao().allRows(farmId).isNotEmpty() }
        compose.waitForIdle()

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals("museum", stored.domain)
        assertEquals("lostbook:1", stored.entityId)
        assertTrue(stored.completed)
        assertEquals(ShellTab.Farm.rootRoute, route())
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).assertIsSelected()
    }

    /**
     * Review round 3 of PR #122: after Back, the detail fades out still composed; a tap on its button then is dropped
     * (the entry is no longer `RESUMED`), so it neither donates nor goes back a second time, past the opener.
     */
    @Test
    fun aTapDuringTheExitFadeAfterBack_doesNothing() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.runOnUiThread { SearchRouting.open(LOST_BOOK_1, ShellTab.Farm, navigator()) }
        waitForText(MuseumStrings.MARK_DONATED)
        detailButton().performScrollTo()

        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(200)
        // Still composed while it fades out: the same button takes the tap.
        detailButton().performClick()
        compose.mainClock.autoAdvance = true
        compose.waitUntil(TIMEOUT) { navigator().currentRoute() == ShellTab.Farm.rootRoute }
        compose.waitForIdle()

        assertTrue(db.getTrackerProgressDao().allRows(farmId).isEmpty())
        assertEquals(ShellTab.Farm.rootRoute, route())
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).assertIsSelected()
    }

    @Test
    fun museumDetails_onAnArtifactsItemScreen_opensThisScreenForThatRow() {
        val itemId = runBlocking { guideData.itemGraph().itemNamed("Amphibian Fossil")!!.id }
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.runOnUiThread { navigator().openItem(ShellTab.Explore, itemId) }
        waitForText("Museum details")

        compose.onNodeWithText("Museum details").performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { navigator().currentRoute() == "tab/Explore/museum/$itemId" }
        waitForText(MuseumStrings.MARK_DONATED)

        compose.onNodeWithText("Amphibian Fossil").assertExists()
        compose.onNodeWithText("Artifact · 150g").assertExists()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).assertIsSelected()
        // The button writes that row's id, the key every donation is stored under, and goes back to the item screen.
        compose.onNodeWithText(MuseumStrings.MARK_DONATED).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { navigator().currentRoute() == "tab/Explore/item/$itemId" }
        compose.waitUntil(TIMEOUT) { runBlocking { farmStoreCompleted() } == setOf("artifact:amphibian-fossil") }
    }

    @Test
    fun aLostBookSearchResult_onTheFarmTab_opensItOnFarm() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()

        compose.runOnUiThread { SearchRouting.open(LOST_BOOK_1, ShellTab.Farm, navigator()) }
        waitForText(MuseumStrings.MARK_DONATED)

        assertEquals("tab/Farm/museum/lostbook:1", route())
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).assertIsSelected()
        compose.onNodeWithText("The Secret of the Stardrop").assertExists()
        compose.onNodeWithText("Lost Book").assertExists()
    }

    /**
     * ASV-443 (BACKLOG 11.8.9): iOS `title = item.name` (`MuseumDetailViewController.swift:65`): the bar is one heading,
     * the item's name with no farm line, and the Report button sits beside it at the bar's trailing edge.
     */
    @Test
    fun theBar_isTheItemsName_withTheReportButtonBesideIt() {
        val name = runBlocking { guideData.museum().rows.single { it.id == "lostbook:1" }.name }
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.runOnUiThread { SearchRouting.open(LOST_BOOK_1, ShellTab.Farm, navigator()) }
        waitForText(MuseumStrings.MARK_DONATED)

        val headings = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).fetchSemanticsNodes()
        val bar = headings.filter { it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(name) }
        assertEquals("headings ${headings.map { it.config.getOrNull(SemanticsProperties.ContentDescription) }}", 1, bar.size)
        val report = compose.onNode(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNode()
        val title = bar.single().boundsInRoot
        val button = report.boundsInRoot
        // Beside it: on the bar's line, past the title's centre, above the scrolling page.
        assertTrue("title $title, button $button", button.center.y in title.top..title.bottom)
        assertTrue("title $title, button $button", button.left > title.center.x)
        val page = compose.onNodeWithTag(MuseumDetailTags.SCREEN).fetchSemanticsNode().boundsInRoot
        assertTrue("title $title, page $page", title.bottom <= page.top)
    }

    // Beyond the criteria

    /** BACKLOG 11.8.6: the bar stays 44 dp under a title too long for it (a wrapping title would grow it). */
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    @Config(qualifiers = "w230dp-h3000dp")
    fun theBarIs44DpHigh_underALongTitle() {
        show("lostbook:1")
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag(MuseumDetailTags.BAR)).fetchSemanticsNodes().isNotEmpty() }
        val bar = compose.onNodeWithTag(MuseumDetailTags.BAR).getUnclippedBoundsInRoot()
        assertEquals(44f, (bar.bottom - bar.top).value, 0.5f)
    }

    @Test
    fun aMineral_showsItsPriceAndEveryPlace() {
        val ruby = snapshot().detail("mineral:ruby")!!
        show("mineral:ruby")
        waitForText("Ruby")

        compose.onNodeWithText("Mineral · 250g").assertExists()
        assertEquals(ruby.locations, centredRows().filter { it in ruby.locations })
        assertEquals(7, ruby.locations.size)
        compose.onNode(hasContentDescription(MuseumStrings.DESCRIPTION)).assertExists()
    }

    @Test
    fun aDonationWrittenElsewhere_retitlesTheButton() {
        show("lostbook:1")
        waitForText(MuseumStrings.MARK_DONATED)

        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.MUSEUM, "lostbook:1", true) }

        waitForText(MuseumStrings.MARK_NOT_DONATED)
    }

    @Test
    fun anIdWithNoRow_showsTheMuseumList() {
        show("nothing:here")

        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(MuseumListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, compose.onAllNodesWithTag(MuseumDetailTags.SCREEN).fetchSemanticsNodes().size)
        // The list from its first row: the Minerals plank, unfiltered (the window composes only the rows it shows).
        compose.onNode(hasContentDescription("Minerals, 0 of 53")).assertExists()
    }

    private suspend fun farmStoreCompleted(): Set<String> =
        farmStore.completedIds(farmId, TrackerDomains.MUSEUM).first()

    private companion object {
        const val TIMEOUT = 10_000L

        /** The first lost book's search result (`SearchKind.MUSEUM`, no item). */
        val LOST_BOOK_1 = SearchEntity("museum:lostbook:1", SearchKind.MUSEUM, "The Secret of the Stardrop", null, emptyList(), null)
    }
}
