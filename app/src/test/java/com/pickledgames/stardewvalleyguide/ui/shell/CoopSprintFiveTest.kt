package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.achievements.AchievementsProgress
import com.pickledgames.stardewvalleyguide.achievements.AchievementsSource
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.equipment.EquipmentProgress
import com.pickledgames.stardewvalleyguide.equipment.EquipmentScreenSource
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.monsters.MonstersSource
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSource
import com.pickledgames.stardewvalleyguide.perfection.StardropProgress
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.skills.SkillPageModel
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.skills.SkillsSource
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsListScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRootScreen
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRootScreen
import com.pickledgames.stardewvalleyguide.ui.perfection.PerfectionScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillPageScreen
import com.pickledgames.stardewvalleyguide.ui.skills.SkillPageTags
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRootScreen
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-413: the switcher on the sprint-5 Checklists screens, and whose rows they read and write. Farm "Home" (current),
 * its host and, once a test adds him, the farmhand Sam. iOS: `AppShellCoop.swift:39-55, 83-87` (Skills, Achievements,
 * Equipment, Monsters and Perfection are switcher screens), `CoopChromeTests.swift:76`, and the store that resolves the
 * player at write time (`SDTrackerProgressService.swift:52-62, 174-193, 233-250`).
 *
 * The screens are hosted alone under a [ShellEnvironment] holding a real [CoopPlayers] and its viewed player
 * ([liveShellEnvironment]); the sources are built as their holders build them ([CoopViewer.sourcePerPlayer]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
@OptIn(ExperimentalTestApi::class)
class CoopSprintFiveTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData: GuideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("coop-sprint-five-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    private val professions = runBlocking { withTimeout(TIMEOUT) { SkillsData.load(guideData) } }.professions
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val options = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        options.edit().clear().commit()
        deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(options),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    // Helpers

    /** Adds Sam and returns his progress `playerId`. */
    private fun addSam(): String = runBlocking {
        withTimeout(TIMEOUT) { PlayerRecord.progressPlayerId(coop.addPlayer(home, "Sam").id, home) }
    }

    /** Views [progressId]'s player on this device, as the chip's menu does, and waits until the shell's flow has it. */
    private fun view(progressId: String) = runBlocking {
        withTimeout(TIMEOUT) {
            val record = coop.players(home).first().single { PlayerRecord.progressPlayerId(it.id, home) == progressId }
            coop.setViewedPlayer(home, record.id)
            coop.viewedPlayer().first { it == progressId }
        }
    }

    private fun chips(): Int = compose.onAllNodes(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true)
        .fetchSemanticsNodes().size

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label, substring = true)).fetchSemanticsNodes().isNotEmpty()

    /** The level card's value ("5"); null while it is not drawn (polled in waits, so it never throws). */
    private fun levelValue(): String? = compose.onAllNodes(hasTestTag(SkillPageTags.LEVEL)).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun level(playerId: String): Int =
        runBlocking { withTimeout(TIMEOUT) { SkillsProgress(store, home, professions, playerId).level(FARMING).first() } }

    private fun setLevel(playerId: String, level: Int) =
        runBlocking { withTimeout(TIMEOUT) { store.setValue(home, SkillsDomains.SKILL_LEVEL, FARMING, level, playerId) } }

    /**
     * The holder's way of building a source ([rememberCoopViewer]): one per viewed player, read from the farm's own
     * `CoopPlayers.viewedPlayer(farmId)` through [ChecklistPlayer], its writes asking [CoopPlayers] at write time.
     */
    private fun viewer(): CoopViewer = CoopViewer.of(ChecklistPlayer(coop), store)

    private fun <S : Any> StateFlow<S?>.await(): S = runBlocking { withTimeout(TIMEOUT) { filterNotNull().first() } }

    private val scope: CoroutineScope get() = room.scope()

    // The chrome

    /** iOS `testEachScreenShowsItsChromeOnlyOnACoopFarm`, the five sprint-5 roots: the chip only once Sam is added. */
    @Test
    fun theFiveRootsShowTheChipOnlyOnACoopFarm() {
        val environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), scope, coop)
        var root by mutableIntStateOf(0)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    when (root) {
                        0 -> MonstersRootScreen(deps)
                        1 -> SkillsRootScreen(deps)
                        2 -> AchievementsListScreen(deps, ShellTab.Checklists)
                        3 -> EquipmentRootScreen(deps)
                        else -> PerfectionScreen(deps)
                    }
                }
            }
        }
        compose.waitUntil(TIMEOUT) { runBlocking { withTimeout(TIMEOUT) { store.currentFarm().first()?.id } } == home }
        repeat(ROOTS) { index ->
            compose.runOnIdle { root = index }
            compose.waitForIdle()
            assertEquals("root $index on a host-only farm", 0, chips())
        }
        addSam()
        repeat(ROOTS) { index ->
            compose.runOnIdle { root = index }
            compose.waitUntil(TIMEOUT) { chips() == 1 }
        }
    }

    // Reads

    /** The Skills root reads the viewed player's levels: Sam's farming 7 is not the host's 3, and back. */
    @Test
    fun samsFarmingLevelIsNotTheHosts() {
        val sam = addSam()
        setLevel(ProgressScope.HOST, 3)
        setLevel(sam, 7)
        view(sam)
        val environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), scope, coop)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { SkillsRootScreen(deps) } }
        }
        compose.waitUntil(TIMEOUT) { shows("Farming, Level 7") }
        view(ProgressScope.HOST)
        compose.waitUntil(TIMEOUT) { shows("Farming, Level 3") }
        assertEquals(3, level(ProgressScope.HOST))
        assertEquals(7, level(sam))
    }

    /**
     * The group holder outlives the activity (a rotation, a theme switch), but the shell's viewed-player flow lives in
     * the activity's scope (review of #244). Here the shell is rebuilt: the first shell's [CoopPlayers] scope is
     * cancelled, as the destroyed activity's is, and a new environment with a new [CoopPlayers] replaces it over the same
     * `ViewModelStore`. A switch made through the new shell must still re-key the Skills root: a holder that kept the
     * first shell's flow would stay frozen on the host's level 3.
     */
    @Test
    fun aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer() {
        val sam = addSam()
        setLevel(ProgressScope.HOST, 3)
        setLevel(sam, 7)
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val first = CoopPlayers(store, ActivePlayerPreference(preferences), firstScope)
        var environment by mutableStateOf(liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), scope, first))
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithShellEnvironment(environment) { SkillsRootScreen(deps) } }
        }
        compose.waitUntil(TIMEOUT) { shows("Farming, Level 3") }

        firstScope.cancel()
        val second = CoopPlayers(store, ActivePlayerPreference(preferences), scope)
        compose.runOnIdle { environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), scope, second) }
        compose.waitForIdle()
        runBlocking {
            withTimeout(TIMEOUT) {
                val record = second.players(home).first().single { PlayerRecord.progressPlayerId(it.id, home) == sam }
                second.setViewedPlayer(home, record.id)
            }
        }
        compose.waitUntil(TIMEOUT) { shows("Farming, Level 7") }
    }

    /**
     * ASV-547 (BACKLOG 14.8.3, the write half of DECISIONS A20): the same rebuild as
     * [aSwitchAfterTheShellIsRebuilt_followsTheNewShellsViewedPlayer] on the Skills page. A switch to Sam made through
     * the second shell's [CoopPlayers] re-keys the page to Sam's level; a step then lands on Sam's row and the host's
     * stays. A holder that kept the first shell's player (its reads or its write-time lookup) fails this (recorded in
     * the ticket's close-out).
     */
    @Test
    fun aWriteAfterTheShellIsRebuilt_landsOnTheViewedPlayer() {
        val sam = addSam()
        setLevel(ProgressScope.HOST, 2)
        setLevel(sam, 5)
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val first = CoopPlayers(store, ActivePlayerPreference(preferences), firstScope)
        var environment by mutableStateOf(liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), scope, first))
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { SkillPageScreen(deps, ShellTab.Checklists, FARMING) }
            }
        }
        compose.waitUntil(TIMEOUT) { levelValue() == "2" }

        firstScope.cancel()
        val second = CoopPlayers(store, ActivePlayerPreference(preferences), scope)
        compose.runOnIdle { environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), scope, second) }
        compose.waitForIdle()
        runBlocking {
            withTimeout(TIMEOUT) {
                val record = second.players(home).first().single { PlayerRecord.progressPlayerId(it.id, home) == sam }
                second.setViewedPlayer(home, record.id)
            }
        }
        compose.waitUntil(TIMEOUT) { levelValue() == "5" }
        compose.onNodeWithTag(SkillPageTags.LEVEL).performCustomAccessibilityActionWithLabel(StardewStepperCard.INCREASE)
        // Either row moving ends the wait; the asserts then say which one did.
        compose.waitUntil(TIMEOUT) { level(sam) == 6 || level(ProgressScope.HOST) != 2 }

        assertEquals("the step missed Sam", 6, level(sam))
        assertEquals("the step wrote the host's row", 2, level(ProgressScope.HOST))
        compose.waitUntil(TIMEOUT) { levelValue() == "6" }
    }

    // Writes

    /**
     * With Sam viewed, a kill step (Monsters), an achievement's box and a weapon's box, each through its group's source
     * as the holder builds it, land on Sam's rows; the host's stay empty.
     */
    @Test
    fun aKillStepAnAchievementTickAndAnOwnedWeaponWithSamViewedLandOnSamsRows() {
        val sam = addSam()
        view(sam)
        val viewer = viewer()
        val monsters = viewer.sourcePerPlayer(scope) { s, p -> MonstersSource.load(guideData, store, s, p, viewer.playerAt) }
        val achievements =
            viewer.sourcePerPlayer(scope) { s, p -> AchievementsSource.load(guideData, store, s, p, viewer.playerAt) }
        val equipment =
            viewer.sourcePerPlayer(scope) { s, p -> EquipmentScreenSource.load(guideData, store, s, p, viewer.playerAt) }
        runBlocking {
            withTimeout(TIMEOUT) {
                monsters.await().write { it.step(SLIMES, 1) }
                achievements.await().write { it.toggle(GREENHORN) }
                equipment.await().toggle(GALAXY_SWORD)

                assertEquals(1, EradicationProgress(store, home, sam).currentKills(SLIMES))
                assertEquals(0, EradicationProgress(store, home, ProgressScope.HOST).currentKills(SLIMES))
                assertEquals(setOf(GREENHORN), AchievementsProgress(store, home, sam).manualIds().first())
                assertEquals(emptySet<String>(), AchievementsProgress(store, home, ProgressScope.HOST).manualIds().first())
                assertEquals(setOf(GALAXY_SWORD), EquipmentProgress(store, home, sam).ownedIds().first())
                assertEquals(emptySet<String>(), EquipmentProgress(store, home, ProgressScope.HOST).ownedIds().first())
            }
        }
    }

    /**
     * ASV-414 with the switcher: Perfection's Stardrops follow the viewed player (the host's hand tick, then Sam's none),
     * while the Farmer Level category is the highest player's (Sam's 10 / 25) whoever is viewed.
     */
    @Test
    fun perfectionsStardropsFollowTheSwitchWhileFarmerLevelIsTheHighestPlayers() {
        val sam = addSam()
        val data = runBlocking { withTimeout(TIMEOUT) { PerfectionData.load(guideData) } }
        val stardrop = data.stardrops.first().id
        runBlocking {
            withTimeout(TIMEOUT) {
                StardropProgress(store, home, ProgressScope.HOST).toggle(stardrop)
                data.skills.take(2).forEach { store.setValue(home, SkillsDomains.SKILL_LEVEL, it.id, 10, sam) }
            }
        }
        val viewer = viewer()
        val perfection =
            viewer.sourcePerPlayer(scope) { s, p -> PerfectionSource.load(guideData, store, s, p, viewer.playerAt) }

        val hosts = perfection.await()
        runBlocking {
            withTimeout(TIMEOUT) { hosts.stardropStatuses().first { it[stardrop]?.handTicked == true } }
            assertEquals(10, farmerLevel(hosts))
        }

        view(sam)
        runBlocking {
            val sams = withTimeout(TIMEOUT) { perfection.filterNotNull().first { it !== hosts } }
            assertNotSame(hosts, sams)
            withTimeout(TIMEOUT) { sams.stardropStatuses().first { it[stardrop]?.handTicked == false } }
            assertEquals("the highest player's farmer level, whoever is viewed", 10, farmerLevel(sams))
        }
    }

    private suspend fun farmerLevel(source: PerfectionSource): Int? = withTimeout(TIMEOUT) {
        source.summary.filterNotNull().first().progress(PerfectionCategoryKind.FARMER_LEVEL)?.count?.completed
    }

    /**
     * AC2, the screen: with the host viewed, switch to Sam, wait until the page shows Sam's level, then step it up; the
     * write lands on Sam's row and the host's is unchanged. Deterministic: each step waits on what the page shows.
     */
    @Test
    fun aStepAfterASwitchToSam_landsOnSam() {
        val sam = addSam()
        setLevel(ProgressScope.HOST, 2)
        setLevel(sam, 5)
        val environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), scope, coop)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { SkillPageScreen(deps, ShellTab.Checklists, FARMING) }
            }
        }
        compose.waitUntil(TIMEOUT) { levelValue() == "2" }

        view(sam)
        compose.waitUntil(TIMEOUT) { levelValue() == "5" }
        compose.onNodeWithTag(SkillPageTags.LEVEL).performCustomAccessibilityActionWithLabel(StardewStepperCard.INCREASE)
        compose.waitUntil(TIMEOUT) { levelValue() == "6" }

        assertEquals(6, level(sam))
        assertEquals(2, level(ProgressScope.HOST))
    }

    /**
     * AC3, the model's write path with no recomposition: the source is built with the host viewed (its reads are the
     * host's); Sam is then viewed on the device without the source being rebuilt; the step asks [CoopPlayers] at write
     * time and lands on Sam's row. A write that used the player the source was built with lands on the host's: then
     * this fails (the run is recorded in the ticket's close-out).
     */
    @Test
    fun aStepReadsTheViewedPlayerAtWriteTime() {
        val sam = addSam()
        setLevel(ProgressScope.HOST, 2)
        setLevel(sam, 5)
        val viewer = viewer()
        // The source is built for the player the viewer reads now: the host (ASV-496).
        val built = runBlocking { withTimeout(TIMEOUT) { viewer.viewedPlayer.first() } }
        assertEquals(ProgressScope.HOST, built)
        val source = runBlocking {
            withTimeout(TIMEOUT) { SkillsSource.load(guideData, store, scope, built, viewer.playerAt) }
        }
        val page = SkillPageModel.of(FARMING, source, scope)!!
        runBlocking { withTimeout(TIMEOUT) { page.state.first { it.isLoaded && it.level == 2 } } }

        view(sam)
        runBlocking { withTimeout(TIMEOUT) { page.step(up = true) } }

        assertEquals("the step missed Sam", 6, level(sam))
        assertEquals("the step wrote the host's row", 2, level(ProgressScope.HOST))
        assertTrue("the page still reads the host's rows: no redraw happened", page.state.value.level == 2)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val ROOTS = 5
        const val FARMING = "farming"
        const val SLIMES = "slimes"
        const val GREENHORN = "greenhorn"
        const val GALAXY_SWORD = "galaxy-sword"
    }
}
