package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasText
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.io.ByteArrayInputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-218: the fish detail ([FishDetailScreen]) over the real `Fish.json` and an in-memory Room, on its own for its
 * content and in the shell for the item screen's "Fishing details" and the toggle's write-then-back. Every expected
 * value is read from the `Fish.json` row in the test (the times formatted here), never from the model under test.
 * The window is tall enough that the whole page is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class FishDetailScreenTest {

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
        context.getSharedPreferences("fish-detail-test", Context.MODE_PRIVATE),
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
    private val table: List<FishRow> by lazy { runBlocking { guideData.fish().rows } }

    /** The fish the lone screen shows; changing it shows another. */
    private var shownId by mutableStateOf("")

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The screen alone on [id], over [tables] (the real ones unless a test swaps a file). */
    private fun show(id: String, tables: GuideData = guideData) {
        shownId = id
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = tables,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { FishDetailScreen(deps, ShellTab.Checklists, shownId) }
            }
        }
        waitForDetail()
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

    private fun waitForDetail() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(FishDetailMetric.TOGGLE_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun descriptions(tag: String): List<String> = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single()
    }

    private fun states(tag: String): List<String?> = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().map {
        it.config.getOrNull(SemanticsProperties.StateDescription)
    }

    private fun toggle(): SemanticsNodeInteraction = compose.onNodeWithTag(FishDetailMetric.TOGGLE_TAG)

    // The table, read here without the model

    private fun row(name: String): FishRow = table.first { it.name == name }

    /** A game hour (6–26) as legacy prints it: 6 → "6:00 AM", 16 → "4:00 PM", 26 → "2:00 AM". */
    private fun hour(value: Int): String {
        val h = value % 24
        return "${if (h % 12 == 0) 12 else h % 12}:00 ${if (h < 12) "AM" else "PM"}"
    }

    private fun spokenTimes(row: FishRow): String = "Time: " + row.times.joinToString(", ") { "${hour(it.start)} to ${hour(it.end)}" }

    // Ticket criteria

    @Test
    fun pufferfish_showsItsWindowsLocationsAndFacts_fromFishJson() {
        val pufferfish = row("Pufferfish")
        show(pufferfish.id)

        assertEquals(listOf(spokenTimes(pufferfish)), descriptions(FishDetailMetric.TIME_TAG))
        assertEquals("Time: 12:00 PM to 4:00 PM", spokenTimes(pufferfish))
        assertEquals(pufferfish.locations, descriptions(FishDetailMetric.LOCATION_TAG))
        assertEquals(listOf("Fishing Level", "Behavior", "Difficulty", "XP"), descriptions(FishDetailMetric.FACT_TAG))
        assertEquals(
            listOf(pufferfish.fishingLevel.toString(), pufferfish.behavior, pufferfish.difficulty.toString(), pufferfish.xp.toString()),
            states(FishDetailMetric.FACT_TAG),
        )
        // Pufferfish bites in the sun only; it is no legendary, so no pictures.
        assertEquals("sunny", pufferfish.weather)
        assertEquals(listOf("Weather: Sunny"), descriptions(FishDetailMetric.WEATHER_TAG))
        assertEquals(emptyList<String>(), descriptions(FishDetailMetric.PICTURE_TAG))
        compose.onNodeWithContentDescription(pufferfish.description).assertExists()
        compose.onNodeWithText(pufferfish.seasons.single().replaceFirstChar { it.uppercaseChar() }).assertExists()
        // Iridium has no energy or health in the table, so the block shows the other three qualities.
        assertTrue(pufferfish.stats.iridium?.energy == null)
        assertEquals(
            listOf("Normal quality", "Silver quality", "Gold quality"),
            listOf("Normal", "Silver", "Gold", "Iridium").map { "$it quality" }.filter { quality ->
                compose.onAllNodes(hasContentDescriptionPrefix(quality)).fetchSemanticsNodes().isNotEmpty()
            },
        )
    }

    /**
     * Opened from item detail on the Checklists tab, "Mark Caught" stores the `fish` row and goes back to the item
     * screen (iOS `onToggle` then `popViewController`); opened again, the toggle says "Mark Not Caught".
     */
    @Test
    fun fromPufferfishsItemScreen_fishingDetailsOpensThisScreen_andMarkCaughtStoresTheRowAndGoesBack() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Checklists, "(O)128") }
        openFishingDetails()

        assertEquals("tab/Checklists/fish/(O)128", route())
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).assertIsSelected()
        toggle().assertTextEquals(FishingStrings.MARK_CAUGHT)
        assertEquals("Caught, not checked", toggleState())
        toggle().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))

        toggle().performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { db.getTrackerProgressDao().allRows(farmId).isNotEmpty() }
        compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == "tab/Checklists/item/(O)128" }

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals("fish", stored.domain)
        assertEquals("(O)128", stored.entityId)
        assertTrue(stored.completed)

        openFishingDetails()
        assertEquals("tab/Checklists/fish/(O)128", route())
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText(FishingStrings.MARK_NOT_CAUGHT).fetchSemanticsNodes().isNotEmpty()
        }
        toggle().assertTextEquals(FishingStrings.MARK_NOT_CAUGHT)
        assertEquals("Caught, checked", toggleState())
        toggle().assertIsSelected()
    }

    @Test
    fun angler_showsBothPictures_withTheirWords() {
        val angler = row("Angler")
        assertTrue(angler.legendary)
        show(angler.id)

        assertEquals(
            listOf("Map showing where to catch Angler", "Where to stand to catch Angler"),
            descriptions(FishDetailMetric.PICTURE_TAG),
        )
        // The location text stays above the pictures (iOS keeps it).
        assertEquals(angler.locations, descriptions(FishDetailMetric.LOCATION_TAG))
        compose.onAllNodesWithTag(FishDetailMetric.PICTURE_TAG).fetchSemanticsNodes().forEach { node ->
            assertTrue(node.boundsInRoot.width > 0f && node.boundsInRoot.height > 0f)
        }
    }

    /** Albacore's two windows: two drawn lines in one row, read as one sentence. */
    @Test
    fun albacore_showsTwoLines() {
        val albacore = row("Albacore")
        assertEquals(2, albacore.times.size)
        val pufferfish = row("Pufferfish")
        assertEquals(1, pufferfish.times.size)
        show(pufferfish.id)
        val oneLine = timeRowHeight()

        compose.runOnUiThread { shownId = albacore.id }
        compose.waitUntil(TIMEOUT) { descriptions(FishDetailMetric.TIME_TAG) == listOf(spokenTimes(albacore)) }

        assertEquals("Time: 6:00 AM to 11:00 AM, 6:00 PM to 2:00 AM", spokenTimes(albacore))
        // A second line makes the row taller by about one line.
        assertTrue("one line $oneLine, Albacore ${timeRowHeight()}", timeRowHeight() > oneLine * 1.4f)
    }

    // ASV-334

    /**
     * iOS sets only the page's `title`: the bar is the fish's name with no farm line under it. The bar is one heading
     * whose content description is the title and the farm line joined ("Fishing, Test Farm"); its children's text is
     * cleared, so the farm line is looked for in the headings (ASV-444: a text lookup of "Test Farm" could never find
     * it). The positive control: the same host, switched to the fishing list, does draw this farm's line.
     */
    @Test
    fun theBar_isTheFishsNameAlone_withNoFarmLine() {
        val pufferfish = row("Pufferfish")
        var showsList by mutableStateOf(false)
        val deps = ChecklistsDependencies(farmStore, guideData, listOptions, { SpriteResolver.resolve(context, it) }, {}, {})
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                if (showsList) WithTestShell(deps.farmStore, deps.guideData) { FishingScreen(deps, ShellTab.Checklists) } else WithTestShell(deps.farmStore, deps.guideData) { FishDetailScreen(deps, ShellTab.Checklists, pufferfish.id) }
            }
        }
        waitForDetail()
        compose.waitForIdle()

        val bars = headings()
        assertEquals("headings $bars", listOf(pufferfish.name), bars.filter { it.startsWith(pufferfish.name) })
        assertTrue("headings $bars", bars.none { FARM_LINE in it })

        compose.runOnUiThread { showsList = true }
        compose.waitUntil(TIMEOUT) { headings().any { FARM_LINE in it } }
        assertTrue(headings().toString(), "${FishingStrings.TITLE}, $FARM_LINE" in headings())
    }

    /** Every heading's content description (a bar title reads "<title>, <farm line>"). */
    private fun headings(): List<String> = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        .fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    /** A place the table lists twice draws twice and does not crash the list (keys by index and place). */
    @Test
    fun aFishWithARepeatedLocation_rendersEveryPlace() {
        val pufferfish = row("Pufferfish")
        val repeated = pufferfish.locations + pufferfish.locations.first()
        show(pufferfish.id, fishTableWith(pufferfish.id, repeated))

        assertEquals(repeated, descriptions(FishDetailMetric.LOCATION_TAG))
    }

    /** The real tables with `Fish.json`'s row [fishId] listing [locations]. */
    private fun fishTableWith(fishId: String, locations: List<String>): GuideData {
        val dir = GuideDataTestFiles.assetsDir
        val fish = JSONObject(File(dir, "Fish.json").readText())
        val rows = fish.getJSONArray("rows")
        for (i in 0 until rows.length()) {
            val r = rows.getJSONObject(i)
            if (r.getString("id") == fishId) r.put("locations", JSONArray(locations))
        }
        val text = fish.toString()
        return GuideData(GuideDataSource { path ->
            if (path == "Fish.json") ByteArrayInputStream(text.toByteArray()) else File(dir, path).inputStream()
        })
    }

    // Beyond the criteria

    /**
     * ASV-216 review: the toggle acts once per visit. With the clock paused, a second tap 200 ms into the exit fade
     * (the popped page still takes taps) neither undoes the write nor pops past the opener.
     */
    @Test
    fun twoQuickTaps_storeOneRow_andLandOnTheOpener() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Checklists, "(O)128") }
        openFishingDetails()
        assertEquals("tab/Checklists/fish/(O)128", route())

        compose.mainClock.autoAdvance = false
        toggle().performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(200)
        toggle().performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.mainClock.autoAdvance = true
        compose.waitUntil(TIMEOUT) { db.getTrackerProgressDao().allRows(farmId).isNotEmpty() }
        compose.waitForIdle()

        val stored = db.getTrackerProgressDao().allRows(farmId).single()
        assertEquals("fish", stored.domain)
        assertEquals("(O)128", stored.entityId)
        assertTrue(stored.completed)
        assertEquals("tab/Checklists/item/(O)128", route())
    }

    @Test
    fun anIdFishJsonDoesNotHave_showsTheFishingList() {
        shownId = "(O)nope"
        val deps = ChecklistsDependencies(farmStore, guideData, listOptions, { SpriteResolver.resolve(context, it) }, {}, {})
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { FishDetailScreen(deps, ShellTab.Checklists, shownId) } }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(FishingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(FishDetailMetric.SCREEN_TAG).assertDoesNotExist()
    }

    /** `fish/{id}` is registered once per tab: it opens the detail on every tab. */
    @Test
    fun theDetailOpens_onEveryTab() {
        showShell()
        for (tab in ShellTab.entries) {
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
            compose.runOnUiThread { ShellNavigator(nav).push(FishingRoutes.fish(tab, "(O)128")) }
            waitForDetail()
            assertEquals("tab/${tab.key}/fish/(O)128", route())
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).assertIsSelected()
            compose.runOnUiThread { nav.popBackStack() }
            compose.waitForIdle()
        }
    }

    // Helpers

    private fun openFishingDetails() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Fishing details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Fishing details") and hasClickAction()).performScrollTo().performClick()
        waitForDetail()
    }

    private fun toggleState(): String? =
        toggle().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun timeRowHeight(): Float = compose.onNodeWithTag(FishDetailMetric.TIME_TAG).fetchSemanticsNode().boundsInRoot.height

    private fun hasContentDescriptionPrefix(prefix: String) =
        SemanticsMatcher("contentDescription starts with $prefix") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(prefix) }
        }

    private companion object {
        const val TIMEOUT = 10_000L

        /** The farm line of this class's farm, "Test". */
        const val FARM_LINE = "Test Farm"
    }
}
