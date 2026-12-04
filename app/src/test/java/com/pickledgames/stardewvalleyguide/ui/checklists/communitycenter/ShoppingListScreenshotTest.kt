package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingListBuilder
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The shopping list's goldens (ASV-214, decision A4): [ShoppingListScreen] for a new Spring farm "Test" on the Standard
 * set (the Forage plank and the start of Crops: sprites, "Name ×N" lines with their details), light and dark; and light
 * with "Out of season" opened (its toggle row, its lines with "Next in …" and the Traveling Cart line) under the search
 * "summer", which leaves no in-season line; and light with nothing left in season (the note header over the collapsed
 * "Show N…" row). Same size as the list's goldens (`w410dp-h1000dp-xhdpi`), where the
 * sprites, icons and plank draw at whole multiples, so they compare exactly on macOS and Linux CI. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class ShoppingListScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cc-shopping-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
    }

    @Test fun shopping_light() = capture("cc_shopping_light", dark = false)

    @Test fun shopping_dark() = capture("cc_shopping_dark", dark = true)

    @Test fun outOfSeasonOpen_light() = capture("cc_shopping_out_of_season_open_light", dark = false, openOutOfSeason = true)

    /**
     * Light, a farm with nothing left in season (the new Spring farm's real list, its in-season lines dropped): the
     * note header "Nothing left to fill this season", then "Out of season" collapsed under its "Show N…" row (ASV-337).
     */
    @Test
    fun nothingInSeason_collapsed_light() {
        val list = runBlocking {
            val farm = farmStore.farms().first().single { it.id == farmId }
            val rooms = CommunityCenterRooms(farmStore, deps.guideData).rooms(farm).first()
            BundleShoppingListBuilder.of(deps.guideData).build(rooms, Season.SPRING).copy(inSeason = emptyList())
        }
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ShoppingListContent(list = list, store = deps.listDisplayOptions, farmName = "Test Farm", sprite = { null }, onOpen = {})
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(ShoppingListMetric.TOGGLE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/cc_shopping_collapsed_light.png")
    }

    private fun capture(name: String, dark: Boolean, openOutOfSeason: Boolean = false) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { ShoppingListScreen(deps) }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(ShoppingListMetric.LINE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        if (openOutOfSeason) {
            // Searched for "summer" (the bundles it fills), so the opened section's first lines fit in the shot.
            compose.onNode(hasSetTextAction()).performTextInput("summer")
            compose.waitForIdle()
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(ShoppingListMetric.TOGGLE_TAG))
            compose.onNodeWithTag(ShoppingListMetric.TOGGLE_TAG).performClick()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
