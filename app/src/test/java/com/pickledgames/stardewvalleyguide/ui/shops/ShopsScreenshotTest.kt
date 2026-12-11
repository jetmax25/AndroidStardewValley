package com.pickledgames.stardewvalleyguide.ui.shops

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.shops.CartItemsModel
import com.pickledgames.stardewvalleyguide.shops.ShopStockModel
import com.pickledgames.stardewvalleyguide.shops.ShopsCenter
import com.pickledgames.stardewvalleyguide.shops.ShopsListModel
import com.pickledgames.stardewvalleyguide.shops.ShopsTables
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import kotlinx.coroutines.Dispatchers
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
 * The Shops goldens (ASV-513), over the bundled tables and a Room farm on Spring 5, Year 1 (a Friday: the cart is in
 * town and the alert shows): `shops_list_{light,dark}` (the list at 9:00 AM, the alert and its items row) and
 * `shops_cart_items_light` (the cart's bundle items); ASV-514's `shops_stock_{light,dark}` (Pierre's General Store on
 * Spring 1, Year 1, at 9:00 AM: the facts card over the stock). Exact on the Mac and Linux, no threshold (sprint-7a LANES rule 4).
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ShopsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("shops-screenshot-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val center = ShopsCenter(CommunityCenterRooms(store, guideData))

    @Before
    @After
    fun clear() {
        preferences.edit().clear().commit()
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun waitForArt() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
    }

    @Test fun list_light() = captureList("shops_list_light", dark = false)

    @Test fun list_dark() = captureList("shops_list_dark", dark = true)

    @Test fun cart_items_light() = captureCartItems("shops_cart_items_light")

    @Test fun stock_light() = captureStock("shops_stock_light", dark = false)

    @Test fun stock_dark() = captureStock("shops_stock_dark", dark = true)

    private fun spring5() = runBlocking {
        val id = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id) { it.copy(season = Season.SPRING, day = 5, year = 1) }
    }

    private fun captureList(name: String, dark: Boolean) {
        spring5()
        val tables = runBlocking { ShopsTables.load(guideData) }
        val graph = runBlocking { guideData.itemGraph() }
        val model = ShopsListModel.of(
            tables, { graph.item(it)?.name }, store, center,
            ListDisplayOptionsStore.create(context), room.scope(),
        )
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                ShopsListScreen(model, farmName = "Test Farm", search = "", onSearchChange = {})
            }
        }
        compose.waitUntil("the alert", TIMEOUT) { model.state.value.cartAlert != null }
        compose.waitUntil("the items row", TIMEOUT) {
            compose.onAllNodes(hasTestTag(ShopsListMetric.CART_ITEMS_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil("the Blacksmith's row", TIMEOUT) {
            compose.onAllNodes(hasTestTag(StardewTrackerListMetric.rowTag(ShopsListModel.LIST_ID, "blacksmith")))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    /** Pierre's General Store on Spring 1, Year 1 (a Monday) at 9:00 AM: the facts card over the stock. */
    private fun captureStock(name: String, dark: Boolean) {
        runBlocking {
            val id = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
            store.updateContext(id) { it.copy(season = Season.SPRING, day = 1, year = 1) }
        }
        val tables = runBlocking { ShopsTables.load(guideData) }
        val graph = runBlocking { guideData.itemGraph() }
        val model = checkNotNull(
            ShopStockModel.of(
                shopId = "pierres-general-store",
                tables = tables,
                itemName = { graph.item(it)?.name },
                store = store,
                center = center,
                displayOptions = ListDisplayOptionsStore.create(context),
                scope = room.scope(),
            ),
        )
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                ShopStockScreen(model, farmName = "Test Farm")
            }
        }
        compose.waitUntil("the facts", TIMEOUT) { model.state.value.isLoaded }
        compose.waitUntil("the facts card", TIMEOUT) {
            compose.onAllNodes(hasTestTag(ShopStockMetric.FACTS_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun captureCartItems(name: String) {
        spring5()
        val graph = runBlocking { guideData.itemGraph() }
        val model = CartItemsModel.of({ graph.itemNamed(it)?.id }, store, center, room.scope())
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val state by model.state.collectAsState()
                CartItemsScreen(state, graph, onOpen = {})
            }
        }
        compose.waitUntil(TIMEOUT) { model.state.value.isLoaded && model.lines.isNotEmpty() }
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
