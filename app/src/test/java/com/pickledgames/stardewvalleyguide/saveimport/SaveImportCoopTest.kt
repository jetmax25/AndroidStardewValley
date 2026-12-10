package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.saveimport.saveImportDependencies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-487: a co-op save's farmhands on the import screen's model. Ports iOS `SaveImportCoopTests`
 * (`Packages/SaveImportFeature/Tests/SaveImportFeatureTests/SaveImportCoopTests.swift` at `034ccf35`) by name over
 * [SaveImportTestBed]: the preview lists the players (host first, a blank cabin never); each farmhand is diffed off the
 * main thread against the farm's co-op player with its `UniqueMultiplayerID` (or an empty farm), is one switch, and is
 * handed to the same write as the host's categories. Below them, Android's own: the switches reset on a new pick, the
 * farmhands are written whatever the category switches say, and the app's wiring (`saveImportDependencies`, over Room
 * through [RoomTestDb], A15) offers the **current** farm's players, so a co-op re-import after "Create New Farm from
 * Save" matches the new farm's players. Every wait is bounded; no test sleeps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportCoopTest {
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = SaveImportTestBed()

    @After
    fun close() = bed.close()

    private val SaveImportModel.phase: SaveImportPhase get() = state.value.phase
    private val SaveImportModel.preview: SaveImportPreview? get() = state.value.preview
    private val SaveImportModel.farmhands: List<FarmhandImport> get() = read?.farmhands.orEmpty()
    private val SaveImportModel.freshFarmhands: List<FarmhandImport> get() = read?.freshFarmhands.orEmpty()

    private fun farmhand(
        name: String,
        id: String,
        fish: Map<String, Int> = emptyMap(),
    ): SaveFarmhand {
        val header = SaveImportTestBed.header().copy(farmerName = name, uniqueMultiplayerId = id)
        return SaveFarmhand(name, id, SaveSnapshot(header = header, fishCaught = fish))
    }

    /** Host Mira; Ben (known, nothing new), Ana (new, caught a Sunfish); a blank cabin; Decoy without an id. iOS 26-34. */
    private fun coopSave() {
        bed.snapshot =
            bed.snapshot.copy(
                farmhands = listOf(farmhand("Ben", "111"), farmhand("Ana", "222", mapOf("(O)145" to 1))),
                skippedFarmhands =
                    listOf(
                        SaveSkippedFarmhand("", SaveSkippedFarmhand.Reason.BLANK_CABIN),
                        SaveSkippedFarmhand("Decoy", SaveSkippedFarmhand.Reason.NO_UNIQUE_MULTIPLAYER_ID),
                    ),
            )
        bed.known = KnownCoopPlayers(players = mapOf("111" to KnownCoopPlayers.Player("Ben", SaveImportTestBed.emptyFarm())))
    }

    /** A model that has read the bed's save. iOS `previewing()`. */
    private suspend fun previewing(model: SaveImportModel = bed.model()): SaveImportModel {
        model.handlePicked(Result.success(SaveImportTestBed.folder))?.join()
        return model
    }

    // iOS SaveImportCoopTests

    @Test
    fun testACoopSavePreviewListsThreePlayers() =
        bed.onMain {
            coopSave()
            val model = previewing()
            val preview = model.preview!!
            assertEquals("host + 2 farmhands; the blank cabin is no one", listOf("host", "111", "222"), preview.players.map { it.id })
            assertEquals(
                listOf("Mira: host", "Ben: already up to date", "Ana: new player, 1 change"),
                preview.players.map { it.title },
            )
            assertEquals(listOf(false, false, true), preview.players.map { it.isToggleable })
            assertTrue(preview.warnings.contains("The farmhand Decoy has no player id in this save, so they aren't imported."))
            assertFalse("a blank cabin is never mentioned", preview.warnings.any { it.contains("cabin") })
            assertEquals(listOf(FarmhandImport.Status.Existing("Ben"), FarmhandImport.Status.New), model.farmhands.map { it.status })
            assertEquals(setOf("Sunfish"), model.farmhands[1].diff[ImportCategory.FISH].toComplete)
            assertEquals(
                "a new farm knows no players",
                listOf(FarmhandImport.Status.New, FarmhandImport.Status.New),
                model.freshFarmhands.map { it.status },
            )
        }

    @Test
    fun testApplyHandsTheFarmhandsLeftOnToTheSameWrite() =
        bed.onMain {
            coopSave()
            val model = previewing()
            model.applyToCurrentFarm()!!.join()
            assertEquals("Ben writes nothing; Ana is new", listOf(listOf("Ana")), bed.applied.map { write -> write.farmhands.map { it.name } })
            val applied = model.phase as SaveImportPhase.Applied
            assertEquals("Players: 1 new", applied.lines.last())
        }

    @Test
    fun testATurnedOffFarmhandIsNotWritten() =
        bed.onMain {
            coopSave()
            val model = previewing()
            model.setPlayer("222", on = false)
            assertFalse(model.isPlayerOn("222"))
            model.createNewFarm()!!.join()
            assertEquals("a new farm creates Ben, not Ana", listOf(listOf("Ben")), bed.created.map { write -> write.farmhands.map { it.name } })
            val applied = model.phase as SaveImportPhase.Applied
            assertEquals("Players: 1 new", applied.lines.last())
        }

    /** Only a farmhand has something new: the screen previews (not "up to date") and Apply is enabled. */
    @Test
    fun testAFarmhandAloneMakesThePreviewApplicable() =
        bed.onMain {
            coopSave()
            bed.makeFarmMatchSave()
            val model = previewing()
            assertEquals(SaveImportPhase.Preview, model.phase)
            assertTrue(model.preview!!.categories.isEmpty())
            assertTrue(model.canApply)
            model.setPlayer("222", on = false)
            assertFalse(model.canApply)
            assertNull("nothing to write: Apply does nothing", model.applyToCurrentFarm())
        }

    @Test
    fun testASinglePlayerSaveShowsNoPlayers() =
        bed.onMain {
            val model = previewing()
            assertEquals(emptyList<SaveImportPreview.Player>(), model.preview!!.players)
            assertEquals(emptyList<FarmhandImport>(), model.farmhands)
            model.applyToCurrentFarm()!!.join()
            assertEquals(listOf(emptyList<FarmhandImport>()), bed.applied.map { it.farmhands })
            val applied = model.phase as SaveImportPhase.Applied
            assertFalse(applied.lines.any { it.startsWith("Players") })
        }

    /**
     * The farmhand diffs are made with the host's, inside the read's off-main work: never the main thread. Android
     * proves it by the mapping's fish table, which every diff reads ([MainThreadWatch]), and by the co-op player read.
     */
    @Test
    fun testFarmhandDiffsAreMadeOffTheMainActor() =
        bed.onMain {
            coopSave()
            val reads = java.util.Collections.synchronizedList(mutableListOf<Boolean>())
            bed.mapping = bed.mapping.copy(fish = MainThreadWatch(bed.mapping.fish, reads))
            val model = bed.model()
            val job = model.handlePicked(Result.success(SaveImportTestBed.folder))!!
            assertEquals(SaveImportPhase.Reading, model.phase)
            assertEquals("nothing diffed on the main thread before the read", emptyList<FarmhandImport>(), model.farmhands)
            job.join()
            assertEquals(listOf(false), bed.readsOnMain)
            assertEquals(2, model.farmhands.size)
            // The host's two diffs and each farmhand's two (against the farm and against an empty farm) read the table.
            assertTrue("no diff read the mapping", reads.size >= 6)
            assertFalse("a diff read the mapping on the main thread", reads.toList().any { it })
            assertEquals("the co-op players were read on the main thread", listOf(false), bed.knownReadsOnMain.toList())
        }

    /**
     * Gate B1: picking a save makes no store read on the synchronous path, so "Reading your save…" shows at once. The
     * farm's state and the co-op players are read only after the read, and only for the farmhands the save names.
     */
    @Test
    fun testReadingShowsBeforeAnyStoreRead() =
        bed.onMain {
            coopSave()
            val hold = bed.reader.holdNext()
            val model = bed.model()
            val job = model.handlePicked(Result.success(SaveImportTestBed.folder))!!
            bed.awaitStarted(1)
            assertEquals(SaveImportPhase.Reading, model.phase)
            assertEquals("a co-op player read before the save was read", emptyList<Set<String>>(), bed.knownReads.toList())
            assertEquals("a farm read before the save was read", 0, bed.farmReads)
            hold.countDown()
            job.join()
            assertEquals("one read, for the save's farmhands only", listOf(setOf("111", "222")), bed.knownReads.toList())
            assertEquals(1, bed.farmReads)
            assertEquals(SaveImportPhase.Preview, model.phase)
        }

    @Test
    fun testASinglePlayerSaveReadsNoCoopPlayers() =
        bed.onMain {
            val model = previewing()
            assertEquals(emptyList<Set<String>>(), bed.knownReads.toList())
            assertEquals(SaveImportPhase.Preview, model.phase)
        }

    @Test
    fun testARemovedPlayerRowSaysSoAndHasNoSwitch() {
        val removed = FarmhandImport("Ben", "111", FarmhandImport.Status.Removed, FarmImportDiff())
        val row = SaveImportPreview.player(removed)
        assertEquals("Ben: removed from this farm, so not imported", row.title)
        assertFalse(row.isToggleable)
        val renamed =
            FarmhandImport(
                "Ben",
                "111",
                FarmhandImport.Status.Existing("Benny"),
                FarmImportDiff(categories = mapOf(ImportCategory.FISH to CategoryDiff(toComplete = setOf("Carp", "Eel")))),
            )
        assertEquals("Ben (Benny in the app): 2 changes", SaveImportPreview.player(renamed).title)
        assertEquals(
            listOf("Only the first 64 farmhands in this save are imported."),
            SaveImportPreview.skippedWarnings(
                listOf(
                    SaveSkippedFarmhand("P64", SaveSkippedFarmhand.Reason.OVER_LIMIT),
                    SaveSkippedFarmhand("P65", SaveSkippedFarmhand.Reason.OVER_LIMIT),
                ),
            ),
        )
    }

    // Android's own

    /** A removed player in the farm: its row says so, it has no switch, and it is never handed to a write. */
    @Test
    fun aRemovedPlayerIsListedButNeverWritten() =
        bed.onMain {
            coopSave()
            bed.known = bed.known.copy(removed = setOf("222"))
            val model = previewing()
            val ana = model.preview!!.players.single { it.id == "222" }
            assertEquals("Ana: removed from this farm, so not imported", ana.title)
            assertFalse(ana.isToggleable)
            assertEquals(SaveImportPhase.Preview, model.phase) // the host's categories still write
            model.applyToCurrentFarm()!!.join()
            assertEquals(listOf(emptyList<String>()), bed.applied.map { write -> write.farmhands.map { it.name } })
            assertFalse((model.phase as SaveImportPhase.Applied).lines.any { it.startsWith("Players") })
        }

    /** A new pick starts with every farmhand on again (iOS `handlePickerResult` resets `turnedOffPlayers`, 130). */
    @Test
    fun aNewPickTurnsEveryFarmhandOnAgain() =
        bed.onMain {
            coopSave()
            val model = previewing()
            model.setPlayer("222", on = false)
            assertFalse(model.isPlayerOn("222"))
            previewing(model)
            assertTrue("the switch was kept across picks", model.isPlayerOn("222"))
            assertEquals(emptySet<String>(), model.state.value.turnedOffPlayers)
            model.applyToCurrentFarm()!!.join()
            assertEquals(listOf(listOf("Ana")), bed.applied.map { write -> write.farmhands.map { it.name } })
        }

    /**
     * The farmhands are written whatever the host's category switches say (iOS `selectedFarmhands` filters only on
     * `writes` and the player's switch; ASV-480): with Fish turned off, Ana's fish still go to the write, and the
     * applied lines carry no category row but the players line. A co-op save the farm already matches is up to date.
     */
    @Test
    fun theFarmhandsIgnoreTheCategorySwitchesAndAMatchedCoopSaveIsUpToDate() =
        bed.onMain {
            coopSave()
            bed.makeFarmMatchSave()
            val model = previewing()
            model.setCategory(ImportCategory.FISH, on = false)
            model.applyToCurrentFarm()!!.join()
            val ana = bed.applied.single().farmhands.single()
            assertEquals(setOf("Sunfish"), ana.diff[ImportCategory.FISH].toComplete)
            assertEquals(listOf("Players: 1 new"), (model.phase as SaveImportPhase.Applied).lines)

            bed.known = bed.known.copy(players = bed.known.players + ("222" to KnownCoopPlayers.Player("Ana", anaCaughtSunfish())))
            previewing(model)
            assertEquals("no category and no farmhand writes", SaveImportPhase.UpToDate, model.phase)
            assertEquals(listOf("Ben: already up to date", "Ana: already up to date"), model.preview!!.players.drop(1).map { it.title })
        }

    private fun anaCaughtSunfish(): CurrentFarmState =
        SaveImportTestBed.emptyFarm().let { it.copy(fish = it.fish.copy(done = setOf("Sunfish"))) }

    /** "Players: 2 new, 1 updated", and nothing without farmhands. iOS `playersSummary` (267-276). */
    @Test
    fun thePlayersSummaryCountsNewAndUpdated() {
        fun import(status: FarmhandImport.Status) = FarmhandImport("P", "1", status, FarmImportDiff())
        val existing = FarmhandImport.Status.Existing("P")
        assertEquals(emptyList<String>(), SaveImportPreview.playersSummary(emptyList()))
        assertEquals(
            listOf("Players: 2 new, 1 updated"),
            SaveImportPreview.playersSummary(listOf(import(FarmhandImport.Status.New), import(existing), import(FarmhandImport.Status.New))),
        )
        assertEquals(listOf("Players: 1 updated"), SaveImportPreview.playersSummary(listOf(import(existing))))
        assertEquals(
            listOf(
                "The farmhand Dup has the same player id as another player, so they're read once.",
                "Only the first 64 farmhands in this save are imported.",
            ),
            SaveImportPreview.skippedWarnings(
                listOf(
                    SaveSkippedFarmhand("P64", SaveSkippedFarmhand.Reason.OVER_LIMIT),
                    SaveSkippedFarmhand("", SaveSkippedFarmhand.Reason.BLANK_CABIN),
                    SaveSkippedFarmhand("Dup", SaveSkippedFarmhand.Reason.DUPLICATE_ID),
                ),
            ),
        )
    }

    /**
     * The app's wiring end to end (`saveImportDependencies`, the real reader over the committed `coop16` save, Room):
     * against the first farm both farmhands are new; "Create New Farm from Save" makes a farm with them and makes it
     * current; picking the same save again matches the **new** farm's players (the co-op players of the farm current
     * at the call, never the wiring's placeholder farm), so each is "already up to date" and the save is up to date.
     */
    @Test
    fun aCoopReimportAfterCreatingANewFarmMatchesTheNewFarmsPlayers() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val preferences = context.getSharedPreferences("save-import-coop-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val guideData = GuideDataTestFiles.guideData()
        val first = blocking { store.ensureFirstFarm(); store.currentFarm().first()!!.id }
        val job = SupervisorJob()
        try {
            bed.onMain {
                val model = SaveImportModel(saveImportDependencies(store, guideData) {}, CoroutineScope(job + bed.main))
                model.handlePicked(Result.success(listOf(coopFolder())))!!.join()
                assertEquals(SaveImportPhase.Preview, model.phase)
                assertEquals(listOf("Ben", "Ana"), model.farmhands.map { it.name })
                assertEquals(listOf(FarmhandImport.Status.New, FarmhandImport.Status.New), model.farmhands.map { it.status })
                assertEquals(
                    listOf("Mira: host", "Ben: new player, 2 changes", "Ana: new player, 2 changes"),
                    model.preview!!.players.map { it.title },
                )

                model.createNewFarm()!!.join()
                assertEquals("Players: 2 new", (model.phase as SaveImportPhase.Applied).lines.last())
                val created = store.currentFarm().first()!!.id
                assertNotEquals(first, created)

                model.handlePicked(Result.success(listOf(coopFolder())))!!.join()
                assertEquals(
                    "the new farm's players, by the app's names",
                    listOf(FarmhandImport.Status.Existing("Ben"), FarmhandImport.Status.Existing("Ana")),
                    model.farmhands.map { it.status },
                )
                assertTrue("a farmhand would write again", model.farmhands.none { it.writes })
                assertEquals(
                    listOf("Mira: host", "Ben: already up to date", "Ana: already up to date"),
                    model.preview!!.players.map { it.title },
                )
            }
        } finally {
            blocking { job.cancelAndJoin() }
        }
    }

    private fun coopFolder(): SaveImportItem.Folder {
        val farm = CoopSaveFixture.committed(CoopSaveFixture.FOLDER)
        val info = CoopSaveFixture.committed("SaveGameInfo")
        return SaveImportItem.Folder(
            CoopSaveFixture.FOLDER,
            listOf(
                SaveFolderEntry(CoopSaveFixture.FOLDER) { farm.inputStream() },
                SaveFolderEntry("SaveGameInfo") { info.inputStream() },
            ),
        )
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(SaveImportTestBed.TIMEOUT_MS) { block() } }

    /** A save-id table that records, for every read of its values or keys, whether it ran on the bed's main thread. */
    private class MainThreadWatch(
        private val inner: Map<String, String>,
        private val onMain: MutableList<Boolean>,
    ) : Map<String, String> by inner {
        override val values: Collection<String>
            get() = inner.values.also { onMain += SaveImportTestBed.isOnMain() }

        override fun get(key: String): String? = inner[key]

        override fun equals(other: Any?): Boolean = inner == other

        override fun hashCode(): Int = inner.hashCode()
    }
}
