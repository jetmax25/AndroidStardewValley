package com.pickledgames.stardewvalleyguide.ui.map

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDomain
import com.pickledgames.stardewvalleyguide.itemdetail.TablePrice
import com.pickledgames.stardewvalleyguide.map.MapFocus
import com.pickledgames.stardewvalleyguide.map.MapLayer
import com.pickledgames.stardewvalleyguide.map.MapPlaces
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailScreen
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailTags
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailScreen
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailStrings
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerMapLink
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersDependencies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-524's goldens: `villagers_detail_show_on_map_light` (the top of Abigail's page with no farm, as
 * `villager_detail_light`, its "Show on map (9:00 AM)" row under Schedule and Events) and `itemdetail_show_on_map_light`
 * (Grape `(O)398` on a summer farm, as the app draws it: Grape is in `Crops.json`, so it has the "Crops details" domain
 * button and "Show on map" is alone on its own line above "Add to to-do" and "Crops details", iOS
 * `ItemDetailView.buttons`; the other placement, beside "Add to to-do", is
 * `ItemDetailScreenTest.showOnMapSitsAsIOSDoes`). The densities and sizes are those of `VillagerDetailScreenshotTest` and
 * `ItemDetailScreenshotTest`, whose sprites are drawn tie-free there, so each compares exactly on the Mac and Linux.
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShowOnMapScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("show-on-map-shots", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Whether the screen is composed; [closeScreen] takes it away first (A15). */
    private var composed by mutableStateOf(true)

    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    @After
    fun closeScreen() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    @Test
    @Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
    fun villager_light() {
        val deps = VillagersDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(
                context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
            ),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            showOnMap = { VillagerMapLink(MapPlaces.VILLAGER_MAP_LINK_TITLE) {} },
            feedback = FeedbackComposer(NoMail),
        )
        compose.registerIdlingResource(artIdle)
        setScreen {
            StardewTheme(darkTheme = false, language = "en") {
                VillagerDetailScreen("Abigail", deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {})
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(VillagerDetailMetric.SHOW_ON_MAP_TAG)).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasContentDescription(VillagerDetailStrings.SCHEDULE)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/villagers_detail_show_on_map_light.png")
    }

    @Test
    @Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1100dp-xhdpi")
    fun item_light() {
        val farmId = runBlocking {
            db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)).also { store.updateContext(it, FarmContext(season = Season.SUMMER)) }
        }
        val farm = runBlocking { store.farms().first().single { it.id == farmId } }
        val viewModel = ItemDetailViewModel(
            GRAPE,
            flowOf(farm.context),
            loadGraph = { guideData.itemGraph() },
            tablePrice = { TablePrice.load(guideData)(it) },
            domainName = { ItemDomain(guideData).name(it) },
            todoLink = flowOf(TodoLink.forEntity(TodoStore(store, farmId, today = { 0 }), GRAPE)),
        )
        val focus = runBlocking { MapPlaces(guideData, store, ChecklistPlayer.HOST).forageMapFocus(GRAPE) }
        assertEquals(MapFocus("forage:backwoods:grape", MapLayer.FORAGE), focus)
        compose.registerIdlingResource(artIdle)
        setScreen {
            StardewTheme(darkTheme = false, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = {}, mapFocus = focus)
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(ItemDetailTags.SHOW_ON_MAP)).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasTestTag(ItemDetailTags.ADD_TO_TODO)).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasText(CROPS_DETAILS)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        // Grape is also a crop (`Crops.json`), so it has the domain button: "Show on map" is alone on its line above it.
        assertEquals(1, compose.onAllNodes(hasText(CROPS_DETAILS)).fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodes(hasText(ItemDetailStrings.SHOW_ON_MAP)).fetchSemanticsNodes().size)
        compose.onRoot().captureRoboImage("src/test/screenshots/itemdetail_show_on_map_light.png")
    }

    private object NoMail : FeedbackEnvironment {
        override fun startActivity(intent: Intent) = Unit
        override fun copyToClipboard(text: String) = Unit
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val GRAPE = "(O)398"
        const val CROPS_DETAILS = "Crops details"

        val composer = FeedbackComposer(NoMail)

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
