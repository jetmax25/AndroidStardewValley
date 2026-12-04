package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingSort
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
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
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
 * The Cooking list's goldens (ASV-219, decision A4): [CookingScreen] on farm "Test" with Fried Egg cooked (so a box
 * shows checked), light and dark with nothing saved, and light with Sort Price, High to low saved. ASV-220: the dish
 * detail ([CookingDetailScreen]) of Fried Egg (cooked, so the foot reads "Mark Incomplete") light and dark, and of
 * Sashimi (its inert "Fish" tile) light. Goldens live in
 * `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CookingScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cooking-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        // Fried Egg's legacyKey.
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.COOKED_DISHES, "28", true) }
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            // ASV-352: a composer, so the detail pages draw their bar Report as the shell's do.
            feedback = FeedbackComposer(NoMail),
        )
    }

    @Test fun list_light() = capture("cooking_list_light", dark = false)

    @Test fun list_dark() = capture("cooking_list_dark", dark = true)

    @Test fun priceHigh_light() {
        listOptions.save(
            ListDisplayOptions()
                .withCustomSort(CookingSort.PRICE.raw)
                .withExtra(CookingModel.ORDER_EXTRA, CookingModel.HIGH_FIRST_VALUE),
            CookingModel.LIST_ID,
        )
        capture("cooking_list_price_high_light", dark = false)
    }

    @Test fun detail_light() = captureDetail("cooking_detail_light", "(O)194", dark = false)

    @Test fun detail_dark() = captureDetail("cooking_detail_dark", "(O)194", dark = true)

    @Test fun detailSashimi_light() = captureDetail("cooking_detail_sashimi_light", "(O)227", dark = false)

    private fun capture(name: String, dark: Boolean) =
        shoot(name, dark, CookingListMetric.ROW_TAG, options = null) { WithTestShell(deps.farmStore, deps.guideData) { CookingScreen(deps) } }

    private fun captureDetail(name: String, itemId: String, dark: Boolean) =
        shoot(name, dark, CookingDetailMetric.TOGGLE_TAG, options = STATS_ICONS) { WithTestShell(deps.farmStore, deps.guideData) { CookingDetailScreen(itemId, deps) } }

    private fun shoot(
        name: String,
        dark: Boolean,
        readyTag: String,
        options: RoborazziOptions?,
        content: @Composable () -> Unit,
    ) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { content() }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(readyTag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        val path = "src/test/screenshots/$name.png"
        if (options == null) compose.onRoot().captureRoboImage(path) else compose.onRoot().captureRoboImage(path, options)
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /**
         * The dish detail draws its sprites nearest-neighbour at non-integer scales (the stats block's Health and Energy
         * crosses, ASV-210's `StardewStatsMetric.valueIcon`, and the header sprite); Linux CI samples a source row or
         * column of them differently from macOS. First CI run (PR #126, run 46731230834): 59 / 58 px (Fried Egg light /
         * dark: 58 in the two crosses, 1 backdrop pixel) and 100 px (Sashimi: 58 in the crosses, 41 in one column of
         * the header sprite, 1 backdrop pixel) of 820 x 2000 px. 0.01% (164 px) admits that and nothing the size of a
         * word.
         */
        val STATS_ICONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0001f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
