package com.pickledgames.stardewvalleyguide.shops

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.calendar.assertEventually
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-511: [ShopStockModel] over the bundled tables, a fixed farm and a fake Center (iOS `ShopsTestBed`), the list
 * choices in Robolectric prefs. Ports iOS `ShopStockViewModelTests` (`ShopsViewModelTests.swift:126-204` at
 * `034ccf35`) by name. No database: the farm and the Center are flows the test sets, as iOS's `LocalFarmContext` and
 * `ccRestored` closure.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShopStockModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("shop-stock-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(preferences)
    private val farm = MutableStateFlow<StoredFarm?>(ShopsFixtures.farm(day = 1, season = Season.SPRING))
    private val ccRestored = MutableStateFlow(false)
    private val opened = mutableListOf<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    private fun setFarm(day: Int, season: Season) {
        farm.value = ShopsFixtures.farm(day, season)
    }

    private fun stockOrNull(id: String, time: Int = ShopTime.DEFAULT_TIME): ShopStockModel? = ShopStockModel.of(
        id, time, ShopsFixtures.bundled, ShopsFixtures.itemName, farm, { ccRestored }, displayOptions, scope,
    )?.also { model -> model.openItemHandler = { opened += it } }

    /** The page of [id], read once (iOS `bed.stock(_:time:)`). */
    private fun stock(id: String, time: Int = ShopTime.DEFAULT_TIME): ShopStockModel {
        val model = checkNotNull(stockOrNull(id, time)) { "no $id in Shops.json" }
        model.state.assertEventually(true, "$id loads") { it.isLoaded }
        return model
    }

    private fun ShopStockModel.rows(): List<ShopStockRow> = state.value.rows

    private fun ShopStockModel.select(section: String, choice: String) =
        menu.sections.single { it.title == section }.choices.single { it.title == choice }.select()

    private fun ShopStockModel.showsParsnip(): Boolean = state.value.visibleRows.any { it.title == "Parsnip Seeds" }

    /** AC6: with "Relevant now" on in Summer, a Spring-only seed is hidden from Pierre's stock; "Show all" shows it. */
    @Test
    fun relevantNowInSummerHidesASpringOnlySeed() {
        setFarm(1, Season.SUMMER)
        val model = stock("pierres-general-store")
        val parsnip = model.rows().single { it.title == "Parsnip Seeds" }
        assertEquals("Spring", parsnip.subtitle)
        assertEquals(false, parsnip.relevantNow)
        assertTrue("relevant now is on by default", TrackerListState.relevantNow(model.menu.options.value))
        assertFalse("a Spring-only seed shows in Summer", model.showsParsnip())
        assertTrue("an all-year row is hidden", model.state.value.visibleRows.any { it.title == "Sugar" })
        assertEquals("no Completed section", listOf("Sort", "Relevant now"), model.menu.sections.map { it.title })
        model.select("Relevant now", "Show all")
        model.state.assertEventually(true, "Show all shows the seed") { model.showsParsnip() }
        setFarm(1, Season.SPRING)
        model.select("Relevant now", "Relevant now")
        model.state.assertEventually(true, "Spring hides a Spring seed") { model.showsParsnip() }
        assertEquals(true, model.rows().single { it.title == "Parsnip Seeds" }.relevantNow)
    }

    /**
     * An item row opens its item through the host with its own id; a row the table could not name to one item
     * (Wallpaper, Flooring) opens nothing and is text; Pierre's Grass Starter recipe opens the Grass Starter its id
     * names.
     */
    @Test
    fun anItemRowOpensItsItemAndANullRowIsText() {
        val model = stock("pierres-general-store")
        val rows = model.rows()
        val parsnip = rows.single { it.title == "Parsnip Seeds" }
        assertEquals("(O)472", parsnip.linkedItemId)
        model.openItem(checkNotNull(parsnip.linkedItemId))
        assertEquals(listOf("(O)472"), opened)
        assertNull(rows.single { it.title == "Wallpaper" }.linkedItemId)
        assertNull(rows.single { it.title == "Flooring" }.linkedItemId)
        assertEquals(listOf("Items", "Recipes"), rows.filter { it.title == "Grass Starter" }.map { it.sectionTitle })
        assertEquals(listOf("(O)297", "(O)297"), rows.filter { it.title == "Grass Starter" }.map { it.linkedItemId })
        assertEquals("two rows share an id", rows.size, rows.map { it.id }.toSet().size)
        assertTrue("a stock row draws a box", rows.all { !it.isToggleable && !it.isCompleted })
    }

    @Test
    fun pricesReadInTheirCurrency() {
        assertEquals("20g", stock("pierres-general-store").rows().single { it.title == "Parsnip Seeds" }.trailingText)
        assertEquals("25,000g", stock("carpenters-shop").rows().single { it.title == "Deluxe Barn" }.trailingText)
        val casino = stock("casino").rows()
        assertTrue(casino.isNotEmpty())
        assertTrue(casino.map { it.trailingText }.toString(), casino.all { it.trailingText.endsWith(" Qi Coins") })
        assertEquals("5 × Iridium Ore", stock("desert-trader").rows().single { it.title == "Mega Bomb" }.trailingText)
    }

    /** A shop that sells several kinds shows each under its kind's plank; recipes whose id is an item open it. */
    @Test
    fun kindsAreSectionsAndRecipesLinkTheirItem() {
        val rows = stock("carpenters-shop").rows()
        assertEquals(setOf("Items", "Recipes", "Buildings"), rows.mapNotNull { it.sectionTitle }.toSet())
        assertEquals("(O)328", rows.single { it.title == "Wood Floor" }.linkedItemId)
        assertNull(rows.single { it.title == "Barn" }.linkedItemId)
        assertTrue("one kind: no plank", stock("blacksmith").rows().all { it.sectionTitle == null })
        val animals = stock("marnies-ranch").rows().filter { it.sectionTitle == "Animals" }
        assertTrue(animals.isNotEmpty())
        assertEquals(setOf<String?>(null), animals.map { it.linkedItemId }.toSet())
    }

    @Test
    fun theFactsCardSaysWhoWhereWhenAndTheNotes() {
        setFarm(3, Season.SPRING)
        val pierre = stock("pierres-general-store", time = 1000)
        assertEquals("Pierre's General Store", pierre.title)
        assertEquals(
            listOf(
                "Run by Pierre, Pelican Town",
                "Hours: 9:00 AM to 5:00 PM",
                "Open Monday, Tuesday, Thursday, Friday, Saturday and Sunday",
                "At 10:00 AM: Closed on Wednesdays",
                "Opens on Wednesdays too once the Community Center bundles are finished.",
                "The counter closes at 5:00 PM; the building stays open until 9:00 PM.",
            ),
            pierre.facts.split("\n"),
        )
        val cart = stock("traveling-cart")
        assertTrue(cart.rows().isEmpty())
        assertTrue(cart.facts, cart.facts.contains("Open Friday and Sunday"))
        assertTrue(cart.facts, cart.facts.contains(ShopStockModel.NO_STOCK_TEXT))
        assertFalse(cart.facts, cart.facts.contains(ShopStockModel.ROTATING_STOCK_TEXT))
        assertNull(stockOrNull("nope"))
    }

    /**
     * Beyond iOS's cases: a shop whose stock rotates and lists some says so; a farm change (its day, its Center, a
     * switch) re-reads the status, and a state never pairs one farm's day with another farm's Center.
     */
    @Test
    fun aFarmChangeReReadsTheDayAndTheCenter() {
        val carpenter = stock("carpenters-shop")
        assertTrue(carpenter.facts, carpenter.facts.endsWith("\n" + ShopStockModel.ROTATING_STOCK_TEXT))
        assertEquals(1, carpenter.facts.split("\n").count { it == ShopStockModel.ROTATING_STOCK_TEXT })

        setFarm(3, Season.SPRING)
        val pierre = stock("pierres-general-store", time = 1000)
        pierre.state.assertEventually("Closed on Wednesdays") { it.status?.text }
        ccRestored.value = true
        pierre.state.assertEventually("Open until 5:00 PM", "the Center lifts Wednesday") { it.status?.text }
        ccRestored.value = false
        pierre.state.assertEventually("Closed on Wednesdays", "the Center is re-read") { it.status?.text }
        setFarm(4, Season.SPRING)
        pierre.state.assertEventually("Open until 5:00 PM", "Thursday is re-read") { it.status?.text }
        ccRestored.value = true

        val other = MutableStateFlow(false)
        val restoredByFarm = mapOf(ShopsFixtures.FARM_ID to ccRestored, 2L to other)
        val model = checkNotNull(
            ShopStockModel.of(
                "pierres-general-store", 1000, ShopsFixtures.bundled, ShopsFixtures.itemName, farm,
                { restoredByFarm.getValue(it.id) }, displayOptions, scope,
            ),
        )
        setFarm(3, Season.SPRING)
        model.state.assertEventually(ShopsFixtures.FARM_ID to "Open until 5:00 PM") { it.farmId to it.status?.text }
        val seen = CopyOnWriteArrayList<Pair<Long?, String?>>()
        val recorder = scope.launch { model.state.collect { seen += it.farmId to it.status?.text } }
        farm.value = ShopsFixtures.farm(3, Season.SPRING, id = 2L)
        model.state.assertEventually(2L to "Closed on Wednesdays", "farm 2's Center is not restored") {
            it.farmId to it.status?.text
        }
        recorder.cancel()
        assertTrue("farm 2's day was paired with farm 1's restored Center: $seen", (2L to "Open until 5:00 PM") !in seen)
        assertTrue("the recorder saw farm 2: $seen", (2L to "Closed on Wednesdays") in seen)
        assertNotNull(model.state.value.status)
    }

    @Test
    fun allSevenDaysReadEveryDay() {
        assertEquals("every day", ShopsText.days(FarmWeekday.entries))
        assertEquals("every day", ShopsText.days(FarmWeekday.entries.reversed()))
        assertEquals("Friday and Sunday", ShopsText.days(listOf(FarmWeekday.SUNDAY, FarmWeekday.FRIDAY)))
    }

    /**
     * Beyond iOS's cases (every bundled recipe names a known item, so the bundled tables cannot show it): a recipe
     * whose ref id the item graph does not know opens nothing, and an item price whose currency item it does not know
     * reads "items".
     */
    @Test
    fun aRecipeOrCurrencyTheGraphDoesNotKnowIsText() {
        val day = ShopsFixtures.farm(1, Season.SPRING).context
        val catalog = ShopsCatalog(ShopsFixtures.bundled, ShopsFixtures.itemName, day, false)
        fun stock(kind: StockKind, refId: String?, currency: StockCurrency, currencyItemId: String?) =
            ShopStock(kind, null, refId, "Fixture", 5, currency, currencyItemId, emptyList(), null)
        fun recipe(refId: String?) = stock(StockKind.RECIPE, refId, StockCurrency.GOLD, null)
        fun paidIn(itemId: String) = stock(StockKind.ITEM, null, StockCurrency.ITEM, itemId)
        assertEquals("(O)297", catalog.linkedItem(recipe("(O)297")))
        assertNull(catalog.linkedItem(recipe("(O)no-such-item")))
        assertNull(catalog.linkedItem(recipe(null)))
        assertEquals("5 × items", catalog.price(paidIn("(O)no-such-item")))
        assertEquals("5 × Iridium Ore", catalog.price(paidIn("(O)386")))
    }
}
