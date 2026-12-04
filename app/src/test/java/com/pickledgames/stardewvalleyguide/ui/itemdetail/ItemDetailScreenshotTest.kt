package com.pickledgames.stardewvalleyguide.ui.itemdetail

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDomain
import com.pickledgames.stardewvalleyguide.itemdetail.ItemStatus
import com.pickledgames.stardewvalleyguide.itemdetail.TablePrice
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The item screen's goldens (ASV-131, decision A4) over the shipped tables, on a summer farm: Parsnip
 * out of season (light and dark), Parsnip with "Show all seasons" on, Fried Egg (a price from the
 * recipe table, no source) and an id the guide does not have; Pufferfish's "Your status" (ASV-133, light
 * and dark) on a new farm with "Caught" checked; ASV-132's "Loved by" and "Needed for" on Prismatic Shard
 * (33 tiles), Parsnip and Coffee Bean (nothing needed, no plank). Each item has its domain button and, beside it, ASV-430's
 * "Add to to-do" over the farm's to-dos (none added). A phone's width, tall
 * enough for the whole screen. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug`
 * rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1100dp-xhdpi")
class ItemDetailScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val guideData = GuideDataTestFiles.guideData()
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("item-detail-shots", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val itemStatus = ItemStatus(store, guideData)

    @Test fun parsnip_light() = capture("item_parsnip_light", "(O)24", "Parsnip", dark = false)
    @Test fun parsnip_dark() = capture("item_parsnip_dark", "(O)24", "Parsnip", dark = true)
    @Test fun parsnip_allSeasons_light() = capture("item_parsnip_all_seasons_light", "(O)24", "Parsnip", dark = false) {
        compose.onNodeWithText("Show all seasons").performClick()
    }
    @Test fun friedEgg_light() = capture("item_fried_egg_light", "(O)194", "Fried Egg", dark = false)
    @Test fun missing_light() = capture("item_missing_light", "(O)does-not-exist", "Item", dark = false)
    @Test fun pufferfishStatus_light() = pufferfish("item_pufferfish_status_light", dark = false)
    @Test fun pufferfishStatus_dark() = pufferfish("item_pufferfish_status_dark", dark = true)

    // ASV-132: "Loved by" and "Needed for", tall enough to show both sections whole.
    @Test @Config(qualifiers = "w411dp-h3400dp-xhdpi")
    fun prismaticShard_light() = capture("item_prismatic_shard_light", "(O)74", "Prismatic Shard", dark = false, waitRow = "Abigail", options = PORTRAITS)

    @Test @Config(qualifiers = "w411dp-h1600dp-xhdpi")
    fun parsnipNeeded_light() = capture("item_parsnip_needed_light", "(O)24", "Parsnip", dark = false, waitRow = "Parsnip Soup")

    @Test @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun coffeeBean_light() =
        capture("item_coffee_bean_light", "(O)433", "Coffee Bean", dark = false, waitRow = "Nothing listed in the guide yet.")

    /** Pufferfish with "Caught" checked and its Specialty Fish Bundle row not, so both boxes show. */
    private fun pufferfish(name: String, dark: Boolean) {
        runBlocking { store.toggleCompleted(farmId, TrackerDomains.FISH, "(O)128") }
        capture(name, "(O)128", "Pufferfish", dark, waitRow = "Specialty Fish Bundle")
    }

    /** A new summer farm: every item's status rows read from it. */
    private val farmId: Long by lazy {
        runBlocking {
            db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)).also { store.updateContext(it, FarmContext(season = Season.SUMMER)) }
        }
    }

    private fun capture(
        name: String,
        id: String,
        title: String,
        dark: Boolean,
        waitRow: String? = null,
        options: RoborazziOptions = SPRITES,
        before: () -> Unit = {},
    ) {
        val created = farmId // created before the read below
        val farm = runBlocking { store.farms().first().single { it.id == created } }
        val viewModel = ItemDetailViewModel(
            id,
            flowOf(farm.context),
            loadGraph = { guideData.itemGraph() },
            tablePrice = { TablePrice.load(guideData)(it) },
            status = itemStatus.entries(farm, id),
            toggleStatus = itemStatus::toggle,
            domainName = { ItemDomain(guideData).name(it) },
            todoLink = flowOf(TodoLink.forEntity(TodoStore(store, created, today = { 0 }), id)),
        )
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = {})
            }
        }
        // The tables load on the IO dispatcher, which the idling check does not see.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() &&
                (waitRow == null || compose.onAllNodesWithContentDescription(waitRow).fetchSemanticsNodes().isNotEmpty())
        }
        before()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    private companion object {
        val composer = FeedbackComposer(
            object : FeedbackEnvironment {
                override fun startActivity(intent: Intent) = Unit
                override fun copyToClipboard(text: String) = Unit
            },
        )

        /**
         * The sprite and the coin draw nearest-neighbour; Linux CI may sample a source row of a
         * non-integer-scaled sprite differently from macOS (as `ShellScreenshotTest.SPRITES`). 0.05%
         * of an 822 by 2200 shot is about 900 pixels; a changed line of text differs by thousands.
         */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        /**
         * Prismatic Shard's 33 portraits: Linux CI resampled about 8,300 of its 822 by 6800 pixels
         * (0.15%, all inside the tiles; PR #87's first run). 0.25% is about 14,000 pixels; a missing
         * tile or a changed row differs by more.
         */
        val PORTRAITS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0025f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
