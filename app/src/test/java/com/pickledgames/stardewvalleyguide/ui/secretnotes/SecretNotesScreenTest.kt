package com.pickledgames.stardewvalleyguide.ui.secretnotes

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNoteDetailModel
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesDomains
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesListModel
import com.pickledgames.stardewvalleyguide.secretnotes.secretNoteRows
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-255: the notes list ([SecretNotesListScreen]) and a note's page ([SecretNoteDetailScreen]) in the shell, opened
 * from the Checklists hub, over the real `SecretNotes.json`, `Museum.json` and an in-memory Room ([RoomTestDb]).
 * Routes are asserted with [ShellNavigator.currentRoute]; planks, rows and fact cards by what TalkBack reads (a fact card
 * clears its children's semantics, so its text is its content description).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class SecretNotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("secret-notes-screen-test", Context.MODE_PRIVATE),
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
    private val solution1: String by lazy { runBlocking { guideData.secretNoteRows().single { it.id == NOTE_1 }.solution } }

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(store, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    /** The shell on the Checklists tab, the hub's "Secret Notes" row tapped, the list's plank drawn. */
    private fun openFromTheHub() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(SecretNotesStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitFor(FOUND_PLANK)
    }

    // Reading and driving the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun push(route: String) = compose.runOnUiThread { ShellNavigator(nav).push(route) }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun noteRow(id: String) = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(SecretNotesListModel.LIST_ID, id))

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(id: String) {
        noteRow(id).performScrollTo().performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private fun stored(): List<String> = db.getTrackerProgressDao().allRows(farmId).map { "${it.domain}/${it.entityId}" }

    /** Opens note 1's page from its row and waits for the page's boxes. */
    private fun openNote1() {
        noteRow(NOTE_1).performScrollTo().performClick()
        waitForTag(SecretNoteDetailMetric.FOUND_TAG)
        assertEquals("tab/Checklists/secretNote/$NOTE_1", route())
    }

    /** No node anywhere reads or shows note 1's solution. */
    private fun solutionHidden(): Boolean =
        !shows(solution1) && compose.onAllNodes(hasText(solution1, substring = true)).fetchSemanticsNodes().isEmpty()

    // Criteria

    @Test
    fun theHeader_readsLostBooksThenTheMuseumRow_whichOpensTheMuseum() {
        openFromTheHub()
        assertEquals("tab/Checklists/secretNotes", route())
        val plank = compose.onNodeWithTag(SecretNotesListMetric.LOST_BOOKS_TAG).fetchSemanticsNode()
        assertTrue(shows(LOST_BOOKS_PLANK))
        val museum = compose.onNodeWithTag(SecretNotesListMetric.MUSEUM_TAG).fetchSemanticsNode()
        assertTrue(shows("${SecretNotesListModel.MUSEUM_ROW_TITLE}, ${SecretNotesListModel.MUSEUM_ROW_SUBTITLE}"))
        assertTrue("the Lost Books plank is above the Museum row", plank.boundsInRoot.bottom <= museum.boundsInRoot.top)
        val firstNote = noteRow(NOTE_1).fetchSemanticsNode()
        assertTrue("the header is pinned over the notes", museum.boundsInRoot.bottom <= firstNote.boundsInRoot.top)

        compose.onNodeWithTag(SecretNotesListMetric.MUSEUM_TAG).performClick()
        assertEquals("tab/Checklists/museum", route())
    }

    @Test
    fun tickingSecretNote1sBox_writesSecretNoteNote1() {
        openFromTheHub()
        tapBox(NOTE_1)
        compose.waitUntil(TIMEOUT) { stored().isNotEmpty() }
        assertEquals(listOf("${SecretNotesDomains.SECRET_NOTE}/$NOTE_1"), stored())
        waitFor("Found, 1 of $NOTE_COUNT")
        // The box ticks in place: the list is still up.
        assertEquals("tab/Checklists/secretNotes", route())
    }

    @Test
    fun theReveal_showsTheSolution_andBackThenReopenHidesItAgain() {
        openFromTheHub()
        openNote1()
        assertTrue(hasTag(SecretNoteDetailMetric.REVEAL_TAG))
        assertTrue(compose.onAllNodes(hasText(SecretNoteDetailModel.REVEAL_TITLE)).fetchSemanticsNodes().isNotEmpty())
        assertTrue(solutionHidden())
        assertFalse(hasTag(SecretNoteDetailMetric.VILLAGERS_TAG))

        compose.onNodeWithTag(SecretNoteDetailMetric.REVEAL_TAG).performScrollTo().performClick()
        waitFor(solution1)
        assertFalse(hasTag(SecretNoteDetailMetric.REVEAL_TAG))
        assertTrue(shows("Abigail"))

        back()
        waitFor(FOUND_PLANK)
        assertEquals("tab/Checklists/secretNotes", route())
        openNote1()
        assertTrue(hasTag(SecretNoteDetailMetric.REVEAL_TAG))
        assertTrue(solutionHidden())
        // Revealing wrote nothing.
        assertEquals(emptyList<String>(), stored())
    }

    @Test
    fun showSolutionsInTheSheet_showsTheSolutionAtOnce() {
        openFromTheHub()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitForIdle()
        compose.onNode(
            hasContentDescription(SecretNotesListModel.SHOW_SOLUTIONS_TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()
        compose.waitForIdle()

        push(SecretNotesRoutes.note(ShellTab.Checklists, NOTE_1))
        waitForTag(SecretNoteDetailMetric.SOLUTION_TAG)
        assertTrue(shows(solution1))
        assertFalse(hasTag(SecretNoteDetailMetric.REVEAL_TAG))
        assertEquals(emptyList<String>(), stored())
    }

    @Test
    fun theFoundBox_onThePage_ticksTheList_andOffersSolved() {
        openFromTheHub()
        openNote1()
        assertFalse(hasTag(SecretNoteDetailMetric.SOLVED_TAG))
        compose.onNodeWithTag(SecretNoteDetailMetric.FOUND_TAG).performClick()
        waitForTag(SecretNoteDetailMetric.SOLVED_TAG)
        assertEquals("the box stays on the page", "tab/Checklists/secretNote/$NOTE_1", route())
        assertEquals(listOf("${SecretNotesDomains.SECRET_NOTE}/$NOTE_1"), stored())

        back()
        waitFor("Found, 1 of $NOTE_COUNT")
    }

    @Test
    fun theListAndItsPage_shareOneSource_inTheGroupsEntry_whichLeavesWithTheList() {
        openFromTheHub()
        openNote1()
        val group = compose.runOnIdle { nav.getBackStackEntry(SecretNotesRoutes.group) }
        val held = compose.runOnIdle {
            // Never creates one: the screens already put the source there.
            val factory = viewModelFactory { initializer<SecretNotesSourceHolder> { error("no shared source") } }
            ViewModelProvider.create(group, factory)[SOURCE_KEY, SecretNotesSourceHolder::class]
        }
        assertNotNull(held.source.value)
        back()
        back()
        waitForTag(hubTestTag(ShellTab.Checklists))
        assertEquals(ShellTab.Checklists.rootRoute, route())
        assertNull(compose.runOnIdle { ShellNavigator(nav).backStackEntry(SecretNotesRoutes.group) })
    }

    @Test
    fun aNotesPage_opensOnAnotherTab_withoutTheList() {
        showShell()
        push(SecretNotesRoutes.note(ShellTab.Explore, NOTE_1))
        waitForTag(SecretNoteDetailMetric.REVEAL_TAG)
        assertEquals("tab/Explore/secretNote/$NOTE_1", route())
        assertTrue(solutionHidden())
        compose.onNodeWithTag(SecretNoteDetailMetric.REVEAL_TAG).performScrollTo().performClick()
        waitFor(solution1)
    }

    @Test
    fun anUnknownId_showsTheList() {
        showShell()
        push(SecretNotesRoutes.note(ShellTab.Explore, "note-999"))
        waitFor(FOUND_PLANK)
        assertEquals("tab/Explore/secretNote/note-999", route())
        assertFalse(hasTag(SecretNoteDetailMetric.FOUND_TAG))
    }

    @Test
    fun aRewardRow_opensItsItem() {
        openFromTheHub()
        noteRow(NOTE_15).performScrollTo().performClick()
        waitForTag(SecretNoteDetailMetric.REVEAL_TAG)
        // Rewards give the answer away: none before the reveal.
        assertFalse(hasTag(SecretNoteDetailMetric.rewardTag(REWARD_15)))
        compose.onNodeWithTag(SecretNoteDetailMetric.REVEAL_TAG).performScrollTo().performClick()
        waitForTag(SecretNoteDetailMetric.rewardTag(REWARD_15))
        compose.onNodeWithTag(SecretNoteDetailMetric.rewardTag(REWARD_15)).performScrollTo().performClick()
        assertEquals("tab/Checklists/item/$REWARD_15", route())

        // Back from the item keeps this visit's reveal.
        back()
        waitForTag(SecretNoteDetailMetric.rewardTag(REWARD_15))
        assertFalse(hasTag(SecretNoteDetailMetric.REVEAL_TAG))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val NOTE_1 = "note-1"
        const val NOTE_15 = "note-15"
        const val REWARD_15 = "(O)797"
        const val NOTE_COUNT = 27
        const val FOUND_PLANK = "Found, 0 of $NOTE_COUNT"
        const val LOST_BOOKS_PLANK = "Lost Books, 0 of 21"
    }
    /** ASV-702: the page's "Solved" box, offered once the note is found, saves and clears the solved flag. */
    @Test
    fun theSolvedBox_savesAndClearsTheSolvedFlag() {
        fun solved() = db.getTrackerProgressDao().allRows(farmId)
            .any { it.domain == SecretNotesDomains.SECRET_NOTE_SOLVED && it.entityId == NOTE_1 && it.completed }
        openFromTheHub()
        openNote1()
        compose.onNodeWithTag(SecretNoteDetailMetric.FOUND_TAG).performClick()
        waitForTag(SecretNoteDetailMetric.SOLVED_TAG)

        compose.onNodeWithTag(SecretNoteDetailMetric.SOLVED_TAG).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { solved() }
        compose.waitForIdle()

        compose.onNodeWithTag(SecretNoteDetailMetric.SOLVED_TAG).performClick()
        compose.waitUntil(TIMEOUT) { !solved() }
        assertEquals("tab/Checklists/secretNote/$NOTE_1", route())
    }

}
