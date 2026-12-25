package com.pickledgames.stardewvalleyguide.ui.animals

import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.animals.AnimalChore
import com.pickledgames.stardewvalleyguide.animals.AnimalChoresModel
import com.pickledgames.stardewvalleyguide.animals.AnimalChoresState
import com.pickledgames.stardewvalleyguide.animals.AnimalChoresText
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterModel
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterRow
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterSection
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterState
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterStore
import com.pickledgames.stardewvalleyguide.animals.AnimalsBook
import com.pickledgames.stardewvalleyguide.animals.AnimalsDomains
import com.pickledgames.stardewvalleyguide.animals.AnimalsKeys
import com.pickledgames.stardewvalleyguide.animals.AnimalsText
import com.pickledgames.stardewvalleyguide.animals.RosterEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-467: today's chores ([AnimalChoresScreen]) and My animals ([AnimalRosterScreen]) over the bundled animal tables
 * and an in-memory Room. It ports iOS `AnimalsScreenTests` (`testTheRootIsTitledAnimalsAndPushesTheRosterTheDetailAndTheForm`,
 * its root and roster half; `testTheRenderedRootComposesItsPartsAndTheyAct`;
 * `testTheRenderedRosterComposesItsPartsAndItsRowsAct`) and `AnimalsWiringTests` (`testTheAnimalsHubRowOpensTodaysChores`;
 * `testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot`, its chores, roster and kept-inside half: Artisan is the
 * page's, ASV-468) at `034ccf35`. Routes are asserted with [ShellNavigator.currentRoute]. iOS's ad hook counts
 * check-offs; Android has none, so "a check-off" is asserted as the slot written (a completion flag).
 *
 * The screens follow the store asynchronously: each check waits for the state it then asserts, never a delay. Every
 * `runBlocking` is under [withTimeout].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class AnimalsScreenTest {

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
        context.getSharedPreferences("animals-screen-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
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
        // Summer: the animals graze, so no Feed until "Animals kept inside".
        timed { farmStore.updateContext(farmId) { it.copy(day = 5, season = Season.SUMMER, year = 1) } }
    }

    /**
     * The chores' and the roster's writes take `AnimalRosterStore.lockFor` (process-wide, held across Room hops): wait,
     * bounded, before the database closes. Polled through [compose]'s clock, never a blocking `withLock` on the main thread.
     */
    @After
    fun waitForTheLock() {
        compose.waitUntil(TIMEOUT) { !AnimalRosterStore.lockFor(farmId).isLocked }
    }

    // Hosts

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /**
     * A write from the test that takes the farm's animals lock. The test thread is the main thread, where the screens'
     * own edits resume: blocking it while one of them still holds the lock would never end, so the lock is waited for
     * first (polled, bounded), and nothing else can take it while the test thread is blocked.
     */
    private fun <T> edit(block: suspend () -> T): T {
        compose.waitUntil(TIMEOUT) { !AnimalRosterStore.lockFor(farmId).isLocked }
        return timed(block)
    }

    private fun showShell() {
        val environment = ShellEnvironment(guideData, farmStore, composer, farmName = MutableStateFlow("Test Farm"))
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun waitForRoute(expected: String) {
        compose.waitUntil(TIMEOUT) { route() == expected }
    }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    /** The shell on the Farm tab with the hub's "Animals" row tapped: today's chores, loaded. */
    private fun openTheRoot() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.onNode(
            hasContentDescription(AnimalChoresMetric.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        waitFor(myAnimals())
    }

    /** [openTheRoot], then the "My animals" row tapped: the roster, loaded. */
    private fun openTheRoster() {
        openTheRoot()
        myAnimals().performClick()
        waitFor(addAnimal())
    }

    private fun waitFor(node: SemanticsNodeInteraction) {
        compose.waitUntil(TIMEOUT) { exists(node) }
    }

    private fun waitGone(node: SemanticsNodeInteraction) {
        compose.waitUntil(TIMEOUT) { !exists(node) }
    }

    private fun exists(node: SemanticsNodeInteraction): Boolean = runCatching { node.fetchSemanticsNode() }.isSuccess

    private fun myAnimals() = compose.onNodeWithTag(AnimalChoresMetric.ROSTER_TAG)
    private fun addAnimal() = compose.onNodeWithTag(AnimalRosterMetric.ADD_TAG)
    private fun chore(id: String) = compose.onNodeWithTag(AnimalChoresMetric.choreTag(id))
    private fun entryRow(entry: RosterEntry) = compose.onNodeWithTag(AnimalRosterMetric.entryTag(entry.id))
    private fun choresField() = compose.onNode(hasSetTextAction() and hasContentDescription(AnimalChoresText.PLACEHOLDER))
    private fun rosterField() = compose.onNode(hasSetTextAction() and hasContentDescription(AnimalsText.ROSTER_PLACEHOLDER))
    private fun plank(title: String) = compose.onNode(isHeading() and hasContentDescription(title))
    private fun emptyRow(state: ListEmptyState) = compose.onNode(hasText(state.message) and hasClickAction())

    /** Waits for the card's count to read [text]. */
    private fun waitLeft(text: String) {
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(AnimalChoresMetric.LEFT_TAG) and hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun top(node: SemanticsNodeInteraction): Float = node.fetchSemanticsNode().boundsInRoot.top

    private fun actionLabels(node: SemanticsNodeInteraction): List<String> =
        node.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun label(node: SemanticsNodeInteraction): String =
        node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    /** Waits until [node]'s label reads [expected] (the node alone may still carry an earlier label). */
    private fun waitForLabel(node: SemanticsNodeInteraction, expected: String) {
        compose.waitUntil(TIMEOUT) { runCatching { label(node) }.getOrNull() == expected }
    }

    private fun height(node: SemanticsNodeInteraction): Int = node.fetchSemanticsNode().size.height

    private val minimum: Float get() = with(compose.density) { 44.dp.toPx() }

    private fun customAction(node: SemanticsNodeInteraction, label: String) {
        val action = node.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
        compose.runOnUiThread { action.action() }
        compose.waitForIdle()
    }

    /** Adds an entry straight to the store, as the form does (iOS `AnimalsTestBed.add`). */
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

    private fun completed(choreId: String): Boolean =
        timed { farmStore.slots(farmId, AnimalsDomains.ANIMAL_CHORES, choreId).completed }

    private fun waitCompleted(choreId: String, expected: Boolean) {
        compose.waitUntil(TIMEOUT) { completed(choreId) == expected }
    }

    private fun keptInside(): String? =
        timed { farmStore.slots(farmId, AnimalsDomains.ANIMALS, AnimalsKeys.KEPT_INSIDE).textValue }

    /** Every completion flag of the farm, as `domain/id`. */
    private fun completions(): List<String> =
        timed { db.getTrackerProgressDao().allRows(farmId) }.filter { it.completed }.map { "${it.domain}/${it.entityId}" }.sorted()

    /** The Animals group's holder on the Farm tab (the root put it there). */
    private fun heldInTheGroup(): AnimalsSourceHolder =
        heldIn(compose.runOnIdle { nav.getBackStackEntry(AnimalsRoutes.group(ShellTab.Farm)) })

    /** The holder already in [owner]'s store; never creates one (the screens put it there). */
    private fun heldIn(owner: ViewModelStoreOwner): AnimalsSourceHolder = compose.runOnIdle {
        val factory = viewModelFactory { initializer<AnimalsSourceHolder> { error("no shared source") } }
        ViewModelProvider.create(owner, factory)[AnimalsSourceHolder.KEY, AnimalsSourceHolder::class]
    }

    /** The group's loaded source: the screens are drawn, so it is there. */
    private fun source(holder: AnimalsSourceHolder = heldInTheGroup()): AnimalsSource {
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { holder.source.value } != null }
        return checkNotNull(compose.runOnIdle { holder.source.value })
    }

    private fun <T> onUi(block: () -> T): T = compose.runOnIdle(block)

    // iOS AnimalsWiringTests, AnimalsScreenTests

    /**
     * iOS `testTheAnimalsHubRowOpensTodaysChores`: the Farm hub's "Animals" row opens today's chores on the Farm tab, its
     * bar "Animals" with the farm line, no Report button.
     */
    @Test
    fun theAnimalsHubRowOpensTodaysChores() {
        openTheRoot()
        assertEquals("tab/Farm/animals", route())
        compose.onNodeWithContentDescription("Animals, Test Farm").assertExists()
        choresField().assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())
        tab(ShellTab.Farm).assertIsSelected()
    }

    /**
     * iOS `testTheRootIsTitledAnimalsAndPushesTheRosterTheDetailAndTheForm`, its root and roster half: the root is
     * "Animals"; "My animals" pushes the roster, titled "My animals"; "Add animal" pushes the form's route and a row its
     * entry's. The form and the entry page are built (ASV-468); this test asserts their routes only.
     */
    @Test
    fun theRootIsTitledAnimalsAndPushesTheRosterTheEntryAndTheForm() {
        val hen = add("white-chicken", name = "Clucky")
        openTheRoot()
        compose.onNodeWithContentDescription("Animals, Test Farm").assertExists()
        val source = source()
        onUi { source.chores.openMyAnimals() }
        waitForRoute("tab/Farm/animals/roster")
        waitFor(entryRow(hen))
        compose.onNodeWithContentDescription("My animals, Test Farm").assertExists()
        val model = source.roster
        onUi { model.openAdd() }
        waitForRoute("tab/Farm/animals/edit/new")
        back()
        waitFor(entryRow(hen))
        onUi { model.open(hen.id) }
        waitForRoute("tab/Farm/animals/entry/${hen.id}")
    }

    /**
     * iOS `testTheRenderedRootComposesItsPartsAndTheyAct`, with a seeded Hen in Summer: the field "Search chores", "2
     * chores left today", "My animals" (it pushes the roster), the Coop plank, "Pet Hen" ("Mark done"; its tap ticks it)
     * and "Collect Egg from Hen"; ticking both reads "All chores done today"; "Mark all petted" ticks every pet; "Animals
     * kept inside" stores `on` and adds "Feed Hen".
     */
    @Test
    fun theRenderedRootComposesItsPartsAndTheyAct() {
        val hen = add("white-chicken", name = "Hen")
        val pet = AnimalChore.Pet.id(hen.id)
        val collect = AnimalChore.Collect(EGG).id(hen.id)
        val feed = AnimalChore.Feed.id(hen.id)
        openTheRoot()
        choresField().assertExists()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).assertExists()
        waitLeft("2 chores left today")
        assertEquals("My animals, 1 animal", label(myAnimals()))
        myAnimals().performClick()
        waitForRoute("tab/Farm/animals/roster")
        back()
        waitFor(chore(pet))

        plank("Coop").assertExists()
        assertEquals("Pet Hen, White Chicken", label(chore(pet)))
        assertEquals("Collect Egg from Hen, White Chicken", label(chore(collect)))
        assertFalse("Feed in Summer", exists(chore(feed)))
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actionLabels(chore(pet)))
        chore(pet).performClick()
        waitCompleted(pet, true)
        waitLeft("1 chore left today")
        compose.waitUntil(TIMEOUT) { runCatching { chore(pet).assertIsSelected() }.isSuccess }
        assertEquals(listOf(StardewComponentStrings.MARK_NOT_DONE), actionLabels(chore(pet)))
        customAction(chore(collect), StardewComponentStrings.MARK_DONE)
        waitCompleted(collect, true)
        waitLeft("All chores done today")

        // "Mark all petted": the Hen's pet unticked again, and a Cat added.
        chore(pet).performClick()
        waitCompleted(pet, false)
        val cat = add("cat", kind = RosterEntry.Kind.PET)
        val catPet = AnimalChore.Pet.id(cat.id)
        waitFor(chore(catPet))
        waitLeft("2 chores left today")
        assertEquals("My animals, 2 animals", label(myAnimals()))
        plank("Pets").assertExists()
        compose.onNodeWithTag(AnimalChoresMetric.MARK_ALL_TAG).performClick()
        waitCompleted(pet, true)
        waitCompleted(catPet, true)
        waitLeft("All chores done today")

        assertNull(keptInside())
        compose.onNodeWithTag(AnimalChoresMetric.KEPT_INSIDE_TAG).performClick()
        compose.waitUntil(TIMEOUT) { keptInside() == AnimalsKeys.ON }
        waitFor(chore(feed))
        assertEquals("Feed Hen, White Chicken", label(chore(feed)))
        assertFalse("a pet is never fed", exists(chore(AnimalChore.Feed.id(cat.id))))
        waitLeft("1 chore left today")
        // The switch hands over its new value: off again clears the text.
        compose.onNodeWithTag(AnimalChoresMetric.KEPT_INSIDE_TAG).performClick()
        compose.waitUntil(TIMEOUT) { keptInside() == null }
        waitGone(chore(feed))
    }

    /**
     * iOS `testTheRenderedRosterComposesItsPartsAndItsRowsAct`: the field "Search animals", "Add animal" (it pushes the
     * form's route), the Barn plank, Daisy's row (its tap pushes `animals/entry/<id>`; its one custom action "Remove
     * animal"). "Remove animal" removes the row with no confirmation, from the long-press menu and as the custom action,
     * and writes no completion flag. The sheet offers the sort alone.
     */
    @Test
    fun theRenderedRosterComposesItsPartsAndItsRowsAct() {
        val cow = add("white-cow", name = "Daisy")
        val hen = add("white-chicken", name = "Clucky")
        openTheRoster()
        assertEquals("tab/Farm/animals/roster", route())
        compose.onNodeWithContentDescription("My animals, Test Farm").assertExists()
        rosterField().assertExists()
        waitFor(entryRow(cow))
        addAnimal().performClick()
        waitForRoute("tab/Farm/animals/edit/new")
        back()
        waitForLabel(entryRow(cow), "Daisy, White Cow · Barn")

        plank("Barn").assertExists()
        plank("Coop").assertExists()
        assertEquals("Daisy, White Cow · Barn", label(entryRow(cow)))
        assertEquals(listOf(AnimalsText.REMOVE_ANIMAL), actionLabels(entryRow(cow)))
        entryRow(cow).performClick()
        waitForRoute("tab/Farm/animals/entry/${cow.id}")
        back()
        waitFor(entryRow(cow))

        // The long-press menu: one item, which removes the entry at once.
        compose.onNodeWithText(AnimalsText.REMOVE_ANIMAL).assertDoesNotExist()
        entryRow(cow).performTouchInput { longClick() }
        waitFor(compose.onNodeWithText(AnimalsText.REMOVE_ANIMAL))
        assertEquals("a long press is not a tap", "tab/Farm/animals/roster", route())
        compose.onNodeWithText(AnimalsText.REMOVE_ANIMAL).performClick()
        waitGone(entryRow(cow))
        compose.waitUntil(TIMEOUT) { entries() == listOf(hen) }
        assertEquals(listOf(hen), entries())
        compose.onNodeWithText(AnimalsText.REMOVE_ANIMAL).assertDoesNotExist()
        waitGone(plank("Barn"))

        // TalkBack's custom action.
        customAction(entryRow(hen), AnimalsText.REMOVE_ANIMAL)
        waitGone(entryRow(hen))
        compose.waitUntil(TIMEOUT) { entries().isEmpty() }
        assertEquals(emptyList<RosterEntry>(), entries())
        waitFor(compose.onNodeWithTag(AnimalRosterMetric.NONE_TAG))
        assertEquals(AnimalsText.ROSTER_NONE_YET, label(compose.onNodeWithTag(AnimalRosterMetric.NONE_TAG)))
        assertEquals("removing an animal is no check-off", emptyList<String>(), completions())

        // The sheet: the sort alone, nothing here being completed.
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        waitFor(compose.onNodeWithTag(StardewFilterSheetMetric.TEST_TAG))
        compose.onNodeWithText(ListDisplayOptionsMenu.SORT_TITLE).assertExists()
        compose.onNodeWithText(ListDisplayOptionsMenu.COMPLETED_TITLE).assertDoesNotExist()
        compose.onNodeWithText(ListDisplayOptionsMenu.SHOW_COMPLETED_TITLE).assertDoesNotExist()
    }

    /**
     * iOS `testAChoreIsACheckOffAndTheRosterKeptInsideAndArtisanAreNot`, through the screens' own models: adding,
     * renaming and removing an animal and "Kept inside" write texts, never a completion flag; a chore's box (Pet, then
     * Collect) is one. Removing an animal whose chores are ticked writes none and leaves them.
     */
    /** ASV-689 (BACKLOG 15.28): the roster row's tap is the screen's own, so it drops a swipe too. */
    @Test
    fun aSwipeOnARosterRow_opensNothing_andTheNextTapDoes() {
        val hen = add("white-chicken", name = "Hen")
        openTheRoster()
        waitFor(entryRow(hen))

        entryRow(hen).performTouchInput {
            down(center)
            moveBy(Offset(width * 0.25f, 0f))
            up()
        }
        compose.waitForIdle()
        assertEquals("tab/Farm/animals/roster", route())

        entryRow(hen).performTouchInput { click() }
        waitForRoute("tab/Farm/animals/entry/${hen.id}")
    }

    @Test
    fun aChoreIsACompletionAndKeptInsideIsNot() {
        openTheRoster()
        val source = source()
        val hen = checkNotNull(edit { source.roster.add(RosterEntry.Kind.ANIMAL, "white-chicken", "Clucky", 1) })
        edit { source.roster.update(hen.id, "Henrietta", 1) }
        edit { source.chores.setKeptInside(true) }
        assertEquals("an edit wrote a completion flag", emptyList<String>(), completions())
        assertNotNull(timed { farmStore.slots(farmId, AnimalsDomains.ANIMAL_ROSTER, hen.id).textValue })
        assertEquals(listOf("Henrietta"), entries().map { it.name })
        assertEquals(AnimalsKeys.ON, keptInside())
        waitForLabel(entryRow(hen), "Henrietta, White Chicken · Coop")
        assertEquals("Henrietta, White Chicken · Coop", label(entryRow(hen)))

        val pet = AnimalChore.Pet.id(hen.id)
        val collect = AnimalChore.Collect(EGG).id(hen.id)
        assertEquals(true, edit { source.chores.toggle(pet) })
        assertEquals("${hen.id}.pet", pet)
        assertEquals(listOf("animalChores/$pet"), completions())
        assertEquals(true, edit { source.chores.toggle(collect) })
        assertEquals(listOf("animalChores/$collect", "animalChores/$pet").sorted(), completions())
        assertNull("a chore that is not today's wrote something", edit { source.chores.toggle("${hen.id}.nope") })

        val before = completions()
        customAction(entryRow(hen), AnimalsText.REMOVE_ANIMAL)
        waitGone(entryRow(hen))
        compose.waitUntil(TIMEOUT) { entries().isEmpty() }
        assertEquals("removing an animal changed a completion flag", before, completions())
        assertNull(timed { farmStore.slots(farmId, AnimalsDomains.ANIMAL_ROSTER, hen.id).textValue })
    }

    // The lists (A13, LANES rule 6, iOS draw order)

    /**
     * A13 (ASV-332): Back from My animals keeps the chores list's search and its scroll. Thirty hens, the search "Pet"
     * (thirty rows), scrolled to the last; after My animals and Back the last row is still on screen and the field
     * still reads "Pet".
     */
    @Test
    fun backFromMyAnimalsKeepsTheChoresSearchAndScroll() {
        val hens = (1..30).map { add("white-chicken", name = "Hen %02d".format(it)) }
        val last = AnimalChore.Pet.id(hens.last().id)
        openTheRoot()
        val model = source().chores
        waitFor(chore(AnimalChore.Pet.id(hens.first().id)))
        choresField().performTextInput("Pet")
        compose.waitUntil(TIMEOUT) { onUi { model.state.value }.let { it.search == "Pet" && it.rows.size == 30 } }
        assertEquals(30, onUi { model.state.value.rows.size })
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(AnimalChoresMetric.choreTag(last))) }.isSuccess
        }
        chore(last).assertIsDisplayed()
        assertFalse("the list did not scroll", exists(myAnimals()))

        push(AnimalsRoutes.roster(ShellTab.Farm))
        waitForRoute("tab/Farm/animals/roster")
        waitFor(addAnimal())
        back()
        waitForRoute("tab/Farm/animals")
        waitFor(chore(last))
        chore(last).assertIsDisplayed()
        assertFalse("the list went back to its top", exists(myAnimals()))
        // The field is the list's first item, scrolled away with the header: scroll back up to read it.
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
        choresField().assertTextContains("Pet")
        assertSame(model, source().chores)
        assertEquals("Pet", onUi { model.search.value })
    }

    /**
     * iOS `AnimalsViews.swift:113-134`: "Add animal" is the roster's first row, during a search too; then the message
     * row when the farm has no animal; then the sections. A search with no match draws the empty row alone, whose tap
     * clears the field.
     */
    @Test
    fun addAnimalComesFirstThenTheMessageThenTheSections() {
        openTheRoster()
        waitFor(compose.onNodeWithTag(AnimalRosterMetric.NONE_TAG))
        assertTrue(top(addAnimal()) < top(compose.onNodeWithTag(AnimalRosterMetric.NONE_TAG)))

        val cow = add("white-cow", name = "Daisy")
        val hen = add("white-chicken", name = "Clucky")
        waitFor(entryRow(cow))
        // Two separate writes: the hen's row can still be missing when the cow's shows (`AssertionError` in `top`'s
        // `fetchSemanticsNode`, CI run 48700703564 on #335), so wait for both rows before reading their positions.
        waitFor(entryRow(hen))
        waitGone(compose.onNodeWithTag(AnimalRosterMetric.NONE_TAG))
        assertTrue(top(addAnimal()) < top(plank("Coop")))
        assertTrue(top(plank("Coop")) < top(entryRow(hen)))
        assertTrue(top(entryRow(hen)) < top(plank("Barn")))
        assertTrue(top(plank("Barn")) < top(entryRow(cow)))

        rosterField().performTextInput("dai")
        waitGone(entryRow(hen))
        waitFor(entryRow(cow))
        assertTrue("Add animal left during a search", exists(addAnimal()))
        assertTrue(top(addAnimal()) < top(plank("Barn")))
        assertFalse(exists(compose.onNodeWithTag(AnimalRosterMetric.NONE_TAG)))

        rosterField().performTextInput("zzz")
        waitFor(emptyRow(ListEmptyState.NoMatches))
        assertFalse("the empty state replaces every row, as iOS", exists(addAnimal()))
        emptyRow(ListEmptyState.NoMatches).performClick()
        waitFor(entryRow(hen))
        waitFor(entryRow(cow))
        compose.onNode(hasSetTextAction() and hasText("daizzz")).assertDoesNotExist()
        val model = source().roster
        compose.waitUntil(TIMEOUT) { onUi { model.search.value } == "" }
        assertEquals("", onUi { model.search.value })
    }

    /**
     * The chores' order (iOS `AnimalsViews.swift:49-80`): "My animals", then the message row alone on a farm with no
     * animal (no card, no switch); with one, the card, the switch, then the planks. Every chore done and hidden draws
     * "all done", whose tap shows them again.
     */
    @Test
    fun theChoresDrawInOrderAndTheirEmptyRowShowsTheCompleted() {
        openTheRoot()
        waitFor(compose.onNodeWithTag(AnimalChoresMetric.NONE_TAG))
        assertEquals("My animals, 0 animals", label(myAnimals()))
        assertEquals(AnimalChoresText.NONE_YET, label(compose.onNodeWithTag(AnimalChoresMetric.NONE_TAG)))
        assertFalse(exists(compose.onNodeWithTag(AnimalChoresMetric.LEFT_TAG)))
        assertFalse(exists(compose.onNodeWithTag(AnimalChoresMetric.KEPT_INSIDE_TAG)))

        val cat = add("cat", kind = RosterEntry.Kind.PET)
        val pet = AnimalChore.Pet.id(cat.id)
        waitFor(chore(pet))
        waitGone(compose.onNodeWithTag(AnimalChoresMetric.NONE_TAG))
        val order = listOf(
            myAnimals(),
            compose.onNodeWithTag(AnimalChoresMetric.LEFT_TAG),
            compose.onNodeWithTag(AnimalChoresMetric.MARK_ALL_TAG),
            compose.onNodeWithTag(AnimalChoresMetric.KEPT_INSIDE_TAG),
            plank("Pets"),
            chore(pet),
        ).map(::top)
        assertEquals(order.sorted(), order)
        assertEquals(order.distinct(), order)
        assertEquals("Pet Cat", label(chore(pet)))

        val model = source().chores
        onUi { model.menu.update { it.copy(showCompleted = false) } }
        chore(pet).performClick()
        waitCompleted(pet, true)
        waitFor(emptyRow(ListEmptyState.AllDone))
        assertFalse(exists(myAnimals()))
        emptyRow(ListEmptyState.AllDone).performClick()
        waitFor(chore(pet))
        assertTrue(onUi { model.menu.options.value.showCompleted })
        assertTrue("showing the completed toggled the chore", completed(pet))
    }

    /**
     * The chores' "Nothing matches" state (`AnimalChoresScreen`'s `NoMatches` → `search = ""`): a search that matches no
     * chore draws the shared empty row in place of every row; its tap clears the field, and the chores come back.
     */
    @Test
    fun theChoresNothingMatchesRow_clearsTheSearchOnTap() {
        val hen = add("white-chicken", name = "Hen")
        val pet = AnimalChore.Pet.id(hen.id)
        openTheRoot()
        waitFor(chore(pet))
        val model = source().chores
        choresField().performTextInput("zzz")
        waitFor(emptyRow(ListEmptyState.NoMatches))
        compose.waitUntil(TIMEOUT) { !exists(chore(pet)) && onUi { model.search.value } == "zzz" }
        assertFalse("a chore drew beside the empty row", exists(chore(pet)))
        assertEquals("zzz", onUi { model.search.value })

        emptyRow(ListEmptyState.NoMatches).performClick()
        compose.waitUntil(TIMEOUT) {
            exists(chore(pet)) && onUi { model.search.value } == "" && !exists(emptyRow(ListEmptyState.NoMatches))
        }
        assertTrue("the chores did not come back", exists(chore(pet)))
        assertEquals("", onUi { model.search.value })
        assertFalse(exists(emptyRow(ListEmptyState.NoMatches)))
        compose.onNode(hasSetTextAction() and hasText("zzz")).assertDoesNotExist()
    }

    /**
     * 44 dp targets (the `minimum` / `height` check of `AnimalPageScreenTest`): the chores' "My animals" row, a chore
     * row, "Mark all petted" (iOS `AnimalsScreenTests`, `testTheRenderedRootComposesItsPartsAndTheyAct`), a My animals
     * entry row, and every row (pill) of the chores' "Sort & filter" sheet. Every row under 44 dp is named in one
     * failure.
     */
    @Test
    fun theRowsAndTheChoresSheet_areAtLeast44DpTall() {
        val hen = add("white-chicken", name = "Hen")
        val pet = AnimalChore.Pet.id(hen.id)
        val under = mutableListOf<String>()
        fun check(name: String, node: SemanticsNodeInteraction) {
            if (height(node) < minimum) under += name
        }
        openTheRoot()
        waitFor(chore(pet))
        check("My animals", myAnimals())
        check("the chore row", chore(pet))
        check("Mark all petted", compose.onNodeWithTag(AnimalChoresMetric.MARK_ALL_TAG))

        myAnimals().performClick()
        waitForRoute("tab/Farm/animals/roster")
        waitFor(entryRow(hen))
        check("the entry row", entryRow(hen))
        back()
        waitForRoute("tab/Farm/animals")
        waitFor(chore(pet))

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        waitFor(compose.onNodeWithTag(StardewFilterSheetMetric.TEST_TAG))
        val sheetRows = hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))
        val pills = compose.onAllNodes(sheetRows).fetchSemanticsNodes()
        assertTrue("the sheet drew no row", pills.isNotEmpty())
        pills.forEach { node ->
            val name = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
            if (node.size.height < minimum) under += "the sheet's \"$name\""
        }
        assertEquals("rows under 44 dp", emptyList<String>(), under)
    }

    /**
     * LANES rule 6: until the farm is read once, each list draws its bar and header alone (the field), never a row, the
     * count or "0 animals"; once loaded, all of them.
     */
    @Test
    fun whileItLoadsOnlyTheHeaderDraws() {
        val hen = add("white-chicken", name = "Hen")
        val book = timed { AnimalsBook.load(guideData) }
        val scope = room.scope(Dispatchers.Default)
        val chores = AnimalChoresModel(farmStore, book, listOptions, scope)
        val rosterModel = AnimalRosterModel(farmStore, book, listOptions, scope)
        var choresState by mutableStateOf(AnimalChoresState())
        var rosterState by mutableStateOf(AnimalRosterState())
        var showsRoster by mutableStateOf(false)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                if (showsRoster) {
                    AnimalRoster(rosterState, rosterModel.menu, "Test Farm", onSearch = {}, onAdd = {}, onOpen = {}, onRemove = {})
                } else {
                    AnimalChores(
                        choresState, chores.menu, "Test Farm", coop = null, onSearch = {}, onResolve = {}, onOpenRoster = {},
                        onToggle = {}, onMarkAllPetted = {}, onKeptInside = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        choresField().assertExists()
        compose.onNodeWithContentDescription("Animals, Test Farm").assertExists()
        assertFalse("My animals drew while loading", exists(myAnimals()))
        assertFalse("the count drew while loading", exists(compose.onNodeWithTag(AnimalChoresMetric.LEFT_TAG)))
        assertFalse(exists(compose.onNodeWithTag(AnimalChoresMetric.NONE_TAG)))
        assertTrue(compose.onAllNodes(hasContentDescription("animals", substring = true)).fetchSemanticsNodes().isEmpty())
        compose.waitUntil(TIMEOUT) { chores.state.value.let { it.isLoaded && it.rows.size == 2 } }
        choresState = chores.state.value
        waitFor(chore(AnimalChore.Pet.id(hen.id)))
        waitLeft("2 chores left today")
        assertEquals("My animals, 1 animal", label(myAnimals()))

        showsRoster = true
        compose.waitForIdle()
        rosterField().assertExists()
        compose.onNodeWithContentDescription("My animals, Test Farm").assertExists()
        assertFalse("Add animal drew while loading", exists(addAnimal()))
        assertFalse("the message drew while loading", exists(compose.onNodeWithTag(AnimalRosterMetric.NONE_TAG)))
        compose.waitUntil(TIMEOUT) { rosterModel.state.value.let { it.isLoaded && it.rows.size == 1 } }
        rosterState = rosterModel.state.value
        waitFor(entryRow(hen))
        addAnimal().assertExists()
    }

    /**
     * The group's model outlives a roster entry: after "dai", Back and My animals again shows every animal and an empty
     * field, on the same model.
     */
    @Test
    fun aRosterOpenedAgainStartsWithAnEmptySearch() {
        val cow = add("white-cow", name = "Daisy")
        val hen = add("white-chicken", name = "Clucky")
        openTheRoster()
        val model = source().roster
        waitFor(entryRow(hen))
        rosterField().performTextInput("dai")
        waitGone(entryRow(hen))
        assertEquals("dai", onUi { model.search.value })
        back()
        waitFor(myAnimals())
        myAnimals().performClick()
        waitFor(entryRow(hen))
        waitFor(entryRow(cow))
        compose.onNode(hasSetTextAction() and hasText("dai")).assertDoesNotExist()
        assertSame(model, source().roster)
        assertEquals("", onUi { model.search.value })
    }

    /**
     * The group's model outlives a roster entry, so a roster opened again can find it still holding an earlier visit's
     * search. Drawn with such a stale state ("dai": Daisy) and an empty field, the roster draws its header alone, never
     * that row nor "Add animal"; once the state carries the field's search, the rows draw, and then stay while the
     * model catches up with a keystroke (here never: `onSearch = {}`), so typing never blanks the list.
     */
    @Test
    fun aRosterOpenedAgainNeverDrawsTheLastSearchsRows() {
        val daisy = AnimalRosterRow("daisy", "Daisy", "White Cow · Barn")
        val clucky = AnimalRosterRow("clucky", "Clucky", "White Chicken · Coop")
        val stale = AnimalRosterState(
            isLoaded = true, farmId = farmId, sections = listOf(AnimalRosterSection("barn", "Barn", listOf(daisy))), search = "dai",
        )
        val fresh = AnimalRosterState(
            isLoaded = true,
            farmId = farmId,
            sections = listOf(AnimalRosterSection("coop", "Coop", listOf(clucky)), AnimalRosterSection("barn", "Barn", listOf(daisy))),
        )
        var state by mutableStateOf(stale)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                AnimalRoster(state, menu = null, farmName = "Test Farm", onSearch = {}, onAdd = {}, onOpen = {}, onRemove = {})
            }
        }
        compose.waitForIdle()
        rosterField().assertExists()
        assertFalse("the stale search's row drew", exists(compose.onNodeWithTag(AnimalRosterMetric.entryTag(daisy.id))))
        assertFalse("Add animal drew over a stale state", exists(addAnimal()))

        state = fresh
        waitFor(compose.onNodeWithTag(AnimalRosterMetric.entryTag(clucky.id)))
        compose.onNodeWithTag(AnimalRosterMetric.entryTag(daisy.id)).assertExists()
        addAnimal().assertExists()

        rosterField().performTextInput("c")
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("c")).assertExists()
        compose.onNodeWithTag(AnimalRosterMetric.entryTag(clucky.id)).assertExists()
        compose.onNodeWithTag(AnimalRosterMetric.entryTag(daisy.id)).assertExists()
    }

    // Holder and openers (A14, A18)

    /**
     * A14: in the shell the group's entry holds the one holder; the chores and My animals read its two models, built
     * once: pop and return (My animals, Back, My animals again) finds the same holder and the same models, which carry
     * the drawn screen's openers.
     */
    @Test
    fun theGroupsSourceLivesInTheGroupsEntryAndPopAndReturnKeepsItsModels() {
        add("white-cow", name = "Daisy")
        openTheRoot()
        val entry = compose.runOnIdle { nav.getBackStackEntry(AnimalsRoutes.group(ShellTab.Farm)) }
        val held = heldIn(entry)
        val first = source(held)
        compose.waitUntil(TIMEOUT) { onUi { first.chores.openRoster != null } }
        repeat(2) {
            myAnimals().performClick()
            waitFor(addAnimal())
            assertEquals("tab/Farm/animals/roster", route())
            assertSame(entry, compose.runOnIdle { nav.getBackStackEntry(AnimalsRoutes.group(ShellTab.Farm)) })
            assertSame(held, heldIn(entry))
            assertSame(first, source(held))
            assertSame(first.roster, source(held).roster)
            // The roster drawn is the holder's: its openers land there.
            compose.waitUntil(TIMEOUT) { onUi { first.roster.openEntry != null && first.roster.openEditor != null } }
            assertFalse("My animals built its own holder", runCatching { heldIn(checkNotNull(onUi { nav.currentBackStackEntry })) }.isSuccess)
            back()
            waitFor(myAnimals())
            assertSame(held, heldIn(entry))
            assertSame(first.chores, source(held).chores)
            compose.waitUntil(TIMEOUT) { onUi { first.chores.openRoster != null } }
        }
    }

    /**
     * The group's models outlive their screens: each carries its screen's openers only while that screen is drawn. My
     * animals over the chores drops the chores' opener; a page over My animals drops the roster's two; Back sets them
     * again; popping the screen drops them.
     */
    @Test
    fun theOpenersAreDroppedOnceTheListLeaves() {
        val cow = add("white-cow", name = "Daisy")
        openTheRoot()
        val source = source()
        val chores = source.chores
        val rosterModel = source.roster
        compose.waitUntil(TIMEOUT) { onUi { chores.openRoster != null } }
        assertNull(onUi { rosterModel.openEntry })
        assertNull(onUi { rosterModel.openEditor })

        myAnimals().performClick()
        waitFor(entryRow(cow))
        compose.waitUntil(TIMEOUT) { onUi { rosterModel.openEntry != null && rosterModel.openEditor != null && chores.openRoster == null } }

        entryRow(cow).performClick()
        waitForRoute("tab/Farm/animals/entry/${cow.id}")
        compose.waitUntil(TIMEOUT) { onUi { rosterModel.openEntry == null && rosterModel.openEditor == null } }
        assertNull(onUi { chores.openRoster })

        back()
        waitFor(entryRow(cow))
        compose.waitUntil(TIMEOUT) { onUi { rosterModel.openEntry != null && rosterModel.openEditor != null } }

        back()
        waitFor(myAnimals())
        compose.waitUntil(TIMEOUT) { onUi { rosterModel.openEntry == null && rosterModel.openEditor == null && chores.openRoster != null } }

        back()
        compose.waitUntil(TIMEOUT) { onUi { chores.openRoster == null } }
        assertNull(onUi { rosterModel.openEntry })
    }

    /** Hosts for the two tests below: the group's entry is a store of the test's, and every lookup of it is counted. */
    private class Group : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
        val lookups = mutableListOf<String>()
    }

    private fun deps(group: Group, pushed: MutableList<String> = mutableListOf()) = FarmDependencies(
        guideData = guideData,
        farmStore = farmStore,
        push = { pushed += it },
        openItem = {},
        listDisplayOptions = listOptions,
        sprite = { SpriteResolver.resolve(context, it) },
        backStackEntry = { route -> group.lookups += route; group },
    )

    /**
     * A14, LANES rule 3: the chores and My animals read through one holder in the group's entry, looked up once per
     * screen and never again on recomposition (the bar's farm line recomposes each screen's body); the roster's model
     * is that holder's (its search lands there, its openers push through the screen's dependencies).
     */
    @Test
    fun theEntryIsLookedUpOncePerScreenAndTheScreensShareTheGroupsHolder() {
        val cow = add("white-cow", name = "Daisy")
        val hen = add("white-chicken", name = "Clucky")
        val group = Group()
        val pushed = mutableListOf<String>()
        val deps = deps(group, pushed)
        var showsRoster by mutableStateOf(false)
        val farmName = MutableStateFlow<String?>("Test Farm")
        val environment = ShellEnvironment(guideData, farmStore, composer, farmName = farmName)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    if (showsRoster) AnimalRosterScreen(deps, ShellTab.Farm) else AnimalChoresScreen(deps, ShellTab.Farm)
                }
            }
        }
        waitFor(chore(AnimalChore.Pet.id(cow.id)))
        val held = heldIn(group)
        val source = source(held)
        val one = listOf(AnimalsRoutes.group(ShellTab.Farm))
        assertEquals(one, group.lookups)
        recomposeThroughTheFarmLine(farmName, AnimalChoresMetric.TITLE, "root")
        assertEquals(one, group.lookups)
        myAnimals().performClick()
        assertEquals(listOf("tab/Farm/animals/roster"), pushed)

        showsRoster = true
        waitFor(entryRow(cow))
        val two = List(2) { AnimalsRoutes.group(ShellTab.Farm) }
        assertEquals(two, group.lookups)
        recomposeThroughTheFarmLine(farmName, AnimalsText.ROSTER_SCREEN_NAME, "roster")
        assertEquals(two, group.lookups)
        assertSame(held, heldIn(group))
        assertSame(source, source(held))
        rosterField().performTextInput("dai")
        waitGone(entryRow(hen))
        assertEquals("the screen drew a model that is not the holder's", "dai", onUi { source.roster.search.value })
        recomposeThroughTheFarmLine(farmName, AnimalsText.ROSTER_SCREEN_NAME, "searched")
        assertEquals(two, group.lookups)
        addAnimal().performClick()
        entryRow(cow).performClick()
        assertEquals(
            listOf("tab/Farm/animals/roster", "tab/Farm/animals/edit/new", "tab/Farm/animals/entry/${cow.id}"),
            pushed,
        )
        assertNotNull(onUi { source.roster.openEntry })
    }

    /** Renames the bar's farm line three times, each time waiting for [title]'s bar to draw the new name. */
    private fun recomposeThroughTheFarmLine(farmName: MutableStateFlow<String?>, title: String, tag: String) {
        repeat(3) { index ->
            val name = "Farm $tag $index"
            farmName.value = name
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasContentDescription("$title, $name")).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    /**
     * A roster still composed while it fades out (the NavHost crossfade) shares the model with the one opened after it:
     * when the old one leaves, the new one's openers stay. Two rosters over one holder; the second's openers replace
     * the first's, and outlive it.
     */
    @Test
    fun aRosterLeavingNeverDropsTheOpenersOfTheOneDrawnAfterIt() {
        add("white-cow", name = "Daisy")
        val group = Group()
        val deps = deps(group)
        var first by mutableStateOf(true)
        var second by mutableStateOf(false)
        val environment = ShellEnvironment(guideData, farmStore, composer, farmName = MutableStateFlow("Test Farm"))
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    Box {
                        key("first") { if (first) AnimalRosterScreen(deps, ShellTab.Farm) }
                        key("second") { if (second) AnimalRosterScreen(deps, ShellTab.Farm) }
                    }
                }
            }
        }
        val model = source(heldIn(group)).roster
        compose.waitUntil(TIMEOUT) { onUi { model.openEntry != null && model.openEditor != null } }
        val firstEntry = onUi { model.openEntry }
        val firstEditor = onUi { model.openEditor }

        second = true
        compose.waitUntil(TIMEOUT) { onUi { model.openEntry != null && model.openEntry !== firstEntry && model.openEditor !== firstEditor } }
        val secondEntry = onUi { model.openEntry }
        val secondEditor = onUi { model.openEditor }
        assertNotSame(firstEntry, secondEntry)

        first = false
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(AnimalRosterMetric.ADD_TAG)).fetchSemanticsNodes().size == 1
        }
        assertSame("the roster that left dropped the next one's opener", secondEntry, onUi { model.openEntry })
        assertSame(secondEditor, onUi { model.openEditor })

        second = false
        compose.waitUntil(TIMEOUT) { onUi { model.openEntry == null && model.openEditor == null } }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val EGG = "(O)176"
    }
}
