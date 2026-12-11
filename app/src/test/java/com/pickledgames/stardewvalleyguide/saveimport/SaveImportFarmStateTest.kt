package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTables
import com.pickledgames.stardewvalleyguide.perfection.ShippedProgress
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesDomains
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesProgress
import com.pickledgames.stardewvalleyguide.secretnotes.secretNoteRows
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.skills.SkillsTables
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * ASV-493: [SaveImportFarmState], the farm as an import sees it, read from the store under ASV-477's keys. Ports iOS
 * `testCurrentStateReadsTheServices` (`SaveImportMappingTests.swift:107-149`) and `testCurrentStateReadsTheFiveTrackers`
 * (`SaveImportExtendedMappingTests.swift:76-97`) at `034ccf35` by name. The `…ScreenWriteIsRead` cases ("the mapping
 * and the screens agree") write one row through the category's own writer, the one its screen calls, and assert
 * `currentState` reads it under the mapped key; each also stores a row the empty farm does not know, which must not be
 * read. In-memory Room through [RoomTestDb] (A15); every wait is bounded by [withTimeout].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportFarmStateTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences =
        context.getSharedPreferences("save-import-farm-state-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val reader = SaveImportFarmState(store, guideData)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { block() } }

    private val mapping: SaveImportMapping by lazy { blocking { SaveImportMappingBuilder.mapping(guideData) } }
    private val emptyFarm: CurrentFarmState by lazy { blocking { SaveImportMappingBuilder.emptyFarm(guideData) } }

    private suspend fun farm(): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        return store.farms().first().single { it.id == id }
    }

    private suspend fun state(farm: StoredFarm): CurrentFarmState = reader.currentState(farm.id)!!

    private fun rows(farm: StoredFarm): List<TrackerProgressEntry> = db.getTrackerProgressDao().allRows(farm.id)

    private fun options(): ListDisplayOptionsStore =
        ListDisplayOptionsStore(context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE))

    /** A completed row of [domain] under an id no table lists: never read. */
    private suspend fun unknownRow(
        farm: StoredFarm,
        domain: String,
    ) = store.setCompleted(farm.id, domain, UNKNOWN_ID, true)

    // iOS, by name

    /** The reader sees exactly what the store holds, in the import's key space, and writes nothing. */
    @Test
    fun testCurrentStateReadsTheServices() =
        blocking {
            val farm = farm()
            val fishing = FishingModel(guideData.fish().rows, store, options(), Season.SPRING)
            fishing.toggle(farm.id, fishing.allFish(emptySet()).single { it.name == "Sunfish" }.id)
            store.setCompleted(farm.id, TrackerDomains.FISH, "Not A Pipeline Fish", true)
            val friedEgg = Dish.of(CookingModel.dishRows(guideData).single { it.id == "(O)194" }, isCompleted = false)
            CookingModel(store, guideData, options()).toggle(farm, friedEgg)
            val museum = MuseumModel(store, guideData)
            val entries = museum.snapshot(farm).first().entries
            museum.toggle(farm, entries.single { it.name == "Emerald" }.id)
            val book = guideData.museum().rows.first { it.kind == "lostBook" }
            museum.toggle(farm, book.id)
            val center = CommunityCenterSlots(store, guideData)
            center.toggle(farm, center.checklistSlots(farm).first().single { it.bundleName == "Construction Bundle" && it.itemName == "More Wood" }.key)
            val friendship = FriendshipProgress(store, farm.id) { ProgressScope.HOST }
            friendship.setSpouse(mapping.villagers.getValue("Penny"))
            friendship.setHearts(12, mapping.villagers.getValue("Penny"))
            friendship.setHearts(3, mapping.villagers.getValue("Abigail"))
            friendship.setDating(true, mapping.villagers.getValue("Haley"))
            store.updateContext(farm.id) {
                it.copy(day = 9, season = Season.FALL, year = 2, farmType = FarmType.Forest, route = FarmRoute.JOJA, remixedBundles = true)
            }
            val before = rows(farm)

            val state = state(farm)

            assertEquals(SaveFarmDate(9, SaveSeason.FALL, 2), state.date)
            assertEquals(SaveFarmType.FOREST, state.farmType)
            assertTrue(state.isJojaMember)
            assertTrue(state.remixedBundles)
            assertEquals("only known fish are read", setOf("(O)145"), state.fish.done)
            assertEquals(setOf("28"), state.cooking.done)
            assertEquals("a done lost book is left out", setOf("mineral:emerald"), state.museum.done)
            assertEquals(setOf("construction-bundle.(O)388#2"), state.communityCenter.done)
            assertEquals(mapOf("Penny" to 12, "Abigail" to 3), state.friendship.hearts)
            assertEquals("Penny", state.friendship.spouse)
            assertEquals(setOf("Haley"), state.friendship.dating)
            assertEquals("read-only", before, rows(farm))
        }

    /** Crafting's two flags, shipped, secret notes, the goals' kills and mastery, each from its own domain. */
    @Test
    fun testCurrentStateReadsTheFiveTrackers() =
        blocking {
            val farm = farm()
            val chest = mapping.craftingRecipes.getValue("Chest")
            val crafting = CraftingProgress(store, farm.id)
            crafting.setLearned(chest, true)
            crafting.setCrafted(chest, true)
            ShippedProgress(store, farm.id).toggle("parsnip")
            SecretNotesProgress(store, farm.id).toggleFound("note-3")
            EradicationProgress(store, farm.id).setKills("slimes", 12)
            val skills = SkillsTables(guideData)
            SkillsProgress(store, farm.id, skills.professions()).toggleMastery("mining")

            val state = state(farm)

            assertEquals(setOf(CraftingImportKey.learned(chest), CraftingImportKey.crafted(chest)), state.crafting.done)
            assertEquals(setOf("parsnip"), state.shipped.done)
            assertEquals(setOf("note-3"), state.secretNotes.done)
            assertEquals(mapOf("slimes" to 12), state.monsters.kills)
            assertEquals(setOf("mining"), state.mastery.done)
            assertEquals("the known goals are the template's", emptyFarm.monsters.known, state.monsters.known)
        }

    // The mapping and the screens agree: one per category

    /** `FishingModel.toggle` with the list's Pufferfish → `(O)128` in `fish.done`. */
    @Test
    fun aFishScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val model = FishingModel(guideData.fish().rows, store, options(), Season.SPRING)
            model.toggle(farm.id, model.allFish(emptySet()).single { it.itemId == "(O)128" }.id)
            unknownRow(farm, TrackerDomains.FISH)
            assertEquals(setOf(mapping.fish.getValue("(O)128")), state(farm).fish.done)
        }

    /** `CookingModel.toggle` with the list's Fried Egg → its `legacyKey` `28` in `cooking.done`. */
    @Test
    fun aCookingScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val friedEgg = Dish.of(CookingModel.dishRows(guideData).single { it.id == "(O)194" }, isCompleted = false)
            CookingModel(store, guideData, options()).toggle(farm, friedEgg)
            unknownRow(farm, TrackerDomains.COOKED_DISHES)
            assertEquals(setOf(mapping.dishes.getValue("(O)194")), state(farm).cooking.done)
        }

    /** `MuseumModel.toggle` with the list's Emerald → its row id; a lost book is never read. */
    @Test
    fun aMuseumScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val model = MuseumModel(store, guideData)
            model.toggle(farm, model.snapshot(farm).first().entries.single { it.name == "Emerald" }.id)
            model.toggle(farm, guideData.museum().rows.first { it.kind == "lostBook" }.id)
            unknownRow(farm, TrackerDomains.MUSEUM)
            assertEquals(setOf(mapping.museum.getValue("(O)60")), state(farm).museum.done)
        }

    /** `CommunityCenterSlots.toggle` with the checklist's More Wood slot → its record key in `communityCenter.done`. */
    @Test
    fun aCommunityCenterScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val slots = CommunityCenterSlots(store, guideData)
            val moreWood = slots.checklistSlots(farm).first().single { it.bundleName == "Construction Bundle" && it.itemName == "More Wood" }
            slots.toggle(farm, moreWood.key)
            unknownRow(farm, TrackerDomains.CC_STANDARD)
            val mapped = mapping.bundles.single { it.name == "Construction Bundle" }.slots[1].key
            assertEquals(setOf(mapped), state(farm).communityCenter.done)
        }

    /**
     * `CraftingProgress.toggleLearned` / `toggleCrafted` (the Crafting page's two boxes) → the two keys; the materials
     * row and an unknown recipe are never read, and a flag reads under its own key only.
     */
    @Test
    fun aCraftingScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val chest = mapping.craftingRecipes.getValue("Chest")
            val torch = mapping.craftingRecipes.getValue("Torch")
            val progress = CraftingProgress(store, farm.id)
            progress.toggleLearned(chest)
            progress.toggleCrafted(torch)
            progress.toggleMaterial("chip")
            unknownRow(farm, CraftingProgress.CRAFTING)
            unknownRow(farm, CraftingProgress.CRAFTING_LEARNED)
            store.setCompleted(farm.id, CraftingProgress.CRAFTING, CraftingProgress.MATERIALS_ID, true)
            assertEquals(setOf(CraftingImportKey.learned(chest), CraftingImportKey.crafted(torch)), state(farm).crafting.done)
        }

    /** `ShippedProgress.toggle` with the collection row of Parsnip → its id in `shipped.done`. */
    @Test
    fun aShippedScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val parsnip = PerfectionTables(guideData).shippingCollection().first { it.itemId == "(O)24" }
            ShippedProgress(store, farm.id).toggle(parsnip.id)
            unknownRow(farm, SaveImportKeys.flagDomain(ImportCategory.SHIPPED)!!)
            assertEquals(setOf(mapping.shipping.getValue("(O)24")), state(farm).shipped.done)
        }

    /** `SecretNotesProgress.toggleFound` with note 1's id → `secretNotes.done`; solving a note is not finding it. */
    @Test
    fun aSecretNoteScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val notes = SecretNotesProgress(store, farm.id)
            notes.toggleFound(guideData.secretNoteRows().single { it.number == 1 }.id)
            store.setCompleted(farm.id, SecretNotesDomains.SECRET_NOTE_SOLVED, guideData.secretNoteRows().single { it.number == 2 }.id, true)
            unknownRow(farm, SaveImportKeys.flagDomain(ImportCategory.SECRET_NOTES)!!)
            assertEquals(setOf(mapping.secretNotes.getValue(1)), state(farm).secretNotes.done)
        }

    /** `SkillsProgress.toggleMastery` with the Mining mastery → save index 3's key in `mastery.done`. */
    @Test
    fun aMasteryScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val skills = SkillsTables(guideData)
            SkillsProgress(store, farm.id, skills.professions()).toggleMastery(skills.masteries().single { it.skillId == "mining" }.id)
            unknownRow(farm, SaveImportKeys.flagDomain(ImportCategory.MASTERY)!!)
            assertEquals(setOf(mapping.masteries.getValue(3)), state(farm).mastery.done)
        }

    /**
     * `EradicationProgress.setKills` for the Green Slime's goal → its count; a claimed reward, a goal at 0 and a goal
     * no table lists are never read (iOS `:223`).
     */
    @Test
    fun aMonsterScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val eradication = EradicationProgress(store, farm.id)
            val slimes = mapping.monsterGoals.getValue(SaveMonsterName.slug("Green Slime")).single()
            eradication.setKills(slimes, 12)
            eradication.toggleClaimed(slimes)
            val other = emptyFarm.monsters.known.keys.first { it != slimes }
            eradication.setKills(other, 0)
            store.setValue(farm.id, SaveImportKeys.KILLS_DOMAIN, UNKNOWN_ID, 5)
            store.setValue(farm.id, SaveImportKeys.KILLS_DOMAIN, EradicationProgress.CLAIMED_PREFIX + slimes, 7)
            // iOS `max(0, v) > 0`: a negative raw count on a known goal is not a kill count.
            val third = emptyFarm.monsters.known.keys.first { it != slimes && it != other }
            store.setValue(farm.id, SaveImportKeys.KILLS_DOMAIN, third, -5)
            assertEquals(mapOf(slimes to 12), state(farm).monsters.kills)
        }

    /** `FriendshipProgress.setHearts` → hearts by villager id, clamped to 10; a villager no table lists is not read. */
    @Test
    fun aHeartsScreenWriteIsRead() =
        blocking {
            val farm = farm()
            FriendshipProgress(store, farm.id) { ProgressScope.HOST }.setHearts(5, mapping.villagers.getValue("Abigail"))
            store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, mapping.villagers.getValue("Sam"), 20)
            store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, UNKNOWN_ID, 4)
            // iOS `min(max(value, 0), cap)` (`SaveImportMapping+Pipeline.swift:204`): a negative raw value reads 0.
            store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, mapping.villagers.getValue("Leah"), -3)
            assertEquals(
                mapOf("Abigail" to 5, "Sam" to FriendshipProgress.MAX_HEARTS, "Leah" to 0),
                state(farm).friendship.hearts,
            )
        }

    /** `FriendshipProgress.setDating` → the villager in `friendship.dating`; un-dating and an unknown id are not read. */
    @Test
    fun aDatingScreenWriteIsRead() =
        blocking {
            val farm = farm()
            val friendship = FriendshipProgress(store, farm.id) { ProgressScope.HOST }
            friendship.setDating(true, mapping.villagers.getValue("Haley"))
            friendship.setDating(true, mapping.villagers.getValue("Leah"))
            friendship.setDating(false, mapping.villagers.getValue("Leah"))
            store.setText(farm.id, TrackerDomains.FRIENDSHIP_DATING, UNKNOWN_ID, FriendshipProgress.DATING_ON_VALUE)
            store.setText(farm.id, TrackerDomains.FRIENDSHIP_DATING, mapping.villagers.getValue("Maru"), "off")
            assertEquals(setOf("Haley"), state(farm).friendship.dating)
        }

    // The ticket's cases

    /**
     * A farmhand viewed through the co-op service (S6a-405) still reads the host's rows: the save's `<player>` is the
     * host (iOS `AppShellCoordinator.swift:1489-1497`). The farmhand's own rows are what `playerState` reads for them.
     */
    @Test
    fun currentStateReadsTheHostWhoeverIsViewed() =
        blocking {
            val farm = farm()
            val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
            val ben = coop.addPlayer(farm.id, "Ben")
            val host = FishingModel(guideData.fish().rows, store, options(), Season.SPRING)
            host.toggle(farm.id, "(O)128")
            FriendshipProgress(store, farm.id) { ProgressScope.HOST }.setHearts(6, "Abigail")
            assertTrue(coop.setViewedPlayer(farm.id, ben.id))
            assertEquals(ben.id, coop.viewedPlayerId(farm.id))
            val viewed = FishingModel(guideData.fish().rows, store, options(), Season.SPRING, ChecklistPlayer(coop))
            viewed.toggle(farm.id, "(O)145")
            FriendshipProgress(store, farm.id, ben.id) { ben.id }.setHearts(2, "Abigail")
            CraftingProgress(store, farm.id, ben.id).setLearned(mapping.craftingRecipes.getValue("Chest"), true)

            val state = state(farm)

            assertEquals(setOf("(O)128"), state.fish.done)
            assertEquals(mapOf("Abigail" to 6), state.friendship.hearts)
            assertTrue(state.crafting.done.isEmpty())
            val benState = reader.playerState(farm.id, ben.id)
            assertEquals(setOf("(O)145"), benState.fish.done)
            assertEquals(mapOf("Abigail" to 2), benState.friendship.hearts)
            assertEquals(setOf(CraftingImportKey.learned(mapping.craftingRecipes.getValue("Chest"))), benState.crafting.done)
        }

    /**
     * A spouse set through `FriendshipProgress` reads back as that villager, from the one `current` row; their hearts
     * cap at 14, anyone else's at 10.
     */
    @Test
    fun aSpouseIsReadFromTheCurrentEntry() =
        blocking {
            val farm = farm()
            val friendship = FriendshipProgress(store, farm.id) { ProgressScope.HOST }
            friendship.setSpouse(mapping.villagers.getValue("Krobus"))
            store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Krobus", 20)
            store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Penny", 20)
            val row = rows(farm).single { it.domain == TrackerDomains.SPOUSE }
            assertEquals(SaveImportKeys.spouse("Krobus"), SaveImportKeys.TextRow(row.domain, row.entityId, row.textValue))

            val state = state(farm)

            assertEquals("Krobus", state.friendship.spouse)
            assertEquals(mapOf("Krobus" to FriendshipProgress.MAX_PARTNER_HEARTS, "Penny" to FriendshipProgress.MAX_HEARTS), state.friendship.hearts)
            friendship.setSpouse(null)
            assertNull(state(farm).friendship.spouse)
            // iOS reads `spouseID` unfiltered: an id no table lists (a pack villager gone) still reads back as itself.
            friendship.setSpouse(UNKNOWN_ID)
            assertEquals(UNKNOWN_ID, state(farm).friendship.spouse)
        }

    // Android-only

    /**
     * `playerState` for a farmhand fills the per-player categories only: the host's museum and Community Center rows,
     * and the farm's date, stay as the template has them (ASV-480 reads a farmhand through it).
     */
    @Test
    fun playerStateReadsOnlyThePerPlayerCategories() =
        blocking {
            val farm = farm()
            store.updateContext(farm.id) { it.copy(day = 9, season = Season.FALL, year = 2) }
            store.setCompleted(farm.id, TrackerDomains.MUSEUM, "mineral:emerald", true)
            store.setCompleted(farm.id, TrackerDomains.CC_STANDARD, "construction-bundle.(O)388", true)
            store.setCompleted(farm.id, TrackerDomains.FISH, "(O)128", true, "farmhand-1")

            val state = reader.playerState(farm.id, "farmhand-1")

            assertEquals(setOf("(O)128"), state.fish.done)
            assertEquals(emptyFarm.date, state.date)
            assertTrue(state.museum.done.isEmpty())
            assertTrue(state.communityCenter.done.isEmpty())
            val host = state(farm)
            assertEquals(setOf("mineral:emerald"), host.museum.done)
            assertTrue(host.fish.done.isEmpty())
        }

    /** Every per-player domain is per-player and every world one shared, so a farmhand read never reaches the host's. */
    @Test
    fun theReadDomainsKeepTheirScope() {
        for (domain in SaveImportFarmState.PER_PLAYER_DOMAINS) assertEquals(domain, ProgressScope.PER_PLAYER, ProgressScope.of(domain))
        for (domain in SaveImportFarmState.WORLD_DOMAINS) assertEquals(domain, ProgressScope.SHARED, ProgressScope.of(domain))
        val flagged = ImportCategory.perPlayer.mapNotNull { SaveImportKeys.flagDomain(it) }
        assertTrue(SaveImportFarmState.PER_PLAYER_DOMAINS.containsAll(flagged))
    }

    /** A farm that does not exist reads null. */
    @Test
    fun aMissingFarmReadsNull() =
        blocking {
            assertNull(reader.currentState(MISSING_FARM))
        }

    private companion object {
        const val TIMEOUT_MS = 60_000L
        const val UNKNOWN_ID = "not-a-known-id"
        const val MISSING_FARM = 9_999L
    }
}
