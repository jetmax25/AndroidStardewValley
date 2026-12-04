package com.pickledgames.stardewvalleyguide.ui.quests

import android.app.Application
import android.content.Context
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
 * The quest page's goldens (ASV-253, decision A4) on farm "Test": "A Dark Reagent" light and dark on Spring 1, year 1
 * (requirements, rewards, no box yet: its letter comes on Winter 12), and "A Curious Substance" under way on Fall 2,
 * year 1 (its card with "Complete" and "Remove", no Requirements plank). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class QuestDetailScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    // ASV-263: closed only after the screen and every reader stopped.
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("quest-detail-screenshot-test", Context.MODE_PRIVATE),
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

    @Test fun detail_light() {
        farm()
        capture("quest_detail_light", dark = false, id = DARK_REAGENT, waitFor = REQUIREMENTS)
    }

    @Test fun detail_dark() {
        farm()
        capture("quest_detail_dark", dark = true, id = DARK_REAGENT, waitFor = REQUIREMENTS)
    }

    @Test fun detailActive_light() {
        farm(day = 2, season = "fall")
        // Due Fall 8, year 1 (absolute day 63): "6 days left" on Fall 2.
        runBlocking { farmStore.setValue(farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, CURIOUS, 63) }
        capture("quest_detail_active_light", dark = false, id = CURIOUS, waitFor = CARD_LABEL)
    }

    private fun capture(name: String, dark: Boolean, id: String, waitFor: String) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { QuestDetailScreen(deps, ShellTab.Checklists, id) } }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(waitFor)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val DARK_REAGENT = "a-dark-reagent"
        const val CURIOUS = "a-curious-substance"
        const val REQUIREMENTS = "Requirements"
        const val CARD_LABEL = "A Curious Substance, Town board · 6 days left, Due Fall 8, year 1"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
