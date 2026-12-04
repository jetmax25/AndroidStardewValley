package com.pickledgames.stardewvalleyguide.ui.notes

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.NotesStore
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * The Notes & To-dos goldens (ASV-428) on farm "Test" at Spring 10, Year 1: the to-dos light and dark (Overdue,
 * Today, No date and Completed groups, the "Notes" row "2 notes"), the to-dos empty ("No to-dos yet…"), the notes list,
 * the to-do editor editing a dated weekly to-do, and the note editor. Notes are stamped at noon UTC, so the "Edited"
 * date is the same in any time zone a machine runs in. The only art is the box's, the arrow's and the planks', drawn
 * at the row's own sizes (no scaled sprite). Goldens live in `app/src/test/screenshots/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class NotesScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("notes-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val farmId = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    private lateinit var deps: FarmDependencies
    private val todos = TodoStore(store, farmId, today = { day() })
    private val notes = NotesStore(store, farmId, now = { NOON })

    private suspend fun day() = NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmId })

    @Before
    fun setUp() = blocking {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = FarmDependencies(
            guideData = GuideDataTestFiles.guideData(),
            farmStore = store,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { 0 },
        )
        store.selectFarm(farmId)
        store.updateContext(farmId) { it.copy(day = 10, season = Season.SPRING, year = 1) }
        Unit
    }

    private fun seedTodos() = blocking {
        todos.add("Water crops", dueDay = 9, repeat = TodoRepeat.DAILY)
        todos.add("Old task", dueDay = 2)
        todos.add("Buy seeds")
        val shipped = todos.add("Ship parsnips")!!
        todos.toggleDone(shipped.id)
        notes.add("Summer plan\nmore")
        notes.add("Barn costs")
    }

    @Test fun todos_light() {
        seedTodos()
        capture("todos_light", dark = false, hasTestTag(NotesTags.group("Completed"))) { TodosUnderTest() }
    }

    @Test fun todos_dark() {
        seedTodos()
        capture("todos_dark", dark = true, hasTestTag(NotesTags.group("Completed"))) { TodosUnderTest() }
    }

    @Test fun todosEmpty_light() = capture("todos_empty_light", dark = false, hasTestTag(NotesTags.NONE_YET)) { TodosUnderTest() }

    @Test fun notesList_light() {
        seedTodos()
        capture("notes_list_light", dark = false, hasTestTag(NotesTags.note("Barn costs"))) {
            NotesListScreen(deps, ShellTab.Farm, farmName = FARM_LINE)
        }
    }

    @Test fun todoEditor_light() {
        val task = blocking { todos.add("Water crops", dueDay = 15, repeat = TodoRepeat.WEEKLY) }!!
        val source = NotesSource(store, room.scope())
        capture("todo_editor_light", dark = false, hasContentDescription("Season")) {
            TodoEditorScreen(source, task.id, farmName = FARM_LINE, onBack = {})
        }
    }

    @Test fun noteEditor_light() {
        val note = blocking { notes.add("Summer plan\nBuy 20 blueberry seeds") }!!
        val source = NotesSource(store, room.scope())
        capture("note_editor_light", dark = false, hasTestTag(NotesTags.DELETE)) {
            NoteEditorScreen(source, note.id, farmName = FARM_LINE, onBack = {})
        }
    }

    @Composable
    private fun TodosUnderTest() = TodosScreen(deps, ShellTab.Farm, farmName = FARM_LINE)

    /** [runBlocking] that fails after [TIMEOUT] instead of hanging the run. */
    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun capture(name: String, dark: Boolean, waitFor: SemanticsMatcher, content: @Composable () -> Unit) {
        // The backdrop and the box art decode off the main thread (StardewArtCache): the shot waits for them.
        compose.registerIdlingResource(artIdle)
        compose.setContent { StardewTheme(darkTheme = dark, language = "en") { content() } }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(waitFor).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(FARM_LINE, substring = true) or hasContentDescription(FARM_LINE, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
        const val FARM_LINE = "Test Farm"

        /** 2026-11-14 12:00:00 UTC. */
        val NOON: Instant = Instant.parse("2026-11-14T12:00:00Z")
    }
}
