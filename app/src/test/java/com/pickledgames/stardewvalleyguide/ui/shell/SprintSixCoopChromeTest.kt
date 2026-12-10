package com.pickledgames.stardewvalleyguide.ui.shell

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.buildings.BuildingsCatalog
import com.pickledgames.stardewvalleyguide.buildings.BuildingsDomains
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListModel
import com.pickledgames.stardewvalleyguide.buildings.BuildingsProgress
import com.pickledgames.stardewvalleyguide.buildings.BuildingsReads
import com.pickledgames.stardewvalleyguide.buildings.UpgradeKind
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.machines.MachinesProgress
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalChoresMetric
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalChoresScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalEditorMetric
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalEditorScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalPageMetric
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalPageScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalRosterMetric
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalRosterScreen
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalsRoutes
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalsSourceHolder
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsListMetric
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsListScreen
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsRoutes
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsSourceHolder
import com.pickledgames.stardewvalleyguide.ui.buildings.UpgradePageMetric
import com.pickledgames.stardewvalleyguide.ui.buildings.UpgradePageScreen
import com.pickledgames.stardewvalleyguide.ui.buildings.UpgradePlannerMetric
import com.pickledgames.stardewvalleyguide.ui.buildings.UpgradePlannerScreen
import com.pickledgames.stardewvalleyguide.ui.crops.CropPageMetric
import com.pickledgames.stardewvalleyguide.ui.crops.CropPageScreen
import com.pickledgames.stardewvalleyguide.ui.crops.CropsListMetric
import com.pickledgames.stardewvalleyguide.ui.crops.CropsScreen
import com.pickledgames.stardewvalleyguide.ui.crops.HarvestCalculatorMetric
import com.pickledgames.stardewvalleyguide.ui.crops.HarvestCalculatorScreen
import com.pickledgames.stardewvalleyguide.ui.crops.PlantingsMetric
import com.pickledgames.stardewvalleyguide.ui.crops.PlantingsScreen
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.machines.ChainCalculatorMetric
import com.pickledgames.stardewvalleyguide.ui.machines.ChainCalculatorScreen
import com.pickledgames.stardewvalleyguide.ui.machines.MachineListMetric
import com.pickledgames.stardewvalleyguide.ui.machines.MachineListScreen
import com.pickledgames.stardewvalleyguide.ui.machines.MachinePageMetric
import com.pickledgames.stardewvalleyguide.ui.machines.MachinePageScreen
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRootMetric
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRootScreen
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRoutes
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesSourceHolder
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-481: the player switcher on the sprint-6b roots (Crops, Machines, Animals, Buildings), iOS
 * `CoopChromeTests.swift` (`testEachScreenShowsItsChromeOnlyOnACoopFarm`, `testTheMountTableFollowsProgressScope`) for
 * these four rows, and whose rows their screens write. Farm "Home" (current), its host and, once a test adds him, the
 * farmhand Sam. iOS: `AppShellCoop.swift:60-62, 83-87, 133-152`; `AppShellCoordinator.swift:711, 745, 768, 798` (each on
 * the feature's **root** builder only, so the pages pushed from it carry no chrome).
 *
 * Screens are hosted alone under a [ShellEnvironment] holding a real [CoopPlayers] ([liveShellEnvironment]), or inside
 * the whole [StardewShell] where a test reads a group's holder from its back-stack entry. A check that no chrome is
 * drawn waits first for the page's content and for [RosterProbe], mounted in the same frame as the page: a roster read
 * and the switcher's own reads (`rememberCoopChrome`, non-null once the farm and its two players are read), so a page's
 * own co-op item has had the same reads to land.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
@OptIn(ExperimentalTestApi::class)
class SprintSixCoopChromeTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData: GuideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("sprint-six-coop-chrome-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    private lateinit var deps: FarmDependencies
    private lateinit var nav: NavHostController
    private var composed by mutableStateOf(true)
    private var samRecord: PlayerRecord? = null

    @Before
    fun setUp() {
        val options = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        options.edit().clear().commit()
        deps = FarmDependencies(
            guideData = guideData,
            farmStore = store,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(options),
            sprite = { SpriteResolver.resolve(context, it) },
        )
    }

    /**
     * Disposes the screens before [RoomTestDb] closes the database under their collectors, then waits until no Artisan
     * or tool write still holds its farm's and player's lock (each held across Room hops).
     */
    @After
    fun clear() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        val players = listOfNotNull(ProgressScope.HOST, samRecord?.let { PlayerRecord.progressPlayerId(it.id, home) })
        compose.waitUntil(TIMEOUT) {
            players.none { SkillsProgress.lockFor(home, it).isLocked || BuildingsProgress.lockFor(home, it).isLocked }
        }
        preferences.edit().clear().commit()
    }

    // Helpers

    /** Adds Sam and returns his progress `playerId`. */
    private fun addSam(): String = runBlocking {
        withTimeout(TIMEOUT) {
            val record = coop.addPlayer(home, "Sam")
            samRecord = record
            PlayerRecord.progressPlayerId(record.id, home)
        }
    }

    /** Views [progressId]'s player on this device, as the chip's menu does, and waits until the shell's flow has it. */
    private fun view(progressId: String) = runBlocking {
        withTimeout(TIMEOUT) {
            val record = coop.players(home).first().single { PlayerRecord.progressPlayerId(it.id, home) == progressId }
            coop.setViewedPlayer(home, record.id)
            coop.viewedPlayer().first { it == progressId }
        }
    }

    private fun hostName(): String =
        runBlocking { withTimeout(TIMEOUT) { coop.players(home).first().first().displayName } }

    private fun environment(): ShellEnvironment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope(), coop)

    private fun chips(): Int = compose.onAllNodes(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true)
        .fetchSemanticsNodes().size

    private fun badges(): Int = compose.onAllNodes(hasTestTag(StardewSharedBadgeMetric.TEST_TAG), useUnmergedTree = true)
        .fetchSemanticsNodes().size

    /** The chip's viewed player's name (its state); null while no chip is drawn. */
    private fun chipPlayer(): String? =
        compose.onAllNodes(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true).fetchSemanticsNodes()
            .singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun shows(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    /** The probe shows [players] read and, as the switcher's own reads give it, whether a co-op item would draw. */
    private fun probeShows(players: Int, chrome: Boolean): Boolean =
        compose.onAllNodes(hasTestTag(PROBE_TAG) and hasText("roster $players, chrome $chrome")).fetchSemanticsNodes()
            .isNotEmpty()

    private fun probeDrawn(): Boolean = shows(PROBE_TAG)

    /**
     * The roster's size as read now through [CoopPlayers.players] (drawn once read; null draws nothing), and whether
     * `rememberCoopChrome` (Today's row: always the switcher on a co-op farm) gives an item through the same reads a
     * screen's bar makes.
     */
    @Composable
    private fun RosterProbe() {
        val players by remember { coop.players(home) }.collectAsState(initial = null)
        val chrome = rememberCoopChrome(CoopScreen.TODAY) != null
        players?.let { Text("roster ${it.size}, chrome $chrome", Modifier.testTag(PROBE_TAG)) }
    }

    /** [screens] hosted alone, the one at [index] drawn under [RosterProbe] (a new probe per screen). */
    private fun host(environment: ShellEnvironment, screens: List<@Composable () -> Unit>, index: () -> Int) {
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    WithShellEnvironment(environment) {
                        val shown = index()
                        Column(Modifier.fillMaxSize()) {
                            key(shown) { RosterProbe() }
                            Box(Modifier.weight(1f).fillMaxWidth()) { key(shown) { screens[shown]() } }
                        }
                    }
                }
            }
        }
    }

    private fun showShell(environment: ShellEnvironment = environment()) {
        compose.setContent {
            if (composed) {
                nav = rememberNavController()
                StardewTheme(darkTheme = false, language = "en") {
                    WithShellEnvironment(environment) { StardewShell(farmName = null, navController = nav) }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun push(route: String) = compose.runOnUiThread { ShellNavigator(nav).push(route) }

    /** The group's holder kept under [key] in [group]'s back-stack entry (never built here). */
    private inline fun <reified H : ViewModel> heldIn(group: String, key: String): H = compose.runOnIdle {
        val owner: ViewModelStoreOwner = nav.getBackStackEntry(group)
        val factory = viewModelFactory { initializer<H> { error("no group source") } }
        ViewModelProvider.create(owner, factory)[key, H::class]
    }

    /**
     * The keys of the ViewModels held in [group]'s entry. A holder keyed on the viewed player adds a key on a switch
     * (the host's `playerId` is "", so its key is the plain one), which the holder's own identity would not show.
     */
    @SuppressLint("RestrictedApi")
    private fun heldKeys(group: String): Set<String> = compose.runOnIdle { nav.getBackStackEntry(group).viewModelStore.keys().map { it.toString() }.toSet() }

    private fun buildingsRow(ref: UpgradeRef) =
        compose.onNodeWithTag(StardewTrackerListMetric.rowTag(BuildingsListModel.LIST_ID, ref.rowId))

    /** Scrolls the Buildings list until [ref]'s row is composed (it may arrive with the next read). */
    private fun scrollToRow(ref: UpgradeRef) {
        val tag = StardewTrackerListMetric.rowTag(BuildingsListModel.LIST_ID, ref.rowId)
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag)) }.isSuccess &&
                shows(tag)
        }
    }

    /** Whether [ref]'s row is drawn ticked (`selected`); null while it is not drawn. */
    private fun rowSelected(ref: UpgradeRef): Boolean? =
        runCatching { buildingsRow(ref).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true }.getOrNull()

    /** Ticks a row's box through its TalkBack action, as `MachinesScreenTest` does. */
    private fun tickBox(node: SemanticsNodeInteraction) {
        val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val action = actions.first {
            it.label == StardewComponentStrings.MARK_DONE || it.label == StardewComponentStrings.MARK_NOT_DONE
        }
        compose.runOnUiThread { action.action() }
    }

    /**
     * The stored row of [domain] / [entity] under [player] exactly, read raw (never through
     * `ProgressScope.storedPlayerId`, which would send a shared domain's read to the host's row).
     */
    private fun stored(domain: String, entity: String, player: String) =
        room.db.getTrackerProgressDao().find(home, domain, entity, player)

    private fun toolLevel(tool: String, player: String): Int? = stored(BuildingsDomains.TOOL_UPGRADE, tool, player)?.intValue

    private fun profession(toggle: String, player: String): String? =
        stored(SkillsDomains.PROFESSION_TOGGLES, toggle, player)?.textValue

    private fun machineOwned(player: String): Boolean = stored(MachinesProgress.MACHINES, KEG, player)?.completed == true

    private fun label(tag: String): String? = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().singleOrNull()
        ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()

    private fun planCopperPickaxe() = runBlocking {
        withTimeout(TIMEOUT) {
            BuildingsReads(BuildingsCatalog.load(guideData), store, ChecklistPlayer.HOST).progress(home)
                .setPlanned(COPPER_PICKAXE, true)
        }
    }

    // The four roots (iOS testEachScreenShowsItsChromeOnlyOnACoopFarm)

    private fun roots(): List<Pair<String, @Composable () -> Unit>> = listOf(
        CropsListMetric.ROW_TAG to { CropsScreen(deps, ShellTab.Farm) },
        MachinesRootMetric.SCREEN_TAG to { MachinesRootScreen(deps, ShellTab.Farm) },
        AnimalChoresMetric.ROSTER_TAG to { AnimalChoresScreen(deps, ShellTab.Farm) },
        BuildingsListMetric.PLANNER_TAG to { BuildingsListScreen(deps, ShellTab.Farm) },
    )

    /**
     * The roots drawn in place of a page whose id the tables do not hold (iOS `openSearchResult` falls back to the
     * feature's root builder, `AppShellCoordinator.swift:2168-2191`): an unknown machine, animal type and upgrade.
     */
    private fun rootsInPlace(): List<Pair<String, @Composable () -> Unit>> = listOf(
        MachinesRootMetric.SCREEN_TAG to { MachinePageScreen(deps, ShellTab.Farm, UNKNOWN_MACHINE) },
        AnimalChoresMetric.ROSTER_TAG to { AnimalPageScreen(deps, ShellTab.Farm, UNKNOWN) },
        BuildingsListMetric.PLANNER_TAG to { UpgradePageScreen(deps, ShellTab.Farm, UNKNOWN) },
    )

    /**
     * The four roots on a farm with the host alone draw no co-op item; once Sam is added each draws the switcher, and
     * never the Shared badge (each lists `professionToggles`, a player's own, or a tool level). The roots drawn in place
     * of an unknown machine, animal type or upgrade draw it too.
     */
    @Test
    fun theFourRootsShowTheSwitcherOnlyOnACoopFarm() {
        val roots = roots()
        val inPlace = rootsInPlace()
        var shown by mutableIntStateOf(0)
        host(environment(), (roots + inPlace).map { it.second }) { shown }
        roots.forEachIndexed { index, (tag, _) ->
            compose.runOnIdle { shown = index }
            compose.waitUntil(TIMEOUT) { shows(tag) && probeDrawn() && !probeShows(2, chrome = true) }
            compose.waitForIdle()
            assertEquals("root $index on a host-only farm", 0, chips())
            assertEquals("root $index on a host-only farm", 0, badges())
        }
        addSam()
        roots.forEachIndexed { index, (tag, _) ->
            compose.runOnIdle { shown = index }
            compose.waitUntil(TIMEOUT) { shows(tag) && chips() == 1 }
            assertEquals("root $index drew the Shared badge", 0, badges())
        }
        inPlace.forEachIndexed { index, (tag, _) ->
            compose.runOnIdle { shown = roots.size + index }
            compose.waitUntil(TIMEOUT) { shows(tag) && chips() == 1 }
            assertEquals("root in place $index drew the Shared badge", 0, badges())
        }
    }

    /**
     * On a farm with two players, the pages pushed from the four roots carry neither item: the crop page, the harvest
     * calculator, My plantings, the Machine list, a machine's page (a **known** machine: an unknown one draws the root,
     * with its switcher), the chain calculator, My animals, an animal's page (a known type), the animal editor, an
     * upgrade's page and the planner. The last screen is a root again: the switcher draws, so the host was able to.
     */
    @Test
    fun thePushedPagesShowNeitherItem() {
        addSam()
        val pages: List<Pair<String, @Composable () -> Unit>> = listOf(
            CropPageMetric.SCREEN_TAG to { CropPageScreen(deps, ShellTab.Farm, CAULIFLOWER) },
            HarvestCalculatorMetric.SCREEN_TAG to { HarvestCalculatorScreen(deps, ShellTab.Farm, CAULIFLOWER) },
            PlantingsMetric.SCREEN_TAG to { PlantingsScreen(deps, ShellTab.Farm) },
            MachineListMetric.rowTag(KEG) to { MachineListScreen(deps, ShellTab.Farm) },
            MachinePageMetric.OWNED_TAG to { MachinePageScreen(deps, ShellTab.Farm, KEG) },
            ChainCalculatorMetric.SCREEN_TAG to { ChainCalculatorScreen(deps, null) },
            AnimalRosterMetric.ADD_TAG to { AnimalRosterScreen(deps, ShellTab.Farm) },
            AnimalPageMetric.SCREEN_TAG to { AnimalPageScreen(deps, ShellTab.Farm, WHITE_CHICKEN) },
            AnimalEditorMetric.TYPE_TAG to { AnimalEditorScreen(deps, ShellTab.Farm, entryId = null) },
            UpgradePageMetric.SCREEN_TAG to { UpgradePageScreen(deps, ShellTab.Farm, COPPER_PICKAXE.rowId) },
            UpgradePlannerMetric.SCREEN_TAG to { UpgradePlannerScreen(deps, ShellTab.Farm) },
        )
        val screens = pages.map { it.second } + listOf<@Composable () -> Unit>({ BuildingsListScreen(deps, ShellTab.Farm) })
        var shown by mutableIntStateOf(0)
        host(environment(), screens) { shown }
        pages.forEachIndexed { index, (tag, _) ->
            compose.runOnIdle { shown = index }
            compose.waitUntil(TIMEOUT) { shows(tag) && probeShows(2, chrome = true) }
            compose.waitForIdle()
            assertEquals("page $tag drew the switcher", 0, chips())
            assertEquals("page $tag drew the Shared badge", 0, badges())
        }
        compose.runOnIdle { shown = pages.size }
        compose.waitUntil(TIMEOUT) { shows(BuildingsListMetric.PLANNER_TAG) && chips() == 1 }
    }

    // The mount table (iOS testTheMountTableFollowsProgressScope)

    /** Each of the four rows lists iOS's sources, and its chrome is the switcher exactly when one is per-player. */
    @Test
    fun theMountTableFollowsProgressScope() {
        val expected = mapOf(
            CoopScreen.CROPS to listOf("plantings", "professionToggles"),
            CoopScreen.MACHINES to listOf("machines", "professionToggles"),
            CoopScreen.ANIMALS to listOf("animals", "animalRoster", "animalChores", "professionToggles"),
            CoopScreen.BUILDINGS to listOf("building", "toolUpgrade", "renovation", "buildingPlan"),
        )
        expected.forEach { (screen, sources) ->
            assertEquals("$screen's sources", sources, screen.sources)
            val perPlayer = screen.sources.any { ProgressScope.of(it) == ProgressScope.PER_PLAYER }
            assertEquals("$screen's chrome", perPlayer, screen.chrome == CoopChromeKind.SWITCHER)
            assertEquals("$screen takes the switcher", CoopChromeKind.SWITCHER, screen.chrome)
        }
    }

    // Writes, with Sam viewed

    /**
     * AC3: with Sam viewed, Artisan on the harvest calculator writes `professionToggles/artisan` under Sam (the host's
     * stays off), ticking the Copper Pickaxe on the Buildings list writes `toolUpgrade/pickaxe` under Sam (the host's
     * stays unset), and ticking Keg's Owned writes the host's (shared) `machines` row.
     */
    @Test
    fun withSamViewed_artisanTillerAndTheToolAreSamsAndAMachineIsTheHosts() {
        val sam = addSam()
        view(sam)
        var shown by mutableIntStateOf(0)
        host(
            environment(),
            listOf(
                { HarvestCalculatorScreen(deps, ShellTab.Farm, CAULIFLOWER) },
                { BuildingsListScreen(deps, ShellTab.Farm) },
                { MachinePageScreen(deps, ShellTab.Farm, KEG) },
            ),
        ) { shown }

        compose.waitUntil(TIMEOUT) { shows(HarvestCalculatorMetric.ARTISAN_TAG) }
        compose.onNodeWithTag(HarvestCalculatorMetric.ARTISAN_TAG).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { profession(ARTISAN, sam) == "on" }
        assertEquals("on", profession(ARTISAN, sam))
        assertNull("Artisan wrote the host's row", profession(ARTISAN, ProgressScope.HOST))
        compose.waitUntil(TIMEOUT) { !SkillsProgress.lockFor(home, sam).isLocked }
        compose.onNodeWithTag(HarvestCalculatorMetric.TILLER_TAG).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { profession(TILLER, sam) == "on" }
        assertEquals("on", profession(TILLER, sam))
        assertNull("Tiller wrote the host's row", profession(TILLER, ProgressScope.HOST))

        compose.runOnIdle { shown = 1 }
        scrollToRow(COPPER_PICKAXE)
        compose.waitUntil(TIMEOUT) { rowSelected(COPPER_PICKAXE) == false }
        tickBox(buildingsRow(COPPER_PICKAXE))
        compose.waitUntil(TIMEOUT) { toolLevel(PICKAXE, sam) == 1 }
        assertEquals(1, toolLevel(PICKAXE, sam))
        assertNull("the tool wrote the host's row", toolLevel(PICKAXE, ProgressScope.HOST))

        compose.runOnIdle { shown = 2 }
        compose.waitUntil(TIMEOUT) { shows(MachinePageMetric.OWNED_TAG) }
        compose.onNodeWithTag(MachinePageMetric.OWNED_TAG).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { machineOwned(ProgressScope.HOST) }
        assertTrue(machineOwned(ProgressScope.HOST))
        assertFalse("Owned wrote Sam's row", machineOwned(sam))
    }

    /**
     * AC3, the source: in the shell, the Buildings list's group holder and its source are built once. Sam ticks the
     * Copper Pickaxe; a Next day runs; switching back to the host re-reads the row (unticked) and switching to Sam again
     * shows it ticked, with the same holder and the same source instance throughout.
     */
    @Test
    fun aSwitchAndANextDayKeepTheBuildingsSource() {
        val sam = addSam()
        val host = hostName()
        showShell()
        push(BuildingsRoutes.buildings(ShellTab.Farm))
        compose.waitUntil(TIMEOUT) { shows(BuildingsListMetric.PLANNER_TAG) && chipPlayer() == host }
        val group = BuildingsRoutes.group(ShellTab.Farm)
        val holder = heldIn<BuildingsSourceHolder>(group, BuildingsSourceHolder.KEY)
        val source = compose.runOnIdle { holder.source.value }
        assertNotNull(source)
        val keys = heldKeys(group)

        view(sam)
        compose.waitUntil(TIMEOUT) { chipPlayer() == "Sam" }
        scrollToRow(COPPER_PICKAXE)
        compose.waitUntil(TIMEOUT) { rowSelected(COPPER_PICKAXE) == false }
        tickBox(buildingsRow(COPPER_PICKAXE))
        compose.waitUntil(TIMEOUT) { toolLevel(PICKAXE, sam) == 1 && rowSelected(COPPER_PICKAXE) == true }

        runBlocking { withTimeout(TIMEOUT) { store.advanceDay(home) } }
        view(ProgressScope.HOST)
        compose.waitUntil(TIMEOUT) { chipPlayer() == host && rowSelected(COPPER_PICKAXE) == false }
        assertEquals(false, rowSelected(COPPER_PICKAXE))
        view(sam)
        compose.waitUntil(TIMEOUT) { chipPlayer() == "Sam" && rowSelected(COPPER_PICKAXE) == true }
        assertEquals(true, rowSelected(COPPER_PICKAXE))

        assertSame("the group's holder was rebuilt", holder, heldIn<BuildingsSourceHolder>(group, BuildingsSourceHolder.KEY))
        assertSame("the source was rebuilt on a switch or a day", source, compose.runOnIdle { holder.source.value })
        assertEquals("a holder was added on a switch", keys, heldKeys(group))
    }

    /**
     * The Machines and Animals groups key on no player (`machines` and the animal domains are shared): a switch to Sam
     * and a Next day keep each group's holder and source instance, the root drawing the switcher on Sam.
     */
    @Test
    fun aSwitchAndANextDayKeepTheMachinesAndAnimalsSources() {
        val sam = addSam()
        val host = hostName()
        showShell()

        push(MachinesRoutes.machines(ShellTab.Farm))
        compose.waitUntil(TIMEOUT) { shows(MachinesRootMetric.SCREEN_TAG) && chipPlayer() == host }
        val machinesGroup = MachinesRoutes.group(ShellTab.Farm)
        val machines = heldIn<MachinesSourceHolder>(machinesGroup, MachinesSourceHolder.KEY)
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { machines.source.value } != null }
        val machinesSource = compose.runOnIdle { machines.source.value }
        val machinesKeys = heldKeys(machinesGroup)

        push(AnimalsRoutes.animals(ShellTab.Farm))
        compose.waitUntil(TIMEOUT) { shows(AnimalChoresMetric.ROSTER_TAG) && chipPlayer() == host }
        val animalsGroup = AnimalsRoutes.group(ShellTab.Farm)
        val animals = heldIn<AnimalsSourceHolder>(animalsGroup, AnimalsSourceHolder.KEY)
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { animals.source.value } != null }
        val animalsSource = compose.runOnIdle { animals.source.value }
        val animalsKeys = heldKeys(animalsGroup)

        view(sam)
        runBlocking { withTimeout(TIMEOUT) { store.advanceDay(home) } }
        compose.waitUntil(TIMEOUT) { chipPlayer() == "Sam" }
        assertSame(animals, heldIn<AnimalsSourceHolder>(animalsGroup, AnimalsSourceHolder.KEY))
        assertSame("the Animals source was rebuilt", animalsSource, compose.runOnIdle { animals.source.value })
        assertEquals("an Animals holder was added on a switch", animalsKeys, heldKeys(animalsGroup))

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(TIMEOUT) { shows(MachinesRootMetric.SCREEN_TAG) && chipPlayer() == "Sam" }
        assertSame(machines, heldIn<MachinesSourceHolder>(machinesGroup, MachinesSourceHolder.KEY))
        assertSame("the Machines source was rebuilt", machinesSource, compose.runOnIdle { machines.source.value })
        assertEquals("a Machines holder was added on a switch", machinesKeys, heldKeys(machinesGroup))
    }

    /**
     * The planner's tool target reads the viewed player's level (ASV-472's surviving mutation 9): the Copper Pickaxe is
     * done for Sam only, so its " · Done" follows the switch, and back.
     */
    @Test
    fun thePlannersToolDoneFollowsTheViewedPlayer() {
        val sam = addSam()
        planCopperPickaxe()
        runBlocking { withTimeout(TIMEOUT) { store.setValue(home, BuildingsDomains.TOOL_UPGRADE, PICKAXE, 1, sam) } }
        host(environment(), listOf({ UpgradePlannerScreen(deps, ShellTab.Farm) })) { 0 }
        val target = UpgradePlannerMetric.targetTag(COPPER_PICKAXE.rowId)
        compose.waitUntil(TIMEOUT) { label(target) == COPPER_PICKAXE_TARGET }
        assertEquals(COPPER_PICKAXE_TARGET, label(target))

        view(sam)
        compose.waitUntil(TIMEOUT) { label(target) == "$COPPER_PICKAXE_TARGET · Done" }
        assertEquals("$COPPER_PICKAXE_TARGET · Done", label(target))

        view(ProgressScope.HOST)
        compose.waitUntil(TIMEOUT) { label(target) == COPPER_PICKAXE_TARGET }
        assertEquals(COPPER_PICKAXE_TARGET, label(target))
    }

    /**
     * The Buildings list is pushed on the Checklists tab too (Perfection's row): there its bar carries the switcher, and
     * choosing Sam in the chip's menu views him on this device.
     */
    @Test
    fun theBuildingsListOnTheChecklistsTabSwitchesThePlayer() {
        val sam = addSam()
        val host = hostName()
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.waitForIdle()
        push(BuildingsRoutes.buildings(ShellTab.Checklists))
        compose.waitUntil(TIMEOUT) { shows(BuildingsListMetric.PLANNER_TAG) && chipPlayer() == host }

        compose.onNode(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true).performClick()
        val row = StardewPlayerSwitcherMetric.rowTag(checkNotNull(samRecord).id)
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(row), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasTestTag(row), useUnmergedTree = true).performClick()
        compose.waitUntil(TIMEOUT) { chipPlayer() == "Sam" }
        assertEquals(sam, runBlocking { withTimeout(TIMEOUT) { coop.viewedPlayerId(home) } })
    }

    // Goldens (exact on Linux)

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = GOLDEN_QUALIFIERS)
    fun crops_coop_light() {
        addSam()
        golden { CropsScreen(deps, ShellTab.Farm) }
        compose.waitUntil(TIMEOUT) { shows(CropsListMetric.ROW_TAG) && chips() == 1 && chipPlayer() == hostName() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/crops_coop_light.png")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = GOLDEN_QUALIFIERS)
    fun buildings_coop_light() {
        addSam()
        golden { BuildingsListScreen(deps, ShellTab.Farm) }
        compose.waitUntil(TIMEOUT) { shows(BuildingsListMetric.PLANNER_TAG) && chips() == 1 && chipPlayer() == hostName() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/buildings_coop_light.png")
    }

    private fun golden(content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = environment()
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { content() } }
            }
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PROBE_TAG = "test.rosterProbe"
        const val GOLDEN_QUALIFIERS = "w410dp-h1000dp-xhdpi"
        const val CAULIFLOWER = "(O)190"
        const val KEG = "(BC)12"
        const val WHITE_CHICKEN = "white-chicken"
        const val ARTISAN = "artisan"
        const val TILLER = "tiller"
        const val UNKNOWN = "none"
        const val UNKNOWN_MACHINE = "(BC)none"
        const val PICKAXE = "pickaxe"
        const val COPPER_PICKAXE_TARGET = "Copper Pickaxe, 2,000g · Copper Bar × 5"
        val COPPER_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.copper")

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
