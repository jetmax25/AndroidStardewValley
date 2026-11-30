package com.pickledgames.stardewvalleyguide.crafting

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.CraftingIngredient
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [CraftingProgress] over a Room in-memory [FarmStore] (ASV-244): the exact `tracker_progress` rows Crafted, Learned
 * and the chosen materials write, per player. iOS `CraftingProgress.swift:5-83` at `034ccf35`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CraftingProgressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("crafting-progress-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val progress = CraftingProgress(store, farm)

    @After
    fun close() = db.close()

    @Test
    fun theDomainsAndTextIdArePinnedAndPerPlayer() {
        assertEquals("crafting", CraftingProgress.CRAFTING)
        assertEquals("craftingLearned", CraftingProgress.CRAFTING_LEARNED)
        assertEquals("materials", CraftingProgress.MATERIALS_ID)
        assertTrue(ProgressScope.isClassified(CraftingProgress.CRAFTING))
        assertTrue(ProgressScope.isClassified(CraftingProgress.CRAFTING_LEARNED))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(CraftingProgress.CRAFTING))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(CraftingProgress.CRAFTING_LEARNED))
    }

    @Test
    fun tickingBeeHouseWritesOneCompletedCraftingRowAndUntickingClearsIt() = runBlocking {
        progress.setCrafted("(BC)10", true)
        val row = trackerDao.allRows(farm).single()
        assertEquals("crafting", row.domain)
        assertEquals("(BC)10", row.entityId)
        assertTrue(row.completed)
        assertEquals(ProgressScope.HOST, row.playerId)
        assertNull(row.intValue)
        assertNull(row.textValue)
        assertTrue(progress.isCrafted("(BC)10"))
        assertEquals(setOf("(BC)10"), progress.snapshot().first().crafted)

        assertFalse(progress.toggleCrafted("(BC)10"))
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
        assertTrue(progress.toggleCrafted("(BC)10"))
        assertTrue(trackerDao.allRows(farm).single().completed)
    }

    @Test
    fun learnedWritesCraftingLearnedApartFromCrafted() = runBlocking {
        progress.setLearned("(BC)10", true)
        val row = trackerDao.allRows(farm).single()
        assertEquals("craftingLearned", row.domain)
        assertEquals("(BC)10", row.entityId)
        assertTrue(row.completed)
        val snapshot = progress.snapshot().first()
        assertEquals(setOf("(BC)10"), snapshot.learned)
        assertEquals(emptySet<String>(), snapshot.crafted)
        assertFalse(progress.toggleLearned("(BC)10"))
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
    }

    @Test
    fun materialsAreStoredAsASortedJsonArrayAndAnEmptySetClearsTheText() = runBlocking {
        progress.setMaterials(setOf("category:Fish", "(O)388"))
        val row = trackerDao.allRows(farm).single()
        assertEquals("crafting", row.domain)
        assertEquals("materials", row.entityId)
        assertEquals("[\"(O)388\",\"category:Fish\"]", row.textValue)
        assertFalse("choosing a chip is an edit, never a completion", row.completed)
        assertEquals(setOf("(O)388", "category:Fish"), progress.materials())
        val snapshot = progress.snapshot().first()
        assertEquals(setOf("(O)388", "category:Fish"), snapshot.materials)
        assertEquals("the materials text is not a crafted recipe", emptySet<String>(), snapshot.crafted)

        progress.setMaterials(emptySet())
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
        assertEquals(emptySet<String>(), progress.materials())
    }

    /** iOS `MaterialsFilterTests.testAnUnsourcedChipIsSaved`: an `(UNSOURCED)` chip is saved like any other. */
    @Test
    fun anUnsourcedChipIsSaved() = runBlocking {
        progress.setMaterials(setOf("(UNSOURCED)Moss"))
        assertEquals("[\"(UNSOURCED)Moss\"]", trackerDao.allRows(farm).single().textValue)
        assertEquals(setOf("(UNSOURCED)Moss"), progress.materials())
    }

    @Test
    fun unreadableMaterialsTextReadsAsNone() = runBlocking {
        for (text in listOf("oops", "{\"a\":1}", "[1,2]", "[\"(O)388\",null]", "")) {
            store.setText(farm, CraftingProgress.CRAFTING, CraftingProgress.MATERIALS_ID, text)
            assertEquals("text $text", emptySet<String>(), progress.materials())
            assertEquals("text $text", emptySet<String>(), progress.snapshot().first().materials)
        }
        assertEquals(emptySet<String>(), CraftingProgress.decodeMaterials(null))
        assertEquals(setOf("(O)388"), CraftingProgress.decodeMaterials("[\"(O)388\"]"))
        assertNull(CraftingProgress.encodeMaterials(emptySet()))
    }

    @Test
    fun aFarmhandsProgressIsStoredUnderTheirPlayerIdAndTheHostDoesNotSeeIt() = runBlocking {
        val farmhand = CraftingProgress(store, farm, "p2")
        farmhand.setCrafted("(BC)10", true)
        farmhand.setMaterials(setOf("(O)388"))
        assertEquals(setOf("p2"), trackerDao.allRows(farm).map { it.playerId }.toSet())
        assertTrue(farmhand.isCrafted("(BC)10"))
        assertFalse(progress.isCrafted("(BC)10"))
        assertEquals(emptySet<String>(), progress.materials())
    }

    @Test
    fun craftedCountCountsOnlyPerfectionRecipes() {
        val recipes = CraftingFixtures.recipes
        assertEquals(0 to 7, CraftingProgress.craftedCount(recipes, emptySet()))
        assertEquals(0 to 7, CraftingProgress.craftedCount(recipes, setOf(CraftingFixtures.WEDDING_RING)))
        assertEquals(
            2 to 7,
            CraftingProgress.craftedCount(recipes, setOf(CraftingFixtures.CHEST, CraftingFixtures.TORCH, "materials")),
        )
    }

    @Test
    fun aChipIdIsTheItemIdElseItsCategory() {
        assertEquals("(O)388", IngredientChip.id(CraftingIngredient("(O)388", null, 50)))
        assertEquals("category:Fish", IngredientChip.id(CraftingIngredient(null, "Fish", 1)))
    }
}
