package com.pickledgames.stardewvalleyguide.ui.machines

import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.assert
import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.machines.ArtisanTables
import com.pickledgames.stardewvalleyguide.machines.ChainCalculatorModel
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.HarvestCalculatorMetric
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-464: the chain calculator ([ChainCalculatorScreen]) over the bundled tables and an in-memory Room
 * ([RoomTestDb]). It ports the calculator half of iOS `ArtisanScreenTests.
 * testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset`, `testTheRenderedCalculatorShowsItsRowsAndTheArtisanToggleActs`,
 * and `MachinesWiringTests.testOwnedIsACheckOffAndTheCalculatorsControlsAreNot` (the calculator's half; Owned is
 * ASV-463's) and `testSeeAllPushesTheCalculatorPresetToTheCropsItem` (`Packages/ArtisanFeature/Tests/`,
 * `Packages/AppShell/Tests/` at `034ccf35`), on Ancient Fruit (`(O)454`), whose rows are pinned here as words. Routes
 * are asserted with [ShellNavigator.currentRoute]. Every `runBlocking` is under [withTimeout]; a wait never fetches one
 * node inside `waitUntil` (the plural fetch).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h3000dp")
class ChainCalculatorScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("chain-calculator-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** Tracker writes through [store] ([FarmStore] reads its clock once per write). */
    private val writes = AtomicInteger(0)
    private val store = FarmStore(
        room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io,
        clock = { writes.incrementAndGet(); System.currentTimeMillis() },
    )
    private val composer = FeedbackComposer(NoMail)
    private val tables: ArtisanTables by lazy { timed { ArtisanTables.load(guideData) } }

    private lateinit var nav: NavHostController
    private var composed by mutableStateOf(true)
    private val opened = mutableListOf<String>()

    /**
     * Disposes the screen before [RoomTestDb] closes the database under its collectors (A15), then waits until no
     * Artisan write still holds its farm's and player's lock ([SkillsProgress.lockFor], held across Room hops). The
     * wait polls, never a blocking `withLock` on the main thread.
     */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        compose.waitUntil(TIMEOUT) {
            listOf(ProgressScope.HOST, SAM).none { SkillsProgress.lockFor(FIRST_FARM, it).isLocked }
        }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** The current farm, "Pelican". */
    private fun farm(): Long = timed { store.createFarm("Pelican", FarmType.Standard) }

    private fun environment(coop: CoopPlayers? = null) = ShellEnvironment(
        guideData, store, composer, farmName = MutableStateFlow("Pelican Farm"), coop = coop,
        viewedPlayer = coop?.viewedPlayer() ?: MutableStateFlow(ProgressScope.HOST),
    )

    private fun deps() = FarmDependencies(
        guideData = guideData,
        farmStore = store,
        feedback = composer,
        push = {},
        openItem = { opened += it },
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { SpriteResolver.resolve(context, it) },
    )

    /** The calculator alone, preset to [input], under [environment]; [setContent] hosts it. */
    private fun showCalculator(
        input: String? = ANCIENT_FRUIT,
        environment: ShellEnvironment = environment(),
        setContent: (@Composable () -> Unit) -> Unit = { compose.setContent(it) },
    ) {
        val deps = deps()
        setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        ChainCalculatorScreen(deps, input)
                    }
                }
            }
        }
    }

    private fun showShell() {
        val environment = environment()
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

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private val isOptionRow = SemanticsMatcher("is an option row") { node ->
        node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(ChainCalculatorMetric.ROW_PREFIX) == true
    }

    private val isResult = SemanticsMatcher("is a search result") { node ->
        node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(ChainCalculatorMetric.RESULT_PREFIX) == true
    }

    /** What TalkBack reads for each option row, top to bottom: "<machines>, <detail>". */
    private fun rows(): List<String> = spoken(isOptionRow)

    /** The search results drawn, top to bottom, by name. */
    private fun results(): List<String> = spoken(isResult)

    private fun spoken(matcher: SemanticsMatcher): List<String> = compose.onAllNodes(matcher).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].joinToString() }

    /** The option row titled exactly [title] ("Keg", never "Keg → Cask"): two rows read "Wine", so never by "Wine". */
    private fun row(title: String): SemanticsMatcher =
        isOptionRow and SemanticsMatcher("is titled $title") { node ->
            node.config[SemanticsProperties.ContentDescription].joinToString().startsWith("$title, ")
        }

    /** The gold a row's output is worth each, read from the row's words ("Keg, Wine · 1650g each · …" is 1650). */
    private fun each(title: String): Int {
        val words = spoken(row(title)).single()
        return checkNotNull(Regex("""· (\d+)g each""").find(words)) { "no value in: $words" }.groupValues[1].toInt()
    }

    private fun plank(name: String) = hasContentDescription(name) and isHeading()

    private fun artisanIs(state: ToggleableState) = hasTestTag(ChainCalculatorMetric.ARTISAN_TAG) and
        SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    private fun search() = compose.onNodeWithTag(ChainCalculatorMetric.SEARCH_TAG)

    private fun searchText(): String? =
        search().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    /** Opens the Quality menu and picks [option]; the button then reads "Quality: [option]". */
    private fun chooseQuality(option: String) {
        // ASV-693 18.1.5: the name says the quality; no state says it again.
        compose.onNode(hasParent(hasTestTag(ChainCalculatorMetric.QUALITY_TAG)) and hasClickAction()).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.onNodeWithTag(ChainCalculatorMetric.QUALITY_TAG).performClick()
        compose.onNodeWithText(option).performClick()
        waitFor(quality(option))
    }

    /** The Quality menu's button, read as "Quality: [option]" (the tagged box holds it). */
    private fun quality(option: String) =
        hasContentDescription("Quality: $option") and hasAnyAncestor(hasTestTag(ChainCalculatorMetric.QUALITY_TAG))

    /** Types [text] and taps the result of item [id]: the input changes and the search closes. */
    private fun pick(text: String, id: String) {
        search().performTextInput(text)
        waitFor(hasTestTag(ChainCalculatorMetric.resultTag(id)))
        compose.onNodeWithTag(ChainCalculatorMetric.resultTag(id)).performClick()
    }

    private fun stored(farmId: Long, player: String = ProgressScope.HOST): String? =
        timed { store.slots(farmId, SkillsDomains.PROFESSION_TOGGLES, "artisan", player).textValue }

    /** The farm's stored rows that hold anything. */
    private fun storedRows(farmId: Long) = room.db.getTrackerProgressDao().allRows(farmId).filterNot { it.isEmpty }

    /** Waits until a node matches [matcher] (the plural fetch: a wait never throws on a missing node). */
    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    // iOS ArtisanScreenTests, MachinesWiringTests

    /**
     * The Machines root's "Chain calculator" row pushes the calculator on the Farm tab: the bar "Chain calculator" with
     * the farm line, the field "Item to process…", and the empty prompt; no Report button.
     */
    @Test
    fun theRootRowOpensTheCalculator() {
        farm()
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.onNode(
            hasContentDescription(MachinesRootMetric.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        val calculatorRow = hasContentDescription(ChainCalculatorModel.SCREEN_NAME) and hasClickAction() and
            hasAnyAncestor(hasTestTag(MachinesRootMetric.SCREEN_TAG))
        waitFor(calculatorRow)
        compose.onNode(calculatorRow).performClick()
        waitFor(hasTestTag(ChainCalculatorMetric.EMPTY_TAG))
        assertEquals("tab/Farm/machines/calculator", route())
        assertTrue(exists(hasTestTag(ChainCalculatorMetric.EMPTY_TAG) and hasContentDescription(EMPTY_PROMPT)))
        assertTrue(exists(hasContentDescription("Chain calculator, Pelican Farm") and isHeading()))
        assertTrue(exists(hasSetTextAction() and hasContentDescription("Item to process…")))
        assertTrue(rows().isEmpty())
        assertFalse(exists(hasContentDescription(StardewReportButtonMetric.LABEL)))
    }

    /**
     * iOS `testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset` (the calculator half): the route with
     * `input=(O)454` opens on Ancient Fruit with a Keg row, with Keg → Cask after the single steps (Dehydrator is first,
     * as on iOS).
     */
    @Test
    fun theCalculatorOpensPreset() {
        farm()
        showShell()
        tab(ShellTab.Farm).performClick()
        push(MachinesRoutes.calculator(ShellTab.Farm, ANCIENT_FRUIT))
        waitFor(row("Keg"))
        assertEquals("tab/Farm/machines/calculator?input=(O)454", route())
        assertTrue(exists(hasContentDescription("Chain calculator, Pelican Farm") and isHeading()))
        assertTrue(exists(plank("Ancient Fruit")))
        assertEquals(ANCIENT_FRUIT_ROWS, rows())
        assertFalse(exists(hasTestTag(ChainCalculatorMetric.EMPTY_TAG)))
    }

    /**
     * iOS `testTheRenderedCalculatorShowsItsRowsAndTheArtisanToggleActs`: the field "Item to process…", every row, "Sell
     * raw: 550g each", the Quality menu and the Artisan switch. Artisan on raises the Wine row by the Artisan percent
     * and stores only `professionToggles/artisan`; the Keg row opens Wine.
     */
    @Test
    fun theRenderedCalculatorShowsItsRowsAndTheArtisanToggleActs() {
        val farmId = farm()
        showCalculator()
        waitFor(row("Keg"))
        assertTrue(exists(hasSetTextAction() and hasContentDescription("Item to process…")))
        assertEquals(ANCIENT_FRUIT_ROWS, rows())
        assertTrue(exists(hasTestTag(ChainCalculatorMetric.RAW_TAG) and hasContentDescription("Sell raw: 550g each")))
        assertTrue(exists(quality("Normal")))
        assertTrue(exists(artisanIs(ToggleableState.Off)))
        assertFalse(exists(hasTestTag(ChainCalculatorMetric.NO_ROWS_TAG)))
        val before = each("Keg")
        assertEquals(1650, before)

        compose.onNodeWithTag(ChainCalculatorMetric.ARTISAN_TAG).performClick()
        waitFor(artisanIs(ToggleableState.On))
        val percent = tables.catalog.professionModifiers.single { it.profession == ModifierProfession.ARTISAN }.percent
        assertEquals(40, percent)
        val raised = before * (100 + percent) / 100
        compose.waitUntil(TIMEOUT) { spoken(row("Keg")).singleOrNull()?.contains("· ${raised}g each") == true }
        assertEquals(raised, each("Keg"))
        // Only the farm's one setting is stored: no completion, no Tiller, no quality, no input.
        assertEquals("on", stored(farmId))
        val rows = storedRows(farmId)
        assertEquals(listOf(SkillsDomains.PROFESSION_TOGGLES to "artisan"), rows.map { it.domain to it.entityId })
        assertFalse(rows.single().completed)

        compose.onNode(row("Keg")).performClick()
        compose.waitForIdle()
        assertEquals(listOf(WINE), opened)
    }

    /**
     * iOS `testOwnedIsACheckOffAndTheCalculatorsControlsAreNot` (the calculator's controls): Artisan, the quality, the
     * search and a picked input are edits. Each acts on the screen, none writes a completion flag, and nothing but the
     * Artisan setting is stored.
     */
    @Test
    fun theCalculatorsControlsAreNotCompletions() {
        val farmId = farm()
        showCalculator()
        waitFor(row("Keg"))
        compose.onNodeWithTag(ChainCalculatorMetric.ARTISAN_TAG).performClick()
        waitFor(artisanIs(ToggleableState.On))
        chooseQuality("Gold")
        // Gold Ancient Fruit sells raw for 825g (550g × 1.5).
        waitFor(hasTestTag(ChainCalculatorMetric.RAW_TAG) and hasContentDescription("Sell raw: 825g each"))
        search().performTextInput("grape")
        waitFor(hasTestTag(ChainCalculatorMetric.resultTag(GRAPE)))
        assertEquals(listOf("Grape"), results())
        assertTrue("the results replace the calculator", rows().isEmpty())
        compose.onNodeWithTag(ChainCalculatorMetric.resultTag(GRAPE)).performClick()
        waitFor(plank("Grape"))
        assertEquals("the pick did not clear the search", "", searchText())
        assertTrue("the quality was lost with the input", exists(quality("Gold")))
        assertTrue(exists(row("Keg")))

        assertEquals(0, room.db.getTrackerProgressDao().allRows(farmId).count { it.completed })
        assertEquals(
            listOf(Triple(SkillsDomains.PROFESSION_TOGGLES, "artisan", "on")),
            storedRows(farmId).map { Triple(it.domain, it.entityId, it.textValue) },
        )
    }

    /**
     * iOS `testSeeAllPushesTheCalculatorPresetToTheCropsItem`: the harvest calculator's "See all" for Ancient Fruit on
     * the Today tab pushes the chain calculator on that tab, preset to the crop's item, showing its rows.
     */
    @Test
    fun seeAllFromTheHarvestCalculatorLandsHere() {
        farm()
        showShell()
        tab(ShellTab.Today).performClick()
        push(CropsRoutes.calculator(ShellTab.Today, ANCIENT_FRUIT))
        waitFor(hasTestTag(HarvestCalculatorMetric.SEE_ALL_TAG))
        compose.onNodeWithTag(HarvestCalculatorMetric.SEE_ALL_TAG).performScrollTo().performClick()
        waitFor(row("Keg"))
        assertEquals("tab/Today/machines/calculator?input=(O)454", route())
        assertTrue(exists(hasContentDescription("Chain calculator, Pelican Farm") and isHeading()))
        assertTrue(exists(plank("Ancient Fruit")))
        assertEquals(ANCIENT_FRUIT_ROWS, rows())
    }

    // A13: the screen's own state

    /**
     * Back from an item page keeps the input, the quality and the search (A13). The picked input (Grape) wins over the
     * route's (`input=(O)454`) when the screen is rebuilt; a search left in the field still filters.
     */
    @Test
    fun backFromAnItemPage_keepsTheInputTheQualityAndTheSearch() {
        farm()
        showShell()
        tab(ShellTab.Farm).performClick()
        push(MachinesRoutes.calculator(ShellTab.Farm, ANCIENT_FRUIT))
        waitFor(row("Keg"))
        chooseQuality("Gold")
        pick("grape", GRAPE)
        waitFor(plank("Grape"))

        // A row opens its output's item page on this tab; Back returns to Grape at Gold, not the route's Ancient Fruit.
        compose.onNode(row("Keg")).performClick()
        compose.waitUntil(TIMEOUT) { route() == ShellRoutes.item(ShellTab.Farm, WINE) }
        assertEquals(ShellRoutes.item(ShellTab.Farm, WINE), route())
        back()
        waitFor(plank("Grape"))
        assertEquals(CALCULATOR_ROUTE, route())
        assertFalse("the route's input came back over the picked one", exists(plank("Ancient Fruit")))
        assertTrue("the quality was lost", exists(quality("Gold")))
        // Gold Grape sells raw for 120g (80g × 1.5): the rebuilt model was given the quality back, not only its words.
        assertTrue(exists(hasTestTag(ChainCalculatorMetric.RAW_TAG) and hasContentDescription("Sell raw: 120g each")))

        // A search left in the field when a page is pushed over the calculator.
        search().performTextInput("ancient")
        waitFor(hasTestTag(ChainCalculatorMetric.resultTag(ANCIENT_FRUIT)))
        push(ShellRoutes.item(ShellTab.Farm, WINE))
        compose.waitUntil(TIMEOUT) { route() == ShellRoutes.item(ShellTab.Farm, WINE) }
        back()
        waitFor(hasTestTag(ChainCalculatorMetric.resultTag(ANCIENT_FRUIT)))
        assertEquals(CALCULATOR_ROUTE, route())
        assertEquals("the search was lost", "ancient", searchText())
        assertEquals(listOf("Ancient Fruit"), results())
        assertTrue("the search no longer replaces the calculator", rows().isEmpty())
        search().performTextClearance()
        waitFor(plank("Grape"))
        assertTrue(exists(quality("Gold")))
    }

    /** A configuration change (a rotation) keeps the picked input, the quality and the search (A13). */
    @Test
    fun aConfigurationChange_keepsTheInputTheQualityAndTheSearch() {
        farm()
        val restoration = StateRestorationTester(compose)
        showCalculator { content -> restoration.setContent(content) }
        waitFor(row("Keg"))
        chooseQuality("Iridium")
        pick("grape", GRAPE)
        waitFor(plank("Grape"))

        restoration.emulateSavedInstanceStateRestore()
        waitFor(plank("Grape"))
        assertFalse("the route's input came back over the picked one", exists(plank("Ancient Fruit")))
        assertTrue("the quality was lost", exists(quality("Iridium")))
        // Iridium Grape sells raw for 160g (80g × 2).
        assertTrue(exists(hasTestTag(ChainCalculatorMetric.RAW_TAG) and hasContentDescription("Sell raw: 160g each")))

        search().performTextInput("ancient")
        waitFor(hasTestTag(ChainCalculatorMetric.resultTag(ANCIENT_FRUIT)))
        restoration.emulateSavedInstanceStateRestore()
        waitFor(hasTestTag(ChainCalculatorMetric.resultTag(ANCIENT_FRUIT)))
        assertEquals("the search was lost", "ancient", searchText())
        assertEquals(listOf("Ancient Fruit"), results())
        assertTrue("the search no longer replaces the calculator", rows().isEmpty())
    }

    /** A search nothing matches draws the no-results row alone; clearing it brings the calculator back. */
    @Test
    fun aSearchNothingMatches_showsTheNoResultsRow() {
        farm()
        showCalculator()
        waitFor(row("Keg"))
        search().performTextInput("zzz")
        waitFor(hasTestTag(ChainCalculatorMetric.NO_RESULTS_TAG))
        assertTrue(exists(hasContentDescription(StardewComponentStrings.noResults("zzz"))))
        assertTrue(results().isEmpty())
        assertTrue(rows().isEmpty())
        search().performTextClearance()
        waitFor(row("Keg"))
        assertTrue(exists(plank("Ancient Fruit")))
    }

    // LANES rule 6

    /**
     * A preset route never shows the empty prompt first: with the tables read and Room's thread held (so the farm's
     * professions cannot be read), the bar and the field draw and nothing under them; the rows arrive once Room answers.
     */
    @Test
    fun aPresetRoute_drawsNothingUnderTheFieldUntilTheFarmIsRead() {
        farm()
        val release = CountDownLatch(1)
        room.db.queryExecutor.execute { release.await() }
        try {
            showCalculator()
            // The screen's own holder (the activity is its ViewModel store here): once its tables arrive the model is
            // built, and only the farm's read is missing.
            val holder = compose.runOnUiThread<MachinePageHolder> {
                val factory = viewModelFactory { initializer { MachinePageHolder(guideData) } }
                ViewModelProvider.create(compose.activity, factory)[MachinePageHolder.KEY, MachinePageHolder::class]
            }
            // The tables' read resumes on the main thread, so the wait pumps its looper.
            compose.waitUntil(LOAD_TIMEOUT) {
                shadowOf(Looper.getMainLooper()).idle()
                holder.tables.value != null
            }
            compose.waitForIdle()
            assertTrue(exists(hasContentDescription("Chain calculator, Pelican Farm") and isHeading()))
            assertTrue(exists(hasTestTag(ChainCalculatorMetric.SEARCH_TAG)))
            assertFalse("the empty prompt drew before the farm was read", exists(hasTestTag(ChainCalculatorMetric.EMPTY_TAG)))
            assertFalse(exists(hasContentDescription(EMPTY_PROMPT)))
            assertFalse(exists(plank("Ancient Fruit")))
            assertTrue(rows().isEmpty())
        } finally {
            release.countDown()
        }
        waitFor(row("Keg"))
        assertEquals(ANCIENT_FRUIT_ROWS, rows())
        assertFalse(exists(hasTestTag(ChainCalculatorMetric.EMPTY_TAG)))
    }

    // The Artisan switch

    /**
     * Two quick taps on Artisan, both made before the page redraws (so both switches drew off), end where they began:
     * off → on → off on the stored row. Each tap flips the stored value under the lock ([SkillsProgress.flipToggle]);
     * with the drawn value sent (`on = !drawn`) both taps write on and the second is lost. The check waits until both
     * flips have written (two tracker writes counted) before it reads the row.
     */
    @Test
    fun twoQuickTapsOnArtisan_endWhereTheyBegan() {
        val farmId = farm()
        showCalculator()
        waitFor(artisanIs(ToggleableState.Off))
        val click = compose.onNodeWithTag(ChainCalculatorMetric.ARTISAN_TAG)
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action
        compose.waitForIdle()
        val before = writes.get()
        compose.runOnUiThread {
            click?.invoke()
            click?.invoke()
        }
        compose.waitUntil(TIMEOUT) { writes.get() >= before + 2 }
        compose.waitForIdle()
        assertEquals("not two writes, one per tap", before + 2, writes.get())
        assertNull("the second tap was lost", stored(farmId))
        waitFor(artisanIs(ToggleableState.Off))
        assertEquals(1650, each("Keg"))
    }

    /**
     * Co-op (A20): the screen reads and writes through the shell's co-op service. With Sam viewed, the Artisan tap lands
     * on Sam's row, the host's stays off, and the page shows Sam's Artisan; the input is kept across the switch.
     */
    @Test
    fun coop_artisanLandsOnThePlayerViewedAtWriteTime() {
        val farmId = farm()
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        timed { coop.addPlayer(farmId, PlayerRecord(id = SAM, name = "Sam")) }
        showCalculator(environment = environment(coop))
        waitFor(artisanIs(ToggleableState.Off))
        assertTrue(timed { coop.setViewedPlayer(farmId, SAM) })
        compose.onNodeWithTag(ChainCalculatorMetric.ARTISAN_TAG).performClick()
        // The page shows Sam's Artisan (what the screen shows, then the rows).
        waitFor(artisanIs(ToggleableState.On))
        assertEquals("on", stored(farmId, SAM))
        assertNull(stored(farmId, ProgressScope.HOST))
        assertTrue(exists(plank("Ancient Fruit")))
    }

    /**
     * Back cannot cancel the Artisan write ([launchEdit], A13): with Room's thread held so the write is still under way,
     * Artisan is tapped and Back pressed at once; the calculator leaves, and once Room answers the row is stored. A
     * plain `scope.launch` is cancelled with the page and stores nothing.
     */
    @Test
    fun backAtOnce_cannotCancelTheArtisanWrite() {
        val farmId = farm()
        showShell()
        tab(ShellTab.Farm).performClick()
        push(MachinesRoutes.calculator(ShellTab.Farm, ANCIENT_FRUIT))
        waitFor(artisanIs(ToggleableState.Off))
        val click = compose.onNodeWithTag(ChainCalculatorMetric.ARTISAN_TAG)
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action
        compose.waitForIdle()
        val release = CountDownLatch(1)
        room.db.queryExecutor.execute { release.await() }
        try {
            compose.runOnUiThread {
                click?.invoke()
                compose.activity.onBackPressedDispatcher.onBackPressed()
            }
            compose.waitUntil(TIMEOUT) { !exists(hasTestTag(ChainCalculatorMetric.SCREEN_TAG)) }
            assertFalse(exists(hasTestTag(ChainCalculatorMetric.SCREEN_TAG)))
        } finally {
            release.countDown()
        }
        compose.waitUntil(TIMEOUT) { stored(farmId) == "on" }
        assertEquals("Back cancelled the write", "on", stored(farmId))
    }

    // The scroll position (the ASV-332 defect class)

    /** Where the "Keg → Cask" row is drawn, from the top of the window. */
    private fun chainRowTop(): Float? = compose.onAllNodes(row("Keg → Cask")).fetchSemanticsNodes()
        .singleOrNull()?.positionInRoot?.y

    /** Scrolls the calculator to its last row and returns where that row then sits. */
    private fun scrollToTheChainRow(): Float {
        waitFor(row("Keg"))
        val atTheTop = checkNotNull(chainRowTop()) { "the chain row is not composed" }
        compose.onNodeWithTag(ChainCalculatorMetric.SCREEN_TAG).performScrollToNode(row("Keg → Cask"))
        compose.waitForIdle()
        val scrolled = checkNotNull(chainRowTop())
        assertTrue("the window is tall enough that nothing scrolled: $atTheTop", scrolled < atTheTop)
        return scrolled
    }

    /**
     * Back from an item page keeps the calculator's scroll: on a short window the list is scrolled to "Keg → Cask", the
     * row's item page is opened and closed, and the row is where it was. The model is rebuilt on Back, so the first
     * frame holds the field alone; a plain saved `LazyListState` clamps to it and the list comes back at its top.
     */
    @Test
    @Config(qualifiers = "w411dp-h480dp")
    fun backFromAnItemPage_keepsTheScroll() {
        farm()
        showShell()
        tab(ShellTab.Farm).performClick()
        push(MachinesRoutes.calculator(ShellTab.Farm, ANCIENT_FRUIT))
        val before = scrollToTheChainRow()
        compose.onNode(row("Keg → Cask")).performClick()
        compose.waitUntil(TIMEOUT) { route() == ShellRoutes.item(ShellTab.Farm, WINE) }
        assertEquals(ShellRoutes.item(ShellTab.Farm, WINE), route())
        back()
        waitFor(row("Keg → Cask"))
        compose.waitForIdle()
        assertEquals(CALCULATOR_ROUTE, route())
        assertEquals("the scroll was lost on Back", before, chainRowTop())
    }

    /** A configuration change keeps the calculator's scroll, as Back does. */
    @Test
    @Config(qualifiers = "w411dp-h480dp")
    fun aConfigurationChange_keepsTheScroll() {
        farm()
        val restoration = StateRestorationTester(compose)
        showCalculator { content -> restoration.setContent(content) }
        val before = scrollToTheChainRow()
        restoration.emulateSavedInstanceStateRestore()
        waitFor(row("Keg → Cask"))
        compose.waitForIdle()
        assertEquals("the scroll was lost on a configuration change", before, chainRowTop())
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val LOAD_TIMEOUT = 60_000L
        const val ANCIENT_FRUIT = "(O)454"
        const val GRAPE = "(O)398"
        const val WINE = "(O)348"
        const val SAM = "player-SAM"
        const val EMPTY_PROMPT = "Search for an item to see what the machines make from it"
        const val CALCULATOR_ROUTE = "tab/Farm/machines/calculator?input=(O)454"

        /** The first farm [farm] makes in a fresh database: the one the lock wait in [closeScreen] checks. */
        const val FIRST_FARM = 1L

        /**
         * Ancient Fruit's rows at normal quality with no profession, as TalkBack reads them: the single steps in the
         * recipe table's order (Dehydrator first, as on iOS), then the depth-2 chain.
         */
        val ANCIENT_FRUIT_ROWS = listOf(
            "Dehydrator, Dried Fruit · 830g each · 1 day · 280g a day",
            "Keg, Wine · 1650g each · 6.3 days · 176g a day",
            "Preserves Jar, Jelly · 1150g each · 2.5 days · 240g a day",
            "Keg → Cask, Wine · 3300g each · 62.3 days · 44.2g a day",
        )
    }
}
