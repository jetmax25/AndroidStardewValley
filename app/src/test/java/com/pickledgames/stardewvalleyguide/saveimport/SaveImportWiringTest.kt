package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ImportHooks
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-485: the import's wiring below the screen. Ports iOS `SaveImportWiringTests` at `034ccf35`
 * (`Packages/AppShell/Tests/AppShellTests/SaveImportWiringTests.swift`) by name where they are not UI, and
 * `testTrackerWritesSetEachDomainAndNeverToggle` (`SaveImportExtendedMappingTests.swift`). iOS's `saveImportDeps` is
 * the screen's (ASV-486); here each case drives what those deps call: [SaveImportApplier] for the current farm,
 * [SaveImportFarmCreator.createFarm], [SaveImportFarmState.currentState], [SaveImportMappingBuilder] and
 * ASV-491's [SaveImportDependencies.saveItemName]. `testDoneAndCancelLeaveTheScreen` is ASV-486's; the share-sheet
 * case is not ported (README decision 2). iOS's check-off counters have no Android hook to count: "no check-off" is that every write is one of
 * the apply's own sets ([Hooks] counts them) and a set applied again changes nothing.
 *
 * In-memory Room through [RoomTestDb] (A15); every wait is bounded ([withTimeout], a latch's timeout); a launched job is
 * joined before the test ends.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportWiringTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences =
        context.getSharedPreferences("save-import-wiring-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val reader = SaveImportFarmState(store, guideData)
    private val creator = SaveImportFarmCreator(store, guideData)

    @After
    fun clear() {
        store.importHooks = null
        preferences.edit().clear().commit()
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { block() } }

    private val mapping: SaveImportMapping by lazy { blocking { SaveImportMappingBuilder.mapping(guideData) } }

    private fun header(farmType: SaveFarmType?): SaveHeader =
        SaveHeader(
            gameVersion = "1.6.15", farmerName = "Mira", farmName = "Willow", day = 17, season = SaveSeason.SUMMER,
            year = 3, farmType = farmType, money = 0, totalMoneyEarned = 0, uniqueMultiplayerId = "-571",
            warnings = emptyList(),
        )

    /** The app's first farm ("Unnamed", made current), as at launch. */
    private suspend fun firstFarm(): StoredFarm {
        store.ensureFirstFarm()
        return store.currentFarm().first()!!
    }

    private fun selectedFarmId(): Long = preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1)

    private fun rows(farmId: Long): List<TrackerProgressEntry> = db.getTrackerProgressDao().allRows(farmId)

    private fun rowValues(farmId: Long) = rows(farmId).map { listOf(it.domain, it.entityId, it.playerId, it.completed, it.intValue, it.textValue) }

    // iOS SaveImportWiringTests, by name

    /** The current farm is written through the applier (the import's own transaction and sets): no check-off. */
    @Test
    fun testApplyWritesTheCurrentFarmThroughTheRawApplierWithNoCheckOff() =
        blocking {
            val farm = firstFarm()
            assertEquals("Unnamed Farm", farm.displayName)
            val hooks = Hooks()
            store.importHooks = hooks

            SaveImportApplier(store, guideData).apply(FarmImportDiff(), setOf(ImportCategory.FISH), farm.id, "-571")

            assertEquals("-571", SaveImportRecord(store).uniqueMultiplayerId(farm.id))
            assertEquals("the context, then the record's two rows: all the import's own writes", 3, hooks.writes)
            assertEquals(setOf(SaveImportRecord.DOMAIN), rows(farm.id).map { it.domain }.toSet())
        }

    /**
     * G2: the new farm gets the save's name and type and the diff (pc16 against the empty farm); it becomes current
     * after the apply; the farm that was current is never the applier's target.
     */
    @Test
    fun testCreateFarmAddsTheSavesFarmWritesItThenSwitches() =
        blocking {
            val first = firstFarm()
            val incoming = SaveFixtures.snapshot("pc16.farm")
            val diff = FarmImportDiff.make(SaveImportMappingBuilder.emptyFarm(guideData), incoming, mapping)
            val hooks = Hooks(onRecord = { hooksSelected = selectedFarmId() })
            store.importHooks = hooks

            val id = creator.createFarm(header(SaveFarmType.WILDERNESS), diff, setOf(ImportCategory.FISH, ImportCategory.MUSEUM))

            val created = store.farms().first().single { it.id == id }
            assertNotEquals(first.id, created.id)
            assertEquals("Willow", created.name)
            assertEquals("the app's display rule", "Willow Farm", created.displayName)
            assertEquals(FarmType.Wilderness, created.context.farmType)
            assertEquals("the apply ran with the old farm still current", first.id, hooksSelected)
            assertEquals("the new farm is current", created, store.currentFarm().first())
            assertEquals("-571", SaveImportRecord(store).uniqueMultiplayerId(created.id))
            assertEquals(setOf("(O)128", "(O)145"), reader.currentState(created.id)!!.fish.done)
            assertEquals(setOf("artifact:chipped-amphora", "mineral:emerald"), reader.currentState(created.id)!!.museum.done)
            assertTrue("the diff went to the new farm only", rows(first.id).isEmpty())
            assertNull(SaveImportRecord(store).uniqueMultiplayerId(first.id))
        }

    @Test
    fun testAnUnknownFarmTypeCreatesAStandardFarm() =
        blocking {
            firstFarm()
            val id = creator.createFarm(header(farmType = null), FarmImportDiff(), emptySet())
            assertEquals(FarmType.Standard, store.farms().first().single { it.id == id }.context.farmType)
            assertEquals(FarmType.Standard, SaveImportFarmCreator.farmType(null))
            assertEquals(FarmType.Beach, SaveImportFarmCreator.farmType(SaveFarmType.BEACH))
        }

    /** A refused write (ASV-495's seam throws on the record) leaves the current farm current and no farm behind. */
    @Test
    fun testAThrowingApplyDoesNotSwitch() =
        blocking {
            val first = firstFarm()
            val before = store.farms().first().map { it.id }
            store.importHooks = Hooks(throwOnRecord = true)
            try {
                creator.createFarm(header(SaveFarmType.BEACH), FarmImportDiff(), emptySet())
                fail("the apply's exception reaches the caller")
            } catch (_: Refused) {
            }
            assertEquals(first.id, store.currentFarm().first()!!.id)
            assertEquals(first.id, selectedFarmId())
            assertEquals("the added farm was left behind", before, store.farms().first().map { it.id })
        }

    /** The farm state is read from the store; the empty farm and the mapping are the bundled tables'. */
    @Test
    fun testTheFarmStateIsReadFromTheServicesAndTheTablesAreBundled() =
        blocking {
            val farm = firstFarm()
            store.setCompleted(farm.id, TrackerDomains.FISH, "(O)145", true)
            val empty = SaveImportMappingBuilder.emptyFarm(guideData)
            assertEquals(setOf("(O)145"), reader.currentState(farm.id)!!.fish.done)
            assertTrue(empty.fish.done.isEmpty())
            assertEquals("Sunfish", empty.fish.known["(O)145"])
            assertEquals("(O)145", mapping.fish["(O)145"])
            assertEquals(setOf("Krobus"), mapping.roommates)
        }

    /** A word id the table writes as `(UNSOURCED)` reads by its name. */
    @Test
    fun testSaveIdsAreNamedFromTheItemTable() =
        blocking {
            val graph = guideData.itemGraph()
            val name: (String) -> String? = { graph.item(it)?.name }
            assertEquals("Sunfish", SaveImportDependencies.saveItemName("(O)145", name))
            assertEquals("Goby", SaveImportDependencies.saveItemName("(O)Goby", name))
            assertEquals("River Jelly", SaveImportDependencies.saveItemName("(O)RiverJelly", name))
            assertNull(SaveImportDependencies.saveItemName("(O)NoSuchThing", name))
            assertNull(SaveImportDependencies.saveItemName("Lewis", name))
        }

    // iOS SaveImportExtendedMappingTests

    /**
     * Each tracker category sets its own domain: crafting both flags, shipped (and unships what the save lacks),
     * `secretNote` (never `secretNoteSolved`), mastery, the goal's kills (never "Reward claimed"). Fish is in the diff
     * but not selected: nothing of it is written. Applied again, nothing changes (sets, never toggles).
     */
    @Test
    fun testTrackerWritesSetEachDomainAndNeverToggle() =
        blocking {
            val farm = firstFarm()
            val chest = mapping.craftingRecipes.getValue("Chest")
            val apple = mapping.shipping.values.first { it != "parsnip" }
            store.setCompleted(farm.id, PerfectionTrackers.SHIPPED, apple, true)
            val diff =
                FarmImportDiff(
                    mapOf(
                        ImportCategory.CRAFTING to CategoryDiff(toComplete = setOf(CraftingImportKey.learned(chest), CraftingImportKey.crafted(chest))),
                        ImportCategory.SHIPPED to CategoryDiff(toComplete = setOf("parsnip"), toUncomplete = setOf(apple)),
                        ImportCategory.SECRET_NOTES to CategoryDiff(toComplete = setOf("note-1")),
                        ImportCategory.MASTERY to CategoryDiff(toComplete = setOf("farming")),
                        ImportCategory.MONSTERS to CategoryDiff(changed = listOf(FarmImportChange.Kills("slimes", 0, 42))),
                        ImportCategory.FISH to CategoryDiff(toComplete = setOf("(O)145")),
                    ),
                )
            val five = setOf(ImportCategory.CRAFTING, ImportCategory.SHIPPED, ImportCategory.SECRET_NOTES, ImportCategory.MASTERY, ImportCategory.MONSTERS)

            SaveImportApplier(store, guideData).apply(diff, five, farm.id, "7")

            val crafting = CraftingProgress(store, farm.id)
            assertTrue(crafting.isLearned(chest) && crafting.isCrafted(chest))
            assertEquals(setOf("parsnip"), store.completedIds(farm.id, PerfectionTrackers.SHIPPED).first())
            assertEquals(setOf("note-1"), store.completedIds(farm.id, SecretNotesDomains.SECRET_NOTE).first())
            assertTrue(store.completedIds(farm.id, SecretNotesDomains.SECRET_NOTE_SOLVED).first().isEmpty())
            assertEquals(setOf("farming"), store.completedIds(farm.id, SkillsDomains.MASTERY).first())
            val eradication = EradicationProgress(store, farm.id)
            assertEquals(42, eradication.kills("slimes").first())
            assertFalse(eradication.isClaimed("slimes").first())
            assertEquals(
                "fish is not a tracker write and was not selected",
                setOf(
                    CraftingProgress.CRAFTING, CraftingProgress.CRAFTING_LEARNED, PerfectionTrackers.SHIPPED,
                    SecretNotesDomains.SECRET_NOTE, SkillsDomains.MASTERY, SaveImportKeys.KILLS_DOMAIN, SaveImportRecord.DOMAIN,
                ),
                rows(farm.id).map { it.domain }.toSet(),
            )
            assertEquals(
                "one kills row, never a claimed. row",
                listOf("slimes"),
                rows(farm.id).filter { it.domain == SaveImportKeys.KILLS_DOMAIN }.map { it.entityId },
            )
            val written = rowValues(farm.id).filter { it[0] != SaveImportRecord.DOMAIN }
            SaveImportApplier(store, guideData).apply(diff, five, farm.id, "7")
            assertEquals("no toggles", written, rowValues(farm.id).filter { it[0] != SaveImportRecord.DOMAIN })
        }

    // Android-only: cancellation (iOS has none)

    /**
     * A create cancelled while its apply is in its transaction ends as a finished one: it returns the new farm's id, the
     * farm is imported and current, the old farm untouched; the caller's job is cancelled. Without
     * [kotlinx.coroutines.NonCancellable] the cancellation lands after the commit: the create throws and the imported
     * farm is left behind, never made current.
     */
    @Test
    fun aCreateCancelledDuringItsApplyStillFinishes() =
        blocking {
            val first = firstFarm()
            val reached = CountDownLatch(1)
            val gate = CountDownLatch(1)
            store.importHooks =
                Hooks(onRecord = {
                    reached.countDown()
                    gate.await(GATE_SECONDS, TimeUnit.SECONDS)
                })
            var returned: Long? = null
            var thrown: Throwable? = null
            val job =
                room.scope(Dispatchers.Default).launch {
                    try {
                        returned = creator.createFarm(header(SaveFarmType.FOREST), FarmImportDiff(), setOf(ImportCategory.FISH))
                    } catch (e: Throwable) {
                        thrown = e
                        throw e
                    }
                }
            try {
                assertTrue("the apply reached its record", reached.await(GATE_SECONDS, TimeUnit.SECONDS))
                job.cancel()
                gate.countDown()
                job.join()
            } finally {
                gate.countDown()
                job.cancelAndJoin()
            }

            assertTrue("the caller's job is cancelled", job.isCancelled)
            assertNull("the create ran to its end: $thrown", thrown)
            val created = store.farms().first().single { it.id != first.id }
            assertEquals(created.id, returned)
            assertEquals(FarmType.Forest, created.context.farmType)
            assertEquals("-571", SaveImportRecord(store).uniqueMultiplayerId(created.id))
            assertEquals("the imported farm is current", created.id, store.currentFarm().first()!!.id)
            assertTrue(rows(first.id).isEmpty())
        }

    /** A caller already cancelled when it calls the create writes nothing: no farm, no switch. */
    @Test
    fun aCreateCancelledBeforeItStartsWritesNothing() =
        blocking {
            val first = firstFarm()
            val before = store.farms().first()
            var thrown: Throwable? = null
            val job =
                room.scope(Dispatchers.Default).launch {
                    cancel()
                    try {
                        creator.createFarm(header(SaveFarmType.FOREST), FarmImportDiff(), setOf(ImportCategory.FISH))
                    } catch (e: Throwable) {
                        thrown = e
                    }
                }
            job.join()
            assertTrue("$thrown", thrown is CancellationException)
            assertEquals(before, store.farms().first())
            assertEquals(first.id, store.currentFarm().first()!!.id)
        }

    private var hooksSelected: Long? = null

    private class Refused : RuntimeException("refused")

    /** Counts the apply's writes; at the record's checkpoint runs [onRecord], and with [throwOnRecord] its first write throws. */
    private class Hooks(
        private val throwOnRecord: Boolean = false,
        private val onRecord: () -> Unit = {},
    ) : ImportHooks {
        var writes = 0
        private var atRecord = false

        override fun checkpoint(point: String) {
            if (point != SaveImportApplier.RECORD_CHECKPOINT) return
            atRecord = true
            onRecord()
        }

        override fun beforeWrite(index: Int) {
            writes++
            if (atRecord && throwOnRecord) throw Refused()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 60_000L
        const val GATE_SECONDS = 20L
    }
}
