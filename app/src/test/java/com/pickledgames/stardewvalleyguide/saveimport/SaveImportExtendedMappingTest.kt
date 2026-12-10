package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.perfection.ShippedProgress
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesDomains
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesProgress
import com.pickledgames.stardewvalleyguide.secretnotes.secretNoteRows
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.skills.SkillsTables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
 * ASV-477: crafting, shipped, secret notes, mastery and monsters in the mapping and the empty farm, in Android's keys.
 * Ports iOS `SaveImportExtendedMappingTests` at `034ccf35` (`Packages/AppShell/Tests/AppShellTests/
 * SaveImportExtendedMappingTests.swift`) by name; `testCurrentStateReadsTheFiveTrackers` is ASV-493's and
 * `testTrackerWritesSetEachDomainAndNeverToggle` ASV-485's. The `…IsWhatTheScreenWrites` cases write through each
 * category's own progress class on an in-memory Room and read the stored row back.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportExtendedMappingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("save-import-extended-mapping-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()

    @After
    fun close() = db.close()

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { block() } }

    private val mapping: SaveImportMapping by lazy { blocking { SaveImportMappingBuilder.mapping(guideData) } }
    private val emptyFarm: CurrentFarmState by lazy { blocking { SaveImportMappingBuilder.emptyFarm(guideData) } }

    private suspend fun farm(): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        return store.farms().first().single { it.id == id }
    }

    private fun rows(farm: StoredFarm): List<TrackerProgressEntry> = db.getTrackerProgressDao().allRows(farm.id)

    // iOS SaveImportExtendedMappingTests, by name

    /** Crafting by recipe name → recipe id; shipping by item id → collection slug; notes by number. */
    @Test
    fun testCraftingShippingAndNotesMapFromTheBundledTables() {
        val recipes = blocking { guideData.craftingRecipeRows() }
        val chest = recipes.single { it.name == "Chest" }
        assertEquals("(BC)130", chest.id)
        assertEquals(chest.id, mapping.craftingRecipes["Chest"])
        assertEquals(recipes.map { it.name }.toSet().size, mapping.craftingRecipes.size)
        assertFalse(mapping.craftingRecipes.isEmpty())
        val collection = blocking { PerfectionTables(guideData).shippingCollection() }
        val parsnip = collection.first { it.itemId == "(O)24" }
        assertEquals("parsnip", parsnip.id)
        assertEquals(parsnip.id, mapping.shipping["(O)24"])
        assertEquals(collection.map { it.itemId }.toSet().size, mapping.shipping.size)
        assertEquals("note-1", mapping.secretNotes[1])
        val notes = blocking { guideData.secretNoteRows() }
        assertEquals(notes.size, mapping.secretNotes.size)
        assertTrue("journal scraps are never notes", mapping.secretNotes.keys.all { it < JOURNAL_SCRAP_INDEX })
    }

    /** The save's `mastery_<n>` index is the game's skill constant (Farmer.cs: farming 0 … combat 4). */
    @Test
    fun testMasteryIndexIsTheGamesSkillIndex() {
        assertEquals(mapOf(0 to "farming", 1 to "fishing", 2 to "foraging", 3 to "mining", 4 to "combat"), mapping.masteries)
        assertEquals(blocking { SkillsTables(guideData).masteries() }.map { it.id }.toSet(), mapping.masteries.values.toSet())
    }

    /**
     * Every app monster is in the table (an empty list when in no goal); goal members point at their goals. The save's
     * names from Data/MonsterSlayerQuests.json 1.6.15 reach a goal through [SaveMonsterName.slug]; "Shadow Guy" has no
     * app monster.
     */
    @Test
    fun testGameMonsterNamesReachTheirGoals() {
        val tables = MonstersTables(guideData)
        val monsters = blocking { tables.monsters() }
        assertEquals(monsters.size, mapping.monsterGoals.size)
        assertEquals(monsters.map { it.id }.toSet(), mapping.monsterGoals.keys)
        val expected =
            mapOf(
                "Green Slime" to "slimes", "Frost Jelly" to "slimes", "Sludge" to "slimes", "Tiger Slime" to "slimes",
                "Dust Spirit" to "dust-sprites", "Fly" to "cave-insects", "Grub" to "cave-insects", "Bug" to "cave-insects",
                "Bat" to "bats", "Iridium Bat" to "bats", "Rock Crab" to "rock-crabs", "Iridium Crab" to "rock-crabs",
                "Skeleton Mage" to "skeletons", "Duggy" to "duggies", "Magma Duggy" to "duggies", "Mummy" to "mummies",
                "Pepper Rex" to "pepper-rex", "Royal Serpent" to "serpents", "Magma Sparker" to "magma-sprites",
                "Shadow Brute" to "void-spirits",
            )
        for ((name, goal) in expected) assertEquals(name, listOf(goal), mapping.monsterGoals[SaveMonsterName.slug(name)])
        assertNull("not guessed: unmapped", mapping.monsterGoals[SaveMonsterName.slug("Shadow Guy")])
        // A monster in no goal is still in the table, with no goal, so the diff skips it rather than listing it.
        val members = blocking { tables.eradicationGoals() }.flatMap { it.memberMonsterIds }.toSet()
        val loners = monsters.map { it.id }.filter { it !in members }
        assertTrue("the table has monsters in no goal", loners.isNotEmpty())
        for (id in loners) assertEquals(id, emptyList<String>(), mapping.monsterGoals[id])
    }

    @Test
    fun testEmptyFarmKnowsTheNewCategoriesKeys() {
        val farm = emptyFarm
        val chest = blocking { guideData.craftingRecipeRows() }.single { it.name == "Chest" }
        assertEquals("Learned: Chest", farm.crafting.known[CraftingImportKey.learned(chest.id)])
        assertEquals("Crafted: Chest", farm.crafting.known[CraftingImportKey.crafted(chest.id)])
        assertEquals(2 * mapping.craftingRecipes.values.toSet().size, farm.crafting.known.size)
        assertEquals("Secret Note #1", farm.secretNotes.known["note-1"])
        assertEquals("Slimes", farm.monsters.known["slimes"])
        assertEquals(blocking { MonstersTables(guideData).eradicationGoals() }.map { it.id }.toSet(), farm.monsters.known.keys)
        assertEquals(5, farm.mastery.known.size)
        assertEquals(blocking { PerfectionTables(guideData).shippingCollection() }.size, farm.shipped.known.size)
        assertTrue(
            farm.crafting.done.isEmpty() && farm.shipped.done.isEmpty() && farm.secretNotes.done.isEmpty() &&
                farm.monsters.kills.isEmpty() && farm.mastery.done.isEmpty(),
        )
    }

    // Each mapped key is what the category's screen writes (Android only).

    /**
     * `CraftingProgress.setLearned` / `toggleCrafted` (`CraftingProgress.kt:75-89`) store the recipe id a crafting key
     * decodes to, in the domain [SaveImportKeys.craftingDomain] names.
     */
    @Test
    fun aCraftingKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val chest = mapping.craftingRecipes.getValue("Chest")
            val progress = CraftingProgress(store, farm.id)
            progress.setLearned(chest, true)
            progress.toggleCrafted(chest)
            val stored = rows(farm).filter { it.completed }.map { it.domain to it.entityId }.toSet()
            val keys = setOf(CraftingImportKey.learned(chest), CraftingImportKey.crafted(chest))
            assertTrue(emptyFarm.crafting.known.keys.containsAll(keys))
            val expected = keys.map { CraftingImportKey.decode(it)!! }.map { SaveImportKeys.craftingDomain(it) to it.recipeId }.toSet()
            assertEquals(setOf(CraftingProgress.CRAFTING_LEARNED to "(BC)130", CraftingProgress.CRAFTING to "(BC)130"), expected)
            assertEquals(expected, stored)
        }

    /** `ShippedProgress.toggle` (`PerfectionTrackers.kt:197`) with the collection row's id stores the mapped key. */
    @Test
    fun aShippedKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val parsnip = PerfectionTables(guideData).shippingCollection().first { it.itemId == "(O)24" }
            ShippedProgress(store, farm.id).toggle(parsnip.id)
            val row = rows(farm).single()
            assertEquals(PerfectionTrackers.SHIPPED, row.domain)
            assertEquals(SaveImportKeys.flagDomain(ImportCategory.SHIPPED), row.domain)
            assertEquals(mapping.shipping["(O)24"], row.entityId)
            assertTrue(row.entityId in emptyFarm.shipped.known)
        }

    /** `SecretNotesProgress.toggleFound` (`SecretNotesProgress.kt:68`) with note 1's id stores the mapped key. */
    @Test
    fun aSecretNoteKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val one = guideData.secretNoteRows().single { it.number == 1 }
            SecretNotesProgress(store, farm.id).toggleFound(one.id)
            val row = rows(farm).single()
            assertEquals(SecretNotesDomains.SECRET_NOTE, row.domain)
            assertEquals(SaveImportKeys.flagDomain(ImportCategory.SECRET_NOTES), row.domain)
            assertEquals(mapping.secretNotes[1], row.entityId)
            assertTrue(row.entityId in emptyFarm.secretNotes.known)
        }

    /** `SkillsProgress.toggleMastery` (`SkillsProgress.kt:178-179`) with the Mining mastery's id stores the mapped key. */
    @Test
    fun aMasteryKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val skills = SkillsTables(guideData)
            val mining = skills.masteries().single { it.skillId == "mining" }
            SkillsProgress(store, farm.id, skills.professions()).toggleMastery(mining.id)
            val row = rows(farm).single()
            assertEquals(SkillsDomains.MASTERY, row.domain)
            assertEquals(SaveImportKeys.flagDomain(ImportCategory.MASTERY), row.domain)
            assertEquals("save index 3 is mining", mapping.masteries[3], row.entityId)
            assertTrue(row.entityId in emptyFarm.mastery.known)
        }

    /**
     * `EradicationProgress.setKills` (`EradicationProgress.kt:60, 77-78`) stores a goal's kills as an int under the goal id
     * the mapping gives the Green Slime, in `eradication`; never a `claimed.` row.
     */
    @Test
    fun aMonsterGoalKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val goal = mapping.monsterGoals.getValue(SaveMonsterName.slug("Green Slime")).single()
            EradicationProgress(store, farm.id).setKills(goal, 12)
            val row = rows(farm).single()
            assertEquals(SaveImportKeys.KILLS_DOMAIN, row.domain)
            assertEquals("eradication", row.domain)
            assertEquals("slimes", row.entityId)
            assertEquals(12, row.intValue)
            assertTrue(row.entityId in emptyFarm.monsters.known)
            assertFalse(emptyFarm.monsters.known.keys.any { it.startsWith(EradicationProgress.CLAIMED_PREFIX) })
        }

    private companion object {
        const val TIMEOUT_MS = 60_000L
    }
}
