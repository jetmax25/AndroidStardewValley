package com.pickledgames.stardewvalleyguide.ui.saveimport

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.saveimport.FarmImportDiff
import com.pickledgames.stardewvalleyguide.saveimport.FarmhandImport
import com.pickledgames.stardewvalleyguide.saveimport.ImportCategory
import com.pickledgames.stardewvalleyguide.saveimport.KnownCoopPlayers
import com.pickledgames.stardewvalleyguide.saveimport.SaveFarmhand
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportPreview
import com.pickledgames.stardewvalleyguide.saveimport.SaveFixtures
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportFarmState
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportHelp
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportItem
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportMappingBuilder
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportPhase
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportTestBed
import com.pickledgames.stardewvalleyguide.saveimport.SaveParseError
import com.pickledgames.stardewvalleyguide.saveimport.SaveSnapshot
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-486: the Import from Save screen as drawn. Ports iOS `SaveImportScreenTests` by name (the preview, the
 * informational rows, the intro, the reading / up-to-date / unsupported states, the help sheet) over ASV-491's test
 * bed, and `SaveImportWiringTests.testDoneAndCancelLeaveTheScreen` through the shell. The pickers are faked at the
 * activity-result registry; the picked documents come from a fake documents provider serving the `pc16` fixtures, read
 * through the app's [ContentResolverSaveImportDocuments], so a pick reaches the real reader.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class SaveImportScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("save-import-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val bed = SaveImportTestBed()
    private val registry = FakeRegistry()

    @Before
    fun registerTheDocumentsProvider() {
        Robolectric.setupContentProvider(SaveDocuments::class.java, SaveDocuments.AUTHORITY)
    }

    @After
    fun closeBed() = bed.close()

    // iOS SaveImportScreenTests

    @Test
    fun testTheRenderedPreviewComposesEveryPartAndItsControlsAct() {
        val model = previewing()
        model.toggleExpanded(ImportCategory.MUSEUM)
        compose.waitForIdle()

        val header = compose.onNodeWithTag(SaveImportTags.HEADER).fetchSemanticsNode()
        val facts = header.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString(" | ") { it.text }
        for (fact in listOf("Farmer: Mira", "Farm: Willow", "Date: Summer 17, Year 3", "Farm type: Wilderness", "Game version: 1.6.15")) {
            assertTrue("$fact: $facts", facts.contains(fact))
        }
        val museum = compose.onNodeWithTag(SaveImportTags.category(ImportCategory.MUSEUM))
        museum.assert(hasText("Museum: +1 donated, 1 removed")).assertHeightIsAtLeast(44.dp).assertIsOn()
        assertEquals("not one stop", 1, compose.onAllNodes(hasText("Museum:", substring = true)).fetchSemanticsNodes().size)
        for (title in listOf(
            "Date: Spring 1, Year 1 → Summer 17, Year 3", "Farm type: Standard → Wilderness", "Fish: +1 caught",
            "Cooking: +1 cooked", "Friendship: 1 villager's hearts changed",
        )) {
            assertEquals("no toggle $title", 1, compose.onAllNodes(hasText(title) and isToggle).fetchSemanticsNodes().size)
        }
        assertExists(hasText("Emerald"))
        assertExists(hasText("Removed: Chipped Amphora"))
        compose.onNodeWithTag(SaveImportTags.expand(ImportCategory.MUSEUM))
            .assert(hasText("Hide changes (Museum)")).assertHeightIsAtLeast(44.dp)
        val showFish = compose.onNodeWithTag(SaveImportTags.expand(ImportCategory.FISH))
        showFish.assert(hasText("Show 1 change (Fish)")).assertHeightIsAtLeast(44.dp)

        museum.performScrollTo().performClick()
        assertFalse("the toggle did not turn the category off", model.isOn(ImportCategory.MUSEUM))
        showFish.performScrollTo().performClick()
        assertTrue("the show button did not show the names", model.isExpanded(ImportCategory.FISH))
        for (tag in listOf(SaveImportTags.APPLY, SaveImportTags.CREATE, SaveImportTags.CANCEL)) {
            compose.onNodeWithTag(tag).assertHeightIsAtLeast(44.dp)
        }
        compose.onNodeWithTag(SaveImportTags.APPLY).assert(hasText("Apply to “Elm Farm”"))
        compose.onNodeWithTag(SaveImportTags.CANCEL).performScrollTo().performClick()
        assertEquals("Cancel did not leave", 1, bed.finished)
        compose.onNodeWithTag(SaveImportTags.APPLY).performScrollTo().performClick()
        until { bed.applied.size == 1 }
        assertFalse(ImportCategory.MUSEUM in bed.applied[0].categories)
    }

    /** iOS gate G1: the walnut and achievement rows are one text stop each, with no toggle and no action. */
    @Test
    fun testTheRenderedInformationalRowsAreTextWithoutAToggle() {
        bed.snapshot = bed.snapshot.copy(goldenWalnutsFound = 12, achievements = setOf(0, 5))
        val model = previewing()
        for (text in listOf("Golden walnuts found: 12 — not tracked per location yet", "Achievements: 2 — not mapped yet")) {
            val rows = compose.onAllNodes(hasText(text)).fetchSemanticsNodes()
            assertEquals("no $text", 1, rows.size)
            val row = rows.single().config
            assertFalse("$text is a toggle", SemanticsProperties.ToggleableState in row)
            assertFalse("$text is a button", androidx.compose.ui.semantics.SemanticsActions.OnClick in row)
        }
        assertTrue(ImportCategory.entries.all(model::isOn))
    }

    /** The intro offers both pick buttons and the help; each pick opens its own picker, the help opens the sheet. */
    @Test
    fun testTheRenderedIntroOffersTheFolderAndTheHelp() {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showScreen { SaveImportScreen(model, farmName = "Elm Farm") }
        compose.onNodeWithTag(SaveImportTags.INTRO).assert(hasText(SaveImportModel.INTRO_TEXT))
        val choose = compose.onNodeWithTag(SaveImportTags.CHOOSE).assert(hasText("Choose Save Folder"))
        choose.assertHeightIsAtLeast(44.dp)
        compose.onNodeWithTag(SaveImportTags.CHOOSE_FILES).assert(hasText("Choose Files")).assertHeightIsAtLeast(44.dp)
        compose.onNodeWithTag(SaveImportTags.HELP_BUTTON).assert(hasText("Where are my saves?"))

        registry.answer = dismissed
        choose.performClick()
        until { registry.launched.size == 1 }
        assertTrue(registry.launched[0] is ActivityResultContracts.OpenDocumentTree)
        compose.onNodeWithTag(SaveImportTags.CHOOSE_FILES).performClick()
        until { registry.launched.size == 2 }
        val files = registry.launched[1]
        assertTrue(files is ActivityResultContracts.OpenMultipleDocuments)
        assertEquals("every type: the farm file has no extension", listOf("*/*"), registry.inputs[1].toList())
        compose.waitForIdle()
        assertEquals("a dismissed picker changes nothing", SaveImportPhase.Intro, model.state.value.phase)

        compose.onNodeWithTag(SaveImportTags.HELP_BUTTON).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(SaveImportTags.HELP)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(SaveImportTags.HELP_DONE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(SaveImportTags.HELP)).fetchSemanticsNodes().isEmpty() }
    }

    /**
     * ASV-487 (iOS `players`, `SaveImportViews.swift:106-133`): a co-op save's Players card, after the facts and before
     * the categories: the host and an up-to-date player are text with no switch, a farmhand that writes is one switch
     * (on by default) whose tap turns the player off and back on; Apply then hands only the players left on to the
     * write. A single-player save shows no Players card.
     */
    @Test
    fun theRenderedPlayersCardHasOneSwitchPerFarmhandThatWrites() {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showContent(model)
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        until { model.state.value.phase == SaveImportPhase.Preview }
        assertFalse("a single-player save has a Players card", exists(hasTestTag(SaveImportTags.PLAYERS)))

        fun farmhand(name: String, id: String, fish: Map<String, Int> = emptyMap()) =
            SaveFarmhand(name, id, SaveSnapshot(header = SaveImportTestBed.header().copy(farmerName = name, uniqueMultiplayerId = id), fishCaught = fish))
        bed.snapshot = bed.snapshot.copy(farmhands = listOf(farmhand("Ben", "111"), farmhand("Ana", "222", mapOf("(O)145" to 1))))
        bed.known = KnownCoopPlayers(players = mapOf("111" to KnownCoopPlayers.Player("Ben", SaveImportTestBed.emptyFarm())))
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.PLAYERS)) }

        tag(SaveImportTags.PLAYERS).assert(androidx.compose.ui.test.hasAnyDescendant(hasText(SaveImportPreview.PLAYERS_TITLE)))
        for ((id, title) in listOf(SaveImportPreview.HOST_ID to "Mira: host", "111" to "Ben: already up to date")) {
            val row = tag(SaveImportTags.player(id)).assert(hasText(title)).assertHeightIsAtLeast(44.dp).fetchSemanticsNode()
            assertFalse("$title is a switch", SemanticsProperties.ToggleableState in row.config)
        }
        val ana = tag(SaveImportTags.player("222")).assert(hasText("Ana: new player, 1 change")).assert(isToggle)
        ana.assertHeightIsAtLeast(44.dp).assertIsOn()
        val top = { t: String -> tag(t).fetchSemanticsNode().boundsInRoot.top }
        assertTrue("the Players card is after the facts", top(SaveImportTags.PLAYERS) > top(SaveImportTags.HEADER))
        assertTrue(
            "the Players card is before the categories",
            top(SaveImportTags.PLAYERS) < top(SaveImportTags.category(ImportCategory.FISH)),
        )

        ana.performScrollTo().performClick()
        assertFalse("the switch did not turn Ana off", model.isPlayerOn("222"))
        ana.performScrollTo().performClick()
        assertTrue("the switch did not turn Ana back on", model.isPlayerOn("222"))
        ana.performScrollTo().performClick()
        tag(SaveImportTags.APPLY).performScrollTo().performClick()
        until { bed.applied.size == 1 }
        assertEquals("Ana was turned off", emptyList<FarmhandImport>(), bed.applied.single().farmhands)
    }

    @Test
    fun testTheRenderedReadingUpToDateAndUnsupportedStates() {
        bed.makeFarmMatchSave()
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showContent(model)
        val hold = bed.reader.holdNext()
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.READING)) }
        compose.onNodeWithTag(SaveImportTags.READING).assert(hasText("Reading your save…"))
        assertFalse("a second pick is offered while reading", exists(hasTestTag(SaveImportTags.CHOOSE)))
        hold.countDown()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.UP_TO_DATE)) }
        compose.onNodeWithTag(SaveImportTags.UP_TO_DATE).assert(hasText("Already up to date"))
        assertFalse("nothing to apply", exists(hasText("Apply to", substring = true)))

        bed.readError = SaveParseError.UnsupportedVersion("1.4.5")
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.MESSAGE)) }
        compose.onNodeWithTag(SaveImportTags.MESSAGE).assert(hasText("Unsupported game version"))
    }

    @Test
    fun testTheHelpSheetDrawsEveryPlatformAndTheConsoleLine() {
        showScreen { SaveImportHelpContent(onDone = {}) }
        for (location in SaveImportHelp.locations) {
            assertExists(hasText(location.platform) and hasText(location.path))
        }
        assertExists(hasText(SaveImportHelp.INTRO))
        compose.onNodeWithTag(SaveImportTags.HELP_CONSOLES).assert(hasText(SaveImportHelp.CONSOLES))
    }

    // iOS SaveImportWiringTests

    /** Cancel (preview) and Done (after a new farm) pop the screen; the hub row pushes `tab/Farm/saveImport`. */
    @Test
    fun testDoneAndCancelLeaveTheScreen() {
        val first = blocking { store.ensureFirstFarm(); store.currentFarm().first()!!.id }
        val nav = showShell()
        openImportFromTheHub(nav)
        pickFolder()
        tag(SaveImportTags.CANCEL).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { route(nav) == ShellTab.Farm.rootRoute }

        openImportFromTheHub(nav)
        pickFolder()
        tag(SaveImportTags.CREATE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        tag(SaveImportTags.APPLIED).assert(hasText("Created “Willow”"))
        val created = blocking { store.currentFarm().first()!! }
        assertNotEquals("the new farm is current", first, created.id)
        assertEquals("Willow", created.name)
        assertEquals("the screen stays on the Farm tab", "tab/Farm/saveImport", route(nav))
        tag(SaveImportTags.DONE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { route(nav) == ShellTab.Farm.rootRoute }
    }

    // ASV-543

    /**
     * BACKLOG 14.2.1: the screen stays composed and tappable through its exit fade; a second tap on Cancel, or on Done
     * after "Created “Willow”", about 200 ms after the first does not pop a second time, past the Farm hub (whose Back
     * would switch to Today).
     */
    @Test
    fun aDoubleTapOnCancelOrDone_popsOnce() {
        blocking { store.ensureFirstFarm() }
        val nav = showShell()
        openImportFromTheHub(nav)
        pickFolder()
        doubleTap(SaveImportTags.CANCEL)
        assertOnTheFarmHub(nav, SaveImportTags.CANCEL)

        openImportFromTheHub(nav)
        pickFolder()
        tag(SaveImportTags.CREATE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        tag(SaveImportTags.APPLIED).assert(hasText("Created “Willow”"))
        doubleTap(SaveImportTags.DONE)
        assertOnTheFarmHub(nav, SaveImportTags.DONE)
    }

    /** Two clicks on [buttonTag], the second 200 ms into the exit fade (the clock held between them). */
    private fun doubleTap(buttonTag: String) {
        tag(buttonTag).performScrollTo()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tag(buttonTag).performClick()
        compose.mainClock.advanceTimeBy(200)
        // Still composed while it fades out: the same button takes the second tap.
        tag(buttonTag).performClick()
        compose.mainClock.autoAdvance = true
    }

    /** After [buttonTag]'s double tap: the screen gone, one pop, the Farm tab showing its hub. */
    private fun assertOnTheFarmHub(nav: NavHostController, buttonTag: String) {
        compose.waitUntil(TIMEOUT) {
            !exists(hasTestTag(buttonTag)) && route(nav) == ShellTab.Farm.rootRoute &&
                exists(hasTestTag(hubTestTag(ShellTab.Farm)))
        }
        compose.waitForIdle()
        assertEquals("$buttonTag popped once", ShellTab.Farm.rootRoute, route(nav))
        assertTrue("$buttonTag: the Farm hub shows", exists(hasTestTag(hubTestTag(ShellTab.Farm))))
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).assertIsSelected()
    }

    // ASV-486

    /**
     * A faked folder pick (a tree holding `pc16` and `SaveGameInfo`) and a faked files pick (`pc16.farm.xml` and
     * `SaveGameInfo`) reach the same preview of the same save; two farm files picked as files are "Not a save".
     */
    @Test
    fun bothPicksReachTheReader() {
        blocking { store.ensureFirstFarm() }
        var round by mutableIntStateOf(0)
        lateinit var model: SaveImportModel
        showScreen {
            key(round) {
                model = remember { SaveImportModel(saveImportDependencies(store, guideData) {}, room.scope(Dispatchers.Main)) }
                SaveImportScreen(model, farmName = "Unnamed Farm")
            }
        }
        pickFolder()
        val fromFolder = model.read!!.snapshot
        assertEquals(SaveFixtures.pcHeader, fromFolder.header)

        round = 1
        compose.waitForIdle()
        pickFiles(SaveDocuments.file("pc16.farm.xml"), SaveDocuments.file("SaveGameInfo"))
        assertEquals("both picks read the same save", fromFolder, model.read!!.snapshot)
        assertEquals(registry.launched.map { it::class }, listOf(ActivityResultContracts.OpenDocumentTree::class, ActivityResultContracts.OpenMultipleDocuments::class))

        round = 2
        compose.waitForIdle()
        registry.answer = { listOf(SaveDocuments.file("pc16.farm.xml"), SaveDocuments.file("other.farm.xml")) }
        tag(SaveImportTags.CHOOSE_FILES).performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.MESSAGE)) }
        tag(SaveImportTags.MESSAGE).assert(hasText("Not a save"))
    }

    /** Each phase draws exactly its own buttons (iOS `SaveImportViews.swift:51-74`). */
    @Test
    fun theButtonsFollowThePhase() {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showContent(model)
        assertButtons("intro", SaveImportTags.CHOOSE, SaveImportTags.CHOOSE_FILES, SaveImportTags.HELP_BUTTON)
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLY)) }
        assertButtons("preview", SaveImportTags.APPLY, SaveImportTags.CREATE, SaveImportTags.CANCEL)
        tag(SaveImportTags.APPLY).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        tag(SaveImportTags.APPLIED).assert(hasText("Imported into “Elm Farm”"))
        assertButtons("applied", SaveImportTags.DONE, SaveImportTags.CHOOSE, SaveImportTags.CHOOSE_FILES, SaveImportTags.HELP_BUTTON)
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.UP_TO_DATE)) }
        assertButtons(
            "up to date", SaveImportTags.CREATE, SaveImportTags.DONE, SaveImportTags.CHOOSE, SaveImportTags.CHOOSE_FILES,
            SaveImportTags.HELP_BUTTON,
        )
        bed.readError = SaveParseError.NotASaveFolder
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.MESSAGE)) }
        assertButtons("failed", SaveImportTags.CHOOSE, SaveImportTags.CHOOSE_FILES, SaveImportTags.HELP_BUTTON)
        model.handlePicked(Result.failure(IllegalStateException("picker")))
        compose.waitUntil(TIMEOUT) { exists(hasText(SaveImportModel.COULDNT_OPEN_TITLE)) }
    }

    /** While an apply or a new farm is written, Apply, Create, Cancel, Done and both picks are disabled. */
    @Test
    fun theWriteButtonsAreDisabledWhileWriting() {
        val gate = CompletableDeferred<Unit>()
        bed.writeGate = gate
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showContent(model)
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLY)) }
        tag(SaveImportTags.APPLY).performScrollTo().performClick()
        until { bed.writesStarted.value == 1 }
        for (button in listOf(SaveImportTags.APPLY, SaveImportTags.CREATE, SaveImportTags.CANCEL)) {
            tag(button).assertIsNotEnabled()
        }
        gate.complete(Unit)
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        tag(SaveImportTags.DONE).assertIsEnabled()

        // Up to date: Create held, then Done and both picks are disabled.
        val second = CompletableDeferred<Unit>()
        bed.writeGate = second
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.UP_TO_DATE)) }
        tag(SaveImportTags.CREATE).performScrollTo().performClick()
        until { bed.writesStarted.value == 2 }
        for (button in listOf(SaveImportTags.CREATE, SaveImportTags.DONE, SaveImportTags.CHOOSE, SaveImportTags.CHOOSE_FILES)) {
            tag(button).assertIsNotEnabled()
        }
        tag(SaveImportTags.HELP_BUTTON).assertIsEnabled()
        second.complete(Unit)
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        tag(SaveImportTags.CHOOSE).assertIsEnabled()
    }

    /** A double tap on a pick button opens one picker: the second request waits for the first picker's result. */
    @Test
    fun aDoubleTapOpensOnePicker() {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showScreen { SaveImportScreen(model, farmName = "Elm Farm") }
        registry.answer = null // the picker stays up
        tag(SaveImportTags.CHOOSE).performClick()
        tag(SaveImportTags.CHOOSE).performClick()
        tag(SaveImportTags.CHOOSE_FILES).performClick()
        compose.waitForIdle()
        assertEquals("one picker", 1, registry.launched.size)
        // Its result (dismissed) frees the next pick.
        compose.runOnUiThread { registry.answerPending(null) }
        compose.waitForIdle()
        registry.answer = dismissed
        tag(SaveImportTags.CHOOSE).performClick()
        until { registry.launched.size == 2 }
    }

    /** A picked folder is listed off the main thread, and the screen reads "Reading your save…" meanwhile. */
    @Test
    fun aPickedFolderIsListedOffTheMainThread() {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        val listed = CountDownLatch(1)
        val release = CountDownLatch(1)
        var listedOn: Thread? = null
        val documents = object : SaveImportDocuments {
            override fun folder(tree: Uri): SaveImportItem.Folder {
                listedOn = Thread.currentThread()
                listed.countDown()
                check(release.await(TIMEOUT, TimeUnit.MILLISECONDS))
                return SaveImportItem.Folder("Mira_1", emptyList())
            }

            override fun files(uris: List<Uri>): List<SaveImportItem> = error("not picked")
        }
        showScreen {
            SaveImportScreen(model, farmName = "Elm Farm", pickers = rememberSaveImportPickers(model::handlePicked, documents))
        }
        registry.answer = { SaveDocuments.tree }
        tag(SaveImportTags.CHOOSE).performClick()
        until { listed.count == 0L }
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.READING)) }
        assertFalse(exists(hasTestTag(SaveImportTags.CHOOSE)))
        assertNotEquals("listed on the main thread", Looper.getMainLooper().thread, listedOn)
        release.countDown()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLY)) }
        assertEquals(listOf(listOf<SaveImportItem>(SaveImportItem.Folder("Mira_1", emptyList()))), bed.reads)
    }

    /**
     * The farm-id trap (ASV-492's note): after "Create New Farm from Save" made the new farm current, a Choose → Apply
     * on the same screen reads and writes the **new** farm (iOS reads `currentFarm` on every call); the farm that was
     * current is never written.
     */
    @Test
    fun anApplyAfterACreateWritesTheNewCurrentFarm() {
        val first = blocking { store.ensureFirstFarm(); store.currentFarm().first()!!.id }
        val farmState = SaveImportFarmState(store, guideData)
        val before = blocking { farmState.currentState(first) }
        val nav = showShell()
        openImportFromTheHub(nav)
        pickFolder()
        // Create the farm without its fish, so the next read of the same save has fish to apply.
        tag(SaveImportTags.category(ImportCategory.FISH)).performScrollTo().performClick()
        tag(SaveImportTags.CREATE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        val created = blocking { store.currentFarm().first()!!.id }
        assertNotEquals(first, created)

        pickFolder()
        tag(SaveImportTags.APPLY).assert(hasText("Apply to “Willow Farm”"))
        assertTrue(exists(hasTestTag(SaveImportTags.category(ImportCategory.FISH))))
        tag(SaveImportTags.APPLY).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        tag(SaveImportTags.APPLIED).assert(hasText("Imported into “Willow Farm”", substring = true))
        val snapshot = SaveFixtures.snapshot("pc16.farm")
        val mapping = blocking { SaveImportMappingBuilder.mapping(guideData) }
        val now = blocking { farmState.currentState(created) }!!
        assertTrue("the new farm got the fish", FarmImportDiff.make(now, snapshot, mapping)[ImportCategory.FISH].isEmpty)
        assertEquals("the old farm was not written", before, blocking { farmState.currentState(first) })
    }

    /**
     * A tab switch (Farm → Explore → Farm) keeps the preview (the model lives in the screen's entry, A13 / A18), and an
     * apply started before the switch ends in its "Imported into …" summary on the screen shown after it.
     */
    @Test
    fun aTabSwitchKeepsThePreviewAndAWriteInFlightEndsInItsSummary() {
        blocking { store.ensureFirstFarm() }
        val nav = showShell()
        openImportFromTheHub(nav)
        pickFolder()
        switchTabAndBack(nav)
        tag(SaveImportTags.APPLY).assert(hasText("Apply to “Unnamed Farm”"))

        // Hold Room's one thread, so the apply starts and cannot finish before the switch.
        val roomHeld = CountDownLatch(1)
        room.io.dispatch(EmptyCoroutineContext, Runnable { roomHeld.await(TIMEOUT, TimeUnit.MILLISECONDS) })
        try {
            tag(SaveImportTags.APPLY).performScrollTo().performClick()
            compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.CANCEL) and isNotEnabledNode) }
            switchTabAndBack(nav)
        } finally {
            roomHeld.countDown()
        }
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLIED)) }
        tag(SaveImportTags.APPLIED).assert(hasText("Imported into “Unnamed Farm”", substring = true))
    }

    /**
     * The holder's pop is cleared when the screen leaves composition: after Import → Explore, a stale `onFinished`
     * (the hidden holder still holds it) leaves the route on Explore's root.
     */
    @Test
    fun aHiddenScreensPopIsClearedOnATabSwitch() {
        blocking { store.ensureFirstFarm() }
        val nav = showShell()
        openImportFromTheHub(nav)
        val holder = compose.runOnIdle {
            ViewModelProvider.create(nav.currentBackStackEntry!!)[SaveImportModelHolder.KEY, SaveImportModelHolder::class]
        }
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.waitUntil(TIMEOUT) { route(nav) == ShellTab.Explore.rootRoute }
        compose.runOnUiThread { holder.onFinished() }
        compose.waitForIdle()
        assertEquals("a stale pop moved another tab", ShellTab.Explore.rootRoute, route(nav))
    }

    /** A picked folder that can't be listed shows "Couldn't open that", and the next Choose still opens a picker. */
    @Test
    fun aListingFailureShowsCouldntOpenThatAndChooseStillWorks() {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        val documents = object : SaveImportDocuments {
            override fun folder(tree: Uri): SaveImportItem.Folder = throw SecurityException("permission revoked")
            override fun files(uris: List<Uri>): List<SaveImportItem> = throw SecurityException("permission revoked")
        }
        showScreen {
            SaveImportScreen(model, farmName = "Elm Farm", pickers = rememberSaveImportPickers(model::handlePicked, documents))
        }
        registry.answer = { SaveDocuments.tree }
        tag(SaveImportTags.CHOOSE).performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.MESSAGE)) }
        tag(SaveImportTags.MESSAGE).assert(hasText(SaveImportModel.COULDNT_OPEN_TITLE))
        assertTrue("nothing was read", bed.reads.isEmpty())
        registry.answer = dismissed
        tag(SaveImportTags.CHOOSE).performClick()
        until { registry.launched.size == 2 }
    }

    /** A picker that fails to launch shows "Couldn't open that" and leaves both pick buttons working. */
    @Test
    fun aFailedLaunchFreesThePickButtons() {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showScreen { SaveImportScreen(model, farmName = "Elm Farm") }
        registry.failLaunch = IllegalStateException("no documents app")
        tag(SaveImportTags.CHOOSE).performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.MESSAGE)) }
        tag(SaveImportTags.MESSAGE).assert(hasText(SaveImportModel.COULDNT_OPEN_TITLE))
        registry.failLaunch = null
        registry.answer = dismissed
        tag(SaveImportTags.CHOOSE_FILES).performClick()
        until { registry.launched.size == 1 }
        tag(SaveImportTags.CHOOSE).performClick()
        until { registry.launched.size == 2 }
    }

    /** The app's model reads behind the process-wide bound ([SaveImportModel.READ_LIMIT], ASV-498). */
    @Test
    fun theAppModelReadsBehindTheProcessWideReadLimit() {
        blocking { store.ensureFirstFarm() }
        showScreen {
            SaveImportScreen(rememberSaveImportModel(store, guideData) {}, farmName = "Unnamed Farm")
        }
        val held = CountDownLatch(1)
        SaveDocuments.gate = held
        try {
            registry.answer = { SaveDocuments.tree }
            tag(SaveImportTags.CHOOSE).performClick()
            until { SaveImportModel.READ_LIMIT.running.value == 1 }
        } finally {
            held.countDown()
            SaveDocuments.gate = null
        }
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLY)) }
        assertEquals(0, SaveImportModel.READ_LIMIT.running.value)
    }

    // Helpers

    private val isNotEnabledNode = SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled)

    private fun switchTabAndBack(nav: NavHostController) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.waitUntil(TIMEOUT) { route(nav) == ShellTab.Explore.rootRoute }
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.waitUntil(TIMEOUT) { route(nav) == "tab/Farm/saveImport" }
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.CONTENT)) }
    }


    /** A dismissed picker: no folder, or no files. */
    private val dismissed: (ActivityResultContract<*, *>) -> Any? =
        { contract -> if (contract is ActivityResultContracts.OpenMultipleDocuments) emptyList<Uri>() else null }

    private val isToggle = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)

    private fun previewing(): SaveImportModel {
        val model = bed.model(scope = room.scope(Dispatchers.Main))
        showContent(model)
        model.handlePicked(Result.success(SaveImportTestBed.folder))
        until { model.state.value.phase == SaveImportPhase.Preview }
        return model
    }

    private fun showScreen(content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry.owner) {
                StardewTheme(darkTheme = false, language = "en") { content() }
            }
        }
        compose.waitForIdle()
    }

    private fun showContent(model: SaveImportModel) = showScreen {
        SaveImportContent(model, onChoose = {}, onHelp = {}, modifier = Modifier.verticalScroll(rememberScrollState()))
    }

    private fun showShell(): NavHostController {
        lateinit var nav: NavHostController
        val environment = buildTestShellEnvironment(
            guideData, store, composer, MutableStateFlow(null), null, MutableStateFlow(ProgressScope.HOST),
        )
        compose.setContent {
            nav = rememberNavController()
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides registry.owner,
                LocalShellEnvironment provides environment,
            ) {
                StardewTheme(darkTheme = false, language = "en") { StardewShell(farmName = null, navController = nav) }
            }
        }
        compose.waitForIdle()
        return nav
    }

    private fun openImportFromTheHub(nav: NavHostController) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.onNode(
            hasContentDescription("Import from Save") and hasClickAction() and
                androidx.compose.ui.test.hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { route(nav) == "tab/Farm/saveImport" }
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.CHOOSE)) }
    }

    private fun route(nav: NavHostController): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** Picks the `pc16` save folder through the folder picker and waits for its preview. */
    private fun pickFolder() {
        registry.answer = { SaveDocuments.tree }
        tag(SaveImportTags.CHOOSE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLY)) }
    }

    private fun pickFiles(vararg uris: Uri) {
        registry.answer = { uris.toList() }
        tag(SaveImportTags.CHOOSE_FILES).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(SaveImportTags.APPLY)) }
    }

    private fun tag(tag: String) = compose.onNodeWithTag(tag)

    /** Waits for [condition], idling the main looper between checks (a condition that reads no node idles nothing). */
    private fun until(condition: () -> Boolean) = compose.waitUntil(TIMEOUT) { compose.runOnIdle { condition() } }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun assertExists(matcher: SemanticsMatcher) =
        assertTrue("no ${matcher.description}", exists(matcher))

    private fun assertButtons(phase: String, vararg tags: String) {
        val all = listOf(
            SaveImportTags.APPLY, SaveImportTags.CREATE, SaveImportTags.CANCEL, SaveImportTags.DONE, SaveImportTags.CHOOSE,
            SaveImportTags.CHOOSE_FILES, SaveImportTags.HELP_BUTTON,
        )
        val shown = all.filter { exists(hasTestTag(it)) }
        assertEquals(phase, tags.toList().sorted(), shown.sorted())
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    /**
     * The system pickers, faked: each launch is recorded; [answer] (when set) is posted back as the picker's result,
     * else the picker stays up until [answerPending].
     */
    private class FakeRegistry : ActivityResultRegistry() {
        val launched = mutableListOf<ActivityResultContract<*, *>>()
        val inputs = mutableListOf<Array<String>>()
        var answer: ((ActivityResultContract<*, *>) -> Any?)? = null

        /** Thrown by the next launches (no picker comes up) while set. */
        var failLaunch: Exception? = null
        private var pending: Int? = null

        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry get() = this@FakeRegistry
        }

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            failLaunch?.let { throw it }
            launched += contract
            @Suppress("UNCHECKED_CAST")
            inputs += (input as? Array<String>) ?: emptyArray()
            val reply = answer
            if (reply == null) {
                pending = requestCode
            } else {
                val result = reply(contract)
                Handler(Looper.getMainLooper()).post { dispatchResult(requestCode, result) }
            }
        }

        fun answerPending(result: Any?) {
            dispatchResult(checkNotNull(pending), result)
            pending = null
        }
    }

    companion object {
        const val TIMEOUT = 20_000L
    }
}

/**
 * A documents provider serving the `pc16` fixtures: a tree `Mira_413298771/` holding the farm file (named like the
 * folder) and `SaveGameInfo`, and loose files `pc16.farm.xml`, `other.farm.xml` (the same farm text) and `SaveGameInfo`.
 * Queries answer the display name; [openFile] serves a copy under `build/tmp/` (the provider's own storage, as a real
 * provider's; the app never copies).
 */
class SaveDocuments : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val columns = projection ?: arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val cursor = MatrixCursor(columns)
        fun row(id: String) = cursor.addRow(
            columns.map { column ->
                when (column) {
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID -> id
                    DocumentsContract.Document.COLUMN_MIME_TYPE ->
                        if (id == FOLDER) DocumentsContract.Document.MIME_TYPE_DIR else "application/octet-stream"
                    else -> id.substringAfterLast('/')
                }
            }.toTypedArray(),
        )
        if (uri.lastPathSegment == "children") {
            listOf("$FOLDER/$FOLDER", "$FOLDER/SaveGameInfo").forEach(::row)
        } else {
            row(documentId(uri))
        }
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        gate?.let { check(it.await(SaveImportScreenTest.TIMEOUT, TimeUnit.MILLISECONDS)) { "a held open was never released" } }
        val name = documentId(uri).substringAfterLast('/')
        val fixture = if (name == "SaveGameInfo") "pc16.SaveGameInfo" else "pc16.farm"
        val file = File(DIRECTORY, name).apply {
            parentFile!!.mkdirs()
            writeBytes(SaveFixtures.bytes(fixture))
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun documentId(uri: Uri): String =
        if (uri.pathSegments.firstOrNull() == "file") uri.lastPathSegment!! else DocumentsContract.getDocumentId(uri)

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY = "com.pickledgames.stardewvalleyguide.test.saves"
        const val FOLDER = "Mira_413298771"

        /** When set, every open waits for it (holds a read inside its permit). */
        @Volatile var gate: CountDownLatch? = null
        private val DIRECTORY = File("build/tmp/save-import-documents")

        val tree: Uri get() = DocumentsContract.buildTreeDocumentUri(AUTHORITY, FOLDER)

        fun file(name: String): Uri = Uri.parse("content://$AUTHORITY/file/$name")
    }
}
