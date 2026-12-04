package com.pickledgames.stardewvalleyguide.ui.crops

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.FruitTreeRow
import com.pickledgames.stardewvalleyguide.crops.fruitTrees
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsQuality
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-421: the crop page ([CropPageScreen]) and the fruit tree page ([FruitTreePageScreen]) over the real `Crops.json`,
 * `FruitTrees.json` and item graph, with an in-memory Room behind the shell. It ports iOS `CropDetailTests`
 * (`Packages/CropsFeature/Tests/CropsFeatureTests/CropsFeatureTests.swift` at `034ccf35`:
 * `testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt`, `testAMissingFigureIsLeftOut`), `testMakeDetailBuildsTheCropsDetail`
 * and the fruit tree half of `CropsPlanningTests.testTheChipsAndThePlantingRowOpenTheirItems`, over the real tables
 * instead of iOS's stubbed Green Bean (Parsnip and Blueberry here). Routes are asserted with
 * [ShellNavigator.currentRoute]. Every expectation is written out or read from the tables, never from the code under test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h3000dp")
class CropPageScreenTest {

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
        context.getSharedPreferences("crop-page-screen-test", Context.MODE_PRIVATE),
        room.io,
    )

    /** Every intent the composer starts: the fake mail app. */
    private val sent = mutableListOf<Intent>()
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) {
                sent += intent
            }

            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController
    private var composed by mutableStateOf(true)
    private val opened = mutableListOf<String>()
    private val pushed = mutableListOf<String>()
    private val crops: List<CropRow> by lazy { runBlocking { guideData.crops().rows } }
    private val trees: List<FruitTreeRow> by lazy { runBlocking { guideData.fruitTrees().rows } }

    @Before
    fun farm() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    /** Disposes the screen before [RoomTestDb] closes the database under its collectors (A15). */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    // Hosts

    private fun showShell() {
        val environment = ShellEnvironment(guideData, farmStore, composer)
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
        compose.waitForIdle()
    }

    private fun deps() = FarmDependencies(
        guideData = guideData,
        farmStore = farmStore,
        feedback = composer,
        push = { pushed += it },
        openItem = { opened += it },
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { SpriteResolver.resolve(context, it) },
    )

    /** What the one `setContent` of a test without the shell draws; swapped to show another page. */
    private var screen by mutableStateOf<(@Composable () -> Unit)?>(null)
    private var hosted = false

    /** Shows [content] alone (the rule allows one `setContent` a test, so later calls swap the content). */
    private fun host(content: @Composable () -> Unit) {
        if (!hosted) {
            hosted = true
            compose.setContent {
                if (composed) StardewTheme(darkTheme = false, language = "en") { screen?.invoke() }
            }
        }
        compose.runOnIdle { screen = content }
        compose.waitForIdle()
    }

    /** The crop page of [itemId] alone, its pushes recorded. */
    private fun showCrop(itemId: String) {
        val deps = deps()
        host { key(itemId) { CropPageScreen(deps, ShellTab.Explore, itemId) } }
        waitFor(hasTestTag(CropPageMetric.SCREEN_TAG))
    }

    /** [crop]'s page body alone, as the screen draws it once loaded. */
    private fun showCropRow(crop: CropRow) {
        host { key(crop) { CropPage(crop, sprite = null, onCalculator = {}) } }
    }

    /** The fruit tree page of [id] alone, its item opens recorded. */
    private fun showTree(id: String) {
        val deps = deps()
        host { key(id) { FruitTreePageScreen(deps, ShellTab.Farm, id) } }
        waitFor(hasTestTag(FruitTreePageMetric.SCREEN_TAG))
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    /** What TalkBack reads for each node tagged [tag], top to bottom. */
    private fun spoken(tag: String): List<String> = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].joinToString() }

    private fun crop(name: String) = crops.single { it.name == name }

    // iOS CropDetailTests

    /** iOS `testMakeDetailBuildsTheCropsDetail`: the page's bar is the crop's name. */
    @Test
    fun testMakeDetailBuildsTheCropsDetail() {
        showCrop("(O)24")
        // The bar: one heading read as the name alone (no farm line, as iOS sets only `title`).
        compose.onNode(hasContentDescription("Parsnip") and isHeading()).assertExists()
        assertEquals(1, compose.onAllNodesWithTag(StardewReportButtonMetric.TEST_TAG).fetchSemanticsNodes().size)
    }

    /**
     * iOS `testTheHeaderIsTheNameInTheDisplayFaceOverTheFrameWithTheSeason`, its season half (the name's face and place
     * are a recorded deviation): a one-season crop's header reads its season with the season's icon (Parsnip "Spring",
     * the `Spring` art), a two-season crop's reads both and draws no icon (Sunflower "Summer, Fall").
     */
    @Test
    fun theHeaderLine_isTheSeasons_withTheIconForOneSeason() {
        val parsnip = crop("Parsnip")
        val sunflower = crop("Sunflower")
        assertEquals("Spring", CropPageFacts.seasonLine(parsnip))
        assertEquals("Spring", CropPageFacts.seasonIcon(parsnip))
        assertTrue(SpriteResolver.find(context, "Spring") != null)
        assertEquals("Summer, Fall", CropPageFacts.seasonLine(sunflower))
        assertEquals(null, CropPageFacts.seasonIcon(sunflower))
        // 38 of the 46 crops are one-season and draw the icon.
        assertEquals(38, crops.count { CropPageFacts.seasonIcon(it) != null })

        showCrop("(O)24")
        compose.onNode(hasText("Spring") and hasAnyAncestor(hasTestTag(CropPageMetric.SCREEN_TAG))).assertExists()
        showCrop("(O)421")
        compose.onNode(hasText("Summer, Fall") and hasAnyAncestor(hasTestTag(CropPageMetric.SCREEN_TAG))).assertExists()
    }

    /**
     * iOS `testTheNameStartsBelowTheBar`: the header's name starts below the bar (iOS pinned
     * `contentInsetAdjustmentBehavior = .always`; here the bar and the page are one column, which this pins).
     */
    @Test
    fun testTheNameStartsBelowTheBar() {
        showCrop("(O)24")
        val bar = compose.onNode(hasContentDescription("Parsnip") and isHeading()).fetchSemanticsNode().boundsInRoot
        val name = compose.onNode(hasText("Parsnip") and hasAnyAncestor(hasTestTag(CropPageMetric.SCREEN_TAG)))
            .fetchSemanticsNode().boundsInRoot
        assertTrue("name ${name.top} under bar ${bar.bottom}", name.top >= bar.bottom)
    }

    /**
     * iOS `testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt`, over Parsnip (stages 1, 1, 1, 1, 0: four days, no
     * regrowth) and Blueberry (1, 3, 3, 4, 2, regrowing every 4 days): the stats rows, the figure lines and the growth.
     */
    @Test
    fun testTheStatsFiguresAndGrowthAreLegacysWithLegacysArt() {
        showCrop("(O)24")
        assertEquals(
            listOf(
                "Normal quality: 35 gold, 25 energy, 11 health",
                "Silver quality: 43 gold, 31 energy, 14 health",
                "Gold quality: 52 gold, 38 energy, 16 health",
            ),
            compose.onNodeWithTag(CropPageMetric.STATS_TAG).fetchSemanticsNode().children
                .map { it.config[SemanticsProperties.ContentDescription].joinToString() },
        )
        assertEquals(listOf("3.75 gold a day", "Seeds: 20 gold"), spoken(CropPageMetric.FIGURE_TAG))
        compose.onNodeWithText("3.75 Gold/Day", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Seeds: 20g", useUnmergedTree = true).assertExists()
        assertEquals(
            listOf("Planting", "Day: 1", "Day: 2", "Day: 3", "Harvest: 4 Days"),
            spoken(GrowthStripMetric.STAGE_TAG),
        )

        showCrop("(O)258")
        assertEquals(
            listOf("Planting", "Day: 1", "Day: 4", "Day: 7", "Day: 11", "Harvest: 13 Days", "Regrowth: 4 Days"),
            spoken(GrowthStripMetric.STAGE_TAG),
        )
        assertEquals(listOf("20.8 gold a day", "Seeds: 80 gold"), spoken(CropPageMetric.FIGURE_TAG))
    }

    /** The art each phase names, as iOS asks its `sprite` lookup for (legacy's asset names). */
    @Test
    fun thePhaseArt_isLegacysAssetNames() {
        val growth = CropPageFacts.growth(crop("Blueberry"))
        assertEquals(
            listOf("Blueberry_Phase_1", "Blueberry_Phase_2", "Blueberry_Phase_3", "Blueberry_Phase_4", "Blueberry_Phase_5"),
            growth.stages.map { it.image },
        )
        assertEquals("Blueberry_Harvest", growth.harvest.image)
        assertEquals("Blueberry_Regrowth", growth.regrowth?.image)
        // Every asset the strip names for these two crops exists, so no phase is a blank.
        for (name in growth.stages.map { it.image } + listOf(growth.harvest.image, growth.regrowth?.image)) {
            assertTrue("$name", SpriteResolver.find(context, name) != null)
        }
        // The seed's own name (`seedName`), as iOS `Crop.seedAssetName`; the resolver finds its art.
        assertEquals("Blueberry Seeds", CropPageFacts.figureLines(crop("Blueberry"))[1].icon)
        assertTrue(SpriteResolver.find(context, "Blueberry Seeds") != null)
    }

    /**
     * iOS `testAMissingFigureIsLeftOut`: no gold per day is no line (not legacy's "0.0 Gold/Day"), no seed price no seed
     * line, so the figure plate is left out; no regrowth is no regrowth stage.
     */
    @Test
    fun testAMissingFigureIsLeftOut() {
        showCropRow(crop("Parsnip").copy(goldPerDay = null, seedPrice = null))
        compose.onNodeWithTag(CropPageMetric.FIGURES_TAG).assertDoesNotExist()
        assertEquals("Harvest: 4 Days", spoken(GrowthStripMetric.STAGE_TAG).last())

        showCropRow(crop("Parsnip").copy(seedPrice = null))
        assertEquals(listOf("3.75 gold a day"), spoken(CropPageMetric.FIGURE_TAG))
    }

    /**
     * Review correction 2: a quality with no energy or health is left out, as iOS's `GDStats` drops the iridium row
     * (`CropDetailViewController.swift` `statRows`, as Android's `FishingModel.statRows`). Every `Crops.json` iridium row
     * has a price and no energy or health, so no crop page draws an iridium row; a crop whose every quality is partial
     * draws no stats block.
     */
    @Test
    fun aQualityWithNoEnergyOrHealth_isLeftOut() {
        val parsnip = crop("Parsnip")
        assertEquals(70, parsnip.stats.iridium?.price)
        assertEquals(null, parsnip.stats.iridium?.energy)
        assertEquals(
            listOf(StardewStatsQuality.Normal, StardewStatsQuality.Silver, StardewStatsQuality.Gold),
            CropPageFacts.statRows(parsnip.stats).map { it.quality },
        )
        assertTrue(crops.none { row -> CropPageFacts.statRows(row.stats).any { it.quality == StardewStatsQuality.Iridium } })
        // Energy present but health missing is dropped too; an inedible crop's 0 / 0 is kept.
        val partial = QualityStats(
            base = StatRow(price = 10, energy = 0, health = 0),
            silver = StatRow(price = 12, energy = 5, health = null),
            gold = StatRow(price = 15, energy = null, health = 5),
            iridium = null,
        )
        assertEquals(listOf(StardewStatsQuality.Normal), CropPageFacts.statRows(partial).map { it.quality })

        showCropRow(parsnip.copy(stats = QualityStats(null, StatRow(1, null, null), null, StatRow(2, null, null))))
        compose.onNodeWithTag(CropPageMetric.STATS_TAG).assertDoesNotExist()
    }

    // The fruit tree page

    /**
     * The fruit tree half of iOS `CropsPlanningTests.testTheChipsAndThePlantingRowOpenTheirItems`: Apple Tree's chips open
     * the fruit, then the sapling, and its lines are "Fruits in Fall", "28 days to mature", "Sapling: 4000g".
     */
    @Test
    fun testTheChipsAndThePlantingRowOpenTheirItems_theFruitTreesChips() {
        val apple = trees.single { it.name == "Apple Tree" }
        assertEquals("(O)613" to "(O)633", apple.fruitItemId to apple.saplingItemId)
        val facts = FruitTreeFacts.of(apple, runBlocking { guideData.itemGraph() })
        assertEquals(listOf("(O)613", "(O)633"), facts.chips.map { it.itemId })
        assertEquals(listOf("Fruits in Fall", "28 days to mature", "Sapling: 4000g"), facts.lines)

        showTree(apple.id)
        compose.onNodeWithTag(FruitTreePageMetric.FACTS_TAG)
            .assert(hasContentDescription("Fruits in Fall, 28 days to mature, Sapling: 4000g"))
        val chips = compose.onAllNodesWithTag(FruitTreePageMetric.CHIP_TAG).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString() }
        assertEquals(listOf("Open Apple", "Open Apple Sapling"), chips)
        compose.onNode(hasTestTag(FruitTreePageMetric.CHIP_TAG) and hasText("Open Apple"))
            .performClick()
        compose.onNode(hasTestTag(FruitTreePageMetric.CHIP_TAG) and hasText("Open Apple Sapling"))
            .performClick()
        compose.waitForIdle()
        assertEquals(listOf("(O)613", "(O)633"), opened)
        // No Report: iOS's fruit tree detail is not a ReportableScreen (LANES rule 7).
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).assertDoesNotExist()
    }

    /** A tree no shop sells the sapling of has no sapling line; one with no season reads "Fruits in no season". */
    @Test
    fun aTreeWithNoSaplingPrice_hasNoSaplingLine() {
        val mango = trees.single { it.name == "Mango Tree" }
        assertEquals(null, mango.saplingPrice)
        assertEquals(listOf("Fruits in Summer", "28 days to mature"), FruitTreeFacts.of(mango, null).lines)
        assertEquals(
            "Fruits in no season",
            FruitTreeFacts.of(mango.copy(seasons = emptyList()), null).seasonsText,
        )
        // With no item names, iOS's fallbacks: the tree's name and "<tree> sapling".
        assertEquals(listOf("Open Mango Tree", "Open Mango Tree sapling"), FruitTreeFacts.of(mango, null).chips.map { it.title })
    }

    // In the shell

    /** Parsnip's item page on Explore → "Crops details" lands on the crop page, on Explore. */
    @Test
    fun parsnipsCropsDetails_landsOnTheCropPageOnExplore() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { navigator().openItem(ShellTab.Explore, "(O)24") }
        waitFor(hasText("Crops details"))
        compose.onNodeWithText("Crops details").performScrollTo().performClick()
        waitFor(hasTestTag(CropPageMetric.SCREEN_TAG))
        assertEquals("tab/Explore/crop/(O)24", route())
        tab(ShellTab.Explore).assertIsSelected()
        compose.onNode(hasTestTag(GrowthStripMetric.STAGE_TAG) and hasContentDescription("Planting"))
            .assertExists()
    }

    /** The bar's Report sends "Crop: Parsnip" as a data issue through the shell's composer. */
    @Test
    fun theReportButton_sendsCropParsnip() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { navigator().push(CropsRoutes.crop(ShellTab.Explore, "(O)24")) }
        waitFor(hasTestTag(CropPageMetric.SCREEN_TAG))
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, sent.size)
        assertEquals("Stardew Guide: Incorrect info — Crop: Parsnip", sent.single().getStringExtra(Intent.EXTRA_SUBJECT))
        assertTrue(sent.single().getStringExtra(Intent.EXTRA_TEXT)!!.startsWith("Screen and item: Crop: Parsnip\n\n"))
    }

    /** "Harvest calculator" pushes `crop/(O)24/calculator` on the page's tab. */
    @Test
    fun harvestCalculator_pushesTheCalculatorRoute() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.runOnUiThread { navigator().push(CropsRoutes.crop(ShellTab.Farm, "(O)24")) }
        waitFor(hasTestTag(CropPageMetric.CALCULATOR_TAG))
        compose.onNodeWithTag(CropPageMetric.CALCULATOR_TAG).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("tab/Farm/crop/(O)24/calculator", route())
    }

    /** Alone, the row pushes the calculator on the page's own tab. */
    @Test
    fun harvestCalculator_pushesOnThePagesTab() {
        showCrop("(O)24")
        compose.onNodeWithTag(CropPageMetric.CALCULATOR_TAG).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("tab/Explore/crop/(O)24/calculator"), pushed)
    }

    /** The fruit tree page in the shell: its chip opens the fruit's item page on the same tab. */
    @Test
    fun aFruitTreeChip_opensItsItemOnTheSameTab() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.runOnUiThread { navigator().push(CropsRoutes.fruitTree(ShellTab.Farm, "(O)613")) }
        waitFor(hasTestTag(FruitTreePageMetric.CHIP_TAG))
        compose.onNode(hasTestTag(FruitTreePageMetric.CHIP_TAG) and hasText("Open Apple Sapling"))
            .performClick()
        compose.waitForIdle()
        assertEquals("tab/Farm/item/(O)633", route())
    }

    /**
     * An id the tables do not hold: once the table is read, the bar "Crops" over the backdrop alone, no page and no
     * Report. While the table loads no bar is drawn at all (the backdrop alone), so waiting for the "Crops" heading waits
     * for the lookup to finish: the absent page below is the unknown id's answer, not the load.
     */
    @Test
    fun anUnknownId_showsTheBarAlone() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { navigator().push(CropsRoutes.crop(ShellTab.Explore, "(O)99999")) }
        waitFor(hasContentDescription(CropsText.SCREEN_TITLE) and isHeading())
        assertEquals("tab/Explore/crop/(O)99999", route())
        compose.onNodeWithTag(CropPageMetric.SCREEN_TAG).assertDoesNotExist()
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).assertDoesNotExist()

        compose.runOnUiThread { navigator().push(CropsRoutes.fruitTree(ShellTab.Explore, "(O)99999")) }
        waitFor(hasContentDescription(CropsText.SCREEN_TITLE) and isHeading())
        assertEquals("tab/Explore/fruitTree/(O)99999", route())
        compose.onNodeWithTag(FruitTreePageMetric.SCREEN_TAG).assertDoesNotExist()
    }

    /**
     * BACKLOG 11.1.4, with ASV-413's first-frame pattern (`SprintFiveFirstFrameTest`): the clock is held
     * (`autoAdvance = false`), so only the page's **first composed frame** is drawn when it is read. That frame has no
     * "Crops" heading (the group title the bar used to show while the table loaded): it is the backdrop alone. Then the
     * clock runs and the first bar drawn is the crop's own name, with its Report.
     */
    @Test
    fun aKnownCrop_firstFrameHasNoGroupTitle() {
        val deps = deps()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            if (composed) StardewTheme(darkTheme = false, language = "en") { CropPageScreen(deps, ShellTab.Explore, "(O)24") }
        }
        compose.onNode(hasContentDescription(CropsText.SCREEN_TITLE) and isHeading()).assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        waitFor(hasTestTag(CropPageMetric.SCREEN_TAG))
        compose.onNode(hasContentDescription("Parsnip") and isHeading()).assertExists()
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).assertExists()
    }

    /** The same for the fruit tree page: its first frame has no "Crops" heading, and its first bar is the tree's. */
    @Test
    fun aKnownFruitTree_firstFrameHasNoGroupTitle() {
        val deps = deps()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            if (composed) StardewTheme(darkTheme = false, language = "en") { FruitTreePageScreen(deps, ShellTab.Explore, "(O)613") }
        }
        compose.onNode(hasContentDescription(CropsText.SCREEN_TITLE) and isHeading()).assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        waitFor(hasTestTag(FruitTreePageMetric.SCREEN_TAG))
        compose.onNode(hasContentDescription("Apple Tree") and isHeading()).assertExists()
    }

    /** Waits until a node matches [matcher] (the plural fetch: a wait never throws on a missing node). */
    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
