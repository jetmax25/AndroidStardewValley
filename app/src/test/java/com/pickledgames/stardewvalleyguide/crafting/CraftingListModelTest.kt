package com.pickledgames.stardewvalleyguide.crafting

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.CraftingIngredient
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.CraftingUnlock
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private typealias F = CraftingFixtures

/**
 * Small recipes over real item ids, as iOS `CraftingFixtures` (`CraftingTestBed.swift` at `034ccf35`): in-game Wood
 * Sign, Chest, Stone Chest, Torch, Mini-Jukebox, Wedding Ring, Fish Thing, Tent Kit; the Wedding Ring does not count
 * for Perfection; Tent Kit keeps an `(UNSOURCED)` id.
 */
object CraftingFixtures {
    const val WOOD = "(O)388"
    const val STONE = "(O)390"
    const val SAP = "(O)92"
    const val IRON_BAR = "(O)335"
    const val IRIDIUM_BAR = "(O)337"
    const val PRISMATIC = "(O)74"
    const val HARDWOOD = "(O)709"
    const val DAFFODIL = "(O)18"
    const val SARDINE = "(O)131"
    const val MOSS = "(UNSOURCED)Moss"

    const val WOOD_SIGN = "(BC)37"
    const val CHEST = "(BC)130"
    const val STONE_CHEST = "(BC)232"
    const val TORCH = "(O)93"
    const val JUKEBOX = "(BC)209"
    const val WEDDING_RING = "(O)801"
    const val FISH_THING = "(BC)fx-fish"
    const val TENT_KIT = "(UNSOURCED)TentKit"

    /** Recipes that count for Perfection: all but the Wedding Ring. */
    const val COUNTING_TOTAL = 7

    private fun ingredient(id: String, count: Int) = CraftingIngredient(id, null, count)

    private fun unlock(
        kind: String = "default",
        text: String = "Known from the start",
        villagerId: String? = null,
    ) = CraftingUnlock(kind, text, null, null, villagerId, null, null, null, null)

    private fun recipe(
        id: String,
        name: String,
        ingredients: List<CraftingIngredient>,
        order: Int,
        category: String = "Misc",
        unlock: CraftingUnlock = unlock(),
        counts: Boolean = true,
        quantity: Int = 1,
    ) = CraftingRecipeRow(id, name, "crafting", category, order, counts, id, quantity, ingredients, unlock)

    val recipes: List<CraftingRecipeRow> = listOf(
        recipe(WOOD_SIGN, "Wood Sign", listOf(ingredient(WOOD, 25)), 1, category = "Signs"),
        recipe(CHEST, "Chest", listOf(ingredient(WOOD, 50)), 2, category = "Storage Equipment"),
        recipe(
            STONE_CHEST, "Stone Chest", listOf(ingredient(STONE, 50)), 3, category = "Storage Equipment",
            unlock = unlock("specialOrder", "Robin's special order \"Robin's Resource Rush\"", "Robin"),
        ),
        recipe(TORCH, "Torch", listOf(ingredient(WOOD, 1), ingredient(SAP, 2)), 4, category = "Lighting", quantity = 5),
        recipe(
            JUKEBOX, "Mini-Jukebox", listOf(ingredient(IRON_BAR, 2), ingredient(DAFFODIL, 1)), 5,
            unlock = unlock("friendship", "Gus's 5-heart event", "Gus"),
        ),
        recipe(
            WEDDING_RING, "Wedding Ring", listOf(ingredient(IRIDIUM_BAR, 5), ingredient(PRISMATIC, 1)), 6,
            category = "Rings", unlock = unlock("purchase", "Buy from the Traveling Cart for 500g"), counts = false,
        ),
        recipe(
            FISH_THING, "Fish Thing", listOf(ingredient(WOOD, 1), CraftingIngredient(null, "Fish", 1)), 7,
            category = "Fishing",
        ),
        recipe(
            TENT_KIT, "Tent Kit", listOf(ingredient(HARDWOOD, 10), ingredient(MOSS, 2)), 8,
            unlock = unlock("skillLevel", "Reach Foraging level 8"),
        ),
    )
}

/**
 * [CraftingListModel] (ASV-244) over a Room in-memory [FarmStore]: against the bundled `CraftingRecipes.json`, and
 * every iOS `CraftingListViewModelTests` / `MaterialsFilterTests` case that concerns the list, against the fixture.
 * The picker's own cases (chip titles, "In season now") are ASV-245's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CraftingListModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("crafting-list-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences("crafting-list-options-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    init {
        selectFarm(farmA)
    }

    @After
    fun close() {
        scope.cancel()
        db.close()
        optionsPreferences.edit().clear().commit()
        preferences.edit().clear().commit()
    }

    private fun selectFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun model(recipes: Flow<List<CraftingRecipeRow>> = flowOf(F.recipes)) =
        CraftingListModel.forCurrentFarm(recipes, store, displayOptions, scope)

    private fun realModel() = CraftingListModel.forCurrentFarm(GuideDataTestFiles.guideData(), store, displayOptions, scope)

    /** The first loaded state that satisfies [predicate] (the store re-emits after a write). */
    private fun CraftingListModel.awaitState(predicate: (CraftingListState) -> Boolean = { true }): CraftingListState =
        runBlocking { withTimeout(10_000) { state.first { it.isLoaded && predicate(it) } } }

    private fun progress(farm: Long = farmA) = CraftingProgress(store, farm)

    private fun toggle(model: CraftingListModel, id: String) = runBlocking { model.toggleCrafted(id) }

    // MARK: against CraftingRecipes.json

    @Test
    fun theBundledListHas150RowsAndCountsCrafted0Of149() {
        val state = realModel().awaitState()
        assertEquals(150, state.rows.size)
        assertEquals("Crafted 0 / 149", state.craftedText)
        assertEquals("None chosen", state.materialsSummary)
    }

    @Test
    fun beeHouseSaysItsCategoryAndUnlock() {
        val state = realModel().awaitState()
        assertEquals("Artisan Equipment · Reach Farming level 3", state.row("(BC)10")?.subtitle)
    }

    @Test
    fun beeHouseIsShownWithItsFourMaterialsChosenAndIHaveTheMaterialsOn() {
        runBlocking { progress().setMaterials(setOf("(O)388", "(O)382", "(O)335", "(O)724")) }
        val model = realModel()
        model.setMaterialsOnly(true)
        val state = model.awaitState { it.filters.materialsOnly && it.materialsSummary == "4 chosen" }
        assertTrue(state.shownNames.contains("Bee House"))
        assertTrue(state.rows.all { recipe -> recipe.name.isNotEmpty() })
        runBlocking { progress().setMaterials(setOf("(O)388", "(O)382", "(O)335")) }
        assertFalse(model.awaitState { it.materialsSummary == "3 chosen" }.shownNames.contains("Bee House"))
    }

    @Test
    fun hideCompletedByDefaultHidesACraftedRecipe() {
        val model = realModel()
        assertFalse(model.awaitState().options.showCompleted)
        toggle(model, "(BC)10")
        val state = model.awaitState { it.craftedText == "Crafted 1 / 149" }
        assertNull(state.row("(BC)10"))
        assertEquals(149, state.rows.size)
    }

    @Test
    fun theCategoryFilterOffers17CategoriesAToZ() {
        val model = realModel()
        val categories = model.awaitState().categories
        assertEquals(17, categories.size)
        assertEquals(categories.sorted(), categories)
        val section = model.menu.sections.first { it.key == "Category" }
        assertEquals(listOf("All") + categories, section.choices.map { it.title })
    }

    @Test
    fun theSavedOptionsHoldOnlySortAndShowCompleted() {
        val model = realModel()
        model.awaitState()
        model.setMaterialsOnly(true)
        model.setLearnedOnly(true)
        model.setCategory("Artisan Equipment")
        model.setUnlockKind(CraftingUnlockKind.SKILL_LEVEL)
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        val json = JSONObject(optionsPreferences.getString("crafting", null)!!)
        assertEquals("alphabetical", json.getString("sort"))
        assertFalse(json.getBoolean("showCompleted"))
        assertEquals(setOf("sort", "showCompleted", "extras"), json.keys().asSequence().toSet())
        assertEquals("no filter is saved", 0, json.getJSONObject("extras").length())
    }

    // MARK: iOS CraftingListViewModelTests

    /** iOS `testTheListIDAndPlaceholdersAreFixed` (the picker's placeholder is ASV-245's). */
    @Test
    fun theListIdAndPlaceholdersAreFixed() {
        assertEquals("crafting", CraftingListModel.LIST_ID)
        assertEquals("Search recipes", CraftingStrings.PLACEHOLDER)
        assertEquals("Crafting", CraftingStrings.TITLE)
        assertEquals("crafting", CraftingProgress.CRAFTING)
        assertEquals("craftingLearned", CraftingProgress.CRAFTING_LEARNED)
        assertEquals("materials", CraftingProgress.MATERIALS_ID)
        assertEquals(listOf("Materials", "Learned", "Category", "Unlock"), listOf(
            CraftingListModel.MATERIALS_SECTION_KEY, CraftingListModel.LEARNED_SECTION_KEY,
            CraftingListModel.CATEGORY_SECTION_KEY, CraftingListModel.UNLOCK_SECTION_KEY,
        ))
    }

    /** iOS `testCraftedTogglesPersistPerFarm`. */
    @Test
    fun craftedTogglesPersistPerFarm() {
        val model = model()
        model.menu.update { it.copy(showCompleted = true) }
        toggle(model, F.CHEST)
        assertEquals(true, model.awaitState { it.row(F.CHEST)?.isCrafted == true }.row(F.CHEST)?.isCrafted)
        assertTrue(runBlocking { progress().isCrafted(F.CHEST) })
        selectFarm(farmB)
        val onB = model.awaitState { it.row(F.CHEST)?.isCrafted == false }
        assertEquals("Crafted 0 / ${F.COUNTING_TOTAL}", onB.craftedText)
        selectFarm(farmA)
        model.awaitState { it.row(F.CHEST)?.isCrafted == true }
        toggle(model, F.CHEST)
        model.awaitState { it.row(F.CHEST)?.isCrafted == false }
        assertFalse(runBlocking { progress().isCrafted(F.CHEST) })
    }

    /** iOS `testCraftedCounterCountsOnlyPerfectionRecipes`. */
    @Test
    fun craftedCounterCountsOnlyPerfectionRecipes() {
        val model = model()
        assertEquals("Crafted 0 / 7", model.awaitState().craftedText)
        toggle(model, F.WEDDING_RING)
        assertEquals("Crafted 0 / 7", model.awaitState { it.row(F.WEDDING_RING) == null }.craftedText)
        toggle(model, F.CHEST)
        toggle(model, F.TORCH)
        model.awaitState { it.craftedText == "Crafted 2 / 7" }
    }

    /** iOS `testCompletedIdsOfCraftingIsCraftedOnly`. */
    @Test
    fun completedIdsOfCraftingIsCraftedOnly() = runBlocking {
        val model = model()
        model.toggleCrafted(F.CHEST)
        progress().toggleLearned(F.TORCH)
        progress().setMaterials(setOf(F.WOOD))
        assertEquals(setOf(F.CHEST), store.completedIds(farmA, "crafting").first())
        assertEquals(setOf(F.TORCH), store.completedIds(farmA, "craftingLearned").first())
        assertEquals("[\"(O)388\"]", store.slots(farmA, "crafting", "materials").textValue)
    }

    /** iOS `testTheDefaultViewHidesCraftedRecipes`. */
    @Test
    fun theDefaultViewHidesCraftedRecipes() {
        val model = model()
        val first = model.awaitState()
        assertFalse(first.options.showCompleted)
        assertTrue(first.row(F.CHEST) != null)
        toggle(model, F.CHEST)
        val hidden = model.awaitState { it.row(F.CHEST) == null }
        assertEquals(F.recipes.size - 1, hidden.rows.size)
        model.menu.update { it.copy(showCompleted = true) }
        model.awaitState { it.row(F.CHEST) != null }
    }

    /** iOS `testInGameAndAlphabeticalOrderDiffer`. */
    @Test
    fun inGameAndAlphabeticalOrderDiffer() {
        val model = model()
        val inGame = listOf("Wood Sign", "Chest", "Stone Chest", "Torch", "Mini-Jukebox", "Wedding Ring", "Fish Thing", "Tent Kit")
        assertEquals(inGame, model.awaitState().shownNames)
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        val alphabetical = listOf("Chest", "Fish Thing", "Mini-Jukebox", "Stone Chest", "Tent Kit", "Torch", "Wedding Ring", "Wood Sign")
        assertEquals(alphabetical, model.awaitState { it.options.sort == ListSort.ALPHABETICAL }.shownNames)
        assertNotEquals(inGame, alphabetical)
    }

    /** iOS `testARowSaysItsCategoryUnlockAndLearned`. */
    @Test
    fun aRowSaysItsCategoryUnlockAndLearned() {
        val model = model()
        assertEquals("Misc · Gus's 5-heart event", model.awaitState().row(F.JUKEBOX)?.subtitle)
        runBlocking { progress().toggleLearned(F.JUKEBOX) }
        model.awaitState { it.row(F.JUKEBOX)?.subtitle == "Misc · Gus's 5-heart event · Learned" }
    }

    /** iOS `testTheFiltersNarrowAndAreNotSaved`. */
    @Test
    fun theFiltersNarrowAndAreNotSaved() {
        val model = model()
        model.setCategory("Storage Equipment")
        assertEquals(listOf("Chest", "Stone Chest"), model.awaitState { it.filters.category != null }.shownNames)
        model.setCategory(null)
        model.setUnlockKind(CraftingUnlockKind.FRIENDSHIP)
        assertEquals(listOf("Mini-Jukebox"), model.awaitState { it.filters.unlockKind != null }.shownNames)
        model.setUnlockKind(null)
        model.setLearnedOnly(true)
        val none = model.awaitState { it.filters.learnedOnly }
        assertEquals(emptyList<CraftingRow>(), none.rows)
        assertEquals(ListEmptyState.NoMatches, none.emptyState)
        runBlocking { progress().toggleLearned(F.TORCH) }
        assertEquals(listOf("Torch"), model.awaitState { it.rows.isNotEmpty() }.shownNames)
        assertEquals(emptyMap<String, String>(), displayOptions.options("crafting", ListDisplayOptions()).extras)
        val fresh = model()
        assertFalse("a filter was saved", fresh.awaitState().filters.learnedOnly)
        model.setLearnedOnly(false)
        model.setCategory("Rings")
        model.search.value = "chest"
        assertEquals(ListEmptyState.NoMatches, model.awaitState { it.search == "chest" && it.filters.category == "Rings" }.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        val cleared = model.awaitState { it.search.isEmpty() && !it.filters.isActive }
        assertNull(cleared.filters.category)
        assertEquals(F.recipes.size, cleared.rows.size)
    }

    /** iOS `testTheMenuOffersTheFiltersInTheAppsWords`. */
    @Test
    fun theMenuOffersTheFiltersInTheAppsWords() {
        val model = model()
        model.awaitState()
        val layout = model.menu.layout(CraftingListModel.PILL_KEYS)
        assertEquals(listOf("Materials"), layout.pills.map { it.title })
        assertEquals(listOf("All recipes", "I have the materials"), layout.pills[0].choices.map { it.title })
        assertEquals(listOf("Sort", "Completed", "Learned", "Category", "Unlock"), layout.sheet.map { it.title })
        val unlock = layout.sheet.first { it.title == "Unlock" }
        assertEquals(
            listOf("All", "Known from the start", "Skill level", "Friendship", "Bought", "Quest", "Special order", "Mastery", "Other"),
            unlock.choices.map { it.title },
        )
        unlock.choices[3].select()
        assertEquals(CraftingUnlockKind.FRIENDSHIP, model.currentFilters.value.unlockKind)
        layout.pills[0].choices[1].select()
        assertTrue(model.currentFilters.value.materialsOnly)
    }

    /** iOS `testAnUnsourcedRecipeIdIsStoredPerFarm`. */
    @Test
    fun anUnsourcedRecipeIdIsStoredPerFarm() {
        val model = model()
        toggle(model, F.TENT_KIT)
        model.awaitState { it.craftedText == "Crafted 1 / 7" }
        assertTrue(runBlocking { progress(farmA).isCrafted(F.TENT_KIT) })
        assertFalse(runBlocking { progress(farmB).isCrafted(F.TENT_KIT) })
    }

    /** iOS `testSearchMatchesARecipesName`. */
    @Test
    fun searchMatchesARecipesName() {
        val model = model()
        model.search.value = "chest"
        assertEquals(listOf("Chest", "Stone Chest"), model.awaitState { it.search == "chest" }.shownNames)
    }

    /** iOS `testARowOpensItsRecipeAndTheMaterialsRowOpensThePicker`. */
    @Test
    fun aRowOpensItsRecipeAndTheMaterialsRowOpensThePicker() {
        val model = model()
        val opened = mutableListOf<String>()
        var pickers = 0
        model.openRecipe = { opened += it }
        model.openMaterials = { pickers += 1 }
        model.open(F.CHEST)
        model.openMaterialsPicker()
        assertEquals(listOf(F.CHEST), opened)
        assertEquals(1, pickers)
    }

    /** Empty-state way out "All done": shows the crafted recipes again. */
    @Test
    fun allDoneShowsCraftedRecipesAgain() {
        val model = model()
        model.search.value = "chest"
        toggle(model, F.CHEST)
        toggle(model, F.STONE_CHEST)
        val done = model.awaitState { it.search == "chest" && it.rows.isEmpty() }
        assertEquals(ListEmptyState.AllDone, done.emptyState)
        model.resolve(ListEmptyState.AllDone)
        assertEquals(listOf("Chest", "Stone Chest"), model.awaitState { it.options.showCompleted }.shownNames)
    }

    // MARK: iOS MaterialsFilterTests (the list's side; chips and "In season now" are ASV-245's)

    private fun shownWithMaterials(vararg chips: String): List<String> {
        runBlocking { progress().setMaterials(progress().materials() + chips) }
        val model = model()
        model.setMaterialsOnly(true)
        val expected = runBlocking { progress().materials() }.size
        return model.awaitState {
            it.filters.materialsOnly && (if (expected == 0) it.materialsSummary == "None chosen" else it.materialsSummary == "$expected chosen")
        }.shownNames
    }

    /** iOS `testTheFilterShowsARecipeOnlyWhenEveryIngredientIsChosen`. */
    @Test
    fun theFilterShowsARecipeOnlyWhenEveryIngredientIsChosen() {
        assertEquals(listOf("Wood Sign", "Chest"), shownWithMaterials(F.WOOD))
        assertEquals("Wood + Sap", listOf("Wood Sign", "Chest", "Torch"), shownWithMaterials(F.SAP))
        val model = model()
        assertEquals("the filter is on before the user chose it", F.recipes.size, model.awaitState().rows.size)
        model.setMaterialsOnly(true)
        model.setMaterialsOnly(false)
        assertEquals(F.recipes.size, model.awaitState { !it.filters.materialsOnly }.rows.size)
    }

    /** iOS `testWithNoChipsChosenTheFilterShowsNothing`. */
    @Test
    fun withNoChipsChosenTheFilterShowsNothing() {
        val model = model()
        assertEquals("None chosen", model.awaitState().materialsSummary)
        model.setMaterialsOnly(true)
        val state = model.awaitState { it.filters.materialsOnly }
        assertEquals(emptyList<CraftingRow>(), state.rows)
        assertEquals(ListEmptyState.NoMatches, state.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertFalse(model.awaitState { !it.filters.materialsOnly }.filters.materialsOnly)
    }

    /** iOS `testACategoryIngredientIsItsOwnChip` (the filter's side; the chip's title is ASV-245's). */
    @Test
    fun aCategoryIngredientIsItsOwnChip() {
        assertEquals("a Sardine stood in for Any Fish", listOf("Wood Sign", "Chest"), shownWithMaterials(F.WOOD, F.SARDINE))
        assertEquals(listOf("Wood Sign", "Chest", "Fish Thing"), shownWithMaterials("category:Fish"))
    }

    /** iOS `testChipSelectionPersistsPerFarm` (the list's side). */
    @Test
    fun chipSelectionPersistsPerFarm() {
        runBlocking { progress().setMaterials(setOf(F.WOOD, F.STONE)) }
        assertEquals("[\"(O)388\",\"(O)390\"]", runBlocking { store.slots(farmA, "crafting", "materials").textValue })
        val model = model()
        model.setMaterialsOnly(true)
        assertEquals("2 chosen", model.awaitState { it.materialsSummary == "2 chosen" }.materialsSummary)
        assertEquals(listOf("Wood Sign", "Chest", "Stone Chest"), model.awaitState { it.filters.materialsOnly }.shownNames)
        selectFarm(farmB)
        assertEquals("farm B shows farm A's chips", emptyList<String>(), model.awaitState { it.materialsSummary == "None chosen" }.shownNames)
        selectFarm(farmA)
        assertEquals(listOf("Wood Sign", "Chest", "Stone Chest"), model.awaitState { it.materialsSummary == "2 chosen" }.shownNames)
        runBlocking { progress().setMaterials(emptySet()) }
        assertNull("no chips left a stored text", runBlocking { store.slots(farmA, "crafting", "materials").textValue })
    }

    /** iOS `testChoosingAChipIsAnEditNotACheckOff`: chips write only the text slot; filters write nothing. */
    @Test
    fun choosingAChipIsAnEditNotACheckOff() {
        runBlocking { progress().setMaterials(setOf(F.WOOD, "category:Fish")) }
        assertFalse(trackerDao.allRows(farmA).single().completed)
        val model = model()
        model.setMaterialsOnly(true)
        model.setCategory("Signs")
        model.setLearnedOnly(true)
        model.awaitState { it.filters.learnedOnly }
        assertEquals("a filter reached the store", 1, trackerDao.allRows(farmA).size)
        assertEquals(emptySet<String>(), runBlocking { store.completedIds(farmA, "crafting").first() })
    }
}
