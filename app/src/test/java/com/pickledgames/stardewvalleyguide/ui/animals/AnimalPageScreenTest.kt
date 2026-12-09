package com.pickledgames.stardewvalleyguide.ui.animals

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.animals.AnimalDetailModel
import com.pickledgames.stardewvalleyguide.animals.AnimalEditorModel
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterStore
import com.pickledgames.stardewvalleyguide.animals.AnimalsBook
import com.pickledgames.stardewvalleyguide.animals.AnimalsText
import com.pickledgames.stardewvalleyguide.animals.RosterEntry
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.search.providers.AnimalSearchProvider
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-468: the animal page ([AnimalPageScreen], [AnimalEntryPageScreen]) and the add or edit form
 * ([AnimalEditorScreen]) over the bundled tables and an in-memory Room, in the shell. It ports iOS `AnimalsScreenTests`
 * (`testTheRootIsTitledAnimalsAndPushesTheRosterTheDetailAndTheForm`, its form and page half;
 * `testTheRenderedDetailShowsTheBuildingTheProductsAndTheArtisanToggle`; `testWithoutShowBuildingTheBuildingIsPlainText`;
 * `testTheRenderedFormSavesAndItsControlsAreAtLeast44pt`), `BuildingsWiringTests.testAnimalsBuildingLinkPushesTheBuildingsDetail`
 * and the Artisan half of `AnimalsWiringTests.testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot` at `034ccf35`.
 * Routes are asserted with [ShellNavigator.currentRoute].
 *
 * The screens follow the store asynchronously: each check waits for the node it then asserts, never a delay; a wait on
 * the store alone would not run the main thread, where a screen's write resumes. Every `runBlocking` is under
 * [withTimeout]. The test thread is the main thread: a test's own roster write waits for the farm's lock first ([edit]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class AnimalPageScreenTest {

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
        context.getSharedPreferences("animal-page-screen-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private val roster = AnimalRosterStore(farmStore)
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var nav: NavHostController
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = timed { farmStore.createFarm("Test", FarmType.Standard).also { farmStore.selectFarm(it) } }
        timed { farmStore.updateContext(farmId) { it.copy(day = 5, season = Season.SUMMER, year = 1) } }
    }

    /**
     * The form's and the page's writes take `AnimalRosterStore.lockFor` and the Artisan flip `SkillsProgress.lockFor`
     * (both process-wide, held across Room hops): wait, bounded, before the database closes. Polled through
     * [compose]'s clock, never a blocking `withLock` on the main thread.
     */
    @After
    fun waitForTheLocks() {
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            !AnimalRosterStore.lockFor(farmId).isLocked && !SkillsProgress.lockFor(farmId, ProgressScope.HOST).isLocked
        }
    }

    // Hosts

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /**
     * A write from the test that takes the farm's animals lock. The test thread is the main thread, where the screens'
     * own edits resume: blocking it while one of them still holds the lock would never end, so the lock is waited for
     * first (polled, bounded), and nothing else can take it while the test thread is blocked.
     */
    private fun <T> edit(block: suspend () -> T): T {
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            !AnimalRosterStore.lockFor(farmId).isLocked
        }
        return timed(block)
    }

    private fun environment() = ShellEnvironment(guideData, farmStore, composer, farmName = MutableStateFlow("Test Farm"))

    /** The shell, hosted through [restoration] when given (its saved state then survives a configuration change). */
    private fun showShell(restoration: StateRestorationTester? = null) {
        val environment = environment()
        val content: @Composable () -> Unit = {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        if (restoration == null) compose.setContent(content) else restoration.setContent(content)
        compose.waitForIdle()
    }

    /** Dependencies for a screen hosted alone: no group entry, so each screen keeps its tables in the activity. */
    private fun aloneDeps(): FarmDependencies = FarmDependencies(
        guideData = guideData,
        farmStore = farmStore,
        push = {},
        openItem = {},
        listDisplayOptions = listOptions,
        sprite = { SpriteResolver.resolve(context, it) },
    )

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun waitForRoute(expected: String) {
        compose.waitUntil(TIMEOUT) { route() == expected }
    }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    /** The shell on the Farm tab with the hub's "Animals" row tapped: today's chores, loaded. */
    private fun openTheRoot(restoration: StateRestorationTester? = null) {
        showShell(restoration)
        tab(ShellTab.Farm).performClick()
        compose.onNode(
            hasContentDescription(AnimalChoresMetric.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        waitFor(myAnimals())
    }

    /** [openTheRoot], then the "My animals" row tapped: the roster, loaded. */
    private fun openTheRoster(restoration: StateRestorationTester? = null) {
        openTheRoot(restoration)
        myAnimals().performClick()
        waitFor(addAnimal())
    }

    /** [openTheRoster], then [entry]'s row tapped: its page, loaded. */
    private fun openThePageOf(entry: RosterEntry) {
        openTheRoster()
        waitFor(entryRow(entry))
        entryRow(entry).performClick()
        waitForRoute("tab/Farm/animals/entry/${entry.id}")
        waitFor(removeRow())
    }

    /** The shell on [shellTab] with the type page of [typeId] pushed and loaded. */
    private fun openTheTypePage(typeId: String, shellTab: ShellTab = ShellTab.Farm) {
        showShell()
        tab(shellTab).performClick()
        push(AnimalsRoutes.animal(shellTab, typeId))
        waitFor(compose.onNodeWithTag(AnimalPageMetric.FACTS_TAG))
    }

    private fun waitFor(node: SemanticsNodeInteraction) {
        compose.waitUntil(TIMEOUT) { exists(node) }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitGone(node: SemanticsNodeInteraction) {
        compose.waitUntil(TIMEOUT) { !exists(node) }
    }

    private fun exists(node: SemanticsNodeInteraction): Boolean = runCatching { node.fetchSemanticsNode() }.isSuccess

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun myAnimals() = compose.onNodeWithTag(AnimalChoresMetric.ROSTER_TAG)
    private fun addAnimal() = compose.onNodeWithTag(AnimalRosterMetric.ADD_TAG)
    private fun entryRow(entry: RosterEntry) = entryRow(entry.id)
    private fun entryRow(id: String) = compose.onNodeWithTag(AnimalRosterMetric.entryTag(id))
    private fun heading(title: String) = compose.onNode(isHeading() and hasText(title))
    private fun buildingRow() = compose.onNodeWithTag(AnimalPageMetric.BUILDING_TAG)
    private fun editRow() = compose.onNodeWithTag(AnimalPageMetric.EDIT_TAG)
    private fun removeRow() = compose.onNodeWithTag(AnimalPageMetric.REMOVE_TAG)
    private fun artisan() = compose.onNodeWithTag(AnimalPageMetric.ARTISAN_TAG)
    private fun product(itemId: String) = compose.onNodeWithTag("animals.detail.product.$itemId")
    private fun typeControl() = compose.onNode(hasContentDescription(AnimalsText.TYPE) and hasClickAction())
    private fun nameField() = compose.onNodeWithTag(AnimalEditorMetric.NAME_TAG)
    private fun countCard() = compose.onNodeWithTag(AnimalEditorMetric.COUNT_TAG)
    private fun saveButton() = compose.onNodeWithTag(AnimalEditorMetric.SAVE_TAG)
    private fun bar(title: String) = compose.onNodeWithContentDescription(title)

    private fun label(node: SemanticsNodeInteraction): String =
        node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    private fun state(node: SemanticsNodeInteraction): String? =
        node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun height(node: SemanticsNodeInteraction): Int = node.fetchSemanticsNode().size.height

    private val minimum: Float get() = with(compose.density) { 44.dp.toPx() }

    /** [node]'s tap, twice in one main-thread turn: the second lands before anything of the first could redraw. */
    private fun tapTwiceAtOnce(node: SemanticsNodeInteraction) {
        val click = checkNotNull(node.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            click()
            click()
        }
    }

    private fun add(
        typeId: String,
        name: String? = null,
        kind: RosterEntry.Kind = RosterEntry.Kind.ANIMAL,
        count: Int = 1,
    ): RosterEntry {
        val entry = RosterEntry(RosterEntry.newId(), kind, typeId, name, count)
        edit { roster.add(farmId, entry) }
        return entry
    }

    private fun entries(): List<RosterEntry> = timed { roster.entries(farmId).first() }

    private fun artisanText(): String? =
        timed { farmStore.slots(farmId, SkillsDomains.PROFESSION_TOGGLES, "artisan").textValue }

    /** Every completion flag of the farm, as `domain/id`. */
    private fun completions(): List<String> =
        timed { db.getTrackerProgressDao().allRows(farmId) }.filter { it.completed }.map { "${it.domain}/${it.entityId}" }.sorted()

    private fun currentEntry(): ViewModelStoreOwner = compose.runOnIdle { checkNotNull(nav.currentBackStackEntry) }

    /** The Animals source holder already in [owner]'s store; never creates one (the screens put it there). */
    private fun heldIn(owner: ViewModelStoreOwner): AnimalsSourceHolder = compose.runOnIdle {
        val factory = viewModelFactory { initializer<AnimalsSourceHolder> { error("no source here") } }
        ViewModelProvider.create(owner, factory)[AnimalsSourceHolder.KEY, AnimalsSourceHolder::class]
    }

    /** The type page's holder already in [owner]'s store; never creates one. */
    private fun pageHolderIn(owner: ViewModelStoreOwner): AnimalPageHolder = compose.runOnIdle {
        val factory = viewModelFactory { initializer<AnimalPageHolder> { error("no page holder here") } }
        ViewModelProvider.create(owner, factory)[AnimalPageHolder.KEY, AnimalPageHolder::class]
    }

    private fun heldInTheGroup(shellTab: ShellTab = ShellTab.Farm): AnimalsSourceHolder =
        heldIn(compose.runOnIdle { nav.getBackStackEntry(AnimalsRoutes.group(shellTab)) })

    private fun <T> onUi(block: () -> T): T = compose.runOnIdle(block)

    // The page (iOS AnimalsScreenTests, AnimalsWiringTests, BuildingsWiringTests)

    /**
     * iOS `testTheRenderedDetailShowsTheBuildingTheProductsAndTheArtisanToggle`, for `white-chicken`: the bar and the
     * title "White Chicken", "Lives in: Coop" as a button, the Egg row (at least 44 dp; its tap opens `(O)176` on the
     * tab) over its four quality lines with Mayonnaise as the best use, the Rancher note, and the Artisan switch, which
     * raises the drawn Mayonnaise value. Artisan is one text write, never a completion (the Artisan half of iOS
     * `testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot`). No Report button.
     */
    @Test
    fun theRenderedPageShowsTheBuildingTheProductsAndTheArtisanToggle() {
        openTheTypePage("white-chicken")
        assertEquals("tab/Farm/animal/white-chicken", route())
        heading("White Chicken").assertExists()
        bar("White Chicken").assertExists()
        assertFalse(exists(hasContentDescription(StardewReportButtonMetric.LABEL)))
        // A type's page has no entry: no Edit, no Remove.
        assertFalse(exists(editRow()))
        assertFalse(exists(removeRow()))

        assertEquals("Lives in: Coop", label(buildingRow()))
        buildingRow().assert(hasClickAction())
        compose.onNode(hasText(AnimalsText.PRODUCTS), useUnmergedTree = true).assertExists()
        compose.onNode(hasText(NORMAL_PLAIN)).assertExists()
        listOf("Silver: raw 62g · Mayonnaise ", "Gold: raw 75g · Mayonnaise ", "Iridium: raw 100g · Mayonnaise ").forEach { line ->
            assertTrue(line, exists(hasText(line, substring = true)))
        }
        compose.onNode(hasText(AnimalsText.RANCHER_NOTE)).assertExists()

        val egg = product(EGG).performScrollTo()
        assertTrue(label(egg).startsWith("Egg"))
        assertTrue("the product row is under 44 dp", height(egg) >= minimum)
        egg.performClick()
        assertEquals("tab/Farm/item/$EGG", route())
        back()
        waitFor(artisan())

        assertNull(artisanText())
        artisan().performScrollTo().performClick()
        waitFor(hasText(NORMAL_ARTISAN))
        assertFalse("the plain value stayed", exists(hasText(NORMAL_PLAIN)))
        assertEquals("on", artisanText())
        assertEquals("Artisan wrote a completion", emptyList<String>(), completions())
        assertEquals("tab/Farm/animal/white-chicken", route())
        // Off again: the stored text is cleared and the value falls back.
        artisan().performScrollTo().performClick()
        waitFor(hasText(NORMAL_PLAIN))
        assertNull(artisanText())
    }

    /**
     * iOS `testAnimalsBuildingLinkPushesTheBuildingsDetail`: "Lives in: Coop" pushes the Coop's Buildings page on the
     * tab the animal's page is on (`upgrade/building:coop`, S6a-ASV-400's builder): Farm, and Explore (LANES rule 5).
     */
    @Test
    fun theBuildingLinkPushesTheBuildingsPage() {
        openTheTypePage("white-chicken")
        buildingRow().performClick()
        assertEquals("tab/Farm/upgrade/building:coop", route())
        waitFor(heading("Coop"))
        tab(ShellTab.Farm).assertIsSelected()

        tab(ShellTab.Explore).performClick()
        push(AnimalsRoutes.animal(ShellTab.Explore, "white-cow"))
        waitFor(heading("White Cow"))
        assertEquals("Lives in: Barn", label(buildingRow()))
        buildingRow().performClick()
        assertEquals("tab/Explore/upgrade/building:barn", route())
        waitFor(heading("Barn"))
        tab(ShellTab.Explore).assertIsSelected()
    }

    /**
     * iOS `testWithoutShowBuildingTheBuildingIsPlainText`: a model given no way to show a building draws "Lives in: Coop"
     * as text, not a button. (The app's two routes always give one, so this hosts the page's column alone.)
     */
    @Test
    fun withoutShowBuildingTheBuildingIsPlainText() {
        val book = timed { AnimalsBook.load(guideData) }
        val catalog = timed { FarmCalcCatalog.load(guideData) }
        val model = checkNotNull(
            AnimalDetailModel.of(
                RosterEntry.Kind.ANIMAL, "white-chicken", null, book, catalog, farmStore, ChecklistPlayer.HOST,
                room.scope(Dispatchers.Default),
            ),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val state by model.state.collectAsState()
                if (state.isLoaded) AnimalPage(model, state, graph = null, onArtisan = {}, onRemove = {})
            }
        }
        waitFor(buildingRow())
        assertEquals("Lives in: Coop", label(buildingRow()))
        assertFalse(
            "a building with no screen reads as a button",
            buildingRow().fetchSemanticsNode().config.contains(SemanticsActions.OnClick),
        )
    }

    /**
     * iOS `testAPetHasNoProductsOrBuilding`, drawn: a Cat's entry page is titled "Cat", with its obtain text, "Edit" and
     * "Remove animal", and no building row, no Products plank, no Artisan switch, no Rancher note.
     */
    @Test
    fun aPetHasNoProductsOrBuilding() {
        val cat = add("cat", kind = RosterEntry.Kind.PET)
        openThePageOf(cat)
        heading("Cat").assertExists()
        bar("Cat").assertExists()
        editRow().assertExists()
        removeRow().assertExists()
        assertFalse(exists(buildingRow()))
        assertFalse(exists(artisan()))
        assertFalse(exists(hasText(AnimalsText.PRODUCTS)))
        assertFalse(exists(hasText(AnimalsText.RANCHER_NOTE)))
        assertFalse(exists(hasText("Lives in", substring = true)))
    }

    /**
     * iOS `openSearchResult`'s `.animal`: a result searched on Explore opens the type's page on Explore. The page keeps
     * its tables in its own entry and builds no Animals group and no list model under a search result.
     */
    @Test
    fun anAnimalSearchResultOpensItsPageOnTheSearchedTab() {
        val entity = timed { AnimalSearchProvider(guideData).searchEntities() }.single { it.id == "animal:white-chicken" }
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, navigator()) }
        assertEquals("tab/Explore/animal/white-chicken", route())
        waitFor(heading("White Chicken"))
        waitFor(artisan())
        tab(ShellTab.Explore).assertIsSelected()
        val entry = currentEntry()
        pageHolderIn(entry)
        assertTrue("the page built the list models", runCatching { heldIn(entry) }.isFailure)
        assertTrue(
            "the page opened an Animals group",
            runCatching { onUi { nav.getBackStackEntry(AnimalsRoutes.group(ShellTab.Explore)) } }.isFailure,
        )
    }

    /**
     * iOS `openSearchResult`: "an id the table no longer holds falls back to Animals". The root (today's chores) draws
     * in place on `animal/no-such-animal` on Explore, and its rows push on Explore: "My animals" pushes
     * `tab/Explore/animals/roster`, and "Add animal" there `tab/Explore/animals/edit/new`; an entry's row its page,
     * whose "Edit" pushes `tab/Explore/animals/edit/<id>` and whose product row opens the item on Explore (LANES rule 5).
     */
    @Test
    fun anUnknownAnimalIdShowsTheAnimalsRoot() {
        val hen = add("white-chicken", name = "Hen")
        showShell()
        tab(ShellTab.Explore).performClick()
        push(AnimalsRoutes.animal(ShellTab.Explore, UNKNOWN))
        waitFor(myAnimals())
        bar("${AnimalChoresMetric.TITLE}, Test Farm").assertExists()
        assertEquals("tab/Explore/animal/$UNKNOWN", route())

        myAnimals().performClick()
        assertEquals("tab/Explore/animals/roster", route())
        waitFor(addAnimal())
        addAnimal().performClick()
        assertEquals("tab/Explore/animals/edit/new", route())
        waitFor(saveButton())
        tab(ShellTab.Explore).assertIsSelected()
        back()
        waitFor(entryRow(hen))
        entryRow(hen).performClick()
        waitForRoute("tab/Explore/animals/entry/${hen.id}")
        waitFor(editRow())
        editRow().performClick()
        assertEquals("tab/Explore/animals/edit/${hen.id}", route())
        waitFor(saveButton())
        back()
        waitFor(product(EGG))
        product(EGG).performScrollTo().performClick()
        assertEquals("tab/Explore/item/$EGG", route())
        tab(ShellTab.Explore).assertIsSelected()
    }

    /**
     * A18: the root drawn in place of a missing page over an open Animals group keeps its own source, in its own entry,
     * never the group's (whose chores model carries the covered root's search and its way to My animals). So for an
     * unknown `animal/{typeId}` and for an `animals/entry/{uuid}` the farm does not hold.
     */
    @Test
    fun theRootDrawnInPlaceOverAGroupKeepsItsOwnSource() {
        openTheRoster()
        val group = heldInTheGroup()
        push(AnimalsRoutes.animal(ShellTab.Farm, UNKNOWN))
        waitFor(myAnimals())
        assertEquals("tab/Farm/animal/$UNKNOWN", route())
        assertNotSame(group, heldIn(currentEntry()))
        back()
        waitFor(addAnimal())

        push(AnimalsRoutes.entry(ShellTab.Farm, MISSING))
        waitFor(myAnimals())
        assertEquals("tab/Farm/animals/entry/$MISSING", route())
        assertNotSame(group, heldIn(currentEntry()))
        // The root in place acts: its "My animals" pushes the roster on this tab.
        myAnimals().performClick()
        assertEquals("tab/Farm/animals/roster", route())
    }

    /**
     * iOS pushes nothing for an entry that is gone (`AnimalsFeature.swift`, `openEntry`'s guard); Android's roster
     * pushes the route unchecked, so the page resolves it: a row tapped as its entry was removed draws the Animals root
     * in place (no stale page of the removed animal, no crash), and Back returns to My animals.
     */
    @Test
    fun aRowTappedAsItsEntryWasRemovedDrawsTheAnimalsRootNotAStalePage() {
        val hen = add("white-chicken", name = "Hen")
        openTheRoster()
        waitFor(entryRow(hen))
        val rosterModel = checkNotNull(onUi { heldInTheGroup().source.value }).roster
        edit { roster.remove(farmId, hen.id) }
        // The stale row's tap: the model opens the id it drew.
        onUi { rosterModel.open(hen.id) }
        waitForRoute("tab/Farm/animals/entry/${hen.id}")
        waitFor(myAnimals())
        assertEquals("My animals, 0 animals", label(myAnimals()))
        assertFalse("the removed animal's page drew", exists(heading("Hen")))
        assertFalse(exists(removeRow()))
        back()
        waitFor(addAnimal())
        assertEquals("tab/Farm/animals/roster", route())
    }

    /**
     * The page's "Remove animal" removes the entry (an edit: no completion) and goes back once, to My animals; a second
     * tap in the same turn does nothing, and nothing pops the roster after (A12's lesson).
     */
    @Test
    fun removeGoesBackOnceAndASecondTapDoesNothing() {
        val hen = add("white-chicken", name = "Hen")
        val cow = add("white-cow", name = "Daisy")
        openThePageOf(hen)
        heading("Hen").assertExists()
        tapTwiceAtOnce(removeRow().performScrollTo())
        waitForRoute("tab/Farm/animals/roster")
        waitGone(removeRow())
        waitFor(entryRow(cow))
        waitGone(entryRow(hen))
        compose.waitForIdle()
        assertEquals("a second Back ran", "tab/Farm/animals/roster", route())
        assertEquals(listOf(cow.id), entries().map { it.id })
        assertEquals("Remove animal wrote a completion", emptyList<String>(), completions())
    }

    /**
     * B1 (review of #276), for "Remove animal": a remove whose write is still running (the roster lock held) when the
     * tab is switched; the lock is freed and the write lands while Farm is not drawn. Back on Farm the page has left,
     * to My animals, and the entry is gone: a page drawn again over its removed entry shows the Animals root in place.
     */
    @Test
    fun aRemoveSpanningATabSwitchLeavesThePage() {
        val hen = add("white-chicken", name = "Hen")
        openThePageOf(hen)
        val lock = AnimalRosterStore.lockFor(farmId)
        compose.waitUntil(TIMEOUT) { lock.tryLock() }
        try {
            removeRow().performScrollTo().performClick()
            tab(ShellTab.Explore).performClick()
            compose.waitUntil(TIMEOUT) { route()?.startsWith("tab/Explore") == true }
        } finally {
            lock.unlock()
        }
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            !lock.isLocked && entries().isEmpty()
        }
        tab(ShellTab.Farm).performClick()
        waitFor(addAnimal())
        compose.waitForIdle()
        assertEquals("the page stayed", "tab/Farm/animals/roster", route())
        assertFalse("the Animals root drew in place", exists(myAnimals()))
    }

    /**
     * An entry removed elsewhere while its page is in front (another tab's roster, an import): the page leaves once,
     * to My animals, and no further.
     */
    @Test
    fun anEntryRemovedElsewhereLeavesThePageOnce() {
        val hen = add("white-chicken", name = "Hen")
        openThePageOf(hen)
        edit { roster.remove(farmId, hen.id) }
        waitForRoute("tab/Farm/animals/roster")
        waitGone(removeRow())
        waitFor(addAnimal())
        compose.waitForIdle()
        assertEquals("tab/Farm/animals/roster", route())
    }

    /**
     * An entry removed elsewhere while the activity is stopped: the page stays while stopped, and once the activity is
     * resumed it leaves once, to My animals (the removed-entry watch waits for `RESUMED`, not only checks it). The
     * group's roster model reads the same roster flow as the page's model: once it has dropped the row, the removal
     * was seen while stopped.
     */
    @Test
    fun anEntryRemovedWhileStoppedLeavesOnceOnResume() {
        val hen = add("white-chicken", name = "Hen")
        openThePageOf(hen)
        val rosterModel = checkNotNull(onUi { heldInTheGroup().source.value }).roster
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        edit { roster.remove(farmId, hen.id) }
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            entries().isEmpty() && rosterModel.state.value.rows.none { it.id == hen.id }
        }
        compose.waitForIdle()
        assertEquals("left while stopped", "tab/Farm/animals/entry/${hen.id}", route())
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForRoute("tab/Farm/animals/roster")
        waitFor(addAnimal())
        compose.waitForIdle()
        assertEquals("a second Back ran", "tab/Farm/animals/roster", route())
    }

    /** The page's scroll place survives a push and Back: its scroll state is made once the page is loaded (ASV-464). */
    @Test
    @Config(qualifiers = "w411dp-h500dp")
    fun thePageKeepsItsScrollAcrossBack() {
        openTheTypePage("white-chicken")
        fun scroll() = compose.onNodeWithTag(AnimalPageMetric.SCREEN_TAG).fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange].value()
        product(LARGE_EGG).performScrollTo()
        val before = scroll()
        assertTrue("the page did not scroll", before > 0f)
        product(LARGE_EGG).performClick()
        assertEquals("tab/Farm/item/$LARGE_EGG", route())
        back()
        waitFor(product(LARGE_EGG))
        compose.waitForIdle()
        assertEquals(before, scroll())
    }

    // The form (iOS AnimalsScreenTests)

    /**
     * iOS `testTheRenderedFormSavesAndItsControlsAreAtLeast44pt`: the Type menu, the name field, the stepper and "Add"
     * are each at least 44 dp tall; "Add" with a name stores one named Hen and pops to My animals, which draws the row.
     * Then its page's "Edit" opens the form on the entry ("Edit animal", the type as text, "Save"): saving a new name
     * renames the entry in place (the same id, the same type) and pops to the page, titled by the new name.
     */
    @Test
    fun theRenderedFormSavesAndItsControlsAreAtLeast44dp() {
        openTheRoster()
        addAnimal().performClick()
        waitForRoute("tab/Farm/animals/edit/new")
        waitFor(saveButton())
        bar("Add animal, Test Farm").assertExists()
        assertFalse(exists(hasContentDescription(StardewReportButtonMetric.LABEL)))
        assertEquals("White Chicken", state(typeControl()))
        assertTrue("Type is under 44 dp", height(typeControl()) >= minimum)
        assertTrue("the name field is under 44 dp", height(nameField()) >= minimum)
        assertEquals(AnimalsText.NAME_OPTIONAL, label(nameField()))
        assertTrue("the stepper is under 44 dp", height(countCard()) >= minimum)
        assertEquals("1", state(countCard()))
        assertEquals("Add", saveButton().fetchSemanticsNode().config[SemanticsProperties.Text].single().text)
        assertTrue("Add is under 44 dp", height(saveButton()) >= minimum)

        nameField().performTextInput("Hen")
        // A named entry is one animal: the stepper goes.
        waitGone(countCard())
        saveButton().performClick()
        waitForRoute("tab/Farm/animals/roster")
        waitFor(hasContentDescription("Hen, White Chicken · Coop"))
        val hen = entries().single()
        assertEquals(RosterEntry(hen.id, RosterEntry.Kind.ANIMAL, "white-chicken", "Hen", 1), hen)
        assertEquals("the form wrote a completion", emptyList<String>(), completions())

        entryRow(hen).performClick()
        waitForRoute("tab/Farm/animals/entry/${hen.id}")
        waitFor(editRow())
        editRow().performClick()
        waitForRoute("tab/Farm/animals/edit/${hen.id}")
        waitFor(saveButton())
        bar("Edit animal, Test Farm").assertExists()
        // The type is fixed: text, not a menu.
        compose.onNode(hasText("Type: White Chicken")).assertExists()
        assertFalse(exists(typeControl()))
        assertTrue(height(compose.onNodeWithTag(AnimalEditorMetric.TYPE_TAG)) >= minimum)
        nameField().assert(hasText("Hen"))
        assertEquals("Save", saveButton().fetchSemanticsNode().config[SemanticsProperties.Text].single().text)
        nameField().performTextReplacement("Henrietta")
        saveButton().performClick()
        waitForRoute("tab/Farm/animals/entry/${hen.id}")
        waitFor(heading("Henrietta"))
        bar("Henrietta").assertExists()
        assertEquals(listOf(RosterEntry(hen.id, RosterEntry.Kind.ANIMAL, "white-chicken", "Henrietta", 1)), entries())
        back()
        waitFor(hasContentDescription("Henrietta, White Chicken · Coop"))
        assertEquals("tab/Farm/animals/roster", route())
    }

    /**
     * iOS `testTheRootIsTitledAnimalsAndPushesTheRosterTheDetailAndTheForm`, its form and page half: the form's bar is
     * "Add animal"; saving "Clucky" pops to My animals, which holds the row; its page's bar is "Clucky"; "Edit" opens
     * "Edit animal"; back on the page, "Remove animal" leaves to My animals; `goat` resolves to a page and `nope` does
     * not (the root draws).
     */
    @Test
    fun theFormPopsToTheRosterAndThePageIsTitledByTheEntryEditsAndRemoves() {
        openTheRoster()
        val rosterModel = checkNotNull(onUi { heldInTheGroup().source.value }).roster
        onUi { rosterModel.openAdd() }
        waitForRoute("tab/Farm/animals/edit/new")
        waitFor(saveButton())
        bar("Add animal, Test Farm").assertExists()
        nameField().performTextInput("Clucky")
        saveButton().performClick()
        waitForRoute("tab/Farm/animals/roster")
        waitFor(hasContentDescription("Clucky, White Chicken · Coop"))
        val entry = entries().single()

        onUi { rosterModel.open(entry.id) }
        waitForRoute("tab/Farm/animals/entry/${entry.id}")
        waitFor(editRow())
        // A14: the entry page reads the group's holder; its own back-stack entry holds none.
        assertTrue("the entry page keeps its own source", runCatching { heldIn(currentEntry()) }.isFailure)
        assertNotNull(heldInTheGroup().source.value)
        bar("Clucky").assertExists()
        heading("Clucky").assertExists()
        // The type's name sits on the fact card under an entry's own name.
        compose.onNode(hasText("White Chicken") and hasAnyAncestor(hasTestTag(AnimalPageMetric.FACTS_TAG))).assertExists()
        editRow().performClick()
        waitForRoute("tab/Farm/animals/edit/${entry.id}")
        waitFor(saveButton())
        bar("Edit animal, Test Farm").assertExists()
        back()
        waitFor(removeRow())
        removeRow().performScrollTo().performClick()
        waitForRoute("tab/Farm/animals/roster")
        waitGone(entryRow(entry))
        assertEquals(emptyList<RosterEntry>(), entries())

        push(AnimalsRoutes.animal(ShellTab.Farm, "goat"))
        waitFor(heading("Goat"))
        back()
        waitFor(addAnimal())
        push(AnimalsRoutes.animal(ShellTab.Farm, "nope"))
        waitFor(myAnimals())
        assertFalse(exists(compose.onNodeWithTag(AnimalPageMetric.FACTS_TAG)))
    }

    /**
     * An unnamed group: the Type menu picks another type and the stepper steps the count inside 1…99 ("How many: N");
     * "Add" stores the type with its count and no name, and My animals draws "White Cow ×3".
     */
    @Test
    fun anUnnamedGroupStoresItsTypeAndCount() {
        openTheRoster()
        addAnimal().performClick()
        waitFor(saveButton())
        typeControl().performClick()
        compose.onNode(hasText("White Cow") and hasClickAction()).performScrollTo().performClick()
        waitFor(hasContentDescription(AnimalsText.TYPE) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "White Cow"))
        // At 1 the minus does nothing.
        compose.onNodeWithTag(StardewStepperCard.MINUS_TAG, useUnmergedTree = true).performClick()
        assertEquals("How many: 1", label(countCard()))
        repeat(2) { compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true).performClick() }
        waitFor(hasTestTag(AnimalEditorMetric.COUNT_TAG) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "3"))
        assertEquals("How many: 3", label(countCard()))
        saveButton().performClick()
        waitForRoute("tab/Farm/animals/roster")
        waitFor(hasContentDescription("White Cow ×3, Barn"))
        val cows = entries().single()
        assertEquals(RosterEntry(cows.id, RosterEntry.Kind.ANIMAL, "white-cow", null, 3), cows)
    }

    /**
     * One model per visit: a form opened again after a save is a new form (an empty name, a save that writes), so two
     * adds store two entries. A model kept across visits would hold the first save's claim and its name.
     */
    @Test
    fun aFormOpenedAgainIsANewFormAndSavesAgain() {
        openTheRoster()
        addAnimal().performClick()
        waitFor(saveButton())
        nameField().performTextInput("Hen")
        saveButton().performClick()
        waitForRoute("tab/Farm/animals/roster")
        waitFor(hasContentDescription("Hen, White Chicken · Coop"))

        addAnimal().performClick()
        waitForRoute("tab/Farm/animals/edit/new")
        waitFor(saveButton())
        assertFalse("the last visit's name drew", exists(hasTestTag(AnimalEditorMetric.NAME_TAG) and hasText("Hen")))
        countCard().assertExists()
        nameField().performTextInput("Pip")
        saveButton().performClick()
        waitForRoute("tab/Farm/animals/roster")
        waitFor(hasContentDescription("Pip, White Chicken · Coop"))
        assertEquals(listOf("Hen", "Pip"), entries().map { it.name })
    }

    /** Two taps on "Add" in one turn store one entry and go back once: to My animals, not past it. */
    @Test
    fun aDoubleTapOnSaveStoresOneEntryAndGoesBackOnce() {
        openTheRoster()
        addAnimal().performClick()
        waitFor(saveButton())
        nameField().performTextInput("Hen")
        tapTwiceAtOnce(saveButton())
        waitForRoute("tab/Farm/animals/roster")
        waitGone(saveButton())
        waitFor(hasContentDescription("Hen, White Chicken · Coop"))
        compose.waitForIdle()
        assertEquals("a second Back ran", "tab/Farm/animals/roster", route())
        assertEquals(listOf("Hen"), entries().map { it.name })
    }

    /**
     * A12, A13: "Add" goes back in the same turn as the tap, before its write lands, and the write still lands. The
     * test holds the farm's roster lock (taken without blocking), so the save waits inside the store: the route is
     * already My animals and the form has left the composition; once the lock is free the entry is stored and nothing
     * more is popped. A save run on the form's own scope would be cancelled with it.
     */
    @Test
    fun aSaveGoesBackAtOnceAndItsWriteLandsAfter() {
        openTheRoster()
        addAnimal().performClick()
        waitFor(saveButton())
        nameField().performTextInput("Hen")
        val lock = AnimalRosterStore.lockFor(farmId)
        compose.waitUntil(TIMEOUT) { lock.tryLock() }
        try {
            saveButton().performClick()
            waitForRoute("tab/Farm/animals/roster")
            waitGone(saveButton())
            waitFor(addAnimal())
            assertEquals("the save landed before the lock was free", emptyList<RosterEntry>(), entries())
        } finally {
            lock.unlock()
        }
        waitFor(hasContentDescription("Hen, White Chicken · Coop"))
        compose.waitForIdle()
        assertEquals("the late save popped the roster", "tab/Farm/animals/roster", route())
        assertEquals(listOf("Hen"), entries().map { it.name })
    }

    /**
     * A12: a tap on "Add" after Back was pressed (in the same turn, so during the form's exit fade) does nothing: no
     * entry stored, no second Back past My animals.
     */
    @Test
    fun aSaveTappedAfterBackStoresNothing() {
        openTheRoster()
        addAnimal().performClick()
        waitFor(saveButton())
        nameField().performTextInput("Hen")
        val click = checkNotNull(saveButton().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.onBackPressed()
            click()
        }
        waitForRoute("tab/Farm/animals/roster")
        waitGone(saveButton())
        waitFor(addAnimal())
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            !AnimalRosterStore.lockFor(farmId).isLocked
        }
        assertEquals("a second Back ran", "tab/Farm/animals/roster", route())
        assertEquals("a save after Back stored", emptyList<RosterEntry>(), entries())
    }

    /**
     * B1 (review of #276): a save whose write is still running when the tab is switched. The test holds the farm's
     * roster lock, so "Add" waits inside the store while Explore is shown; the lock is freed and the write lands while
     * Farm is not drawn. Back on Farm the form is gone (My animals, with the row), and the roster holds one Hen: a form
     * left open there would be rebuilt with the saved name and a second "Add" would store a second Hen.
     */
    @Test
    fun aSaveSpanningATabSwitchLeavesTheFormAndStoresOneEntry() {
        openTheRoster()
        addAnimal().performClick()
        waitFor(saveButton())
        nameField().performTextInput("Hen")
        val lock = AnimalRosterStore.lockFor(farmId)
        compose.waitUntil(TIMEOUT) { lock.tryLock() }
        try {
            saveButton().performClick()
            tab(ShellTab.Explore).performClick()
            compose.waitUntil(TIMEOUT) { route()?.startsWith("tab/Explore") == true }
        } finally {
            lock.unlock()
        }
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            !lock.isLocked && entries().map { it.name } == listOf("Hen")
        }
        tab(ShellTab.Farm).performClick()
        waitFor(hasContentDescription("Hen, White Chicken · Coop"))
        assertEquals("the form stayed open", "tab/Farm/animals/roster", route())
        assertFalse(exists(saveButton()))
        assertEquals(listOf("Hen"), entries().map { it.name })
    }

    /**
     * B1 (review of #276), the configuration-change half: a save whose write is still running (the roster lock held)
     * when the activity's state is saved and restored. After the restore the form is gone (My animals, with the row)
     * and the roster holds one Hen: a form restored with the saved name would offer "Add" again.
     */
    @Test
    fun aSaveSpanningAConfigurationChangeLeavesTheFormAndStoresOneEntry() {
        val restoration = StateRestorationTester(compose)
        openTheRoster(restoration)
        addAnimal().performClick()
        waitFor(saveButton())
        nameField().performTextInput("Hen")
        val lock = AnimalRosterStore.lockFor(farmId)
        compose.waitUntil(TIMEOUT) { lock.tryLock() }
        try {
            saveButton().performClick()
            restoration.emulateSavedInstanceStateRestore()
            compose.waitForIdle()
        } finally {
            lock.unlock()
        }
        compose.waitUntil(TIMEOUT) {
            compose.waitForIdle()
            !lock.isLocked && entries().map { it.name } == listOf("Hen")
        }
        waitFor(hasContentDescription("Hen, White Chicken · Coop"))
        assertEquals("the form stayed open", "tab/Farm/animals/roster", route())
        assertFalse(exists(saveButton()))
        assertEquals(listOf("Hen"), entries().map { it.name })
    }

    /**
     * The form opens with the stored count as it is (iOS `init` does not clamp; a save file can hold more than the
     * stepper's 99): "How many: 150". Only a step clamps it, into 1…99.
     */
    @Test
    fun aStoredCountPastTheRangeOpensAsStoredAndAStepClampsIt() {
        val flock = add("white-chicken", count = 150)
        openThePageOf(flock)
        heading("White Chicken ×150").assertExists()
        editRow().performClick()
        waitForRoute("tab/Farm/animals/edit/${flock.id}")
        waitFor(countCard())
        assertEquals("How many: 150", label(countCard()))
        assertEquals("150", state(countCard()))
        compose.onNodeWithTag(StardewStepperCard.MINUS_TAG, useUnmergedTree = true).performClick()
        waitFor(hasTestTag(AnimalEditorMetric.COUNT_TAG) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "99"))
    }

    /** LANES rule 6: until the form's model is there (the book loading), only the bar draws; then the form. */
    @Test
    fun whileTheBookLoadsOnlyTheFormsBarDraws() {
        val book = timed { AnimalsBook.load(guideData) }
        val loaded = timed { AnimalEditorModel.load(farmStore, book, entryId = null) }
        var model by mutableStateOf<AnimalEditorModel?>(null)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                AnimalEditorForm("Add animal", "Test Farm", model, onName = {}, onType = {}, onCount = {}, onSave = {})
            }
        }
        compose.waitForIdle()
        bar("Add animal, Test Farm").assertExists()
        assertFalse(exists(saveButton()))
        assertFalse(exists(nameField()))
        assertFalse(exists(compose.onNodeWithTag(AnimalEditorMetric.TYPE_TAG)))
        model = loaded
        waitFor(saveButton())
        nameField().assertExists()
        countCard().assertExists()
    }

    /**
     * The form's type, count and name are `rememberSaveable`: each survives a configuration change and is handed back
     * to the model loaded again (the form draws the model's values).
     */
    @Test
    fun theFormSurvivesAConfigurationChange() {
        val deps = aloneDeps()
        val environment = environment()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    AnimalEditorScreen(deps, ShellTab.Farm, entryId = null)
                }
            }
        }
        waitFor(saveButton())
        typeControl().performClick()
        compose.onNode(hasText("White Cow") and hasClickAction()).performScrollTo().performClick()
        repeat(3) { compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true).performClick() }
        waitFor(hasTestTag(AnimalEditorMetric.COUNT_TAG) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "4"))

        restoration.emulateSavedInstanceStateRestore()

        waitFor(hasContentDescription(AnimalsText.TYPE) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "White Cow"))
        waitFor(hasTestTag(AnimalEditorMetric.COUNT_TAG) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "4"))
        nameField().performTextInput("Daisy")

        restoration.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(AnimalEditorMetric.NAME_TAG) and hasText("Daisy"))
        // The drawn values are the model's own flows: the model loaded again holds the name and the type.
        assertEquals("White Cow", state(typeControl()))
        assertFalse("a named entry still asks how many", exists(countCard()))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val EGG = "(O)176"
        const val LARGE_EGG = "(O)174"
        const val UNKNOWN = "no-such-animal"
        const val MISSING = "00000000-0000-4000-8000-00000000DEAD"
        const val NORMAL_PLAIN = "Normal: raw 50g · Mayonnaise 190g (Mayonnaise Machine, 3 hours)"
        const val NORMAL_ARTISAN = "Normal: raw 50g · Mayonnaise 266g (Mayonnaise Machine, 3 hours)"
    }
}
