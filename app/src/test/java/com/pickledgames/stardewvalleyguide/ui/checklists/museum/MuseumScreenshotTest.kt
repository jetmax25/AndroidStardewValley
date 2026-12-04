package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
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
 * The Museum list's goldens (ASV-215, decision A4): [MuseumScreen] on farm "Test" with the Ruby donated
 * (so a box shows checked and the Minerals plank reads 1 / 53), light and dark with nothing saved, and light with
 * Kind "Lost Books" chosen; and the museum detail (ASV-216, [MuseumDetailScreen]) of the donated Ruby (price, seven
 * places, "Mark Not Donated") light and dark, and of the first lost book (no price, "—") light. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites
 * them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class MuseumScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    // ASV-263: closed only after the screen and every reader stopped; the store's writes run on its thread.
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("museum-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.MUSEUM, "mineral:ruby", true) }
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            // ASV-352: a composer, so the detail pages draw their bar Report as the shell's do.
            feedback = FeedbackComposer(NoMail),
        )
    }

    @Test fun list_light() = capture("museum_list_light", dark = false)

    @Test fun list_dark() = capture("museum_list_dark", dark = true)

    @Test fun lostBooks_light() = capture("museum_list_lost_books_light", dark = false) {
        compose.onNode(
            hasContentDescription("Lost Books") and hasClickAction() and
                !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
                hasAnyAncestor(hasContentDescription(MuseumModel.KIND_TITLE)),
        ).performClick()
    }

    @Test fun detail_light() = captureDetail("museum_detail_light", "mineral:ruby", dark = false, options = SPRITES)

    @Test fun detail_dark() = captureDetail("museum_detail_dark", "mineral:ruby", dark = true, options = SPRITES)

    /** The book's sprite lands on whole pixels: Linux CI matched it exactly (PR #122), so it stays exact. */
    @Test fun detailLostBook_light() = captureDetail("museum_detail_lost_book_light", "lostbook:1", dark = false)

    private fun captureDetail(name: String, id: String, dark: Boolean, options: RoborazziOptions = RoborazziOptions()) {
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { MuseumDetailScreen(deps, ShellTab.Checklists, id) }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription(MuseumStrings.LOCATIONS)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    private fun capture(name: String, dark: Boolean, before: () -> Unit = {}) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { MuseumScreen(deps, ShellTab.Checklists) }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(MuseumListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        before()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /**
         * The Ruby detail's framed sprite draws nearest-neighbour at a non-integer scale; Linux CI samples one source
         * column differently from macOS (about 105 of 820 by 2000 pixels, PR #122's first run). The same value as
         * `ItemDetailScreenshotTest.SPRITES`: 0.05% is about 820 pixels, so it catches a missing row, plank or line of
         * text, but not necessarily a single changed glyph (a digit of the price): the screen test asserts that text.
         */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
