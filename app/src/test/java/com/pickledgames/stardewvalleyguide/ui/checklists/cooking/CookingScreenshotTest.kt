package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingSort
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Cooking list's goldens (ASV-219, decision A4): [CookingScreen] on farm "Test" with Fried Egg cooked (so a box
 * shows checked), light and dark with nothing saved, and light with Sort Price, High to low saved. Goldens live in
 * `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CookingScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cooking-screenshot-test", Context.MODE_PRIVATE),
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
        )
    }

    @After
    fun closeDatabase() = db.close()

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

    private fun capture(name: String, dark: Boolean) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { CookingScreen(deps) }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CookingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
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
