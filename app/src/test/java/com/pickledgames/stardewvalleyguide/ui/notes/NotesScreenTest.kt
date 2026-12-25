package com.pickledgames.stardewvalleyguide.ui.notes

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.NotesStore
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * ASV-428: the Notes & To-dos screens as drawn, ports of iOS `NotesScreenTests` and `NotesWiringTests` (at
 * `034ccf35`) by name, on farm A at Spring 10, Year 1 (absolute day 9). Routes are asserted with
 * [ShellNavigator.currentRoute]. iOS counts check-offs at its ad hook; Android has none, so a check-off is a changed
 * completion flag on a `todo` / `note` row ([flags]): every edit leaves them all false, the box sets one. The iOS
 * `testTheRenderedNotesListAndFormsAct`'s to-do form half is [theAddForm_drawsItsFieldsAndNoDelete].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class NotesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("notes-screen-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val guideData = GuideDataTestFiles.guideData()
    private val todosA = TodoStore(store, farmA, today = { dayOf(farmA) })
    private val notesA = NotesStore(store, farmA)
    private val pushed = mutableListOf<String>()
    private lateinit var nav: NavHostController

    private suspend fun dayOf(farmId: Long) = NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmId })

    @Before
    fun setUp() = blocking {
        optionsPreferences.edit().clear().commit()
        store.selectFarm(farmA)
        store.updateContext(farmA) { it.copy(day = 10, season = Season.SPRING, year = 1) }
        Unit
    }

    /**
     * Ends the test only once its screen writes have settled. A store's remove holds the process-wide
     * [TodoStore.lockFor] lock across several database hops, resuming on the screen's (test) dispatcher between them,
     * and the list shows the delete after the first. A test that ended there would strand the rest of the write, and
     * the lock with it, on a dispatcher that never runs again, and the next test writing farm 1's to-dos or notes
     * would wait forever (PR #227 review). This runs inside the Compose rule, so the dispatcher still runs here.
     */
    @After
    fun clear() {
        compose.waitUntil(TIMEOUT) {
            !TodoStore.lockFor(farmA, TodoStore.DOMAIN).isLocked && !TodoStore.lockFor(farmA, NotesStore.DOMAIN).isLocked
        }
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    // region hosts

    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides ShellEnvironment(guideData, store, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun deps() = FarmDependencies(
        guideData = guideData,
        farmStore = store,
        push = { pushed += it },
        openItem = {},
        listDisplayOptions = ListDisplayOptionsStore(optionsPreferences),
        sprite = { 0 },
    )

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { StardewTheme(darkTheme = false, language = "en") { content() } }
    }

    /** [runBlocking] that fails after [TIMEOUT] instead of hanging the run (a held lock fails in seconds). */
    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** Clicks the one node tagged [tag], once a push or Back has finished and only one such node is left. */
    private fun click(tag: String) {
        val matcher = hasTestTag(tag) and hasClickAction()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        compose.onNode(matcher).performClick()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun waitGone(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == expected }

    /** The row's one TalkBack stop: its spoken label starts with [title]. */
    private fun row(title: String) = compose.onNode(hasContentDescription(title, substring = true) and hasClickAction())

    private fun rowMatcher(title: String) = hasContentDescription(title, substring = true) and hasClickAction()

    /** The Notes row once its spoken label is exactly [label] ("Notes", or with its count, "Notes, 1 note"). */
    private fun notesRow(label: String) = hasTestTag(NotesTags.NOTES_ROW) and hasClickAction() and
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(label))

    private fun barTitle(title: String) = hasContentDescription(title, substring = true) or hasText(title)

    private fun SemanticsNodeInteraction.customAction(label: String) {
        val action = fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
        compose.runOnUiThread { action.action() }
    }

    private fun SemanticsNodeInteraction.customActionLabels(): List<String> =
        fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }

    private fun field(tag: String) = compose.onNodeWithTag(tag)

    /** Every `todo` / `note` row's completion flag on [farmId]. */
    private fun flags(farmId: Long = farmA): Map<String, Boolean> = trackerDao.allRows(farmId)
        .filter { it.domain == TodoStore.DOMAIN || it.domain == NotesStore.DOMAIN }
        .associate { "${it.domain}/${it.entityId}" to it.completed }

    private fun openNotesHub() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.onNode(
            hasContentDescription("Notes & To-dos") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        waitForRoute("tab/Farm/notes")
        waitFor(hasTestTag(NotesTags.ADD_TODO))
    }

    // endregion

    @Test
    fun testTheHubRowPushesTheToDosTitledAsTheRow() {
        openNotesHub()
        assertEquals("tab/Farm/notes", route())
        compose.onNode(barTitle("Notes & To-dos") and !hasClickAction()).assertIsDisplayed()
        // The group's nested graph holds the source.
        assertNotNull(compose.runOnIdle { ShellNavigator(nav).backStackEntry(NotesRoutes.group(ShellTab.Farm)) })
    }

    @Test
    fun testTheRootIsTitledNotesAndToDosAndItsRowsPushTheirScreens() {
        val task = blocking { todosA.add("Water crops") }!!
        openNotesHub()

        click(NotesTags.NOTES_ROW)
        waitForRoute("tab/Farm/notes/notes")
        waitFor(hasTestTag(NotesTags.ADD_NOTE))
        compose.onNode(barTitle("Notes") and !hasClickAction() and !hasTestTag(NotesTags.NOTES_ROW)).assertExists()
        click(NotesTags.ADD_NOTE)
        waitForRoute("tab/Farm/note/new")
        waitFor(barTitle("Add note"))
        back()
        waitForRoute("tab/Farm/notes/notes")
        back()
        waitForRoute("tab/Farm/notes")

        click(NotesTags.ADD_TODO)
        waitForRoute("tab/Farm/todo/new")
        waitFor(barTitle("Add to-do"))
        back()
        waitForRoute("tab/Farm/notes")
        waitFor(rowMatcher("Water crops"))
        row("Water crops").performClick()
        waitForRoute("tab/Farm/todo/${task.id}")
        waitFor(barTitle("Edit to-do"))
        waitFor(hasTestTag(NotesTags.TITLE_FIELD) and hasText("Water crops"))
    }

    @Test
    fun testTheRenderedToDosComposeEveryPartAndTheirControlsAct() {
        val water = blocking { todosA.add("Water crops", dueDay = 9, repeat = TodoRepeat.DAILY) }!!
        val gone = blocking { todosA.add("Old task", dueDay = 2) }!!
        blocking { notesA.add("Plan") }
        show { TodosScreen(deps(), ShellTab.Farm, farmName = "A Farm") }
        waitFor(rowMatcher("Water crops"))

        compose.onNode(hasContentDescription("Search to-dos") and hasSetTextAction()).assertExists()
        compose.onNodeWithTag(NotesTags.group("Overdue")).assertExists()
        compose.onNodeWithTag(NotesTags.group("Today")).assertExists()
        val row = row("Water crops")
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Water crops, Due Spring 10, year 1 · Every day")))
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not done"))
        assertTrue(row.fetchSemanticsNode().size.height >= with(compose.density) { 44.dp.toPx() })
        assertEquals(1, compose.onAllNodes(rowMatcher("Water crops")).fetchSemanticsNodes().size)
        val names = row.customActionLabels()
        assertTrue(names.toString(), "Mark done" in names && "Delete" in names)

        row.performClick()
        assertEquals(listOf(NotesRoutes.todo(ShellTab.Farm, water.id)), pushed)

        row("Old task").customAction("Delete")
        waitGone(rowMatcher("Old task"))
        assertNull(blocking { todosA.task(gone.id) })
        assertTrue("Delete fired a check-off: ${flags()}", flags().values.none { it })

        row("Water crops").customAction("Mark done")
        compose.waitUntil(TIMEOUT) { flags()["todo/${water.id}"] == true }
        assertEquals(listOf("todo/${water.id}"), flags().filterValues { it }.keys.toList())

        val notes = row("Notes")
        notes.assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Notes, 1 note")))
        notes.performClick()
        click(NotesTags.ADD_TODO)
        assertEquals(
            listOf(
                NotesRoutes.todo(ShellTab.Farm, water.id),
                NotesRoutes.notesList(ShellTab.Farm),
                NotesRoutes.todo(ShellTab.Farm, null),
            ),
            pushed,
        )
    }

    @Test
    fun testTheRenderedNotesListAndFormsAct() {
        val note = blocking { notesA.add("Summer plan\nmore") }!!
        show { NotesListScreen(deps(), ShellTab.Farm, farmName = "A Farm") }
        waitFor(rowMatcher("Summer plan"))
        compose.onNode(hasContentDescription("Search my notes") and hasSetTextAction()).assertExists()
        val row = row("Summer plan")
        assertTrue(row.fetchSemanticsNode().size.height >= with(compose.density) { 44.dp.toPx() })
        row.performClick()
        assertEquals(listOf(NotesRoutes.note(ShellTab.Farm, note.id)), pushed)
        row.customAction("Delete")
        waitGone(rowMatcher("Summer plan"))
        assertNull(blocking { notesA.note(note.id) })
        // A loaded empty list draws its empty-state row.
        waitFor(hasTestTag(NotesTags.NONE_YET))
    }

    @Test
    fun theAddForm_drawsItsFieldsAndNoDelete() {
        val source = NotesSource(store, room.scope())
        show { TodoEditorScreen(source, taskId = null, farmName = null, onBack = {}) }
        waitFor(hasTestTag(NotesTags.DUE_DATE))
        click(NotesTags.DUE_DATE)
        waitFor(hasContentDescription("Season"))
        for (label in listOf("Repeat", "Due date", "Season", "Save")) {
            waitFor(hasContentDescription(label) or hasText(label))
        }
        assertEquals(0, compose.onAllNodes(hasText("Delete to-do")).fetchSemanticsNodes().size)
        val save = compose.onNodeWithTag(NotesTags.SAVE)
        assertTrue(save.fetchSemanticsNode().size.height >= with(compose.density) { 44.dp.toPx() })
    }

    @Test
    fun theToDoForm_survivesAConfigurationChangeThroughRememberSaveable() {
        val source = NotesSource(store, room.scope())
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                TodoEditorScreen(source, taskId = null, farmName = null, onBack = {})
            }
        }
        waitFor(hasTestTag(NotesTags.TITLE_FIELD))
        field(NotesTags.TITLE_FIELD).performTextInput("Water crops")
        click(NotesTags.DUE_DATE)
        waitFor(hasContentDescription("Season"))
        compose.onNode(hasContentDescription("Repeat")).performClick()
        compose.onNode(hasText("Every week") and hasClickAction()).performClick()
        waitFor(hasContentDescription("Repeat") and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Every week"))

        restoration.emulateSavedInstanceStateRestore()

        waitFor(hasTestTag(NotesTags.TITLE_FIELD) and hasText("Water crops"))
        waitFor(hasContentDescription("Season"))
        waitFor(hasContentDescription("Repeat") and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Every week"))
        // Saving the restored form writes what was typed.
        click(NotesTags.SAVE)
        compose.waitUntil(TIMEOUT) { blocking { todosA.all() }.isNotEmpty() }
        val saved = blocking { todosA.all() }.single()
        assertEquals("Water crops", saved.title)
        assertEquals(TodoRepeat.WEEKLY, saved.repeatRule)
        assertEquals(9, saved.dueDay)
    }

    @Test
    fun theNoteForm_survivesAConfigurationChange() {
        val source = NotesSource(store, room.scope())
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                NoteEditorScreen(source, noteId = null, farmName = null, onBack = {})
            }
        }
        waitFor(hasTestTag(NotesTags.TEXT_FIELD))
        field(NotesTags.TEXT_FIELD).performTextInput("Plan the barn")
        restoration.emulateSavedInstanceStateRestore()
        waitFor(hasTestTag(NotesTags.TEXT_FIELD) and hasText("Plan the barn"))
    }

    /**
     * ASV-541 (BACKLOG 14.2.2): the editors' shared frame keeps its scroll across a recreation. A note long enough to
     * scroll is scrolled to its Save button; the editor is then recreated while its model reloads (its first frame is an
     * empty column, which used to clamp the restored offset to 0), and once the text is back the offset is the one
     * before (±1 px).
     */
    @Test
    fun aLongEditorScrolledDown_keepsItsScrollAcrossRecreation() {
        val text = (1..200).joinToString("\n") { "Line %03d of the barn plan".format(it) }
        val note = blocking { notesA.add(text) }!!
        val source = NotesSource(store, room.scope())
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                NoteEditorScreen(source, noteId = note.id, farmName = null, onBack = {})
            }
        }
        val loaded = hasTestTag(NotesTags.TEXT_FIELD) and hasText("Line 200 of the barn plan", substring = true)
        waitFor(loaded)
        compose.onNode(editorScroll).performScrollToNode(hasTestTag(NotesTags.SAVE))
        compose.waitForIdle()
        val before = scrollOffset()
        assertTrue("the editor did not scroll: $before", before > 0f)

        restoration.emulateSavedInstanceStateRestore()

        waitFor(loaded)
        // Wait for the offset asserted; a timeout falls through to the assertion, which names the offset seen.
        runCatching { compose.waitUntil(TIMEOUT) { abs(scrollOffset() - before) <= 1f } }
        assertEquals(before, scrollOffset(), 1f)
    }

    // region the editor frame's restored scroll (ASV-541 review B1), on a host whose content loads when the test says

    /**
     * The gate a host composition's content waits on before it draws (as an editor's model loads after its first
     * frame), and how many 40 dp lines it has. A recreated composition starts empty again (its `produceState` is not
     * saved), while the one being saved keeps its content, so the save sees the real offset.
     */
    private var frameLoaded by mutableStateOf(false)
    private var frameLines by mutableStateOf(LONG)

    private fun showFrame(): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                NotesEditorFrame("Edit note", farmName = null) {
                    val ready by produceState(false) { snapshotFlow { frameLoaded }.first { it }; value = true }
                    if (ready) repeat(frameLines) { Spacer(Modifier.fillMaxWidth().height(40.dp)) }
                }
            }
        }
        frameLoaded = true
        compose.waitUntil(TIMEOUT) { scrollMax() > 0f }
        return restoration
    }

    private fun scrollMax(): Float = compose.onNode(editorScroll).fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

    private fun scrollBy(px: Float) {
        compose.onNode(editorScroll).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, px) }
        compose.waitForIdle()
    }

    /**
     * Recreates the host while its content is not loaded yet (the model reloading), then loads it with [lines] lines
     * (set only after the save, so the saved offset is the one the old content had).
     */
    private fun recreateThenLoad(restoration: StateRestorationTester, recreations: Int = 1, lines: Int = LONG) {
        frameLoaded = false
        repeat(recreations) {
            restoration.emulateSavedInstanceStateRestore()
            compose.waitForIdle()
        }
        frameLines = lines
        frameLoaded = true
    }

    @Test
    fun aRestoreIntoShorterContent_endsAtItsEnd_andLaterGrowthNeverMovesIt() {
        val restoration = showFrame()
        scrollBy(6000f)
        val before = scrollOffset()
        assertTrue("the frame did not scroll: $before", before > 3000f)

        recreateThenLoad(restoration, lines = SHORT)
        compose.waitUntil(TIMEOUT) { scrollMax() > 0f && abs(scrollOffset() - scrollMax()) <= 1f }
        val atEnd = scrollOffset()
        assertEquals(scrollMax(), atEnd, 1f)
        assertTrue("the shorter content holds the old offset: $atEnd vs $before", atEnd < before - 1f)

        // The content grows back with no drag: the page stays where it opened.
        frameLines = LONG
        compose.waitUntil(TIMEOUT) { scrollMax() > atEnd + 1000f }
        compose.waitForIdle()
        assertEquals(atEnd, scrollOffset(), 1f)
    }

    @Test
    fun twoRecreationsBeforeTheContentLoads_keepTheTarget() {
        val restoration = showFrame()
        scrollBy(3000f)
        val before = scrollOffset()
        assertTrue("the frame did not scroll: $before", before > 0f)

        recreateThenLoad(restoration, recreations = 2)

        runCatching { compose.waitUntil(TIMEOUT) { abs(scrollOffset() - before) <= 1f } }
        assertEquals(before, scrollOffset(), 1f)
    }

    @Test
    fun aDragBeforeTheContentLoads_dropsTheTarget() {
        val restoration = showFrame()
        scrollBy(3000f)
        assertTrue(scrollOffset() > 0f)

        frameLoaded = false
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.onNode(editorScroll).performTouchInput { swipeUp() }
        compose.waitForIdle()
        frameLoaded = true
        compose.waitUntil(TIMEOUT) { scrollMax() > 0f }
        compose.waitForIdle()
        assertEquals(0f, scrollOffset(), 1f)
    }

    @Test
    fun aRestoredPageScrolledBackToTheTop_recreatesAtTheTop() {
        val restoration = showFrame()
        scrollBy(3000f)
        val before = scrollOffset()
        recreateThenLoad(restoration)
        compose.waitUntil(TIMEOUT) { abs(scrollOffset() - before) <= 1f }

        scrollBy(-before)
        assertEquals(0f, scrollOffset(), 1f)
        recreateThenLoad(restoration)
        compose.waitUntil(TIMEOUT) { scrollMax() > 0f }
        compose.waitForIdle()
        assertEquals(0f, scrollOffset(), 1f)
    }

    // endregion

    /** The editor frame's scrolling column: the one node with a vertical scroll range. */
    private val editorScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun scrollOffset(): Float = compose.onNode(editorScroll).fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange].value()

    @Test
    fun testToDosAndNotesArePerFarm() {
        blocking {
            todosA.add("Farm A task")
            notesA.add("Farm A note")
        }
        show { TodosScreen(deps(), ShellTab.Farm, farmName = null) }
        waitFor(rowMatcher("Farm A task"))
        // ASV-454: the list's to-dos and its Notes row's count are two reads that each follow the farm on their own
        // (`TodosListModel` combines them), so the count can land a frame after the rows: wait for it to settle.
        waitFor(notesRow("Notes, 1 note"))

        blocking { store.selectFarm(farmB) }
        waitFor(hasTestTag(NotesTags.NONE_YET))
        waitGone(rowMatcher("Farm A task"))
        waitFor(notesRow("Notes"))
        row("Notes").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Notes")))
        blocking { TodoStore(store, farmB, today = { 0 }).add("Farm B task") }
        waitFor(rowMatcher("Farm B task"))

        blocking { store.selectFarm(farmA) }
        waitFor(rowMatcher("Farm A task"))
        waitGone(rowMatcher("Farm B task"))
    }

    @Test
    fun testTheScreensDeleteAndFormsNeverFireOnCheckOffAndTheBoxDoes() {
        openNotesHub()
        // Add "Water crops", due today, every day.
        click(NotesTags.ADD_TODO)
        waitFor(hasTestTag(NotesTags.TITLE_FIELD))
        field(NotesTags.TITLE_FIELD).performTextInput("Water crops")
        click(NotesTags.DUE_DATE)
        compose.onNode(hasContentDescription("Repeat")).performClick()
        compose.onNode(hasText("Every day") and hasClickAction()).performClick()
        click(NotesTags.SAVE)
        waitForRoute("tab/Farm/notes")
        waitFor(rowMatcher("Water crops"))
        // Add "Gone".
        click(NotesTags.ADD_TODO)
        waitFor(hasTestTag(NotesTags.TITLE_FIELD))
        field(NotesTags.TITLE_FIELD).performTextInput("Gone")
        click(NotesTags.SAVE)
        waitForRoute("tab/Farm/notes")
        waitFor(rowMatcher("Gone"))
        // Edit "Water crops" to "Water the crops".
        row("Water crops").performClick()
        waitFor(hasTestTag(NotesTags.TITLE_FIELD) and hasText("Water crops"))
        field(NotesTags.TITLE_FIELD).performTextReplacement("Water the crops")
        click(NotesTags.SAVE)
        waitForRoute("tab/Farm/notes")
        waitFor(rowMatcher("Water the crops"))
        // Delete "Gone"; add the note "Plan".
        row("Gone").customAction("Delete")
        waitGone(rowMatcher("Gone"))
        click(NotesTags.NOTES_ROW)
        waitFor(hasTestTag(NotesTags.ADD_NOTE))
        click(NotesTags.ADD_NOTE)
        waitFor(hasTestTag(NotesTags.TEXT_FIELD))
        field(NotesTags.TEXT_FIELD).performTextInput("Plan")
        click(NotesTags.SAVE)
        waitForRoute("tab/Farm/notes/notes")
        waitFor(rowMatcher("Plan"))
        assertEquals("an edit wrote a completion flag", emptyMap<String, Boolean>(), flags().filterValues { it })
        back()
        waitForRoute("tab/Farm/notes")
        waitFor(rowMatcher("Water the crops"))
        val shown = blocking { todosA.all() }
        assertEquals(listOf("Water the crops"), shown.map { it.title })
        assertEquals(TodoRepeat.DAILY, shown.single().repeatRule)

        row("Water the crops").customAction("Mark done")
        compose.waitUntil(TIMEOUT) { flags().values.any { it } }
        assertEquals(listOf("todo/${shown.single().id}"), flags().filterValues { it }.keys.toList())
    }

    @Test
    fun swipeLongPressAndAccessibilityDelete_eachRemoveOneRow() {
        blocking { listOf("One", "Two", "Three", "Four").forEach { todosA.add(it) } }
        show { TodosScreen(deps(), ShellTab.Farm, farmName = null) }
        waitFor(rowMatcher("Four"))

        // A swipe left shows "Delete" beside the row; tapping it deletes that row only.
        compose.onNodeWithTag(NotesTags.todo("One")).performTouchInput { swipeLeft() }
        waitFor(hasTestTag(NotesTags.SWIPE_DELETE))
        click(NotesTags.SWIPE_DELETE)
        waitGone(rowMatcher("One"))

        // A long press opens the menu; its "Delete" deletes that row only, and the press does not open the editor.
        compose.onNodeWithTag(NotesTags.todo("Two")).performTouchInput { longClick() }
        waitFor(hasText("Delete") and hasClickAction())
        compose.onNode(hasText("Delete") and hasClickAction()).performClick()
        waitGone(rowMatcher("Two"))
        assertEquals(emptyList<String>(), pushed)

        // The accessibility action.
        row("Three").customAction("Delete")
        waitGone(rowMatcher("Three"))

        waitFor(rowMatcher("Four"))
        assertEquals(listOf("Four"), blocking { todosA.all() }.map { it.title })
        assertTrue(flags().values.none { it })
    }

    @Test
    fun backFromAnEditor_keepsTheListsSearchAndScroll() {
        blocking { (1..40).forEach { todosA.add("Task %02d".format(it)) } }
        openNotesHub()
        waitFor(rowMatcher("Task 01"))
        compose.onNode(hasContentDescription("Search to-dos") and hasSetTextAction()).performTextInput("Task")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(NotesTags.todo("Task 40")))
        row("Task 40").performClick()
        compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute().orEmpty().startsWith("tab/Farm/todo/") }
        waitFor(hasTestTag(NotesTags.TITLE_FIELD) and hasText("Task 40"))
        back()
        waitForRoute("tab/Farm/notes")
        waitFor(rowMatcher("Task 40"))
        row("Task 40").assertIsDisplayed()
        // The search field is the list's first item, scrolled away with the header: scroll back up to read it.
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
        compose.onNode(hasContentDescription("Search to-dos") and hasSetTextAction()).assertTextContains("Task")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val LONG = 200
        const val SHORT = 60
    }
    /** ASV-702: the to-do editor's "Delete to-do" removes that to-do alone and goes back to the list. */
    @Test
    fun theEditorsDeleteButton_removesThatToDoAndGoesBack() {
        blocking { listOf("Keep", "Gone").forEach { todosA.add(it) } }
        openNotesHub()
        waitFor(rowMatcher("Gone"))
        row("Gone").performClick()
        waitFor(hasTestTag(NotesTags.TITLE_FIELD) and hasText("Gone"))

        click(NotesTags.DELETE)

        waitForRoute("tab/Farm/notes")
        waitGone(rowMatcher("Gone"))
        assertEquals(listOf("Keep"), blocking { todosA.all() }.map { it.title })
    }

}
