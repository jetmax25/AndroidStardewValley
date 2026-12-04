package com.pickledgames.stardewvalleyguide.ui.quests

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.quests.QuestsDomains
import com.pickledgames.stardewvalleyguide.quests.SpecialOrderBoard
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
 * The Quests screens' goldens (ASV-252, decision A4) on farm "Test": on Spring 1, year 1 the story list light and
 * dark with nothing done and with "A Curious Substance" under way (its card, requirement row and buttons pinned); on
 * Fall 2, year 1 the town board's list. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class QuestsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("quests-screenshot-test", Context.MODE_PRIVATE),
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
    }

    /** Farm "Test" on [season] [day], year 1: the current farm. */
    private fun farm(day: Int = 1, season: String = "spring") {
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = day, season = season))
    }

    @Test fun list_light() {
        farm()
        capture("quests_list_light", dark = false, waitFor = STORY_PLANK) { story() }
    }

    @Test fun list_dark() {
        farm()
        capture("quests_list_dark", dark = true, waitFor = STORY_PLANK) { story() }
    }

    @Test fun listActive_light() {
        farm()
        // Due Spring 8, year 1: "7 days left".
        runBlocking { farmStore.setValue(farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, CURIOUS, 7) }
        capture("quests_list_active_light", dark = false, waitFor = CARD_LABEL) { story() }
    }

    /** On Fall 2, year 1, the town board's first day, so its fall orders are relevant and listed. */
    @Test fun boardTown_light() {
        farm(day = 2, season = "fall")
        capture("quests_board_town_light", dark = false, waitFor = TOWN_PLANK) {
            SpecialOrdersListScreen(deps, ShellTab.Checklists, SpecialOrderBoard.TOWN)
        }
    }

    @Composable
    private fun story() = QuestsListScreen(deps, ShellTab.Checklists)

    private fun capture(name: String, dark: Boolean, waitFor: String, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { content() } }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(waitFor)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val CURIOUS = "a-curious-substance"
        const val STORY_PLANK = "Story quests, 0 of 54"
        const val TOWN_PLANK = "Town special orders, 0 of 18"
        const val CARD_LABEL = "A Curious Substance, Town board · 7 days left, Due Spring 8, year 1"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
