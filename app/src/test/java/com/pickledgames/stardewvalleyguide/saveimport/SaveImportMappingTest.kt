package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * ASV-477: the mapping table and the empty farm from the bundled tables, in Android's keys (sprint-6b README decision
 * 5). Ports iOS `SaveImportMappingTests` at `034ccf35` (`Packages/AppShell/Tests/AppShellTests/SaveImportMappingTests.
 * swift`) by name, with the Android key in place of iOS's diff string; `testCurrentStateReadsTheServices` is ASV-493's.
 * The `…IsWhatTheScreenWrites` cases toggle each category through its own screen model on an in-memory Room and read
 * back the row it stored: the mapped key must be that row's entity id, in that domain.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportMappingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("save-import-mapping-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, kotlinx.coroutines.Dispatchers.Unconfined)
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

    private fun options(): ListDisplayOptionsStore =
        ListDisplayOptionsStore(context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE))

    // iOS SaveImportMappingTests, by name

    /** Fish by `Fish.json` id, dishes by `legacyKey` (Fried Egg (O)194 → 28), museum by row id; villagers by id. */
    @Test
    fun testItemIdsMapToTheTrackersExistingKeys() {
        assertEquals("(O)145", mapping.fish["(O)145"])
        assertEquals("(O)128", mapping.fish["(O)128"])
        assertEquals("28", mapping.dishes["(O)194"])
        assertEquals("artifact:chipped-amphora", mapping.museum["(O)100"])
        assertEquals("mineral:emerald", mapping.museum["(O)60"])
        assertEquals("Penny", mapping.villagers["Penny"])
        assertEquals("the marriage table's roommate, never dated", setOf("Krobus"), mapping.roommates)
        val fishRows = blocking { guideData.fish().rows }
        assertEquals(fishRows.map { it.itemId }.toSet().size, mapping.fish.size)
        val dishRows = blocking { CookingModel.dishRows(guideData) }
        assertEquals(dishRows.map { it.id }.toSet().size, mapping.dishes.size)
        // One row each of the ticket's key table: the Community Center key is the slot's record key.
        val construction = mapping.bundles.single { it.name == "Construction Bundle" }
        assertEquals(
            listOf("construction-bundle.(O)388", "construction-bundle.(O)388#2", "construction-bundle.(O)390", "construction-bundle.(O)709"),
            construction.slots.map { it.key },
        )
    }

    /** The museum covers minerals and artifacts only; no lost book is in the table or the known keys. */
    @Test
    fun testMuseumMapsMineralsAndArtifactsOnly() {
        val rows = blocking { guideData.museum().rows }
        val books = rows.filter { it.kind == "lostBook" }
        assertTrue("the table has lost books to leave out", books.isNotEmpty())
        val expected = rows.filter { it.kind != "lostBook" && it.itemId != null }.size
        assertEquals(expected, mapping.museum.size)
        assertFalse(mapping.museum.values.any { it.startsWith("lostbook") })
        assertTrue(mapping.museum.values.all { it.startsWith("mineral:") || it.startsWith("artifact:") })
        val known = emptyFarm.museum.known
        assertFalse(known.keys.any { it.startsWith("lostbook") })
        assertTrue(books.none { it.id in known })
        assertEquals(rows.count { it.kind != "lostBook" }, known.size)
    }

    /**
     * The 31 standard bundles only; every item slot has an item id (quality entries resolved by name) and every Vault
     * slot a gold amount; Quality Crops and the Missing Bundle resolve to the game's ids.
     */
    @Test
    fun testStandardBundleSlotsAllResolve() {
        val standard = blocking { guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT } }
        assertEquals(standard.size, mapping.bundles.size)
        assertEquals(31, mapping.bundles.size)
        for (bundle in mapping.bundles) {
            for (slot in bundle.slots) assertTrue(slot.key, (slot.itemId == null) != (slot.gold == null))
        }
        val quality = mapping.bundles.single { it.name == "Quality Crops Bundle" }
        assertEquals(listOf("(O)24", "(O)254", "(O)276", "(O)270"), quality.slots.map { it.itemId })
        assertEquals(listOf(2, 2, 2, 2), quality.slots.map { it.quality })
        val missing = mapping.bundles.single { it.name == "The Missing Bundle" }
        val wine = missing.slots.single { it.key.endsWith("Wine Silver Quality") }
        assertEquals("(O)348", wine.itemId)
        assertEquals(1, wine.quality)
        assertEquals("the-missing-bundle.Wine Silver Quality", wine.key)
        assertEquals(listOf(2500, 5000, 10000, 25000), mapping.bundles.flatMap { it.slots }.mapNotNull { it.gold }.sorted())
    }

    /** Two standard bundles never share a slot signature, and no CC key repeats, so a match is unambiguous. */
    @Test
    fun testStandardBundlesAreDistinctAndKeysAreUnique() {
        val signatures =
            mapping.bundles.map { bundle -> bundle.slots.map { "${it.itemId ?: "-1"}:${it.quality}:${it.gold ?: 0}" }.sorted() }
        assertEquals(signatures.size, signatures.toSet().size)
        val keys = mapping.bundles.flatMap { it.slots }.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }

    /**
     * Every key leads back to the row that made it (iOS checks its separator round trip; Android's keys are row ids):
     * a museum key is the row of the item id it is mapped from; a CC key is its bundle's record key at the slot's
     * position; a dish key reads back to its `legacyKey`; crafting keys decode to their recipe and flag.
     */
    @Test
    fun testKeysRoundTrip() {
        val museumRows = blocking { guideData.museum().rows }.associateBy { it.id }
        for ((itemId, key) in mapping.museum) assertEquals(key, itemId, museumRows.getValue(key).itemId)
        val standard = blocking { guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT } }
        for ((index, bundle) in standard.withIndex()) {
            assertEquals(bundle.name, mapping.bundles[index].name)
            assertEquals(CommunityCenterSlots.recordKeys(bundle), mapping.bundles[index].slots.map { it.key })
        }
        assertEquals(28, SaveImportKeys.dishLegacyKey(SaveImportKeys.dish(28)))
        assertNull(SaveImportKeys.dishLegacyKey("Fried Egg"))
        assertEquals(CraftingImportKey.Decoded("(BC)130", crafted = false), CraftingImportKey.decode(CraftingImportKey.learned("(BC)130")))
        assertEquals(CraftingImportKey.Decoded("(BC)130", crafted = true), CraftingImportKey.decode(CraftingImportKey.crafted("(BC)130")))
        assertFalse("lost books never map", mapping.museum.values.contains("lostbook:1"))
    }

    @Test
    fun testFarmTypesAndSeasonsRoundTrip() {
        for (type in FarmType.entries) {
            assertEquals(type, SaveImportMappingBuilder.farmType(SaveImportMappingBuilder.saveFarmType(type)))
        }
        assertEquals(SaveFarmType.entries.toSet(), FarmType.entries.map(SaveImportMappingBuilder::saveFarmType).toSet())
        assertEquals(SaveFarmType.FOREST, SaveImportMappingBuilder.saveFarmType(FarmType.Forest))
        assertEquals(SaveFarmType.HILL_TOP, SaveImportMappingBuilder.saveFarmType(FarmType.Hilltop))
        for (season in Season.entries) {
            assertEquals(season, SaveImportMappingBuilder.season(SaveImportMappingBuilder.saveSeason(season)))
        }
        assertEquals(SaveSeason.entries.toSet(), Season.entries.map(SaveImportMappingBuilder::saveSeason).toSet())
    }

    /** The empty farm starts on the new-farm default and knows every category's keys, with nothing done. */
    @Test
    fun testEmptyFarmKnowsEveryKeyAndHasNothingDone() {
        val farm = emptyFarm
        assertEquals(SaveFarmDate(1, SaveSeason.SPRING, 1), farm.date)
        assertEquals(SaveFarmType.STANDARD, farm.farmType)
        assertEquals("Sunfish", farm.fish.known["(O)145"])
        assertEquals("Fried Egg", farm.cooking.known["28"])
        assertEquals("More Wood (Construction Bundle)", farm.communityCenter.known["construction-bundle.(O)388#2"])
        assertEquals("Penny", farm.friendship.known["Penny"])
        assertEquals("Emerald", farm.museum.known["mineral:emerald"])
        assertEquals(mapping.bundles.flatMap { it.slots }.map { it.key }.toSet(), farm.communityCenter.known.keys)
        assertTrue(mapping.fish.values.toSet() == farm.fish.known.keys)
        assertTrue(mapping.dishes.values.toSet() == farm.cooking.known.keys)
        assertTrue(farm.friendship.known.keys.containsAll(mapping.villagers.values))
        assertTrue(
            farm.fish.done.isEmpty() && farm.museum.done.isEmpty() && farm.communityCenter.done.isEmpty() &&
                farm.cooking.done.isEmpty() && farm.friendship.hearts.isEmpty() && farm.friendship.dating.isEmpty(),
        )
        assertNull(farm.friendship.spouse)
        assertFalse(farm.isJojaMember || farm.remixedBundles)
    }

    // Ticket criteria

    /** After `packGeneration` moves, the mapping and the empty farm are new instances; before, the same ones. */
    @Test
    fun aPackChangeRebuildsTheMapping() =
        blocking {
            val packs = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true)
            val first = SaveImportMappingBuilder.mapping(packs)
            val farm = SaveImportMappingBuilder.emptyFarm(packs)
            assertSame(first, SaveImportMappingBuilder.mapping(packs))
            assertSame(farm, SaveImportMappingBuilder.emptyFarm(packs))
            assertNotSame("another GuideData has its own cache", first, SaveImportMappingBuilder.mapping(guideData))
            val before = packs.packGeneration.value
            assertTrue(packs.setActivePacks(listOf("test")))
            assertEquals(before + 1, packs.packGeneration.value)
            val second = SaveImportMappingBuilder.mapping(packs)
            assertNotSame(first, second)
            assertNotSame(farm, SaveImportMappingBuilder.emptyFarm(packs))
            assertSame(second, SaveImportMappingBuilder.mapping(packs))
            // The rebuilt table reads the merged villagers: the pack's villager is mapped, the vanilla ones stay.
            val packVillagers = packs.villagers().rows.map { it.id }.toSet() - guideData.vanillaVillagers().rows.map { it.id }.toSet()
            assertTrue("the fixture pack adds a villager", packVillagers.isNotEmpty())
            assertTrue(second.villagers.values.containsAll(packVillagers))
            assertFalse(first.villagers.values.any { it in packVillagers })
            assertEquals("Penny", second.villagers["Penny"])
            // The rebuilt empty farm knows the pack's villager too; the one built before the change does not.
            val rebuiltFarm = SaveImportMappingBuilder.emptyFarm(packs)
            assertTrue("$packVillagers in ${rebuiltFarm.friendship.known.keys}", rebuiltFarm.friendship.known.keys.containsAll(packVillagers))
            assertFalse(farm.friendship.known.keys.any { it in packVillagers })
        }

    /**
     * The spouse maps to the one fixed row: entity `current` in `spouse`, text the villager id; the row the Friendship
     * editor writes (`FriendshipProgress.setSpouse`, `FriendshipProgress.kt:52-53`).
     */
    @Test
    fun theSpouseMapsToTheCurrentEntry() =
        blocking {
            val penny = mapping.villagers.getValue("Penny")
            assertEquals(SaveImportKeys.TextRow(TrackerDomains.SPOUSE, "current", "Penny"), SaveImportKeys.spouse(penny))
            assertEquals(FriendshipProgress.SPOUSE_ENTRY_ID, SaveImportKeys.spouse(penny).entityId)
            val farm = farm()
            FriendshipProgress(store, farm.id).setSpouse(penny)
            val row = rows(farm).single()
            assertEquals(SaveImportKeys.spouse(penny), SaveImportKeys.TextRow(row.domain, row.entityId, row.textValue))
        }

    // Each mapped key is what the category's screen writes (Android only: iOS's keys are its own store's).

    /** `FishingModel.toggle` (`FishingModel.kt:277-278`) with the list's fish id stores the mapped key in `fish`. */
    @Test
    fun aFishKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val model = FishingModel(guideData.fish().rows, store, options(), Season.SPRING)
            val pufferfish = model.allFish(emptySet()).single { it.itemId == "(O)128" }
            model.toggle(farm.id, pufferfish.id)
            val row = rows(farm).single()
            assertEquals(SaveImportKeys.flagDomain(ImportCategory.FISH), row.domain)
            assertEquals(mapping.fish["(O)128"], row.entityId)
            assertTrue(row.entityId in emptyFarm.fish.known)
        }

    /** `CookingModel.toggle` (`CookingModel.kt:215-216`, [Dish.entityId]) stores the mapped key in `eventIds`. */
    @Test
    fun aDishKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val model = CookingModel(store, guideData, options())
            val friedEgg = Dish.of(CookingModel.dishRows(guideData).single { it.id == "(O)194" }, isCompleted = false)
            model.toggle(farm, friedEgg)
            val row = rows(farm).single()
            assertEquals(SaveImportKeys.flagDomain(ImportCategory.COOKING), row.domain)
            assertEquals(TrackerDomains.COOKED_DISHES, row.domain)
            assertEquals(mapping.dishes["(O)194"], row.entityId)
        }

    /** `MuseumModel.toggle` (`MuseumModel.kt:230-231`) with the list's row id stores the mapped key in `museum`. */
    @Test
    fun aMuseumKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val model = MuseumModel(store, guideData)
            val emerald = model.snapshot(farm).first().entries.single { it.name == "Emerald" }
            model.toggle(farm, emerald.id)
            val row = rows(farm).single()
            assertEquals(SaveImportKeys.flagDomain(ImportCategory.MUSEUM), row.domain)
            assertEquals(mapping.museum["(O)60"], row.entityId)
            assertTrue(row.entityId in emptyFarm.museum.known)
        }

    /** `CommunityCenterSlots.toggle` with the checklist slot's key (`recordKeys`) stores the mapped key in `ccStandard`. */
    @Test
    fun aCommunityCenterKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val slots = CommunityCenterSlots(store, guideData)
            val moreWood = slots.checklistSlots(farm).first().single { it.bundleName == "Construction Bundle" && it.itemName == "More Wood" }
            slots.toggle(farm, moreWood.key)
            val row = rows(farm).single()
            assertEquals(SaveImportKeys.flagDomain(ImportCategory.COMMUNITY_CENTER), row.domain)
            val mapped = mapping.bundles.single { it.name == "Construction Bundle" }.slots[1]
            assertEquals(mapped.key, row.entityId)
            assertTrue(row.entityId in emptyFarm.communityCenter.known)
        }

    /**
     * `FriendshipProgress.setHearts` / `setDating` (`FriendshipProgress.kt:78-94`) store under the mapped villager id;
     * dating is the text `on`.
     */
    @Test
    fun aVillagerKeyIsWhatTheScreenWrites() =
        blocking {
            val farm = farm()
            val friendship = FriendshipProgress(store, farm.id)
            friendship.setHearts(5, mapping.villagers.getValue("Abigail"))
            friendship.setDating(true, mapping.villagers.getValue("Haley"))
            val rows = rows(farm)
            val hearts = rows.single { it.domain == TrackerDomains.FRIENDSHIP_HEARTS }
            assertEquals("Abigail", hearts.entityId)
            assertEquals(5, hearts.intValue)
            val dating = rows.single { it.domain == TrackerDomains.FRIENDSHIP_DATING }
            assertEquals(SaveImportKeys.dating("Haley", true), SaveImportKeys.TextRow(dating.domain, dating.entityId, dating.textValue))
            assertNotNull(emptyFarm.friendship.known[hearts.entityId])
        }

    private companion object {
        const val TIMEOUT_MS = 60_000L
    }
}
