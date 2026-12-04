package com.pickledgames.stardewvalleyguide.checklists.cooking

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-207 over the real `Recipes.json` and an in-memory Room farm store. Ports of iOS `CookingFeatureTests` and
 * `CookingDisplayOptionsTests` (`Packages/CookingFeature/Tests` at `034ccf35`) name their iOS case; the iOS stub
 * loaders are replaced by the real table, so expected values come from it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CookingModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmPreferences = context.getSharedPreferences("cooking-model-farm", Context.MODE_PRIVATE)
    private val listPreferences = context.getSharedPreferences("cooking-model-lists", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), farmPreferences, Dispatchers.Unconfined)
    private val displayOptions = ListDisplayOptionsStore(listPreferences)
    private val guideData = GuideDataTestFiles.guideData()

    private fun model(player: ChecklistPlayer = ChecklistPlayer.HOST) = CookingModel(store, guideData, displayOptions, player)

    /** A co-op farm's players: writes ask the real [CoopPlayers] at write time (ASV-412). */
    private val coop = CoopTestPlayers(store, farmPreferences, CoroutineScope(Dispatchers.Unconfined))

    @Before
    fun clear() {
        farmPreferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    @After
    fun close() = db.close()

    private suspend fun farm(context: FarmContext = FarmContext.NEW_FARM_DEFAULT): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, context)
        return store.farms().first().single { it.id == id }
    }

    /** Every stored row of [farm], as "domain/entity/player completed". */
    private fun stored(farm: StoredFarm): List<String> =
        db.getTrackerProgressDao().allRows(farm.id).map { "${it.domain}/${it.entityId}/${it.playerId} ${it.completed}" }

    /** [stored]'s cooked-dish rows alone (a co-op farm also stores its roster). */
    private fun cooked(farm: StoredFarm): List<String> = stored(farm).filter { it.startsWith("${TrackerDomains.COOKED_DISHES}/") }

    private suspend fun state(model: CookingModel, farm: StoredFarm): CookingState = model.state(farm).first()

    private suspend fun names(model: CookingModel, farm: StoredFarm): List<String> = state(model, farm).recipes.map { it.name }

    private fun choose(model: CookingModel, title: String) {
        val choice = model.menu.sections.flatMap { it.choices }.single { it.title == title }
        choice.select()
    }

    private fun marked(model: CookingModel): List<String> =
        model.menu.sections.flatMap { s -> s.choices.filter { it.isOn }.map { it.title } }

    private fun sectionKeys(model: CookingModel): List<String> = model.menu.sections.map { it.key }

    private fun sort(model: CookingModel, sort: CookingSort, highFirst: Boolean) {
        model.menu.update {
            val metric = if (sort.isMetric) sort.raw else null
            val standard = if (sort == CookingSort.ALPHABETICAL) ListSort.ALPHABETICAL else ListSort.IN_GAME
            it.copy(sort = standard).withCustomSort(metric)
                .withExtra(CookingModel.ORDER_EXTRA, if (highFirst) CookingModel.HIGH_FIRST_VALUE else null)
        }
    }

    // The store

    @Test
    fun eightyOneDishesFromTheRecipesTable() = runBlocking {
        val all = state(model(), farm()).all
        assertEquals(81, all.size)
        val egg = all.single { it.name == "Fried Egg" }
        assertEquals(Dish(28, "(O)194", "Fried Egg", 50, 22, 35, listOf("Starter"), listOf(DishIngredient("Egg", 1, "(O)176")), false), egg)
        assertEquals("28", egg.entityId)
    }

    @Test
    fun cookingFriedEggWritesEventIds28UnderTheViewingPlayerAndASecondPlayersRowIsSeparate() = runBlocking {
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of("eventIds"))
        assertEquals("eventIds", TrackerDomains.COOKED_DISHES)
        val farm = farm(FarmContext(playerCount = 2))
        val host = model()
        // The farmhand's model writes for the player viewed when it writes: farmhand-1, viewed through CoopPlayers.
        val farmhand = model(coop.farmhandViewed(farm.id, "farmhand-1"))
        val egg = state(host, farm).all.single { it.name == "Fried Egg" }

        host.toggle(farm, egg)

        assertEquals(listOf("eventIds/28/ true"), cooked(farm))
        assertTrue(state(host, farm).current(28)!!.isCompleted)
        assertFalse(state(farmhand, farm).current(28)!!.isCompleted)

        farmhand.toggle(farm, egg)
        assertEquals(listOf("eventIds/28/ true", "eventIds/28/farmhand-1 true"), cooked(farm).sorted())

        host.toggle(farm, egg)
        assertFalse(state(host, farm).current(28)!!.isCompleted)
        assertTrue(state(farmhand, farm).current(28)!!.isCompleted)
    }

    /** iOS `testToggleCompletionFlipsFlag`. */
    @Test
    fun toggleCompletionFlipsFlag() = runBlocking {
        val farm = farm()
        val model = model()
        val first = state(model, farm).recipes.first()
        assertFalse(first.isCompleted)
        model.toggle(farm, first)
        assertTrue(state(model, farm).recipes.first().isCompleted)
    }

    // Sorts

    /** iOS `testRealDishesRunInGameOrder` and `testAToZDiffersFromInGameOrder`. */
    @Test
    fun realDishesRunInGameOrderAndAToZDiffers() = runBlocking {
        val farm = farm()
        val model = model()
        val inGame = names(model, farm)
        assertEquals(listOf("Fried Egg", "Omelet", "Salad"), inGame.take(3))
        assertEquals("Moss Soup", inGame.last())

        choose(model, "A–Z")
        val alphabetical = names(model, farm)
        assertEquals(inGame.sorted(), alphabetical)
        assertTrue(inGame != alphabetical)
    }

    /** iOS `testAZSortsByNameEitherWay`: High / Low does not reverse A–Z. */
    @Test
    fun aToZSortsByNameEitherWay() = runBlocking {
        val farm = farm()
        val model = model()
        sort(model, CookingSort.ALPHABETICAL, highFirst = false)
        val names = names(model, farm)
        assertEquals(names.sorted(), names)
        sort(model, CookingSort.ALPHABETICAL, highFirst = true)
        assertEquals(names, names(model, farm))
    }

    private suspend fun assertSorted(sort: CookingSort, key: (Dish) -> Int) {
        val farm = farm()
        val model = model()
        for (highFirst in listOf(false, true)) {
            sort(model, sort, highFirst)
            val list = state(model, farm).recipes
            assertEquals(81, list.size)
            list.zipWithNext().forEach { (a, b) ->
                val ka = key(a)
                val kb = key(b)
                when {
                    ka == kb -> assertTrue("tie ${a.name} / ${b.name} by name (highFirst $highFirst)", a.name < b.name)
                    highFirst -> assertTrue("${a.name} before ${b.name}", ka > kb)
                    else -> assertTrue("${a.name} before ${b.name}", ka < kb)
                }
            }
        }
    }

    /** iOS `testPriceSortBreaksTiesByName`: Price low first, then high first, by `stats.price`, ties A–Z. */
    @Test
    fun priceSortLowThenHighFirstBreaksTiesByName() = runBlocking {
        assertSorted(CookingSort.PRICE) { it.price }
        val model = model()
        val farm = farm()
        sort(model, CookingSort.PRICE, highFirst = false)
        val low = state(model, farm).recipes
        assertEquals(low.minOf { it.price }, low.first().price)
        sort(model, CookingSort.PRICE, highFirst = true)
        val high = state(model, farm).recipes
        assertEquals(high.maxOf { it.price }, high.first().price)
    }

    /** iOS `testEnergySortBreaksTiesByName`. */
    @Test
    fun energySortBreaksTiesByName() = runBlocking { assertSorted(CookingSort.ENERGY) { it.energy } }

    /** iOS `testHealthSortBreaksTiesByName`. */
    @Test
    fun healthSortBreaksTiesByName() = runBlocking { assertSorted(CookingSort.HEALTH) { it.health } }

    /** iOS `testDataHasTiedPrices`: the tie-break above is exercised by the real table. */
    @Test
    fun dataHasTiedPrices() = runBlocking {
        val all = state(model(), farm()).all
        assertTrue(all.map { it.price }.toSet().size < all.size)
    }

    /** iOS `testTiedDishesSortByNameFromAnyInputOrder`. */
    @Test
    fun tiedDishesSortByNameFromAnyInputOrder() {
        val tied = listOf("Pumpkin Soup", "Bean Hotpot", "Maki Roll").map {
            Dish(0, "(O)0", it, energy = 50, health = 20, price = 100, sources = emptyList(), ingredients = emptyList(), isCompleted = false)
        }
        for (sort in listOf(CookingSort.PRICE, CookingSort.ENERGY, CookingSort.HEALTH)) {
            for (highFirst in listOf(false, true)) {
                for (input in listOf(tied, tied.reversed(), listOf(tied[1], tied[0], tied[2]))) {
                    assertEquals(
                        "$sort highFirst $highFirst",
                        listOf("Bean Hotpot", "Maki Roll", "Pumpkin Soup"),
                        CookingModel.sorted(input, sort, highFirst).map { it.name },
                    )
                }
            }
        }
    }

    // Hide completed, current, empty state

    /** iOS `testHideCompletedDropsADishAndShowingBringsItBack`. */
    @Test
    fun hideCompletedDropsADishAndShowingBringsItBack() = runBlocking {
        val farm = farm()
        val model = model()
        val omelet = state(model, farm).all.single { it.name == "Omelet" }
        model.toggle(farm, omelet)

        choose(model, "Hide completed")
        val hidden = names(model, farm)
        assertEquals(80, hidden.size)
        assertFalse("Omelet" in hidden)

        choose(model, "Show completed")
        assertEquals(81, names(model, farm).size)
    }

    /** iOS `testCurrentReadsTheFullListWhileHideCompletedHasRemovedTheRow`. */
    @Test
    fun currentReadsTheFullListWhileHideCompletedHasRemovedTheRow() = runBlocking {
        val farm = farm()
        val model = model()
        choose(model, "Hide completed")
        val row = state(model, farm).recipes.single { it.name == "Omelet" }

        model.toggle(farm, row)

        val now = state(model, farm)
        assertFalse(now.recipes.any { it.name == "Omelet" })
        assertFalse("the row is the old snapshot", row.isCompleted)
        assertTrue(now.current(row.id)!!.isCompleted)
    }

    @Test
    fun theEmptyStateIsAllDoneUnderMissingAndNoMatchesForASearchAndEachWayOutWorks() = runBlocking {
        val farm = farm()
        val model = model()
        assertNull(state(model, farm).emptyState())

        model.search.value = "zzz"
        val searched = state(model, farm)
        assertEquals(emptyList<Dish>(), searched.rows)
        assertEquals(ListEmptyState.NoMatches, searched.emptyState())
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)

        model.search.value = "egg"
        val eggs = state(model, farm).rows.map { it.name }
        assertTrue("Fried Egg" in eggs)
        assertTrue(eggs.all { it.contains("egg", ignoreCase = true) })
        model.search.value = ""

        state(model, farm).all.forEach { model.toggle(farm, it) }
        choose(model, "Hide completed")
        assertEquals(ListEmptyState.AllDone, state(model, farm).emptyState())
        model.resolve(ListEmptyState.AllDone)
        assertTrue(model.menu.options.value.showCompleted)
        assertEquals(81, state(model, farm).rows.size)
    }

    // The menu and the saved entry

    /** iOS `testTheInlinePillsAreMissingAllAndSortIsInTheSheet`. */
    @Test
    fun theInlinePillsAreMissingAllAndSortIsInTheSheet() {
        val model = model()
        assertEquals(listOf("Completed"), CookingModel.PILL_SECTIONS)
        val layout = model.menu.layout(CookingModel.PILL_SECTIONS)
        assertEquals(listOf("Completed"), layout.pills.map { it.key })
        assertEquals(listOf("Missing", "All"), layout.pills.single().choices.map { it.shortTitle })
        assertEquals(listOf("Sort"), layout.sheet.map { it.key })
        assertEquals(listOf("In-game order", "A–Z", "Price", "Energy", "Health"), layout.sheet.single().choices.map { it.title })
        assertEquals(listOf("In-game order", "Show completed"), marked(model))
        assertEquals("Search dishes", CookingModel.PLACEHOLDER)
    }

    /** iOS `testTheOrderOnlyShowsForASortItMeansSomethingTo`. */
    @Test
    fun theOrderSectionIsInTheMenuOnlyWhileTheSortIsPriceEnergyOrHealth() {
        val model = model()
        assertEquals(listOf("Sort", "Completed"), sectionKeys(model))

        for (metric in listOf("Price", "Energy", "Health")) {
            choose(model, metric)
            assertEquals(listOf("Sort", "Completed", "Order"), sectionKeys(model))
            val order = model.menu.sections.single { it.key == ListDisplayOptionsMenu.Section.ORDER_SECTION_KEY }
            assertEquals(listOf("Low to high", "High to low"), order.choices.map { it.title })
            assertEquals("High / Low", order.toggleTitle)
            assertEquals("Low to high", marked(model).last())
        }

        choose(model, "A–Z")
        assertEquals(listOf("Sort", "Completed"), sectionKeys(model))
        choose(model, "Health")
        choose(model, "In-game order")
        assertEquals(listOf("Sort", "Completed"), sectionKeys(model))
    }

    /** iOS `testThePillsAndTheSheetWriteWhatTheMenuWrote`: the entry is `cooking`, with the custom key and `order`. */
    @Test
    fun theSavedEntryIsCookingWithTheCustomSortKeyAndTheOrderExtra() = runBlocking {
        val model = model()
        choose(model, "Price")
        choose(model, "High to low")
        choose(model, "Hide completed")

        val raw = listPreferences.getString("cooking", null)!!
        assertEquals(
            """{"sort":"inGame","showCompleted":false,"extras":{"listDisplayOptions.customSort":"price","order":"high"}}""",
            raw,
        )
        val json = JSONObject(raw)
        assertEquals("inGame", json.getString("sort"))
        assertEquals(false, json.getBoolean("showCompleted"))
        val extras = json.getJSONObject("extras")
        assertEquals(setOf("listDisplayOptions.customSort", "order"), extras.keys().asSequence().toSet())
        assertEquals("price", extras.getString("listDisplayOptions.customSort"))
        assertEquals("high", extras.getString("order"))
        assertEquals(listOf("cooking"), listPreferences.all.keys.toList())

        // A fresh model on the same store reads it back and sorts by it.
        val again = model()
        assertEquals(listOf("Price", "Hide completed", "High to low"), marked(again))
        val shown = state(again, farm())
        assertEquals(CookingSort.PRICE, shown.sort)
        assertTrue(shown.highFirst)

        // Low to high removes the extra.
        choose(again, "Low to high")
        assertFalse(JSONObject(listPreferences.getString("cooking", null)!!).getJSONObject("extras").has("order"))
    }

    /** iOS `testAChoiceSavedByTheMenuShowsAsSelectedPillsAndSheetChoices`. */
    @Test
    fun aChoiceSavedByTheMenuShowsAsSelected() {
        val saved = ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false, extras = mapOf("order" to "high"))
            .withCustomSort("health")
        displayOptions.save(saved, "cooking")
        assertEquals(listOf("Health", "Hide completed", "High to low"), marked(model()))
    }

    /** A saved custom key the list no longer offers falls back to the saved standard sort, mark and order alike. */
    @Test
    fun aSavedCustomKeyTheListNoLongerOffersSortsByTheSavedStandardSort() = runBlocking {
        val saved = ListDisplayOptions(sort = ListSort.ALPHABETICAL, extras = mapOf("order" to "high")).withCustomSort("sweetness")
        displayOptions.save(saved, "cooking")
        val model = model()
        val shown = state(model, farm())
        assertEquals(CookingSort.ALPHABETICAL, shown.sort)
        assertEquals(shown.all.map { it.name }.sorted(), shown.recipes.map { it.name })
        assertEquals(listOf("A–Z", "Show completed"), marked(model))
        assertEquals(listOf("Sort", "Completed"), sectionKeys(model))
    }

    /** iOS `testAListComingBackKeepsWhatItsTwinSaved`. */
    @Test
    fun aListComingBackKeepsWhatItsTwinSaved() {
        val underneath = model()
        choose(model(), "Hide completed")

        underneath.menu.reload()
        choose(underneath, "A–Z")

        assertEquals(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false), displayOptions.options("cooking"))
    }

    // The detail

    @Test
    fun sashimiAndMakiRollEachHaveOneIngredientWithNoItemId() = runBlocking {
        val all = state(model(), farm()).all
        for (name in listOf("Sashimi", "Maki Roll")) {
            val generic = all.single { it.name == name }.ingredients.filter { it.itemId == null }
            assertEquals(name, listOf(DishIngredient("Fish", 1, null)), generic)
        }
        assertEquals(listOf("Seaweed", "Rice", "Fish"), all.single { it.name == "Maki Roll" }.ingredients.map { it.displayLabel })
    }

    /** iOS `testTranslatorProducesRecipe` / `testTheStatsLineAndTheHeader`: "Egg ×2" for two, the name alone for one. */
    @Test
    fun anIngredientLabelCarriesItsCount() {
        assertEquals("Egg ×2", DishIngredient("Egg", 2, "(O)176").displayLabel)
        assertEquals("Egg", DishIngredient("Egg", 1, "(O)176").displayLabel)
    }

    @Test
    fun theDetailHasTheHeaderOneStatsRowTheIngredientsAndTheSourcesAndFollowsTheToggle() = runBlocking {
        val farm = farm()
        val model = model()
        assertEquals(28, model.dishId("(O)194"))
        assertNull(model.dishId("(O)24"))
        assertNull(model.detail(farm, -1).first())

        val egg = model.detail(farm, 28).first()!!
        assertEquals("Fried Egg", egg.name)
        assertEquals("(O)194", egg.itemId)
        assertEquals(DishStats(gold = 35, health = 22, energy = 50), egg.stats)
        assertEquals(listOf(DishIngredient("Egg", 1, "(O)176")), egg.ingredients)
        assertEquals(listOf("Starter"), egg.sources)
        assertFalse(egg.isCompleted)

        model.toggle(farm, egg.dish)
        assertTrue(model.detail(farm, 28).first()!!.isCompleted)
        assertEquals(listOf("eventIds/28/ true"), stored(farm))
    }
}
