package com.pickledgames.stardewvalleyguide.crafting

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

private typealias Dx = CraftingFixtures

/**
 * [CraftingDetailModel] (ASV-245) over a Room in-memory [FarmStore]: against the bundled `CraftingRecipes.json` /
 * `Items.json`, and every iOS `CraftingDetailAndSearchTests` case about the detail, against [CraftingFixtures] with the
 * bundled item graph.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CraftingDetailModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("crafting-detail-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences("crafting-detail-options-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    /** What the page asked the host to open, as iOS `CraftingTestBed.opened` / `villagers`. */
    private val opened = mutableListOf<String>()
    private val villagers = mutableListOf<String>()

    init {
        selectFarm(farmA)
    }

    @After
    fun close() {
        scope.cancel()
        db.close()
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    private fun selectFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun wired(model: CraftingDetailModel?): CraftingDetailModel? = model?.apply {
        openItem = { opened += it }
        showVillager = { villagers += it }
    }

    private fun model(recipeId: String) =
        wired(CraftingDetailModel.forCurrentFarm(recipeId, Dx.recipes, graph, store, scope))

    private fun realModel(recipeId: String) =
        wired(runBlocking { CraftingDetailModel.forCurrentFarm(recipeId, GuideDataTestFiles.guideData(), store, scope) })

    private fun CraftingDetailModel.awaitState(predicate: (CraftingDetailState) -> Boolean = { true }): CraftingDetailState =
        runBlocking { withTimeout(10_000) { state.first { it.isLoaded && predicate(it) } } }

    // MARK: against CraftingRecipes.json / Items.json

    @Test
    fun beeHouseMakesABeeHouseFromFourIngredients() {
        val model = realModel("(BC)10")!!
        assertEquals("Bee House", model.title)
        assertEquals("Makes Bee House", model.outputTitle)
        assertEquals(
            listOf("Wood × 40", "Coal × 8", "Iron Bar", "Maple Syrup"),
            model.ingredientRows.map { it.title },
        )
        assertEquals(listOf("(O)388", "(O)382", "(O)335", "(O)724"), model.ingredientRows.map { it.itemId })
        assertEquals(emptyList<String>(), model.categoryLines)
        assertEquals("Artisan Equipment · Reach Farming level 3", model.unlockText)
    }

    @Test
    fun theMiniJukeboxShowsGusAndASkillLevelRecipeShowsNoOne() {
        val jukebox = realModel("(BC)209")!!
        assertEquals("Mini-Jukebox", jukebox.title)
        assertEquals("Show Gus", jukebox.villagerTitle)
        jukebox.openUnlock()
        assertEquals(listOf("Gus"), villagers)
        val beeHouse = realModel("(BC)10")!!
        assertEquals("skillLevel", beeHouse.recipe.unlock.kind)
        assertNull(beeHouse.villagerTitle)
        beeHouse.openUnlock()
        assertEquals(listOf("Gus"), villagers)
    }

    @Test
    fun anUnknownRecipeIdHasNoPage() {
        assertNull(realModel("(BC)nope"))
    }

    @Test
    fun theSectionTitlesAreFixed() {
        assertEquals("Crafted", CraftingDetailModel.CRAFTED_TITLE)
        assertEquals("Learned", CraftingDetailModel.LEARNED_TITLE)
        assertEquals("Ingredients", CraftingDetailModel.INGREDIENTS_TITLE)
        assertEquals("How to learn it", CraftingDetailModel.UNLOCK_TITLE)
    }

    // MARK: iOS CraftingDetailAndSearchTests

    /** iOS `testIngredientsAndTheOutputOpenTheirItems`. */
    @Test
    fun ingredientsAndTheOutputOpenTheirItems() {
        val model = model(Dx.TORCH)!!
        assertEquals("Makes Torch × 5", model.outputTitle)
        assertEquals(listOf("Wood", "Sap × 2"), model.ingredientRows.map { it.title })
        model.ingredientRows.forEach(model::open)
        model.openOutput()
        assertEquals(listOf(Dx.WOOD, Dx.SAP, Dx.TORCH), opened)
        assertEquals("Lighting · Known from the start", model.unlockText)
    }

    /** iOS `testACategoryIngredientIsALineNotARow`. */
    @Test
    fun aCategoryIngredientIsALineNotARow() {
        val model = model(Dx.FISH_THING)!!
        assertEquals(listOf("Wood"), model.ingredientRows.map { it.title })
        assertEquals(listOf("Any Fish"), model.categoryLines)
    }

    /** iOS `testAFriendshipUnlockShowsTheVillager`. */
    @Test
    fun aFriendshipUnlockShowsTheVillager() {
        val jukebox = model(Dx.JUKEBOX)!!
        assertEquals("Show Gus", jukebox.villagerTitle)
        jukebox.openUnlock()
        assertEquals(listOf("Gus"), villagers)
        val stoneChest = model(Dx.STONE_CHEST)!!
        assertNull(stoneChest.villagerTitle)
        stoneChest.openUnlock()
        assertEquals("a special order showed a villager", listOf("Gus"), villagers)
        assertEquals("the unlock opened an item", emptyList<String>(), opened)
    }

    /** iOS `testCraftedAndLearnedOnTheDetailAreTheFarmsFlags`. */
    @Test
    fun craftedAndLearnedOnTheDetailAreTheFarmsFlags() {
        val model = model(Dx.CHEST)!!
        assertFalse(model.awaitState().isCrafted)
        runBlocking {
            model.toggleCrafted()
            model.toggleLearned()
        }
        val ticked = model.awaitState { it.isCrafted && it.isLearned }
        assertTrue(ticked.isCrafted)
        assertTrue(ticked.isLearned)
        assertTrue(runBlocking { store.slots(farmA, CraftingProgress.CRAFTING, Dx.CHEST).completed })
        assertTrue(runBlocking { store.slots(farmA, CraftingProgress.CRAFTING_LEARNED, Dx.CHEST).completed })
        assertEquals(
            "both are check-offs, one row each",
            listOf("crafting/${Dx.CHEST}" to true, "craftingLearned/${Dx.CHEST}" to true),
            trackerDao.allRows(farmA).map { "${it.domain}/${it.entityId}" to it.completed }.sortedBy { it.first },
        )
        selectFarm(farmB)
        val onB = model.awaitState { !it.isCrafted && !it.isLearned }
        assertFalse("farm B shows farm A's tick", onB.isCrafted)
        assertFalse(onB.isLearned)
        selectFarm(farmA)
        assertTrue(model.awaitState { it.isLearned }.isLearned)
        val list = CraftingListModel.forCurrentFarm(
            flowOf(Dx.recipes), store, ListDisplayOptionsStore(optionsPreferences), scope,
        )
        list.menu.update { it.copy(showCompleted = true) }
        val row = runBlocking { withTimeout(10_000) { list.state.first { it.isLoaded && it.row(Dx.CHEST)?.isCrafted == true } } }
        assertEquals(true, row.row(Dx.CHEST)?.isCrafted)
    }

    /** iOS `testTheFactoryMakesADetailOnlyForAKnownRecipe`. */
    @Test
    fun theFactoryMakesADetailOnlyForAKnownRecipe() {
        assertEquals("Chest", model(Dx.CHEST)?.title)
        assertNull(model("(BC)nope"))
    }

    // MARK: Android

    @Test
    fun withNoFarmNothingIsTickedAndAToggleWritesNothing() {
        val model = CraftingDetailModel.of(Dx.CHEST, Dx.recipes, graph, flowOf(null), scope)
        assertNotNull(model)
        assertEquals(CraftingDetailState(isLoaded = true), model!!.awaitState())
        runBlocking {
            model.toggleCrafted()
            model.toggleLearned()
        }
        assertEquals(emptyList<Any>(), trackerDao.allRows(farmA) + trackerDao.allRows(farmB))
    }

    @Test
    fun anUnnamedItemShowsItsRawId() {
        assertNull("the fixture's Fish Thing is not in Items.json", graph.item(Dx.FISH_THING))
        assertEquals("Makes ${Dx.FISH_THING}", model(Dx.FISH_THING)!!.outputTitle)
        assertEquals(listOf("Hardwood × 10", "Moss × 2"), model(Dx.TENT_KIT)!!.ingredientRows.map { it.title })
    }

    private companion object {
        val graph: ItemGraph by lazy { runBlocking { GuideDataTestFiles.guideData().itemGraph() } }
    }
}
