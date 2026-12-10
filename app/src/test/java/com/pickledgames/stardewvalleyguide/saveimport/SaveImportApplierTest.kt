package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ImportHooks
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * ASV-478: [SaveImportApplier] on an in-memory Room ([RoomTestDb], A15). Ports iOS `SaveImportApplierTests` at
 * `034ccf35` (`StardewValleyGuide/StardewValleyGuideTests/SaveImportApplierTests.swift`) by name. Diffs come from
 * [FarmImportDiff.make] against the farm as ASV-493's [SaveImportFarmState.currentState] reads it, so the keys are the
 * trackers' own; every re-read after an apply goes through it too. The pc16 fixture is ASV-474's copy of iOS's.
 *
 * The categories ASV-485 writes (crafting, shipped, secret notes, monsters, mastery) are not written yet, so the
 * re-diff tests select [WRITTEN] only; ASV-485 widens them to every category. Every wait is bounded by [withTimeout].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportApplierTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences =
        context.getSharedPreferences("save-import-applier-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val reader = SaveImportFarmState(store, guideData)

    @After
    fun clear() {
        store.importHooks = null
        preferences.edit().clear().commit()
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { block() } }

    private val mapping: SaveImportMapping by lazy { blocking { SaveImportMappingBuilder.mapping(guideData) } }

    private fun applier(now: () -> Instant = Instant::now) = SaveImportApplier(store, guideData, now)

    private suspend fun farm(): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        return store.farms().first().single { it.id == id }
    }

    private suspend fun storedContext(farm: StoredFarm): FarmContext = store.farms().first().single { it.id == farm.id }.context

    /** The farm as the import sees it: ASV-493's reader, the host's rows. */
    private suspend fun state(farm: StoredFarm): CurrentFarmState = reader.currentState(farm.id)!!

    private suspend fun diff(
        farm: StoredFarm,
        incoming: SaveSnapshot,
    ): FarmImportDiff = FarmImportDiff.make(state(farm), incoming, mapping)

    private fun rows(farm: StoredFarm): List<TrackerProgressEntry> = db.getTrackerProgressDao().allRows(farm.id)

    private fun fixture(): SaveSnapshot = SaveFixtures.snapshot("pc16.farm")

    /** A save that covers every section, has nothing done, and is on a new farm's date and type. iOS `save(friendship:)`. */
    private fun save(friendship: Map<String, SaveFriendship>): SaveSnapshot =
        SaveSnapshot(
            header =
                SaveHeader(
                    gameVersion = "1.6.15", farmerName = "Ann", farmName = "Elm", day = 1, season = SaveSeason.SPRING,
                    year = 1, farmType = SaveFarmType.STANDARD, money = 0, totalMoneyEarned = 0,
                    uniqueMultiplayerId = "7", warnings = emptyList(),
                ),
            friendship = friendship,
        )

    private fun friendship(farm: StoredFarm) = FriendshipProgress(store, farm.id)

    /** Only [WRITTEN]'s parts of a diff: nothing to write in any of them. */
    private fun FarmImportDiff.writtenIsEmpty(): Boolean = WRITTEN.all { this[it].isEmpty }

    // iOS SaveImportApplierTests, by name

    /** AC1: only the Museum category selected → museum rows change; fish, cooking, friendship, CC and the date do not. */
    @Test
    fun testOnlyTheMuseumCategoryChangesOnlyMuseumRecords() =
        blocking {
            val farm = farm()
            val incoming = fixture()
            val diff = diff(farm, incoming)
            assertFalse(
                "the save would change fish, cooking, friendship, the CC and the date",
                diff[ImportCategory.FISH].isEmpty || diff[ImportCategory.COOKING].isEmpty ||
                    diff[ImportCategory.FRIENDSHIP].isEmpty || diff[ImportCategory.COMMUNITY_CENTER].isEmpty ||
                    diff[ImportCategory.DATE].isEmpty,
            )
            val before = state(farm)

            applier().apply(diff, setOf(ImportCategory.MUSEUM), farm.id, incoming.header.uniqueMultiplayerId)

            val after = state(farm)
            assertEquals(setOf("artifact:chipped-amphora", "mineral:emerald"), after.museum.done)
            assertEquals(before.fish, after.fish)
            assertEquals(before.cooking, after.cooking)
            assertEquals(before.friendship, after.friendship)
            assertEquals(before.communityCenter, after.communityCenter)
            assertEquals(before.date, after.date)
            assertEquals(before.farmType, after.farmType)
            assertEquals(
                "only museum rows and the record",
                setOf(TrackerDomains.MUSEUM, SaveImportRecord.DOMAIN),
                rows(farm).map { it.domain }.toSet(),
            )
        }

    /**
     * AC2: a throw on the record's last write (the apply's last, through ASV-495's seam) leaves every category, the
     * context and the record as they were, and the exception reaches the caller.
     */
    @Test
    fun testAThrowingSaveLeavesEveryTouchedModelUnchanged() =
        blocking {
            val farm = farm()
            val dish = mapping.dishes.values.first { it != "28" }
            store.setCompleted(farm.id, TrackerDomains.FISH, CARP, true)
            store.setCompleted(farm.id, TrackerDomains.COOKED_DISHES, dish, true)
            friendship(farm).setHearts(3, "Abigail")
            val incoming = fixture()
            val diff = diff(farm, incoming)
            assertTrue("the save un-does a fish the farm has", CARP in diff[ImportCategory.FISH].toUncomplete)
            assertTrue("and a dish", dish in diff[ImportCategory.COOKING].toUncomplete)
            assertFalse(diff[ImportCategory.DATE].isEmpty || diff[ImportCategory.COMMUNITY_CENTER].isEmpty)
            val before = state(farm)
            val contextBefore = storedContext(farm)
            val rowsBefore = rows(farm)
            val hooks = RecordHooks(throwAfterCheckpoint = 2)
            store.importHooks = hooks

            try {
                applier().apply(diff, ImportCategory.entries.toSet(), farm.id, incoming.header.uniqueMultiplayerId)
                fail("the apply must rethrow the write's exception")
            } catch (_: SaveFailed) {
            }

            assertEquals("the throw was the record's second write", 2, hooks.writesAfterCheckpoint)
            assertTrue("the categories were written before it", hooks.writesBeforeCheckpoint > 5)
            assertEquals(before, state(farm))
            assertEquals(contextBefore, storedContext(farm))
            assertEquals(rowsBefore, rows(farm))
            assertNull(SaveImportRecord(store).uniqueMultiplayerId(farm.id))
            assertEquals(3, friendship(farm).storedHearts("Abigail").first())
            assertNull(friendship(farm).spouseId().first())
        }

    /** AC3: 1500 points → 6 hearts. */
    @Test
    fun testFifteenHundredPointsSetsSixHearts() =
        blocking {
            val farm = farm()
            val incoming = save(mapOf("Abigail" to SaveFriendship(1500, SaveFriendshipStatus.Friendly)))
            applier().apply(diff(farm, incoming), setOf(ImportCategory.FRIENDSHIP), farm.id, "7")
            assertEquals(6, friendship(farm).storedHearts("Abigail").first())
        }

    /** AC3: Married sets the spouse before hearts, so 14 is stored, not clamped to 10. */
    @Test
    fun testAMarriedStatusSetsTheSpouseBeforeFourteenHearts() =
        blocking {
            val farm = farm()
            val incoming = save(mapOf("Penny" to SaveFriendship(3600, SaveFriendshipStatus.Married)))
            applier().apply(diff(farm, incoming), setOf(ImportCategory.FRIENDSHIP), farm.id, "7")
            assertEquals("Penny", friendship(farm).spouseId().first())
            assertEquals("the raw stored value", 14, store.slots(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Penny").intValue)
            val spouseRows = rows(farm).filter { it.domain == TrackerDomains.SPOUSE }
            assertEquals("one spouse row, `current`", listOf(FriendshipProgress.SPOUSE_ENTRY_ID), spouseRows.map { it.entityId })
        }

    /**
     * The save reads Krobus as Engaged during the move-in days; a roommate is never dated. The diff never asks (the
     * mapping's `roommates`), and the applier refuses too: a diff that names Krobus (Android-only half) dates nobody.
     */
    @Test
    fun testAnEngagedRoommateIsNeverSetDating() =
        blocking {
            val farm = farm()
            assertTrue("Krobus" in mapping.roommates)
            val incoming =
                save(
                    mapOf(
                        "Krobus" to SaveFriendship(2500, SaveFriendshipStatus.Engaged),
                        "Haley" to SaveFriendship(2500, SaveFriendshipStatus.Engaged),
                    ),
                )
            applier().apply(diff(farm, incoming), setOf(ImportCategory.FRIENDSHIP), farm.id, "7")
            assertFalse(friendship(farm).isDating("Krobus").first())
            assertTrue("an engaged spouse-to-be still is", friendship(farm).isDating("Haley").first())

            val named = FarmImportDiff(mapOf(ImportCategory.FRIENDSHIP to CategoryDiff(toComplete = setOf("Krobus", "Sam"))))
            applier().apply(named, setOf(ImportCategory.FRIENDSHIP), farm.id, "7")
            assertFalse("a diff naming the roommate still never dates them", friendship(farm).isDating("Krobus").first())
            assertTrue(friendship(farm).isDating("Sam").first())
            assertNull(store.slots(farm.id, TrackerDomains.FRIENDSHIP_DATING, "Krobus").textValue)
        }

    /** An engaged Krobus save re-imports as "Already up to date": the store never dates a roommate, the diff never asks. */
    @Test
    fun testAnEngagedKrobusSaveReimportsAsUpToDate() =
        blocking {
            val farm = farm()
            val incoming = save(mapOf("Krobus" to SaveFriendship(2500, SaveFriendshipStatus.Engaged)))
            val first = diff(farm, incoming)
            assertFalse("Krobus" in first[ImportCategory.FRIENDSHIP].toComplete)
            applier().apply(first, ImportCategory.entries.toSet(), farm.id, "7")
            assertFalse(friendship(farm).isDating("Krobus").first())
            val again = diff(farm, incoming)
            assertTrue("$again", again.isEmpty)
        }

    /**
     * AC4: the same snapshot applied twice through the store, re-read each time through ASV-493's `currentState`, then
     * diffed again → empty (over the categories this ticket writes; ASV-485 widens it to all).
     */
    @Test
    fun testApplyingTheSameSnapshotTwiceThenDiffingIsEmpty() =
        blocking {
            val farm = farm()
            val incoming = fixture()
            val first = diff(farm, incoming)
            assertFalse(first.writtenIsEmpty())
            applier().apply(first, WRITTEN, farm.id, incoming.header.uniqueMultiplayerId)
            val once = diff(farm, incoming)
            assertTrue("one apply through the store is enough: $once", once.writtenIsEmpty())
            applier().apply(once, WRITTEN, farm.id, incoming.header.uniqueMultiplayerId)
            val again = FarmImportDiff.make(reader.currentState(farm.id)!!, incoming, mapping)
            assertTrue("$again", again.writtenIsEmpty())
            assertEquals("Penny", friendship(farm).spouseId().first())
            assertEquals(14, store.slots(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Penny").intValue)
            assertTrue(store.slots(farm.id, TrackerDomains.COOKED_DISHES, "28").completed)
            assertEquals(setOf("(O)128", "(O)145"), state(farm).fish.done)
            assertEquals(
                SaveFarmDate(17, SaveSeason.SUMMER, 3) to FarmType.Wilderness,
                storedContext(farm).let { SaveImportMappingBuilder.date(it) to it.farmType },
            )
        }

    /**
     * A remixed save (a bundle no standard bundle matches, one whose definition does not parse) sets the farm's remixed
     * flag, and nothing writes a `ccRemix`, `ccRemixed` or `joja` row (README decision 7).
     */
    @Test
    fun testARemixedSaveWritesNoRemixTrackerRows() =
        blocking {
            val farm = farm()
            val pc16 = fixture()
            val rareCrops = checkNotNull(SaveBundleDefinition.parse("Pantry/5", "Rare Crops/O 347 1/417 1 0 433 1 0/0//5"))
            val incoming =
                pc16.copy(
                    bundles = pc16.bundles + (5 to rareCrops),
                    bundleProgress = pc16.bundleProgress + (5 to listOf(true, true)),
                    unmappedKeys = pc16.unmappedKeys + "bundleData:Pantry/9",
                    isJojaMember = true,
                )
            val diff = diff(farm, incoming)
            assertEquals(
                listOf("Remixed bundles aren't imported yet: Pantry/9", "Remixed bundles aren't imported yet: Rare Crops"),
                diff[ImportCategory.COMMUNITY_CENTER].unmapped,
            )
            assertFalse("the standard bundles still write", diff[ImportCategory.COMMUNITY_CENTER].toComplete.isEmpty())

            applier().apply(diff, ImportCategory.entries.toSet(), farm.id, incoming.header.uniqueMultiplayerId)

            assertTrue(storedContext(farm).remixedBundles)
            assertEquals(FarmRoute.JOJA, storedContext(farm).route)
            val domains = rows(farm).map { it.domain }.toSet()
            assertTrue(TrackerDomains.CC_STANDARD in domains)
            for (domain in listOf("ccRemix", TrackerDomains.CC_REMIXED, TrackerDomains.JOJA)) {
                assertFalse("$domains", domain in domains)
            }
        }

    /** A lost book done in the app stays done, even when a diff names it. */
    @Test
    fun testALostBookDoneInTheAppSurvivesAnImport() =
        blocking {
            val farm = farm()
            val book = guideData.museum().rows.first { it.kind == "lostBook" }
            MuseumModel(store, guideData).toggle(farm, book.id)
            assertTrue(store.slots(farm.id, TrackerDomains.MUSEUM, book.id).completed)
            val incoming = fixture()
            val base = diff(farm, incoming)
            val museum = base[ImportCategory.MUSEUM]
            val diff = base.copy(categories = base.categories + (ImportCategory.MUSEUM to museum.copy(toUncomplete = museum.toUncomplete + book.id)))

            applier().apply(diff, setOf(ImportCategory.MUSEUM), farm.id, incoming.header.uniqueMultiplayerId)

            assertTrue(store.slots(farm.id, TrackerDomains.MUSEUM, book.id).completed)
            assertEquals(setOf("artifact:chipped-amphora", "mineral:emerald"), state(farm).museum.done)
        }

    /** The `saveImport` rows hold the save's UniqueMultiplayerID and an ISO-8601 `lastImportedAt`, as the host's. */
    @Test
    fun testAnApplyRecordsTheMultiplayerIdAndImportTime() =
        blocking {
            val farm = farm()
            val incoming = fixture()
            val time = Instant.ofEpochSecond(1_700_000_000, 600_000_000)
            applier { time }.apply(diff(farm, incoming), setOf(ImportCategory.DATE), farm.id, incoming.header.uniqueMultiplayerId)
            val record = SaveImportRecord(store)
            assertEquals(incoming.header.uniqueMultiplayerId, record.uniqueMultiplayerId(farm.id))
            assertEquals("2023-11-14T22:13:20Z", store.slots(farm.id, SaveImportRecord.DOMAIN, SaveImportRecord.LAST_IMPORTED_AT).textValue)
            assertEquals("to the second, fractions dropped", Instant.ofEpochSecond(1_700_000_000), record.lastImportedAt(farm.id))
            assertEquals(
                setOf(ProgressScope.HOST),
                rows(farm).filter { it.domain == SaveImportRecord.DOMAIN }.map { it.playerId }.toSet(),
            )
        }

    // Android-only

    /**
     * Save is truth, the removal half: what the farm has and the save does not is undone in every written category
     * (fish, cooking, museum, Community Center, hearts cleared or lowered, dating cleared, the spouse replaced).
     */
    @Test
    fun aSaveThatNoLongerHasItUndoesIt() =
        blocking {
            val incoming = fixture()
            val cc = ccKeyThePc16BundlesHoldUndone()
            val farm = farm()
            val dish = mapping.dishes.values.first { it != "28" }
            val mineral =
                guideData.museum().rows.first {
                    MuseumModel.countsAsDonation(it) && it.id !in setOf("artifact:chipped-amphora", "mineral:emerald")
                }.id
            store.setCompleted(farm.id, TrackerDomains.FISH, CARP, true)
            store.setCompleted(farm.id, TrackerDomains.COOKED_DISHES, dish, true)
            store.setCompleted(farm.id, TrackerDomains.MUSEUM, mineral, true)
            store.setCompleted(farm.id, TrackerDomains.CC_STANDARD, cc, true)
            val friendship = friendship(farm)
            friendship.setHearts(3, "Abigail")
            friendship.setHearts(5, "Emily")
            friendship.setDating(true, "Leah")
            friendship.setSpouse("Harvey")
            friendship.setHearts(12, "Harvey")

            applier().apply(diff(farm, incoming), WRITTEN, farm.id, incoming.header.uniqueMultiplayerId)

            assertFalse("Carp", store.slots(farm.id, TrackerDomains.FISH, CARP).completed)
            assertFalse("the dish", store.slots(farm.id, TrackerDomains.COOKED_DISHES, dish).completed)
            assertFalse("the mineral", store.slots(farm.id, TrackerDomains.MUSEUM, mineral).completed)
            assertFalse("the bundle slot", store.slots(farm.id, TrackerDomains.CC_STANDARD, cc).completed)
            assertEquals("Abigail at pc16's 0 points", 0, store.slots(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail").intValue)
            assertNull("Emily is not in the save", store.slots(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Emily").intValue)
            assertNull("Leah is not dated in the save", store.slots(farm.id, TrackerDomains.FRIENDSHIP_DATING, "Leah").textValue)
            assertEquals("Penny", friendship.spouseId().first())
            assertNull("the ex-spouse is not in the save", store.slots(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Harvey").intValue)
            val again = diff(farm, incoming)
            assertTrue("$again", again.writtenIsEmpty())
        }

    /** A save with the farm's spouse as only a friend clears the spouse; their 14 hearts drop to the cap of 10. */
    @Test
    fun aSaveWithNoSpouseClearsTheSpouse() =
        blocking {
            val farm = farm()
            friendship(farm).setSpouse("Penny")
            friendship(farm).setHearts(14, "Penny")
            val incoming = save(mapOf("Penny" to SaveFriendship(3600, SaveFriendshipStatus.Friendly)))
            val first = diff(farm, incoming)

            applier().apply(first, setOf(ImportCategory.FRIENDSHIP), farm.id, "7")

            assertNull(friendship(farm).spouseId().first())
            assertNull(store.slots(farm.id, TrackerDomains.SPOUSE, FriendshipProgress.SPOUSE_ENTRY_ID).textValue)
            assertEquals(10, store.slots(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Penny").intValue)
            val again = diff(farm, incoming)
            assertTrue("$again", again.isEmpty)
        }

    /** A hand-built diff: a non-spouse's hearts cap at 10 on write; a cooking key that is not a `legacyKey` is skipped. */
    @Test
    fun aHandBuiltDiffKeepsTheCapAndTheCookingKeys() =
        blocking {
            val farm = farm()
            val diff =
                FarmImportDiff(
                    mapOf(
                        ImportCategory.FRIENDSHIP to CategoryDiff(changed = listOf(FarmImportChange.Hearts("Abigail", null, 14))),
                        ImportCategory.COOKING to CategoryDiff(toComplete = setOf("28", "not-a-dish")),
                    ),
                )
            applier().apply(diff, setOf(ImportCategory.FRIENDSHIP, ImportCategory.COOKING), farm.id, "7")
            assertEquals(10, store.slots(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail").intValue)
            assertEquals(
                listOf("28"),
                rows(farm).filter { it.domain == TrackerDomains.COOKED_DISHES }.map { it.entityId },
            )
        }

    /**
     * A `ccStandard` key in a bundle pc16 holds but has not done (`CommunityCenterImportDiff.kt`: save is truth over the
     * matched bundles' keys only): found by setting every known key on a scratch farm and diffing pc16.
     */
    private suspend fun ccKeyThePc16BundlesHoldUndone(): String {
        val scratch = farm()
        val known = SaveImportMappingBuilder.emptyFarm(guideData).communityCenter.known.keys
        store.applyImport(scratch.id) { for (key in known) setCompleted(TrackerDomains.CC_STANDARD, key, true) }
        return diff(scratch, fixture())[ImportCategory.COMMUNITY_CENTER].toUncomplete.sorted().first()
    }

    /** The record is the apply's last two writes, after every category's. */
    @Test
    fun theRecordIsTheApplysLastTwoWrites() =
        blocking {
            val farm = farm()
            val incoming = fixture()
            val hooks = RecordHooks(throwAfterCheckpoint = null)
            store.importHooks = hooks
            applier().apply(diff(farm, incoming), WRITTEN, farm.id, incoming.header.uniqueMultiplayerId)
            assertEquals(2, hooks.writesAfterCheckpoint)
            assertTrue("context and category writes came first: ${hooks.writesBeforeCheckpoint}", hooks.writesBeforeCheckpoint > 5)
            assertEquals(incoming.header.uniqueMultiplayerId, SaveImportRecord(store).uniqueMultiplayerId(farm.id))
        }

    /** A farm that is gone: the apply throws before anything is kept, and no row names it. */
    @Test
    fun anApplyToAFarmThatIsGoneThrowsAndWritesNothing() =
        blocking {
            val farm = farm()
            val incoming = fixture()
            val diff = diff(farm, incoming)
            val gone = farm.id + 100
            try {
                applier().apply(diff, ImportCategory.entries.toSet(), gone, incoming.header.uniqueMultiplayerId)
                fail("an apply to a farm that is gone throws")
            } catch (e: SaveImportFarmNotFoundException) {
                assertEquals(gone, e.farmId)
            }
            assertEquals(emptyList<TrackerProgressEntry>(), db.getTrackerProgressDao().allRows(gone))
            assertEquals(emptyList<TrackerProgressEntry>(), rows(farm))
        }

    /** The import writes the host's rows whoever this device is viewing (iOS `currentSaveImportState`). */
    @Test
    fun anImportWritesTheHostsRowsWhoeverIsViewed() =
        blocking {
            val farm = farm()
            val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
            val ben = coop.addPlayer(farm.id, "Ben")
            assertTrue(coop.setViewedPlayer(farm.id, ben.id))
            val incoming = fixture()

            applier().apply(diff(farm, incoming), WRITTEN, farm.id, incoming.header.uniqueMultiplayerId)

            assertEquals(setOf("(O)128", "(O)145"), state(farm).fish.done)
            assertEquals(9, friendship(farm).storedHearts("Sam").first())
            val benState = reader.playerState(farm.id, ben.id)
            assertTrue(benState.fish.done.isEmpty())
            assertTrue(benState.friendship.hearts.isEmpty())
            assertEquals(
                "every row but the roster's is the host's",
                setOf(ProgressScope.HOST),
                rows(farm).filter { it.domain != TrackerDomains.COOP_PLAYER }.map { it.playerId }.toSet(),
            )
        }

    /** A stale diff that sets a row already done keeps it done: sets, never toggles. */
    @Test
    fun aStaleDiffSetsNeverToggles() =
        blocking {
            val farm = farm()
            val incoming = fixture()
            val diff = diff(farm, incoming)
            assertTrue("(O)145" in diff[ImportCategory.FISH].toComplete)
            store.setCompleted(farm.id, TrackerDomains.FISH, "(O)145", true)
            store.setCompleted(farm.id, TrackerDomains.FISH, CARP, false)
            val stale = diff.copy(categories = diff.categories + (ImportCategory.FISH to diff[ImportCategory.FISH].copy(toUncomplete = setOf(CARP))))

            applier().apply(stale, setOf(ImportCategory.FISH), farm.id, incoming.header.uniqueMultiplayerId)

            assertTrue(store.slots(farm.id, TrackerDomains.FISH, "(O)145").completed)
            assertTrue(store.slots(farm.id, TrackerDomains.FISH, "(O)128").completed)
            assertFalse(store.slots(farm.id, TrackerDomains.FISH, CARP).completed)
        }

    private class SaveFailed : RuntimeException("save failed")

    /**
     * Counts the apply's writes before and after [SaveImportApplier.RECORD_CHECKPOINT]; with [throwAfterCheckpoint], the
     * write that many after it throws [SaveFailed].
     */
    private class RecordHooks(
        private val throwAfterCheckpoint: Int?,
    ) : ImportHooks {
        var writesBeforeCheckpoint = 0
        var writesAfterCheckpoint = 0
        private var reached = false

        override fun checkpoint(point: String) {
            if (point == SaveImportApplier.RECORD_CHECKPOINT) reached = true
        }

        override fun beforeWrite(index: Int) {
            if (!reached) {
                writesBeforeCheckpoint++
                return
            }
            writesAfterCheckpoint++
            if (writesAfterCheckpoint == throwAfterCheckpoint) throw SaveFailed()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 60_000L

        /** Carp's fish key. */
        const val CARP = "(O)142"

        /** The categories this ticket writes (ASV-485 adds the rest). */
        val WRITTEN: Set<ImportCategory> =
            setOf(
                ImportCategory.DATE, ImportCategory.FARM_TYPE, ImportCategory.COMMUNITY_CENTER, ImportCategory.MUSEUM,
                ImportCategory.FISH, ImportCategory.COOKING, ImportCategory.FRIENDSHIP,
            )
    }
}
