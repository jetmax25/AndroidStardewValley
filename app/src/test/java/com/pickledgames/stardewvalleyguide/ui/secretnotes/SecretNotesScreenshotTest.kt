package com.pickledgames.stardewvalleyguide.ui.secretnotes

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesDomains
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Secret Notes screens' goldens (ASV-255, decision A4) on farm "Test": the list light and dark with Secret Note #1
 * found; Secret Note #15's page (found, one reward) with its solution hidden, then revealed. Goldens live in
 * `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class SecretNotesScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val farmStore = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("secret-notes-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        farmId = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    private fun found(id: String) = runBlocking { farmStore.toggleCompleted(farmId, SecretNotesDomains.SECRET_NOTE, id) }

    @Test fun list_light() {
        found("note-1")
        capture("secret_notes_list_light", dark = false, waitForLabel = LIST_PLANK) { list() }
    }

    @Test fun list_dark() {
        found("note-1")
        capture("secret_notes_list_dark", dark = true, waitForLabel = LIST_PLANK) { list() }
    }

    @Test fun detailHidden_light() {
        found(NOTE)
        capture("secret_note_detail_hidden_light", dark = false, waitForTag = SecretNoteDetailMetric.REVEAL_TAG) {
            detail()
        }
    }

    @Test fun detailRevealed_light() {
        found(NOTE)
        capture(
            "secret_note_detail_revealed_light",
            dark = false,
            waitForTag = SecretNoteDetailMetric.REVEAL_TAG,
            before = {
                compose.onNodeWithTag(SecretNoteDetailMetric.REVEAL_TAG).performScrollTo().performClick()
                compose.waitUntil(TIMEOUT) {
                    compose.onAllNodes(hasTestTag(SecretNoteDetailMetric.SOLUTION_TAG)).fetchSemanticsNodes().isNotEmpty()
                }
            },
        ) { detail() }
    }

    @Composable
    private fun list() = SecretNotesListScreen(deps, ShellTab.Checklists)

    @Composable
    private fun detail() = SecretNoteDetailScreen(deps, ShellTab.Checklists, NOTE)

    private fun capture(
        name: String,
        dark: Boolean,
        waitForLabel: String? = null,
        waitForTag: String? = null,
        before: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { content() } }
        }
        compose.waitUntil(TIMEOUT) {
            val matcher = waitForLabel?.let { hasContentDescription(it) } ?: hasTestTag(waitForTag!!)
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
        before()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val NOTE = "note-15"
        const val LIST_PLANK = "Found, 1 of 27"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
