package com.pickledgames.stardewvalleyguide.crafting

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

private typealias Fx = CraftingFixtures

/**
 * [MaterialsPickerModel] (ASV-245) over a Room in-memory [FarmStore]: against the bundled `CraftingRecipes.json` and
 * `Items.json`, and the iOS `MaterialsFilterTests` / `CraftingDetailAndSearchTests` cases that concern the picker,
 * against [CraftingFixtures] with the bundled item graph (as iOS `CraftingTestBed` does).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MaterialsPickerModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("materials-picker-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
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
        preferences.edit().clear().commit()
    }

    private fun selectFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun setSeason(season: Season, farm: Long = farmA) =
        runBlocking { store.updateContext(farm, FarmContext(season = season)) }

    private fun model(recipes: List<CraftingRecipeRow> = Fx.recipes) =
        MaterialsPickerModel.forCurrentFarm(flowOf(recipes), flowOf(graph), store, scope)

    private fun realModel() = MaterialsPickerModel.forCurrentFarm(GuideDataTestFiles.guideData(), store, scope)

    private fun MaterialsPickerModel.awaitState(predicate: (MaterialsPickerState) -> Boolean = { true }): MaterialsPickerState =
        runBlocking { withTimeout(10_000) { state.first { it.isLoaded && predicate(it) } } }

    private fun MaterialsPickerModel.tap(chipId: String) = runBlocking { toggle(chipId) }

    private fun materialsText(farm: Long = farmA): String? =
        runBlocking { store.slots(farm, CraftingProgress.CRAFTING, CraftingProgress.MATERIALS_ID).textValue }

    private fun selectedIds(state: MaterialsPickerState): Set<String> = state.rows.filter { it.isSelected }.map { it.id }.toSet()

    // MARK: against CraftingRecipes.json / Items.json

    @Test
    fun theBundledPickerHas89ChipsTwoOfThemCategories() {
        val chips = realModel().awaitState().chips
        assertEquals(89, chips.size)
        val categories = chips.filter { it.itemId == null }
        assertEquals(
            listOf("category:Fish" to "Any Fish", "category:Wild Seeds" to "Any Wild Seeds"),
            categories.map { it.id to it.title },
        )
        assertFalse("a chip has no name", chips.any { it.title.startsWith("(") })
        assertEquals(chips.sortedWith(compareBy({ it.title }, { it.id })), chips)
    }

    @Test
    fun togglingABundledChipTwiceLeavesNoMaterialsText() {
        val model = realModel()
        model.awaitState()
        model.tap("(O)388")
        assertEquals("[\"(O)388\"]", materialsText())
        assertTrue(model.awaitState { it.row("(O)388")?.isSelected == true }.row("(O)388")!!.isSelected)
        model.tap("(O)388")
        assertNull("no chips left a stored text", materialsText())
        assertFalse(model.awaitState { it.row("(O)388")?.isSelected == false }.row("(O)388")!!.isSelected)
    }

    @Test
    fun wildHorseradishIsInSeasonInSpringNotInSummerAndWoodNever() {
        val horseradish = graph.item(WILD_HORSERADISH)!!
        assertEquals("Items.json: Wild Horseradish is a spring forage", listOf(listOf("spring")), horseradish.sources.map { it.seasons })
        val wood = graph.item(Fx.WOOD)!!
        assertTrue("Items.json: Wood has no seasonal source", wood.sources.all { it.seasons.isEmpty() })

        val model = realModel()
        val spring = model.awaitState()
        assertEquals("In season now", spring.row(WILD_HORSERADISH)?.subtitle)
        assertNull(spring.row(Fx.WOOD)?.subtitle)
        assertNull(spring.row("category:Fish")?.subtitle)
        setSeason(Season.SUMMER)
        val summer = model.awaitState { it.row(WILD_HORSERADISH)?.subtitle == null }
        assertNull("the badge did not follow the farm's season", summer.row(WILD_HORSERADISH)?.subtitle)
        assertNull(summer.row(Fx.WOOD)?.subtitle)
        Season.entries.forEach { assertFalse("Wood in $it", MaterialsPickerModel.isInSeason(wood, it)) }
    }

    @Test
    fun aSearchThatFindsNothingSaysSo() {
        val model = realModel()
        model.awaitState()
        model.search.value = "zzz"
        val state = model.awaitState { it.search == "zzz" }
        assertEquals(emptyList<ChipRow>(), state.rows)
        assertEquals("No results for “zzz”", state.noResultsMessage)
        assertEquals(89, state.chips.size)
    }

    @Test
    fun theTitlesAndPlaceholderAreFixed() {
        assertEquals("Ingredients I have", MaterialsPickerModel.SCREEN_NAME)
        assertEquals("Search ingredients", MaterialsPickerModel.PLACEHOLDER)
        assertEquals("In season now", MaterialsPickerModel.IN_SEASON_TEXT)
    }

    /** The bundled picker of iOS `testTheBundledRecipesFeedTheList` (89 chips, "Any Fish", every chip named). */
    @Test
    fun theBundledRecipesFeedThePicker() {
        val recipes = runBlocking { GuideDataTestFiles.guideData().craftingRecipeRows() }
        val chips = MaterialsPickerModel.chips(recipes, graph)
        assertEquals(89, chips.size)
        assertTrue(chips.any { it.id == "category:Fish" && it.title == "Any Fish" })
        assertFalse(chips.any { it.title.startsWith("(") })
    }

    // MARK: iOS MaterialsFilterTests (the picker's side)

    /** iOS `testACategoryIngredientIsItsOwnChip` (the chip's title; the filter's side is in `CraftingListModelTest`). */
    @Test
    fun aCategoryIngredientIsItsOwnChip() {
        val fish = model().awaitState().chips.firstOrNull { it.id == "category:Fish" }
        assertNotNull(fish)
        assertEquals("Any Fish", fish!!.title)
        assertNull(fish.itemId)
    }

    /** iOS `testThePickerOffersEveryDistinctIngredientOnce`. */
    @Test
    fun thePickerOffersEveryDistinctIngredientOnce() {
        val model = model()
        assertEquals(
            listOf("Any Fish", "Daffodil", "Hardwood", "Iridium Bar", "Iron Bar", "Moss", "Prismatic Shard", "Sap", "Stone", "Wood"),
            model.awaitState().chips.map { it.title },
        )
        model.search.value = "wo"
        assertEquals(listOf("Hardwood", "Wood"), model.awaitState { it.search == "wo" }.rows.map { it.chip.title })
        model.search.value = "zzz"
        assertEquals("No results for “zzz”", model.awaitState { it.search == "zzz" }.noResultsMessage)
    }

    /** iOS `testChipSelectionPersistsPerFarm` (the picker's side; the list's side is in `CraftingListModelTest`). */
    @Test
    fun chipSelectionPersistsPerFarm() {
        val model = model()
        model.awaitState()
        model.tap(Fx.WOOD)
        model.tap(Fx.STONE)
        assertEquals("[\"(O)388\",\"(O)390\"]", materialsText())
        assertEquals(setOf(Fx.WOOD, Fx.STONE), selectedIds(model.awaitState { selectedIds(it).size == 2 }))
        selectFarm(farmB)
        assertEquals("farm B shows farm A's chips", emptySet<String>(), selectedIds(model.awaitState { selectedIds(it).isEmpty() }))
        selectFarm(farmA)
        assertEquals("farm A lost its chips", setOf(Fx.WOOD, Fx.STONE), selectedIds(model().awaitState { selectedIds(it).size == 2 }))
        model.awaitState { selectedIds(it).size == 2 }
        model.tap(Fx.WOOD)
        model.tap(Fx.STONE)
        assertNull("no chips left a stored text", materialsText())
        assertNull(materialsText(farmB))
    }

    /** iOS `testAnUnsourcedChipIsSaved`. */
    @Test
    fun anUnsourcedChipIsSaved() {
        model().apply { awaitState() }.tap(Fx.MOSS)
        assertEquals("[\"(UNSOURCED)Moss\"]", materialsText())
        assertEquals(setOf(Fx.MOSS), selectedIds(model().awaitState { selectedIds(it).isNotEmpty() }))
    }

    /** iOS `testChoosingAChipIsAnEditNotACheckOff` (the picker's side): a chip writes only the text slot. */
    @Test
    fun choosingAChipIsAnEditNotACheckOff() {
        val model = model()
        model.awaitState()
        model.tap(Fx.WOOD)
        model.tap(Fx.WOOD)
        model.tap("category:Fish")
        val rows = trackerDao.allRows(farmA)
        assertEquals(1, rows.size)
        assertFalse("a chip was stored as a completion", rows.single().completed)
        assertEquals(emptySet<String>(), runBlocking { store.completedIds(farmA, CraftingProgress.CRAFTING).first() })
    }

    /** iOS `testInSeasonNowFollowsTheFarmsSeason`. */
    @Test
    fun inSeasonNowFollowsTheFarmsSeason() {
        val model = model()
        val spring = model.awaitState()
        assertEquals("Daffodil is a spring forage", "In season now", spring.row(Fx.DAFFODIL)?.subtitle)
        assertNull("Wood has no season", spring.row(Fx.WOOD)?.subtitle)
        assertNull(spring.row("category:Fish")?.subtitle)
        setSeason(Season.SUMMER)
        assertNull(
            "the badge did not follow the farm's season",
            model.awaitState { it.row(Fx.DAFFODIL)?.subtitle == null }.row(Fx.DAFFODIL)?.subtitle,
        )
    }

    /** iOS `testAnAllYearItemHasNoBadge`: Maple Syrup's four seasons are not "in season". */
    @Test
    fun anAllYearItemHasNoBadge() {
        val syrup = graph.item("(O)724")!!
        assertFalse(MaterialsPickerModel.isInSeason(syrup, Season.SPRING))
        val daffodil = graph.item(Fx.DAFFODIL)!!
        assertTrue(MaterialsPickerModel.isInSeason(daffodil, Season.SPRING))
    }

    // MARK: Android

    /** Two quick taps on two chips keep both: the read-then-write is locked ([CraftingProgress.toggleMaterial]). */
    @Test
    fun quickTapsOnManyChipsLoseNone() {
        val model = model()
        val chips = model.awaitState().chips.map { it.id }
        runBlocking { chips.map { async(Dispatchers.Default) { model.toggle(it) } }.awaitAll() }
        assertEquals(chips.toSet(), CraftingProgress.decodeMaterials(materialsText()))
        assertEquals(chips.toSet(), selectedIds(model.awaitState { selectedIds(it).size == chips.size }))
    }

    @Test
    fun aChoiceTellsTheListAndNoFarmWritesNothing() {
        val model = model()
        model.awaitState()
        var changes = 0
        model.onChange = { changes += 1 }
        model.tap(Fx.WOOD)
        assertEquals(1, changes)

        val noFarm = MaterialsPickerModel(flowOf(Fx.recipes), flowOf(graph), flowOf(null), flowOf(Season.SPRING), scope)
        assertEquals(emptySet<String>(), selectedIds(noFarm.awaitState()))
        noFarm.tap(Fx.STONE)
        assertEquals("[\"(O)388\"]", materialsText())
        assertNull(materialsText(farmB))
    }

    private companion object {
        const val WILD_HORSERADISH = "(O)16"

        val graph: ItemGraph by lazy { runBlocking { GuideDataTestFiles.guideData().itemGraph() } }
    }
}
