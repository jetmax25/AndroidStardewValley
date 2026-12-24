package com.pickledgames.stardewvalleyguide.ui.extras

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Books screens' goldens (ASV-259, decision A4) on farm "Test", Spring 1, year 1: the list light and dark with
 * nothing read, and Price Catalogue's page light (a Bookseller book, so the "Bookseller" card shows Spring's days).
 * Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class BooksScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("books-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies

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
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
    }

    @Test fun list_light() = capture("books_list_light", dark = false) { BooksListScreen(deps) }

    @Test fun list_dark() = capture("books_list_dark", dark = true) { BooksListScreen(deps) }

    @Test fun detail_light() = capture("book_detail_light", dark = false, waitForTag = BookDetailTags.BOOKSELLER) {
        BookDetailScreen(deps, "price-catalogue")
    }

    /** BACKLOG 11.4.2: a book's sources are one text, with no gap between the lines. */
    @Config(qualifiers = "+h1400dp")
    @Test fun detail_sources_light() = capture("book_detail_sources_light", dark = false, waitForTag = BookDetailTags.SOURCES) {
        BookDetailScreen(deps, "bait-and-bobber")
    }

    private fun capture(
        name: String,
        dark: Boolean,
        waitForTag: String? = null,
        content: @Composable () -> Unit,
    ) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { content() } }
        }
        compose.waitUntil(TIMEOUT) {
            if (waitForTag != null) {
                compose.onAllNodes(hasTestTag(waitForTag)).fetchSemanticsNodes().isNotEmpty()
            } else {
                compose.onAllNodes(hasContentDescription(PLANK)).fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PLANK = "Books, 0 of 26"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
