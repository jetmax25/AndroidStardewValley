package com.pickledgames.stardewvalleyguide.ui.calendar

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.calendar.FestivalDetailModel
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.calendar.FestivalTestBed
import com.pickledgames.stardewvalleyguide.calendar.FestivalsListModel
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The festival screens' goldens (ASV-508) over the real tables: `calendar_festivals_light` / `_dark` (the Festivals
 * list on a new farm's date, Spring 1, year 1: the header and the 11 rows, next first) and
 * `calendar_festival_detail_light` / `_dark` (the Luau's page on a farm on Summer 1, year 1: the facts card, "Bring
 * this" and its unchecked soup row, "Shop" and its rows, "Tips" in one card), and `calendar_festival_detail_egg_light` /
 * `_dark` (the Egg Festival's page on Spring 1, year 1: a bring row with its Strawberry Seeds chip), and
 * `calendar_festival_prize_shop_light` / `_dark` (ASV-509: the Desert Festival's page with its Calico Egg shop at "I have
 * 100", the rows costing 100 or less marked "Affordable"). No sprite is scaled, so the shots are
 * exact on every platform: no threshold. `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1120dp-xhdpi")
class FestivalScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("festival-screenshot-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val guideData = GuideDataTestFiles.guideData()

    @After
    fun tearDown() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
        scope.cancel()
        prefs.edit().clear().commit()
    }

    @Test fun festivals_light() = captureList("calendar_festivals_light", dark = false)

    @Test fun festivals_dark() = captureList("calendar_festivals_dark", dark = true)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun festival_detail_light() = captureDetail("calendar_festival_detail_light", dark = false)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun festival_detail_dark() = captureDetail("calendar_festival_detail_dark", dark = true)

    private fun captureList(name: String, dark: Boolean) {
        val tables = runBlocking { FestivalTables.load(guideData) }
        val model = FestivalsListModel(tables, flowOf(null), ListDisplayOptionsStore(prefs), scope)
        compose.waitUntil(TIMEOUT) { model.state.value.isLoaded }
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                FestivalsListScreen(model, farmName = "Home Farm", search = "", onSearchChange = {})
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(FestivalsListMetric.rowTag("egg-festival"))).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    @Config(qualifiers = "w411dp-h1600dp-xhdpi")
    fun festival_detail_egg_light() =
        captureDetail("calendar_festival_detail_egg_light", dark = false, id = "egg-festival", start = Season.SPRING to 1)

    @Test
    @Config(qualifiers = "w411dp-h1600dp-xhdpi")
    fun festival_detail_egg_dark() =
        captureDetail("calendar_festival_detail_egg_dark", dark = true, id = "egg-festival", start = Season.SPRING to 1)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun festival_prize_shop_light() = capturePrizeShop("calendar_festival_prize_shop_light", dark = false)

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xhdpi")
    fun festival_prize_shop_dark() = capturePrizeShop("calendar_festival_prize_shop_dark", dark = true)

    /** ASV-509: the Desert Festival's page on Spring 1, year 1, with "I have 100" Calico Eggs. */
    private fun capturePrizeShop(name: String, dark: Boolean) =
        captureDetail(name, dark, id = "desert-festival", start = Season.SPRING to 1, prizeShopHave = 100)

    private fun captureDetail(
        name: String,
        dark: Boolean,
        id: String = "luau",
        start: Pair<Season, Int> = Season.SUMMER to 1,
        prizeShopHave: Int = 0,
    ) {
        val bed = FestivalTestBed(room, "festival-screenshot-$name", start = start)
        val model = runBlocking {
            val tables = FestivalTables.load(guideData)
            val items = guideData.itemGraph()
            checkNotNull(
                FestivalDetailModel.of(id, tables, bed.store, ChecklistPlayer.HOST, { id -> items.item(id)?.name }, scope),
            )
        }
        compose.waitUntil(TIMEOUT) { model.state.value.isLoaded }
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                FestivalDetailScreen(model, farmName = "Home Farm", onToggle = {}, prizeShopHave = prizeShopHave)
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(FestivalDetailMetric.ROOT_TAG)).fetchSemanticsNodes().isNotEmpty()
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
