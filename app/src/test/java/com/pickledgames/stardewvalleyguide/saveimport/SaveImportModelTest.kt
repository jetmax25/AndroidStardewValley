package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-491: the Import from Save model's reading half — the one picker result path, the reading state off the main
 * thread, the preview, "Already up to date", and the messages for a save that can't be read. Ports the reading cases
 * of iOS `SaveImportViewModelTests` (`Packages/SaveImportFeature/Tests/SaveImportFeatureTests/` at `034ccf35`) by
 * name over [SaveImportTestBed]; the applying cases are ASV-492's. Below them, Android's own: the process-wide read
 * limit (ASV-498), the empty-farm diff, a farm that is gone, and the app's wiring ([SaveImportDependencies.forFarm])
 * over Room (A15) and the bundled item table. Every wait is bounded; no test sleeps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportModelTest {
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = SaveImportTestBed()

    @After
    fun close() = bed.close()

    /** A model that has read the bed's save. iOS `previewing()`. */
    private suspend fun previewing(model: SaveImportModel = bed.model()): SaveImportModel {
        model.handlePicked(Result.success(SaveImportTestBed.folder))?.join()
        return model
    }

    private val SaveImportModel.phase: SaveImportPhase get() = state.value.phase
    private val SaveImportModel.preview: SaveImportPreview? get() = state.value.preview

    private val unsupported =
        SaveImportPhase.Failed(
            title = "Unsupported game version",
            message = "This save is from game version 1.4.5. The app reads saves from version 1.5 and 1.6.",
        )

    // Reading off the main thread (iOS gate FIX round 1)

    /** A late-game save is 20–50 MB: "Reading your save…" at once, the read off the main thread, then the result. */
    @Test
    fun testTheReadRunsOffTheMainThreadBehindAReadingState() =
        bed.onMain {
            val model = bed.model()
            val job = model.handlePicked(Result.success(SaveImportTestBed.folder))
            assertNotNull(job)
            assertEquals("no reading state before the result", SaveImportPhase.Reading, model.phase)
            assertNull(model.preview)
            assertEquals("Reading your save…", SaveImportModel.READING_TITLE)
            job!!.join()
            assertEquals("the save was read on the main thread", listOf(false), bed.readsOnMain)
            assertEquals(SaveImportPhase.Preview, model.phase)
        }

    /**
     * A newer pick wins: the first read is held, a second (an unsupported save) finishes, then the first is released;
     * its result is dropped. Without the generation check the first read's preview replaces the second's message.
     */
    @Test
    fun testANewerPickReplacesAReadInFlight() =
        bed.onMain {
            val model = bed.model()
            val gate = bed.reader.holdNext()
            val first = model.handlePicked(Result.success(SaveImportTestBed.folder))!!
            bed.awaitStarted(1)
            bed.readError = SaveParseError.UnsupportedVersion("1.4.5")
            val second = model.handlePicked(Result.success(SaveImportTestBed.folder))!!
            second.join()
            assertEquals(unsupported, model.phase)
            gate.countDown()
            first.join()
            assertEquals(2, bed.reads.size)
            assertEquals(unsupported, model.phase)
            assertNull(model.preview)
        }

    // Preview (iOS AC2)

    @Test
    fun testAPickedSaveShowsTheHeaderAndOneRowPerChangedCategory() =
        bed.onMain {
            val model = previewing()
            assertEquals(SaveImportPhase.Preview, model.phase)
            assertEquals(listOf(SaveImportTestBed.folder), bed.reads)
            val preview = model.preview!!
            assertEquals(
                listOf("Farmer: Mira", "Farm: Willow", "Date: Summer 17, Year 3", "Farm type: Wilderness", "Game version: 1.6.15"),
                preview.facts,
            )
            assertEquals(
                "the Community Center changes nothing, so it has no row",
                listOf(
                    "Date: Spring 1, Year 1 → Summer 17, Year 3",
                    "Farm type: Standard → Wilderness",
                    "Museum: +1 donated, 1 removed",
                    "Fish: +1 caught",
                    "Cooking: +1 cooked",
                    "Friendship: 1 villager's hearts changed",
                ),
                preview.categories.map { it.title },
            )
            val museum = preview.categories.single { it.id == ImportCategory.MUSEUM }
            assertEquals(listOf("Emerald"), museum.added)
            assertEquals("an un-check is listed apart", listOf("Chipped Amphora"), museum.removed)
            assertEquals(listOf("Fried Egg"), preview.categories.single { it.id == ImportCategory.COOKING }.added)
            assertEquals(listOf("Penny: 6 hearts"), preview.categories.single { it.id == ImportCategory.FRIENDSHIP }.added)
            assertTrue("every toggle starts on", ImportCategory.entries.all(model::isOn))
        }

    @Test
    fun testTheApplyButtonNamesTheCurrentFarm() =
        bed.onMain {
            val model = previewing()
            assertEquals("Apply to “Elm Farm”", model.applyTitle)
        }

    @Test
    fun testParserWarningsAreListed() =
        bed.onMain {
            bed.snapshot =
                bed.snapshot.copy(
                    header = SaveImportTestBed.header(farmType = null, warnings = listOf(SaveParseWarning.UnrecognisedFarmType("Mod"))),
                    warnings = listOf(SaveParseWarning.MissingSection("LibraryMuseum")),
                )
            val preview = previewing().preview!!
            assertEquals(
                listOf(
                    "This save's farm type (Mod) isn't one the app knows, so your farm type is left as it is.",
                    "Museum donations isn't in this save, so the app leaves it as it is.",
                ),
                preview.warnings,
            )
            assertEquals("Farm type: Not one the app knows", preview.facts[3])
        }

    /** iOS follow-up 5: entries the app has no row for read as not tracked yet, by name, never as errors. */
    @Test
    fun testUnmappedEntriesReadAsNotTrackedYet() =
        bed.onMain {
            val save = bed.snapshot
            bed.snapshot =
                save.copy(
                    fishCaught = save.fishCaught + mapOf("(O)Goby" to 1, "(O)RiverJelly" to 1),
                    cooked = save.cooked + ("(O)MossSoup" to 1),
                    museumDonations = save.museumDonations + "(O)126",
                    friendship = save.friendship + ("Marlon" to SaveFriendship(0, SaveFriendshipStatus.Friendly)),
                )
            val preview = previewing().preview!!
            assertEquals(setOf("Item 126", "Goby", "River Jelly", "Moss Soup", "Marlon"), preview.notTracked.toSet())
            assertEquals("Not tracked by the app yet", SaveImportPreview.NOT_TRACKED_TITLE)
            for (words in listOf(SaveImportPreview.NOT_TRACKED_TITLE, SaveImportPreview.NOT_TRACKED_NOTE) + preview.notTracked) {
                assertFalse(words, words.lowercase().contains("error"))
                assertFalse(words, words.lowercase().contains("fail"))
            }
            assertEquals("Strange Doll 1", SaveImportPreview.spelledOut("StrangeDoll1"))
            assertEquals("Haley", SaveImportPreview.displayName("friendshipData:Haley") { null })
        }

    // Already up to date (iOS AC7)

    @Test
    fun testASaveTheFarmMatchesIsAlreadyUpToDate() =
        bed.onMain {
            bed.makeFarmMatchSave()
            val model = previewing()
            assertEquals(SaveImportPhase.UpToDate, model.phase)
            assertEquals("Already up to date", SaveImportModel.UP_TO_DATE_TITLE)
            assertEquals("“Elm Farm” already matches this save. Nothing to import.", model.upToDateMessage)
        }

    // Unreadable saves (iOS AC6)

    @Test
    fun testA14SaveSaysUnsupportedGameVersion() =
        bed.onMain {
            bed.readError = SaveParseError.UnsupportedVersion("1.4.5")
            val model = previewing()
            assertEquals(unsupported, model.phase)
            assertNull(model.preview)
        }

    @Test
    fun testEveryReadErrorHasItsOwnMessage() {
        assertEquals("Unsupported game version", SaveImportModel.message(SaveParseError.UnsupportedVersion(null)).first)
        assertEquals(
            "This save has no game version, so it's older than 1.5. The app reads saves from version 1.5 and 1.6.",
            SaveImportModel.message(SaveParseError.UnsupportedVersion(null)).second,
        )
        assertEquals("Not a save", SaveImportModel.message(SaveParseError.NotASaveFolder).first)
        assertEquals(
            "That isn't a Stardew Valley save. Choose the save's folder (named like Farmer_123456789), or its farm file " +
                "and SaveGameInfo.",
            SaveImportModel.message(SaveParseError.NotASaveFolder).second,
        )
        assertEquals("Damaged save", SaveImportModel.message(SaveParseError.MalformedXml(9)).first)
        assertEquals(
            "This save file is damaged near line 9, so it can't be read.",
            SaveImportModel.message(SaveParseError.MalformedXml(9)).second,
        )
        assertEquals(
            "Couldn't read the save" to "Those files couldn't be read. Try choosing the save folder again.",
            SaveImportModel.message(TestError()),
        )
    }

    /**
     * An empty pick (the picker dismissed) changes nothing and reads nothing; a picker failure says so and reads
     * nothing. Neither writes the farm.
     */
    @Test
    fun testAPickerFailureAndAnEmptyPickWriteNothing() =
        bed.onMain {
            val model = bed.model()
            assertNull(model.handlePicked(Result.success(emptyList())))
            assertEquals(SaveImportPhase.Intro, model.phase)
            assertNull(model.handlePicked(Result.failure(TestError())))
            assertEquals(
                SaveImportPhase.Failed("Couldn't open that", "The picked items couldn't be opened. Try again."),
                model.phase,
            )
            assertTrue(bed.reads.isEmpty())
            assertEquals(0, bed.farmReads)
            assertTrue(bed.applied.isEmpty())
            assertTrue(bed.created.isEmpty())
            assertNull(model.read)
        }

    // Help (iOS AC8)

    @Test
    fun testTheHelpSheetListsEveryPlatformAndTheConsoleLimit() {
        assertEquals(
            listOf(
                "Windows: %appdata%\\StardewValley\\Saves",
                "Mac: ~/.config/StardewValley/Saves",
                "Android: Android/data/com.chucklefish.stardewvalley/files/Saves (on Android 11 and later you may need a " +
                    "computer to reach this folder)",
                "iPhone and iPad: Files → On My iPhone → Stardew Valley",
            ),
            SaveImportHelp.lines,
        )
        assertEquals(
            "Switch, PlayStation and Xbox saves can't be exported without third-party tools, so they aren't supported.",
            SaveImportHelp.CONSOLES,
        )
    }

    // The picker and its seam (iOS G1)

    /** Without the seam, "Choose Save Folder" asks the screen for its picker and reads nothing. */
    @Test
    fun testChooseOpensThePickerWithoutTheSeam() =
        bed.onMain {
            val model = bed.model()
            model.choose()
            assertEquals(SaveImportEvent.OpenPicker, model.events.first())
            assertEquals(SaveImportPhase.Intro, model.phase)
            assertTrue(bed.reads.isEmpty())
        }

    @Test
    fun testChooseWithTheSeamFeedsTheSameResultPath() =
        bed.onMain {
            bed.pickedItems = SaveImportTestBed.folder
            val model = bed.model()
            model.choose()
            assertEquals("no reading state before the result", SaveImportPhase.Reading, model.phase)
            model.readJob!!.join()
            assertEquals(listOf(SaveImportTestBed.folder), bed.reads)
            assertEquals(SaveImportPhase.Preview, model.phase)
        }

    // Android: the process-wide read limit (ASV-498 "Note for ASV-491")

    /**
     * Three screens pick at once: two reads run, the third waits for a permit (it has not started) until one ends.
     * Fails with the limit removed (three run at once).
     */
    @Test
    fun atMostTwoSaveReadsRunAtOnceAcrossModels() =
        bed.onMain {
            val limit = SaveImportModel.READ_LIMIT
            assertEquals(2, limit.permits)
            // The limit is process-wide: wait out any read an earlier test left finishing.
            limit.running.first { it == 0 }
            limit.waiting.first { it == 0 }
            val gates = List(3) { bed.reader.holdNext() }
            val jobs = List(3) { bed.model().handlePicked(Result.success(SaveImportTestBed.folder))!! }
            bed.awaitStarted(2)
            limit.waiting.first { it == 1 }
            assertEquals("a third read started", 2, bed.reader.locked { it.started })
            // Gates go to reads in the order they start, whichever model's read that is: open the first read's gate,
            // and the waiting read starts once that read ends.
            gates[0].countDown()
            bed.awaitStarted(3)
            gates.forEach { it.countDown() }
            jobs.forEach { it.join() }
            assertEquals(2, bed.reader.locked { it.mostAtOnce })
            assertEquals(0, limit.running.value)
            assertEquals(0, limit.waiting.value)
        }

    /** A pick replaced while it waits for a permit never reads; the newer pick reads once a permit is free. */
    @Test
    fun aReplacedPickWaitingForAPermitNeverReads() =
        bed.onMain {
            val limit = SaveReadLimit(1)
            val gate = bed.reader.holdNext()
            val other = bed.model(readLimit = limit).handlePicked(Result.success(SaveImportTestBed.folder))!!
            bed.awaitStarted(1)
            val model = bed.model(readLimit = limit)
            val replaced = model.handlePicked(Result.success(SaveImportTestBed.folder))!!
            limit.waiting.first { it == 1 }
            val newer = model.handlePicked(Result.success(SaveImportTestBed.folder))!!
            limit.waiting.first { it == 2 }
            gate.countDown()
            listOf(other, replaced, newer).forEach { it.join() }
            assertEquals("the replaced pick read the save", 2, bed.reader.locked { it.started })
            assertEquals(SaveImportPhase.Preview, model.phase)
        }

    /**
     * The screen leaves while its read is held: the read cannot be cancelled mid-parse, so it runs to its end, and then
     * its permit comes back; a new screen's pick reads. [throws]: the held read throws instead of returning.
     */
    private fun leaveMidRead(throws: Boolean) =
        bed.onMain {
            val limit = SaveReadLimit(1)
            val screen = CoroutineScope(SupervisorJob() + bed.main)
            val gate = bed.reader.holdNext()
            if (throws) bed.readError = SaveParseError.MalformedXml(3)
            val job = bed.model(bed.dependencies(), limit, screen).handlePicked(Result.success(SaveImportTestBed.folder))!!
            bed.awaitStarted(1)
            bed.readError = null
            screen.cancel()
            gate.countDown()
            job.join()
            limit.running.first { it == 0 }
            val model = bed.model(readLimit = limit)
            model.handlePicked(Result.success(SaveImportTestBed.folder))!!.join()
            assertEquals(SaveImportPhase.Preview, model.phase)
            assertEquals(2, bed.reads.size)
        }

    @Test
    fun leavingTheScreenMidReadReturnsThePermit() = leaveMidRead(throws = false)

    @Test
    fun leavingTheScreenWhileAHeldReadThrowsReturnsThePermit() = leaveMidRead(throws = true)

    /**
     * The main thread's own generation check: the first pick's read is done and its farm read is held; a second pick
     * (an unsupported save) shows its message; then the farm read is released. The first pick's preview is dropped on
     * the main thread, though nothing on the IO side checks again after the farm read.
     */
    @Test
    fun aReadThatEndsAfterANewerPickIsDroppedOnTheMainThread() =
        bed.onMain {
            val farmRead = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val calls = AtomicInteger()
            val base = bed.dependencies()
            val model =
                bed.model(
                    base.copy(
                        currentFarm = {
                            if (calls.incrementAndGet() == 1) {
                                farmRead.complete(Unit)
                                release.await()
                            }
                            base.currentFarm()
                        },
                    ),
                )
            val first = model.handlePicked(Result.success(SaveImportTestBed.folder))!!
            farmRead.await()
            bed.readError = SaveParseError.UnsupportedVersion("1.4.5")
            model.handlePicked(Result.success(SaveImportTestBed.folder))!!.join()
            assertEquals(unsupported, model.phase)
            release.complete(Unit)
            first.join()
            assertEquals(unsupported, model.phase)
            assertNull(model.read)
            assertNull(model.preview)
        }

    // Android: the diffs

    /** "Create New Farm from Save" diffs against an empty farm, never the current farm's state (iOS follow-up 1). */
    @Test
    fun theEmptyFarmDiffIsKeptForANewFarm() =
        bed.onMain {
            val read = previewing().read!!
            assertEquals(FarmImportDiff.make(SaveImportTestBed.emptyFarm(), bed.snapshot, bed.mapping), read.freshDiff)
            assertEquals(setOf("Sunfish", "Pufferfish"), read.freshDiff[ImportCategory.FISH].toComplete)
            assertTrue(read.freshDiff[ImportCategory.MUSEUM].toUncomplete.isEmpty())
            assertEquals(FarmImportDiff.make(bed.farm, bed.snapshot, bed.mapping), read.diff)
        }

    /** A farm deleted while the save was read: a message, no preview, nothing to apply. */
    @Test
    fun aFarmThatIsGoneShowsAnError() =
        bed.onMain {
            bed.farmExists = false
            val model = previewing()
            assertEquals(SaveImportPhase.Failed(SaveImportModel.FARM_GONE_TITLE, SaveImportModel.FARM_GONE_MESSAGE), model.phase)
            assertNull(model.preview)
            assertNull(model.read)
        }

    /** Toggles and expand state; a new pick starts every toggle on again (iOS `handlePickerResult` resets them). */
    @Test
    fun togglesAndExpandStateResetOnANewPick() =
        bed.onMain {
            val model = previewing()
            model.setCategory(ImportCategory.MUSEUM, on = false)
            model.toggleExpanded(ImportCategory.FISH)
            assertFalse(model.isOn(ImportCategory.MUSEUM))
            assertTrue(model.isExpanded(ImportCategory.FISH))
            assertFalse(ImportCategory.MUSEUM in model.selectedCategories)
            assertTrue(model.canApply)
            ImportCategory.entries.forEach { model.setCategory(it, on = false) }
            assertFalse("every row of the preview is off", model.canApply)
            previewing(model)
            assertTrue(ImportCategory.entries.all(model::isOn))
            assertFalse(model.isExpanded(ImportCategory.FISH))
        }

    // Android: the app's wiring

    /** iOS `saveItemName`: the id, else the `(UNSOURCED)` row with the word after `)`, else null. */
    @Test
    fun saveItemNameReadsTheIdThenTheUnsourcedRow() {
        val names = mapOf("(O)126" to "Strange Doll (green)", "(UNSOURCED)OlSlitherlegs" to "Ol' Slitherlegs")
        assertEquals("Strange Doll (green)", SaveImportDependencies.saveItemName("(O)126", names::get))
        assertEquals("Ol' Slitherlegs", SaveImportDependencies.saveItemName("(O)OlSlitherlegs", names::get))
        assertNull(SaveImportDependencies.saveItemName("OlSlitherlegs", names::get))
        assertNull(SaveImportDependencies.saveItemName("(O)Nothing", names::get))
    }

    /**
     * [SaveImportDependencies.forFarm] over Room and the bundled tables: the preview diffs against the **host's** rows
     * while a farmhand is viewed (ASV-493), and names unmapped items through the item table, `(UNSOURCED)` rows
     * included (iOS `saveItemName`), never `{ null }` ("Item 126", "Ol Slitherlegs"). The farm is stored as "Elm": the
     * apply button reads its display name, "Elm Farm" (iOS `displayName`).
     */
    @Test
    fun theAppWiringDiffsTheHostAndNamesItemsFromTheTable() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val preferences = context.getSharedPreferences("save-import-model-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val guideData = GuideDataTestFiles.guideData()
        val options = ListDisplayOptionsStore(context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE))
        val farmId =
            runBlocking {
                withTimeout(SaveImportTestBed.TIMEOUT_MS) {
                    val id = room.db.getFarmDao().insertFarm(Farm("Elm", FarmType.Standard))
                    val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
                    val ben = coop.addPlayer(id, "Ben")
                    FishingModel(guideData.fish().rows, store, options, Season.SPRING).toggle(id, "(O)128")
                    assertTrue(coop.setViewedPlayer(id, ben.id))
                    FishingModel(guideData.fish().rows, store, options, Season.SPRING, ChecklistPlayer(coop)).toggle(id, "(O)145")
                    id
                }
            }
        bed.snapshot =
            bed.snapshot.copy(
                fishCaught = mapOf("(O)145" to 3, "(O)128" to 1),
                museumDonations = emptySet(),
                cooked = mapOf("(O)126" to 1, "(O)OlSlitherlegs" to 1),
                friendship = emptyMap(),
            )
        val dependencies =
            SaveImportDependencies.forFarm(
                farmId = farmId,
                store = store,
                guideData = guideData,
                applyToCurrent = { _, _, _, _ -> error("not applied here") },
                createFarm = { _, _, _, _ -> error("not created here") },
            )
        bed.onMain {
            // The app's wiring with the bed's fake reader in place of the save reader.
            val model = previewing(bed.model(dependencies.copy(read = bed.reader::read)))
            assertEquals(SaveImportPhase.Preview, model.phase)
            assertEquals("the farm's display name, as iOS", "Apply to “Elm Farm”", model.applyTitle)
            val fish = model.preview!!.categories.single { it.id == ImportCategory.FISH }
            assertEquals("the viewed farmhand's fish were diffed", listOf("Sunfish"), fish.added)
            assertTrue(model.preview!!.notTracked.containsAll(listOf("Strange Doll (green)", "Ol' Slitherlegs")))
        }
    }
}
