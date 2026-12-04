package com.pickledgames.stardewvalleyguide.ui.extras

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.extras.ExtrasProgress
import com.pickledgames.stardewvalleyguide.extras.PondListModel
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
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
 * The Fish Ponds screens' goldens (ASV-261, decision A4) on farm "Test", Spring 1, year 1: the root light with no pond,
 * the Fish list light and dark, and Goby's pond page light with a pond at capacity 3 (the capacity card, the open
 * population-3 quest, every quest and the produce). Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class FishPondsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("fish-ponds-screenshot-test", Context.MODE_PRIVATE),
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
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
    }

    @Test fun root_light() = capture("fish_ponds_root_light", dark = false, hasTestTag("extras.ponds.root.Fish")) {
        WithTestShell(deps.farmStore, deps.guideData) { FishPondsRootScreen(deps, ShellTab.Farm) }
    }

    @Test fun fishList_light() = capture("fish_ponds_fish_list_light", dark = false, aFishRow) {
        WithTestShell(deps.farmStore, deps.guideData) { PondListScreen(deps, ShellTab.Farm, FishPondsRoutes.FISH_KIND) }
    }

    @Test fun fishList_dark() = capture("fish_ponds_fish_list_dark", dark = true, aFishRow) {
        WithTestShell(deps.farmStore, deps.guideData) { PondListScreen(deps, ShellTab.Farm, FishPondsRoutes.FISH_KIND) }
    }

    @Test fun pondDetail_light() {
        runBlocking { ExtrasProgress(farmStore, farmId).setCapacity("goby", 3) }
        capture("fish_pond_detail_light", dark = false, hasTestTag(FishPondTags.CAPACITY)) {
            WithTestShell(deps.farmStore, deps.guideData) { FishPondScreen(deps, ShellTab.Farm, "goby") }
        }
    }

    private fun capture(name: String, dark: Boolean, waitFor: SemanticsMatcher, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { content() }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(waitFor).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Any row of the Fish list: the list has drawn its rows. */
        val aFishRow = SemanticsMatcher("a Fish list row") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag).orEmpty()
                .startsWith(StardewTrackerListMetric.rowTag(PondListModel.FISH_LIST_ID, ""))
        }

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
