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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
 * The Import from Save model. ASV-491, the reading half: the one picker result path, the reading state off the main
 * thread, the preview, "Already up to date", and the messages for a save that can't be read. ASV-492, the applying
 * half: apply, create a farm, cancel and done, and iOS `SaveImportExtendedPreviewTests` through the model. Ports iOS
 * `SaveImportViewModelTests` (`Packages/SaveImportFeature/Tests/SaveImportFeatureTests/` at `034ccf35`) by name over
 * [SaveImportTestBed]. Below them, Android's own: the process-wide read limit (ASV-498), the empty-farm diff, a farm
 * that is gone, one write at a time, a cancelled write, and the app's wiring ([SaveImportDependencies.forFarm]) over
 * Room (A15) and the bundled item table. Every wait is bounded; no test sleeps.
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

    // Toggles and apply (iOS AC3)

    @Test
    fun testTurningMuseumOffAppliesEveryOtherCategory() =
        bed.onMain {
            val model = previewing()
            model.setCategory(ImportCategory.MUSEUM, on = false)
            assertFalse(model.isOn(ImportCategory.MUSEUM))
            model.applyToCurrentFarm()!!.join()
            val apply = bed.applied.first()
            assertEquals(1, bed.applied.size)
            assertFalse(ImportCategory.MUSEUM in apply.categories)
            assertTrue(
                apply.categories.containsAll(
                    setOf(
                        ImportCategory.FISH,
                        ImportCategory.COOKING,
                        ImportCategory.FRIENDSHIP,
                        ImportCategory.DATE,
                        ImportCategory.FARM_TYPE,
                    ),
                ),
            )
            assertEquals("the save's UniqueMultiplayerID is recorded", "-571", apply.id)
            assertTrue("the test bed's snapshot has no farmhands, so none is passed", apply.farmhands.isEmpty())
            assertEquals("museum progress unchanged", setOf("artifact|Chipped Amphora"), bed.farm.museum.done)
            assertEquals("fish progress updated", setOf("Sunfish", "Pufferfish"), bed.farm.fish.done)
            val phase = model.phase as SaveImportPhase.Applied
            assertEquals("Imported into “Elm Farm”", phase.title)
            assertFalse(phase.lines.toString(), phase.lines.any { it.startsWith("Museum") })
            assertTrue(phase.lines.toString(), "Fish: +1 caught" in phase.lines)
            // Android: the whole list, in row order (iOS 261).
            assertEquals(
                listOf(
                    "Date: Spring 1, Year 1 → Summer 17, Year 3",
                    "Farm type: Standard → Wilderness",
                    "Fish: +1 caught",
                    "Cooking: +1 cooked",
                    "Friendship: 1 villager's hearts changed",
                ),
                phase.lines,
            )
            model.setCategory(ImportCategory.MUSEUM, on = true)
            assertTrue(model.isOn(ImportCategory.MUSEUM))
        }

    @Test
    fun testAFailedApplyShowsThatNothingWasImported() =
        bed.onMain {
            bed.applyError = TestError()
            val model = previewing()
            model.applyToCurrentFarm()!!.join()
            assertEquals(SaveImportPhase.Failed("Nothing was imported", "Your farm couldn't be saved. Try again."), model.phase)
            assertTrue(bed.applied.isEmpty())
            assertFalse(model.state.value.applying)
        }

    /** Android: the applier's farm-not-found (ASV-478) is a failed apply too: nothing was kept. */
    @Test
    fun aFarmGoneDuringTheApplyShowsThatNothingWasImported() =
        bed.onMain {
            bed.applyError = SaveImportFarmNotFoundException(7)
            val model = previewing()
            model.applyToCurrentFarm()!!.join()
            assertEquals(SaveImportPhase.Failed("Nothing was imported", "Your farm couldn't be saved. Try again."), model.phase)
        }

    // Create a farm (iOS AC4, follow-up 1)

    /**
     * The new farm's diff is made against an empty farm, never the current farm's state: Pufferfish and the Chipped
     * Amphora (done on the current farm) are still to write, and nothing is un-checked.
     */
    @Test
    fun testCreateNewFarmDiffsAgainstAnEmptyFarm() =
        bed.onMain {
            val model = previewing()
            model.setCategory(ImportCategory.FRIENDSHIP, on = false)
            model.createNewFarm()!!.join()
            assertTrue("the current farm was written", bed.applied.isEmpty())
            val create = bed.created.first()
            assertEquals("Willow", create.header.farmName)
            assertEquals(SaveFarmType.WILDERNESS, create.header.farmType)
            assertEquals(setOf("Sunfish", "Pufferfish"), create.diff[ImportCategory.FISH].toComplete)
            assertEquals(setOf("mineral|Emerald"), create.diff[ImportCategory.MUSEUM].toComplete)
            assertTrue(create.diff[ImportCategory.MUSEUM].toUncomplete.isEmpty())
            assertEquals(FarmImportDiff.make(SaveImportTestBed.emptyFarm(), bed.snapshot, bed.mapping), create.diff)
            assertFalse("a toggle turned off is not written to the new farm", ImportCategory.FRIENDSHIP in create.categories)
            assertTrue("the test bed's snapshot has no farmhands, so none is passed", create.farmhands.isEmpty())
            val phase = model.phase as SaveImportPhase.Applied
            assertEquals("Created “Willow”", phase.title)
            // Android: the lines are the empty-farm diff's rows (iOS 277-279), not the current farm's.
            assertEquals(
                listOf(
                    "Date: Spring 1, Year 1 → Summer 17, Year 3",
                    "Farm type: Standard → Wilderness",
                    "Museum: +1 donated",
                    "Fish: +2 caught",
                    "Cooking: +1 cooked",
                ),
                phase.lines,
            )
        }

    /** Android: a failed create says so in iOS's words (274). */
    @Test
    fun aFailedCreateShowsThatNothingWasImported() =
        bed.onMain {
            bed.applyError = TestError()
            val model = previewing()
            model.createNewFarm()!!.join()
            assertEquals(
                SaveImportPhase.Failed("Nothing was imported", "The new farm couldn't be saved. Try again."),
                model.phase,
            )
            assertTrue(bed.created.isEmpty())
            assertFalse(model.state.value.applying)
        }

    /** iOS shows "Create New Farm from Save" under "Already up to date" too (`SaveImportViews.swift:56`). */
    @Test
    fun aSaveTheFarmMatchesCanStillCreateAFarm() =
        bed.onMain {
            bed.makeFarmMatchSave()
            val model = previewing()
            assertEquals(SaveImportPhase.UpToDate, model.phase)
            assertNull("nothing to apply to the current farm", model.applyToCurrentFarm())
            model.createNewFarm()!!.join()
            assertEquals(1, bed.created.size)
            assertEquals("Created “Willow”", (model.phase as SaveImportPhase.Applied).title)
        }

    // Cancel (iOS AC5)

    @Test
    fun testCancelWritesNothingAndLeaves() =
        bed.onMain {
            val model = previewing()
            val before = bed.farm
            model.cancel()
            // Android: the writes are asynchronous, so wait out any the model started before looking.
            model.applyJob?.join()
            assertTrue(bed.applied.isEmpty())
            assertTrue(bed.created.isEmpty())
            assertEquals(before, bed.farm)
            assertEquals(1, bed.finished)
        }

    /** Android: Done leaves after an apply, writing nothing more; Cancel during a read stops it and writes nothing. */
    @Test
    fun doneLeavesAfterAnApplyAndCancelMidReadWritesNothing() =
        bed.onMain {
            val model = previewing()
            model.applyToCurrentFarm()!!.join()
            model.done()
            assertEquals(1, bed.finished)
            assertEquals(1, bed.applied.size)
            assertTrue(bed.created.isEmpty())
            val other = bed.model()
            val gate = bed.reader.holdNext()
            val read = other.handlePicked(Result.success(SaveImportTestBed.folder))!!
            bed.awaitStarted(2)
            other.cancel()
            gate.countDown()
            read.join()
            assertEquals(2, bed.finished)
            assertNull("the cancelled read shows nothing", other.read)
            assertEquals(1, bed.applied.size)
            assertTrue(bed.created.isEmpty())
        }

    // Android: one write at a time

    /**
     * A double tap: the first apply is held; a second Apply, a Create, Cancel, Done and a pick while it runs all do
     * nothing; once it ends, Apply again does nothing (the phase is the summary). One write in all.
     */
    @Test
    fun aDoubleTapAppliesOnce() =
        bed.onMain {
            val model = previewing()
            val gate = CompletableDeferred<Unit>()
            bed.writeGate = gate
            val first = model.applyToCurrentFarm()!!
            assertTrue("Apply is disabled while it runs", model.state.value.applying)
            bed.writesStarted.first { it == 1 }
            assertNull(model.applyToCurrentFarm())
            assertNull(model.createNewFarm())
            model.cancel()
            model.done()
            assertNull("a pick during an apply is ignored", model.handlePicked(Result.success(SaveImportTestBed.folder)))
            gate.complete(Unit)
            first.join()
            assertFalse(model.state.value.applying)
            assertNull(model.applyToCurrentFarm())
            assertEquals(1, bed.writesStarted.value)
            assertEquals(1, bed.applied.size)
            assertTrue(bed.created.isEmpty())
            assertEquals(0, bed.finished)
            assertEquals(1, bed.reads.size)
            assertEquals("Imported into “Elm Farm”", (model.phase as SaveImportPhase.Applied).title)
        }

    /** The same for Create: a second Create and an Apply while it runs do nothing. */
    @Test
    fun aDoubleTapCreatesOnce() =
        bed.onMain {
            val model = previewing()
            val gate = CompletableDeferred<Unit>()
            bed.writeGate = gate
            val first = model.createNewFarm()!!
            bed.writesStarted.first { it == 1 }
            assertNull(model.createNewFarm())
            assertNull(model.applyToCurrentFarm())
            gate.complete(Unit)
            first.join()
            assertNull(model.createNewFarm())
            assertEquals(1, bed.writesStarted.value)
            assertEquals(1, bed.created.size)
            assertTrue(bed.applied.isEmpty())
        }

    /**
     * DECISIONS A13 (`launchEdit`): Back queued behind the Apply tap. The screen's scope ends right after
     * [SaveImportModel.applyToCurrentFarm] returns, before anything suspends: the write still runs, and the model ends
     * in the summary with [SaveImportUiState.applying] cleared. With a plain `launch` the job never starts: nothing
     * written, `applying` stuck on.
     */
    @Test
    fun aBackQueuedBehindTheApplyTapStillWrites() =
        bed.onMain {
            val screen = CoroutineScope(SupervisorJob() + bed.main)
            val model = previewing(bed.model(scope = screen))
            val job = model.applyToCurrentFarm()!!
            screen.cancel()
            job.join()
            assertEquals("written", 1, bed.applied.size)
            assertFalse(model.state.value.applying)
            assertEquals("Imported into “Elm Farm”", (model.phase as SaveImportPhase.Applied).title)
            assertEquals(SaveImportPhase.UpToDate, previewing().phase)
        }

    /**
     * A13: the screen leaves while the seam is suspended (cancellably, as the real applier's reads and
     * `FarmStore.applyImport`'s `withContext(io)` are) before it writes. The write still happens and ends in the
     * summary; the next screen's pick re-reads the farm and finds it up to date.
     */
    @Test
    fun leavingMidApplyStillWrites() =
        bed.onMain {
            val screen = CoroutineScope(SupervisorJob() + bed.main)
            val model = previewing(bed.model(scope = screen))
            val gate = CompletableDeferred<Unit>()
            bed.writeGate = gate
            val job = model.applyToCurrentFarm()!!
            bed.writesStarted.first { it == 1 }
            screen.cancel()
            gate.complete(Unit)
            job.join()
            assertEquals("written", 1, bed.applied.size)
            assertFalse(model.state.value.applying)
            assertTrue(model.phase.toString(), model.phase is SaveImportPhase.Applied)
            assertEquals(SaveImportPhase.UpToDate, previewing().phase)
        }

    /** The same for a create: Back queued behind the tap, and the screen leaving mid-write. */
    @Test
    fun leavingMidCreateStillWrites() =
        bed.onMain {
            val first = CoroutineScope(SupervisorJob() + bed.main)
            val queued = previewing(bed.model(scope = first))
            val job = queued.createNewFarm()!!
            first.cancel()
            job.join()
            assertEquals(1, bed.created.size)
            assertFalse(queued.state.value.applying)
            assertEquals("Created “Willow”", (queued.phase as SaveImportPhase.Applied).title)
            val second = CoroutineScope(SupervisorJob() + bed.main)
            val model = previewing(bed.model(scope = second))
            val gate = CompletableDeferred<Unit>()
            bed.writeGate = gate
            val held = model.createNewFarm()!!
            bed.writesStarted.first { it == 2 }
            second.cancel()
            gate.complete(Unit)
            held.join()
            assertEquals(2, bed.created.size)
            assertFalse(model.state.value.applying)
            assertTrue(model.phase.toString(), model.phase is SaveImportPhase.Applied)
        }

    /**
     * A `CancellationException` the seam itself throws (the screen is still there) is rethrown, never shown as
     * "Nothing was imported": whether it wrote is unknown (ASV-478). `applying` is cleared.
     */
    @Test
    fun aCancellationFromTheSeamIsNotShownAsNothingImported() =
        bed.onMain {
            bed.applyError = CancellationException("from the seam")
            val model = previewing()
            model.applyToCurrentFarm()!!.join()
            assertFalse(model.phase.toString(), model.phase is SaveImportPhase.Failed)
            assertFalse(model.state.value.applying)
        }

    /** "Choose Save Folder" through the seam during a held apply is ignored too: nothing is read. */
    @Test
    fun chooseDuringAnApplyIsIgnored() =
        bed.onMain {
            bed.pickedItems = SaveImportTestBed.folder
            val model = previewing()
            val gate = CompletableDeferred<Unit>()
            bed.writeGate = gate
            val job = model.applyToCurrentFarm()!!
            bed.writesStarted.first { it == 1 }
            model.choose()
            assertTrue("still writing", model.state.value.applying)
            gate.complete(Unit)
            job.join()
            assertEquals("only the first pick read", 1, bed.reads.size)
            assertTrue(model.phase.toString(), model.phase is SaveImportPhase.Applied)
        }

    /**
     * Without the seam, "Choose Save Folder" during a held apply asks the screen for no picker; afterwards it does. The
     * collector runs on the bed's main thread, which runs in order, so an empty-job join drains what it was sent.
     */
    @Test
    fun chooseDuringAnApplyOpensNoPicker() =
        bed.onMain {
            val model = previewing()
            val seen = mutableListOf<SaveImportEvent>()
            val collector = bed.scope.launch(start = CoroutineStart.UNDISPATCHED) { model.events.collect { seen += it } }
            val gate = CompletableDeferred<Unit>()
            bed.writeGate = gate
            val job = model.applyToCurrentFarm()!!
            bed.writesStarted.first { it == 1 }
            model.choose()
            gate.complete(Unit)
            job.join()
            bed.scope.launch {}.join()
            assertTrue("a picker was asked for during the apply: $seen", seen.isEmpty())
            model.choose()
            bed.scope.launch {}.join()
            assertEquals(listOf<SaveImportEvent>(SaveImportEvent.OpenPicker), seen)
            collector.cancel()
        }

    /** A create whose summary preview cannot be made (the empty farm throws) writes nothing and says so. */
    @Test
    fun aCreateWhoseEmptyFarmThrowsWritesNothing() =
        bed.onMain {
            val base = bed.dependencies()
            val calls = AtomicInteger()
            // The read makes the empty-farm diff (the first call); the create's summary preview is the second.
            val model =
                previewing(
                    bed.model(
                        base.copy(
                            emptyFarm = { if (calls.incrementAndGet() > 1) throw TestError() else base.emptyFarm() },
                        ),
                    ),
                )
            assertEquals(SaveImportPhase.Preview, model.phase)
            model.createNewFarm()!!.join()
            assertEquals(2, calls.get())
            assertEquals(0, bed.writesStarted.value)
            assertTrue(bed.created.isEmpty())
            assertEquals(
                SaveImportPhase.Failed("Nothing was imported", "The new farm couldn't be saved. Try again."),
                model.phase,
            )
            assertFalse(model.state.value.applying)
        }

    /** With every row turned off, Apply writes nothing (iOS disables the button, `SaveImportViews.swift:67`). */
    @Test
    fun anApplyWithEveryRowOffWritesNothing() =
        bed.onMain {
            val model = previewing()
            ImportCategory.entries.forEach { model.setCategory(it, on = false) }
            assertFalse(model.canApply)
            assertNull(model.applyToCurrentFarm())
            assertTrue(bed.applied.isEmpty())
            assertEquals(SaveImportPhase.Preview, model.phase)
            assertFalse(model.state.value.applying)
        }

    /** The writes run off the main thread (the seams write Room). */
    @Test
    fun theWritesRunOffTheMainThread() =
        bed.onMain {
            val threads = mutableListOf<String>()
            val base = bed.dependencies()
            val model =
                previewing(
                    bed.model(
                        base.copy(
                            applyToCurrent = { diff, categories, id, farmhands ->
                                synchronized(threads) { threads += Thread.currentThread().name }
                                base.applyToCurrent(diff, categories, id, farmhands)
                            },
                            createFarm = { header, diff, categories, farmhands ->
                                synchronized(threads) { threads += Thread.currentThread().name }
                                base.createFarm(header, diff, categories, farmhands)
                            },
                        ),
                    ),
                )
            model.applyToCurrentFarm()!!.join()
            previewing(model)
            model.createNewFarm()!!.join()
            val seen = synchronized(threads) { threads.toList() }
            assertEquals(2, seen.size)
            assertTrue(seen.toString(), seen.none { it.startsWith(SaveImportTestBed.MAIN_THREAD_NAME) })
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

    @Test
    fun testApplyingThenPickingTheSameSaveIsAlreadyUpToDate() =
        bed.onMain {
            val model = previewing()
            model.applyToCurrentFarm()!!.join()
            model.handlePicked(Result.success(SaveImportTestBed.folder))?.join()
            assertEquals(SaveImportPhase.UpToDate, model.phase)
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

    // iOS SaveImportExtendedPreviewTests (SVG-415), through the model over the bed

    /** The bed's save with something in every SVG-415 category, against a farm that knows their keys. iOS `extend()`. */
    private fun extend() {
        bed.mapping =
            bed.mapping.copy(
                craftingRecipes = mapOf("Chest" to "(BC)130", "Scarecrow" to "(BC)8"),
                shipping = mapOf("(O)24" to "parsnip"),
                secretNotes = mapOf(1 to "note-1", 7 to "note-7"),
                monsterGoals = mapOf("green-slime" to listOf("slimes"), "bat" to listOf("bats")),
                masteries = mapOf(0 to "farming", 2 to "foraging"),
            )
        bed.farm =
            bed.farm.copy(
                crafting =
                    CategoryState(
                        known =
                            mapOf(
                                "learned|(BC)130" to "Learned: Chest",
                                "crafted|(BC)130" to "Crafted: Chest",
                                "learned|(BC)8" to "Learned: Scarecrow",
                                "crafted|(BC)8" to "Crafted: Scarecrow",
                            ),
                    ),
                shipped = CategoryState(known = mapOf("parsnip" to "Parsnip")),
                secretNotes = CategoryState(known = mapOf("note-1" to "Secret Note #1", "note-7" to "Secret Note #7")),
                monsters = KillsState(known = mapOf("slimes" to "Slimes", "bats" to "Bats")),
                mastery =
                    CategoryState(
                        known = mapOf("farming" to "Farming Mastery", "foraging" to "Foraging Mastery"),
                        done = setOf("foraging"),
                    ),
            )
        bed.snapshot =
            bed.snapshot.copy(
                craftingKnown = mapOf("Chest" to 4, "Scarecrow" to 0),
                shipped = mapOf("(O)24" to 15, "(O)388" to 200),
                secretNotesSeen = setOf(1, 7),
                monsterKills = mapOf("Green Slime" to 42, "Bat" to 1),
                masteryExp = 15000,
                masteryClaimed = setOf(0),
                goldenWalnutsFound = 12,
                achievements = setOf(0, 5),
            )
    }

    /** One toggle row per applied category, named by its counts, and the names it would change. */
    @Test
    fun testTheFiveAppliedCategoriesEachHaveARow() =
        bed.onMain {
            extend()
            val preview = previewing().preview!!
            val rows = preview.categories.associateBy { it.id }
            assertEquals("Crafting: +2 learned, +1 crafted", rows[ImportCategory.CRAFTING]?.title)
            assertEquals(listOf("Crafted: Chest", "Learned: Chest", "Learned: Scarecrow"), rows[ImportCategory.CRAFTING]?.added)
            assertEquals("Shipped: +1 shipped", rows[ImportCategory.SHIPPED]?.title)
            assertEquals(listOf("Parsnip"), rows[ImportCategory.SHIPPED]?.added)
            assertEquals("Secret notes: +2 found", rows[ImportCategory.SECRET_NOTES]?.title)
            assertEquals(listOf("Secret Note #1", "Secret Note #7"), rows[ImportCategory.SECRET_NOTES]?.added)
            assertEquals("Monster goals: 2 goals' kills changed", rows[ImportCategory.MONSTERS]?.title)
            assertEquals(listOf("Bats: 1 kill", "Slimes: 42 kills"), rows[ImportCategory.MONSTERS]?.added)
            assertEquals("Mastery: +1 claimed, 1 removed", rows[ImportCategory.MASTERY]?.title)
            assertEquals(listOf("Farming Mastery"), rows[ImportCategory.MASTERY]?.added)
            assertEquals(listOf("Foraging Mastery"), rows[ImportCategory.MASTERY]?.removed)
            assertEquals(
                "the 6 core rows this save changes (not the Community Center) + the 5 new",
                11,
                preview.categories.size,
            )
        }

    /**
     * Gate G1: walnuts and achievements are informational rows in G1's words; they are not categories, so no toggle
     * exists for them and an apply never carries them.
     */
    @Test
    fun testWalnutsAndAchievementsAreInformationalRowsOnly() =
        bed.onMain {
            extend()
            val model = previewing()
            val preview = model.preview!!
            assertEquals(
                listOf("Golden walnuts found: 12 — not tracked per location yet", "Achievements: 2 — not mapped yet"),
                preview.information.map { it.text },
            )
            assertEquals(listOf("walnuts", "achievements"), preview.information.map { it.id })
            assertFalse(preview.categories.any { it.title.contains("walnut") || it.title.contains("Achievement") })
            model.applyToCurrentFarm()!!.join()
            val apply = bed.applied.first()
            assertEquals(ImportCategory.entries.toSet(), apply.categories)
            assertEquals(
                "carried for display only: the applier has no case for them",
                listOf(ImportInformation.Walnuts(found = 12), ImportInformation.Achievements(count = 2)),
                apply.diff.information,
            )
            val lines = (model.phase as SaveImportPhase.Applied).lines
            assertFalse(lines.toString(), lines.any { it.contains("walnut") || it.contains("Achievement") })
        }

    /** A save the farm already matches, but with walnuts and achievements, is still "Already up to date". */
    @Test
    fun testInformationalRowsDoNotMakeASaveChangeAnything() =
        bed.onMain {
            bed.snapshot = bed.snapshot.copy(goldenWalnutsFound = 30, achievements = setOf(1))
            bed.makeFarmMatchSave()
            val model = previewing()
            assertEquals(SaveImportPhase.UpToDate, model.phase)
            assertEquals(2, model.preview!!.information.size)
        }

    /** Gate G2: a remixed bundle reads "Remixed bundles aren't imported yet: <name>" in the not-tracked list, as it is. */
    @Test
    fun testRemixedBundlesReadAsNotImportedYet() =
        bed.onMain {
            val rareCrops = checkNotNull(SaveBundleDefinition.parse("Pantry/5", "Rare Crops/O 347 1/417 1 0 433 1 0/0//5"))
            bed.snapshot = bed.snapshot.copy(bundles = mapOf(5 to rareCrops), bundleProgress = mapOf(5 to listOf(true, false)))
            val preview = previewing().preview!!
            assertTrue(
                preview.notTracked.toString(),
                preview.notTracked.contains("Remixed bundles aren't imported yet: Rare Crops"),
            )
            assertEquals(
                "Remixed bundles aren't imported yet: Pantry/9",
                SaveImportPreview.displayName(unmapped = "Remixed bundles aren't imported yet: Pantry/9", itemName = { "Wrong" }),
            )
        }

    /** The new sections' missing-section warnings name them in words. */
    @Test
    fun testMissingNewSectionsAreNamed() =
        bed.onMain {
            bed.snapshot =
                bed.snapshot.copy(
                    warnings =
                        listOf(
                            SaveParseWarning.MissingSection("craftingRecipes"),
                            SaveParseWarning.MissingSection("specificMonstersKilled"),
                        ),
                )
            assertEquals(
                listOf(
                    "Crafting recipes isn't in this save, so the app leaves it as it is.",
                    "Monster kills isn't in this save, so the app leaves it as it is.",
                ),
                previewing().preview!!.warnings,
            )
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
