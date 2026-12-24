package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterStore
import com.pickledgames.stardewvalleyguide.animals.RosterEntry
import com.pickledgames.stardewvalleyguide.buildings.BuildingsProgress
import com.pickledgames.stardewvalleyguide.buildings.ClintReminder
import com.pickledgames.stardewvalleyguide.buildings.UpgradeKind
import com.pickledgames.stardewvalleyguide.buildings.UpgradePlannerModel
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.crops.fruitTrees
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsModel
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsState
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmsListModel
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.notes.NotesListModel
import com.pickledgames.stardewvalleyguide.notes.NotesStore
import com.pickledgames.stardewvalleyguide.notes.NotesText
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalChoresScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalEditorScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalEntryPageScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalPageScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalRosterScreen
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsListScreen
import com.pickledgames.stardewvalleyguide.ui.buildings.UpgradePageScreen
import com.pickledgames.stardewvalleyguide.ui.buildings.UpgradePlannerScreen
import com.pickledgames.stardewvalleyguide.ui.crops.CropPageFacts
import com.pickledgames.stardewvalleyguide.ui.crops.CropPageScreen
import com.pickledgames.stardewvalleyguide.ui.crops.CropsListMetric
import com.pickledgames.stardewvalleyguide.ui.crops.CropsScreen
import com.pickledgames.stardewvalleyguide.ui.crops.FruitTreePageScreen
import com.pickledgames.stardewvalleyguide.ui.crops.HarvestCalculatorMetric
import com.pickledgames.stardewvalleyguide.ui.crops.HarvestCalculatorScreen
import com.pickledgames.stardewvalleyguide.ui.crops.PlantingsScreen
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.CoopActions
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmEditorMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmEditorScreen
import com.pickledgames.stardewvalleyguide.ui.farm.FarmSettingsContent
import com.pickledgames.stardewvalleyguide.ui.farm.FarmSettingsMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmSettingsScreen
import com.pickledgames.stardewvalleyguide.ui.farm.FarmsMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmsScreen
import com.pickledgames.stardewvalleyguide.ui.machines.ChainCalculatorMetric
import com.pickledgames.stardewvalleyguide.ui.machines.ChainCalculatorScreen
import com.pickledgames.stardewvalleyguide.ui.machines.MachineListMetric
import com.pickledgames.stardewvalleyguide.ui.machines.MachineListScreen
import com.pickledgames.stardewvalleyguide.ui.machines.MachinePageScreen
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRootScreen
import com.pickledgames.stardewvalleyguide.ui.notes.NoteEditorScreen
import com.pickledgames.stardewvalleyguide.ui.notes.NotesListScreen
import com.pickledgames.stardewvalleyguide.ui.notes.NotesTags
import com.pickledgames.stardewvalleyguide.ui.notes.TodoEditorScreen
import com.pickledgames.stardewvalleyguide.ui.notes.TodosScreen
import com.pickledgames.stardewvalleyguide.ui.notes.rememberEditorNotesSource
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-664: the Farm tab's screens (farms, farm settings, crops, machines, animals, buildings, notes) over a real store:
 * each is swept in English, pseudo and German, and what a player saves in another language is stored as in English.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class FarmL10nTest {

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true)
    private val preferences = context.getSharedPreferences("farm-l10n-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val optionsPreferences =
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val coop by lazy { CoopPlayers(store, ActivePlayerPreference(preferences), room.scope()) }
    private var composed by mutableStateOf(true)

    private val deps = FarmDependencies(
        guideData = guideData,
        farmStore = store,
        feedback = composer,
        push = {},
        openItem = {},
        listDisplayOptions = ListDisplayOptionsStore(optionsPreferences),
        sprite = { SpriteResolver.resolve(context, it) },
    )

    /**
     * "Pelican", "Riverside", "Sam", "Bessie" and the to-do and note texts are the test's own. [more] names the
     * sweep-only allow files of words that are translated screen text elsewhere.
     */
    private fun sweepWith(vararg more: String) = L10nSweep(
        compose, "farm", "component", *more,
        seeded = listOf("Pelican", "Riverside", "Sam", "Bessie", "Water the crops", "Buy seeds", "zzz", "S", "P", "R") +
            // The note's real "Edited" date.
            NotesListModel.edited(Instant.now(), ZoneId.systemDefault(), Locale.getDefault()),
    )

    private val sweep by lazy { sweepWith() }

    /** For the screens that draw a season as iOS does, in English. */
    private val englishSeasons by lazy { sweepWith("farm-seasons") }

    /** For the Farms list and editor, whose type line and type names are English as iOS's. */
    private val englishTypeLines by lazy { sweepWith("farm-typelines", "farm-typenames") }

    /** For Farm Settings: a season and the farm type names in English. */
    private val settingsSweep by lazy { sweepWith("farm-seasons", "farm-typenames") }

    /** For the machine screens, which name the Keg. */
    private val machines by lazy { sweepWith("farm-keg") }

    /** For the harvest calculator: a season in English and the machine named Keg. */
    private val calculatorSweep by lazy { sweepWith("farm-seasons", "farm-keg") }

    @After
    fun close() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun farm(name: String = "Pelican"): Long = timed {
        val id = store.createFarm(name, FarmType.Standard)
        store.updateContext(id) { it.copy(day = 12, season = Season.SPRING, year = 1) }
        store.selectFarm(id)
        id
    }

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        if (!composed) return
        CompositionLocalProvider(
            LocalShellEnvironment provides
                ShellEnvironment(guideData, store, composer, farmName = MutableStateFlow(farmDisplayName("Pelican"))),
        ) {
            StardewTheme(darkTheme = false, language = L10n.language) { content() }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForTag(tag: String) = waitFor(hasTestTag(tag))

    /** Waits for a node showing or saying [text] (written with `tr`, so it is the pass's own word). */
    private fun waitForText(text: String) =
        waitFor(hasText(text, substring = true) or hasContentDescription(text, substring = true))

    private fun click(matcher: SemanticsMatcher) {
        waitFor(matcher)
        compose.onAllNodes(matcher).onFirst().performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun tap(matcher: SemanticsMatcher) {
        waitFor(matcher)
        compose.onAllNodes(matcher).onFirst().performClick()
        compose.waitForIdle()
    }

    private fun sortAndFilter() = tap(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true))

    /** Types a query nothing matches into the screen's search field and waits for the row that says so. */
    private fun search() {
        type("zzz")
        waitForText(StardewComponentStrings.NO_MATCHES)
    }

    private fun type(query: String) {
        waitFor(hasSetTextAction())
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(query)
        compose.waitForIdle()
    }

    // Farms

    @Test
    fun farmsListSheetAndEditor() {
        val id = farm()
        timed { store.createFarm("Riverside", FarmType.FourCorners) }
        englishTypeLines.screen(open = { waitForText("Riverside") }) { Page { FarmsScreen(deps, ShellTab.Farm) } }
        englishTypeLines.screen(open = {
            waitForText("Riverside")
            compose.onAllNodes(hasContentDescription("Riverside", substring = true) and hasClickAction())
                .onFirst().performClick()
            waitForTag(FarmsMetric.SHEET_TAG)
        }) { Page { FarmsScreen(deps, ShellTab.Farm) } }
        englishTypeLines.screen(open = { waitForTag(FarmEditorMetric.TYPE_TAG) }) {
            Page { FarmEditorScreen(deps, ShellTab.Farm, null) }
        }
        englishTypeLines.screen(open = {
            waitForTag(FarmEditorMetric.TYPE_TAG)
            tap(hasTestTag(FarmEditorMetric.TYPE_TAG))
            waitForText("Beach")
        }) { Page { FarmEditorScreen(deps, ShellTab.Farm, id) } }
    }

    @Test
    fun farmSettingsWithPacksMenusAndCoop() {
        val id = farm()
        timed {
            coop.addPlayer(id, "Sam")
            // The same name from a save import: the duplicate-name warning.
            coop.addPlayer(id, PlayerRecord("farmhand-7", "Sam", uniqueMultiplayerId = "7"))
        }
        val screen = @Composable { Page { FarmSettingsScreen(deps) } }
        val ready = {
            waitForTag(FarmSettingsMetric.coopPlayerTag(2))
            waitForTag(FarmSettingsMetric.COOP_WARNING_TAG)
        }
        settingsSweep.screen(open = ready, content = screen)
        for (tag in listOf(FarmSettingsMetric.SEASON_TAG, FarmSettingsMetric.FARM_TYPE_TAG, FarmSettingsMetric.ROUTE_TAG)) {
            settingsSweep.screen(open = { ready(); click(hasTestTag(tag)) }, content = screen)
        }
        // The add prompt, then a farmhand's menu (Rename, Remove Sam: drawn, never tapped) and the rename prompt.
        settingsSweep.screen(open = { ready(); click(hasTestTag(FarmSettingsMetric.COOP_ADD_TAG)) }, content = screen)
        val row = hasTestTag(FarmSettingsMetric.coopPlayerTag(1))
        settingsSweep.screen(open = { ready(); click(row) }, content = screen)
        settingsSweep.screen(open = {
            ready()
            click(row)
            tap(hasText(tr("Rename")))
        }, content = screen)
        settingsSweep.screen(open = { ready(); click(hasTestTag(FarmSettingsMetric.coopPlayerTag(0))) }, content = screen)
        // The roster's refusal alert, with each of its words.
        for (error in CoopRoster.WriteError.entries) {
            settingsSweep.screen(open = { waitForTag(FarmSettingsMetric.PROMPT_TAG) }) {
                Page {
                    FarmSettingsContent(
                        state = FarmSettingsState(id, "Pelican", FarmContext(), emptyList()),
                        onChange = {},
                        onPack = { _, _ -> },
                        coop = CoopActions(error = FarmSettingsModel.message(error)),
                    )
                }
            }
        }
    }

    // Crops

    @Test
    fun cropsListPagesCalculatorAndPlantings() {
        val id = farm()
        val empty = @Composable { Page { PlantingsScreen(deps, ShellTab.Farm) } }
        englishSeasons.screen(open = { waitForText(tr("My plantings")) }, content = empty)
        val plantings = PlantingsStore(store)
        timed {
            plantings.add(id, planting("A", "(O)190", day = 1, quantity = 12))
            plantings.add(id, planting("B", "(O)188", day = 1, quantity = 6))
            plantings.add(id, planting("C", "(O)24", day = 10, quantity = 3))
        }
        val list = @Composable { Page { CropsScreen(deps, ShellTab.Farm) } }
        val listed = { waitForTag(CropsListMetric.ROW_TAG) }
        englishSeasons.screen(open = listed, content = list)
        englishSeasons.screen(open = { listed(); sortAndFilter() }, content = list)
        // Sorted by Gold/Day, each row draws and says its figure.
        englishSeasons.screen(open = {
            listed()
            sortAndFilter()
            tap(hasContentDescription(CropsText.GOLD_PER_DAY_TITLE) and hasClickAction())
        }, content = list)
        val tree = timed { guideData.fruitTrees().rows.first().id }
        englishSeasons.screen(open = { waitForText(tr("Harvest calculator")) }) {
            Page { CropPageScreen(deps, ShellTab.Farm, "(O)188") }
        }
        englishSeasons.screen(open = { waitForTag("fruit_tree_page") }) { Page { FruitTreePageScreen(deps, ShellTab.Farm, tree) } }
        englishSeasons.screen(open = { listed(); search() }, content = list)
        englishSeasons.screen(open = { waitForText("12") }, content = empty)
        englishSeasons.screen(open = { waitForText("12"); search() }, content = empty)
        englishSeasons.screen(open = { waitForText("12"); sortAndFilter() }, content = empty)
        compose.waitUntil(TIMEOUT) { !PlantingsStore.lockFor(id).isLocked }
    }

    /** The calculator: its own test, because one test draws with one sweep. */
    @Test
    fun harvestCalculatorAndItsMenus() {
        val id = farm()
        val calculator = @Composable { Page { HarvestCalculatorScreen(deps, ShellTab.Farm, "(O)188") } }
        val calculated = { waitForTag(HarvestCalculatorMetric.BEST_USE_ROW_TAG) }
        calculatorSweep.screen(open = calculated, content = calculator)
        for (tag in listOf(
            HarvestCalculatorMetric.SEASON_TAG,
            HarvestCalculatorMetric.FERTILIZER_TAG,
            HarvestCalculatorMetric.WHERE_TAG,
        )) {
            calculatorSweep.screen(open = { calculated(); click(hasTestTag(tag)) }, content = calculator)
        }
        // "Added …", after the add button.
        calculatorSweep.screen(open = {
            calculated()
            click(hasTestTag(HarvestCalculatorMetric.ADD_TAG))
            waitForTag(HarvestCalculatorMetric.CONFIRMATION_TAG)
        }, content = calculator)
        compose.waitUntil(TIMEOUT) { !PlantingsStore.lockFor(id).isLocked }
    }

    private fun planting(id: String, cropItemId: String, day: Int, quantity: Int) = Planting(
        id = id,
        cropItemId = cropItemId,
        plantedOn = Planting.PlantedOn(FarmDate(day, Season.SPRING, 1)),
        modifiers = Planting.Modifiers(null, agriculturist = false, paddyNearWater = false),
        location = FarmLocation.OUTDOOR.raw,
        quantity = quantity,
    )

    // Machines

    @Test
    fun machinesListPageAndChainCalculator() {
        farm()
        machines.screen { Page { MachinesRootScreen(deps, ShellTab.Farm) } }
        val list = @Composable { Page { MachineListScreen(deps, ShellTab.Farm) } }
        val listed = { waitForTag(MachineListMetric.rowTag("(BC)12")) }
        machines.screen(open = listed, content = list)
        machines.screen(open = { listed(); sortAndFilter() }, content = list)
        machines.screen(open = { listed(); search() }, content = list)
        machines.screen(open = { waitForTag("artisan.machine.owned") }) {
            Page { MachinePageScreen(deps, ShellTab.Farm, "(BC)12") }
        }
        machines.screen(open = { waitForTag(ChainCalculatorMetric.EMPTY_TAG) }) {
            Page { ChainCalculatorScreen(deps, null) }
        }
        machines.screen(open = {
            waitForTag(ChainCalculatorMetric.EMPTY_TAG)
            type("zzz")
            waitForTag(ChainCalculatorMetric.NO_RESULTS_TAG)
        }) { Page { ChainCalculatorScreen(deps, null) } }
        machines.screen(open = { waitForTag(ChainCalculatorMetric.RAW_TAG) }) {
            Page { ChainCalculatorScreen(deps, "(O)454") }
        }
    }

    // Animals

    @Test
    fun animalChoresRosterEditorAndPages() {
        val id = farm()
        val roster = AnimalRosterStore(store)
        val chores = @Composable { Page { AnimalChoresScreen(deps, ShellTab.Farm) } }
        sweep.screen(open = { waitForText(tr("My animals")) }, content = chores)
        val list = @Composable { Page { AnimalRosterScreen(deps, ShellTab.Farm) } }
        sweep.screen(open = { waitForText(tr("Add animal")) }, content = list)
        timed {
            roster.add(id, RosterEntry("E1", RosterEntry.Kind.ANIMAL, "white-chicken", "Bessie", 1))
            roster.add(id, RosterEntry("E2", RosterEntry.Kind.ANIMAL, "white-chicken", null, 3))
        }
        sweep.screen(open = { waitForText("Bessie") }, content = chores)
        sweep.screen(open = { waitForText("Bessie"); sortAndFilter() }, content = chores)
        sweep.screen(open = { waitForText("Bessie") }, content = list)
        sweep.screen(open = { waitForText("Bessie"); search() }, content = chores)
        sweep.screen(open = { waitForText("Bessie"); search() }, content = list)
        sweep.screen(open = { waitForText(tr("Type")) }) { Page { AnimalEditorScreen(deps, ShellTab.Farm, null) } }
        sweep.screen(open = { waitForText("Bessie") }) { Page { AnimalEditorScreen(deps, ShellTab.Farm, "E1") } }
        sweep.screen(open = { waitForText(tr("Products")) }) {
            Page { AnimalPageScreen(deps, ShellTab.Farm, "white-chicken") }
        }
        sweep.screen(open = { waitForText(tr("Products")) }) {
            Page { AnimalEntryPageScreen(deps, ShellTab.Farm, "E1") }
        }
        compose.waitUntil(TIMEOUT) { !AnimalRosterStore.lockFor(id).isLocked }
    }

    // Buildings

    @Test
    fun buildingsUpgradePagesAndPlanner() {
        val id = farm()
        val planner = @Composable { Page { UpgradePlannerScreen(deps, ShellTab.Farm) } }
        englishSeasons.screen(open = { waitForText(UpgradePlannerModel.EMPTY_TEXT) }, content = planner)
        timed {
            val catalog = com.pickledgames.stardewvalleyguide.buildings.BuildingsCatalog.load(guideData)
            val progress = BuildingsProgress(store, id, catalog.tables.buildings, catalog.tables.toolUpgrades) { ProgressScope.HOST }
            progress.setPlanned(UpgradeRef(UpgradeKind.BUILDING, "coop"), true)
            progress.setPlanned(UpgradeRef(UpgradeKind.BUILDING, "bigCoop"), true)
            progress.setPlanned(UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.gold"), true)
        }
        englishSeasons.screen(open = { waitForText(tr("Upgrade planner")) }) { Page { BuildingsListScreen(deps, ShellTab.Farm) } }
        englishSeasons.screen(open = { waitForText(tr("Upgrade planner")); search() }) {
            Page { BuildingsListScreen(deps, ShellTab.Farm) }
        }
        for (row in listOf("building:coop", "building:bigCoop", "toolUpgrade:pickaxe.gold", "renovation:addAttic")) {
            englishSeasons.screen(open = { waitForText(tr("In upgrade plan")) }) { Page { UpgradePageScreen(deps, ShellTab.Farm, row) } }
        }
        englishSeasons.screen(open = { waitForText(tr("Shopping list")) }, content = planner)
    }

    // Notes

    @Test
    fun todosNotesAndEditors() {
        val id = farm()
        val todos = @Composable { Page { TodosScreen(deps, ShellTab.Farm, farmDisplayName("Pelican")) } }
        val notes = @Composable { Page { NotesListScreen(deps, ShellTab.Farm, farmDisplayName("Pelican")) } }
        sweep.screen(open = { waitForText(tr("Add to-do")) }, content = todos)
        sweep.screen(open = { waitForText(tr("Add note")) }, content = notes)
        val todoStore = TodoStore(store, id, today = { 12 })
        val (todo, note) = timed {
            todoStore.add("Water the crops", dueDay = 3, repeat = TodoRepeat.DAILY)
            todoStore.add("Buy seeds") to NotesStore(store, id).add("Buy seeds")
        }
        sweep.screen(open = { waitForText("Buy seeds") }, content = todos)
        sweep.screen(open = { waitForText("Buy seeds"); sortAndFilter() }, content = todos)
        sweep.screen(open = { waitForText("Buy seeds") }, content = notes)
        sweep.screen(open = { waitForText("Buy seeds"); search() }, content = todos)
        sweep.screen(open = { waitForText("Buy seeds"); search() }, content = notes)
        // The dated to-do's editor draws the season menu, so the season's name is read on a Notes screen too.
        val dated = timed { todoStore.all() }.single { it.dueDay != null }.id
        for (task in listOf(null, todo!!.id, dated)) {
            sweep.screen(open = { waitForText(tr("Repeat")) }) {
                Page { TodoEditorScreen(rememberEditorNotesSource(deps), task, farmDisplayName("Pelican"), {}) }
            }
        }
        for (noteId in listOf(null, note!!.id)) {
            sweep.screen(open = { waitForText(tr("Save")) }) {
                Page { NoteEditorScreen(rememberEditorNotesSource(deps), noteId, farmDisplayName("Pelican"), {}) }
            }
        }
        compose.waitUntil(TIMEOUT) {
            !TodoStore.lockFor(id, TodoStore.DOMAIN).isLocked && !TodoStore.lockFor(id, NotesStore.DOMAIN).isLocked
        }
    }

    // German words

    @Test
    fun germanCountsAndPlacedArguments() {
        L10nTestAssets.use("de")
        // The calculator's sweep excuses the machine named Keg, so the processing titles are read here.
        assertEquals(listOf("Roh", "Fass", "Einmachgefäß"), CropsText.PROCESSING_TITLES)
        assertEquals("1 Tag", com.pickledgames.stardewvalleyguide.crops.PlantingsText.dayCount(1))
        assertEquals("4 Tage", com.pickledgames.stardewvalleyguide.crops.PlantingsText.dayCount(4))
        assertEquals("Gepflanzt: Spring 5", CropsText.planted(Season.SPRING, 5))
        assertEquals("Tag 3", com.pickledgames.stardewvalleyguide.notes.NotesText.day(3))
    }

    @Test
    fun theFarmTypeLineIsEnglishForEveryTypeAsIos() {
        for (language in listOf("ja", "de")) {
            L10nTestAssets.use(language)
            for (type in FarmType.entries) {
                assertEquals("${type.displayName} Farm", FarmsListModel.typeLine(type, isCurrent = false))
            }
        }
    }

    @Test
    fun seasonNamesAreEnglishWhereIosLeavesThem() {
        farm()
        L10nTestAssets.use("de")
        val date = FarmDate(5, Season.SUMMER, 2)
        assertEquals("Summer", CropsText.seasonTitle(Season.SUMMER))
        assertEquals("Spring, Fall", CropsText.seasons(listOf(Season.SPRING, Season.FALL)))
        assertEquals("Summer 5, Jahr 2", CropsText.date(date))
        assertEquals("Summer 5, Jahr 2", ClintReminder.dateText(date, FarmDate(1, Season.SPRING, 1)))
        assertEquals("Summer 5", ClintReminder.dateText(date, FarmDate(1, Season.SPRING, 2)))
        // Notes does translate them.
        assertEquals("Sommer", NotesText.season(Season.SUMMER))
        compose.setContent { Page { FarmSettingsScreen(deps) } }
        waitForTag(FarmSettingsMetric.SEASON_TAG)
        click(hasTestTag(FarmSettingsMetric.SEASON_TAG))
        waitFor(hasText("Summer"))
    }

    /** iOS draws the type's English name in the creator and in Farm Settings (`Farm.swift:28-38`). */
    @Test
    fun theFarmTypeIsEnglishInTheEditorAndSettings() {
        val id = farm()
        timed { store.updateContext(id) { it.copy(farmType = FarmType.FourCorners) } }
        L10nTestAssets.use("de")
        show { FarmSettingsScreen(deps) }
        waitForTag(FarmSettingsMetric.FARM_TYPE_TAG)
        waitForText("Four Corners")
        click(hasTestTag(FarmSettingsMetric.FARM_TYPE_TAG))
        waitFor(hasText("Forest"))
        show { FarmEditorScreen(deps, ShellTab.Farm, null) }
        waitForTag(FarmEditorMetric.TYPE_TAG)
        tap(hasTestTag(FarmEditorMetric.TYPE_TAG))
        waitFor(hasText("Forest"))
        waitFor(hasText("Four Corners"))
    }

    /** All four seasons in Notes' season menu are German, where iOS translates them. */
    @Test
    fun theSeasonMenuInNotesIsGerman() {
        farm()
        L10nTestAssets.use("de")
        show { TodoEditorScreen(rememberEditorNotesSource(deps), null, farmDisplayName("Pelican"), {}) }
        click(hasTestTag(NotesTags.DUE_DATE))
        click(hasContentDescription(NotesText.SEASON) and hasClickAction())
        for (season in listOf("Frühling", "Sommer", "Herbst", "Winter")) waitFor(hasText(season))
        assertEquals(listOf("Frühling", "Sommer", "Herbst", "Winter"), Season.entries.map { NotesText.season(it) })
    }

    @Test
    fun aOneSeasonCropsIconIsTheEnglishArtNameInGerman() {
        L10nTestAssets.use("de")
        val parsnip = timed { guideData.crops().rows }.single { it.itemId == "(O)24" }
        assertEquals("Spring", CropPageFacts.seasonIcon(parsnip))
    }

    // What is saved

    /** Types a new farm with no name, picks the farm type and submits, all in the current language. */
    private fun makeFarm(): Long {
        val before = timed { store.farms().first() }.map { it.id }.toSet()
        tap(hasTestTag(FarmEditorMetric.TYPE_TAG))
        tap(hasText("Beach"))
        tap(hasTestTag(FarmEditorMetric.SUBMIT_TAG))
        compose.waitUntil(TIMEOUT) { timed { store.farms().first() }.size == before.size + 1 }
        return timed { store.farms().first() }.map { it.id }.single { it !in before }
    }

    private fun stored(id: Long) = timed { store.farms().first() }.single { it.id == id }

    /** Picks Summer and adds a day on Farm Settings in the current language. */
    private fun setTheDate(id: Long) {
        waitForTag(FarmSettingsMetric.SEASON_TAG)
        click(hasTestTag(FarmSettingsMetric.SEASON_TAG))
        tap(hasText("Summer"))
        compose.waitUntil(TIMEOUT) { stored(id).context.season == Season.SUMMER }
        click(hasTestTag(StardewStepperCard.PLUS_TAG) and hasAnyAncestor(hasTestTag(FarmSettingsMetric.DAY_TAG)))
        compose.waitUntil(TIMEOUT) { stored(id).context.day == 2 }
    }

    private var screen by mutableStateOf<(@Composable () -> Unit)?>(null)
    private var generation by mutableStateOf(0)
    private var hosted = false

    /** Draws [content] from scratch, with view models of its own (as an activity recreated for a language does). */
    private fun show(content: @Composable () -> Unit) {
        compose.runOnUiThread {
            screen = content
            generation++
        }
        if (!hosted) {
            hosted = true
            compose.setContent {
                key(generation) {
                    val owner = remember {
                        object : ViewModelStoreOwner {
                            override val viewModelStore = ViewModelStore()
                        }
                    }
                    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { Page { screen?.invoke() } }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun speak(language: String) {
        compose.runOnUiThread { if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language) }
    }

    @Test
    fun aFarmSavedInJapaneseStoresWhatEnglishStores() {
        farm()
        val saved = listOf("en", "ja").map { language ->
            speak(language)
            show { FarmEditorScreen(deps, ShellTab.Farm, null) }
            val id = makeFarm()
            timed { store.selectFarm(id) }
            show { FarmSettingsScreen(deps) }
            setTheDate(id)
            stored(id)
        }
        val (english, japanese) = saved
        assertEquals("", japanese.name)
        assertEquals(english.name, japanese.name)
        assertEquals(english.context, japanese.context)
        assertEquals(FarmType.Beach, japanese.context.farmType)
    }

    @Test
    fun aToDoWrittenInGermanStoresTheRowEnglishStores() {
        val id = farm()
        val todos = TodoStore(store, id, today = { 12 })
        val rows = listOf("en", "de").map { language ->
            speak(language)
            val before = timed { todos.all() }.map { it.id }.toSet()
            show { TodoEditorScreen(rememberEditorNotesSource(deps), null, farmDisplayName("Pelican"), {}) }
            waitFor(hasContentDescription(NotesText.TITLE_FIELD))
            compose.onNode(hasContentDescription(NotesText.TITLE_FIELD)).performTextInput("Water the crops")
            click(hasContentDescription(NotesText.REPEAT) and hasClickAction())
            tap(hasText(tr("Every week")))
            click(hasTestTag(NotesTags.DUE_DATE))
            click(hasContentDescription(NotesText.SEASON) and hasClickAction())
            tap(hasText(tr("Summer")))
            click(hasTestTag(NotesTags.SAVE))
            compose.waitUntil(TIMEOUT) { timed { todos.all() }.size == before.size + 1 }
            compose.waitUntil(TIMEOUT) { !TodoStore.lockFor(id, TodoStore.DOMAIN).isLocked }
            timed { todos.all() }.single { it.id !in before }.copy(id = "")
        }
        val (english, german) = rows
        assertEquals(TodoRepeat.WEEKLY, german.repeatRule)
        assertEquals(english, german)
    }

    @Test
    fun aFarmMadeInGermanReadsInEnglishAfterSwitching() {
        farm()
        L10nTestAssets.use("de")
        compose.setContent { Page { FarmEditorScreen(deps, ShellTab.Farm, null) } }
        val id = makeFarm()
        assertEquals("", stored(id).name)
        val german = farmDisplayName(stored(id).name)
        L10n.use("en", null)
        assertEquals("Unnamed Farm", farmDisplayName(stored(id).name))
        assertEquals("the two languages must differ for this to prove anything", false, german == "Unnamed Farm")
    }

    @Test
    fun aPlayerAddedUnnamedInGermanIsStoredBlankAndReadsInEnglishAfterSwitching() {
        val id = farm()
        L10nTestAssets.use("de")
        val added = timed { coop.addPlayer(id, "") }
        val german = added.displayName
        val stored = timed { coop.players(id).first() }.single { it.id == added.id }
        assertEquals("", stored.name)
        assertEquals("Spieler", german)
        assertEquals("Gastgeber", PlayerRecord.host(id).displayName)
        L10n.use("en", null)
        assertEquals("Player", stored.displayName)
        assertEquals("Host", PlayerRecord.host(id).displayName)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
