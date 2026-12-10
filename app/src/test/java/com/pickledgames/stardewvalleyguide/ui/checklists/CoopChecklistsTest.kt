package com.pickledgames.stardewvalleyguide.ui.checklists

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingListModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.quests.QuestsDomains
import com.pickledgames.stardewvalleyguide.quests.QuestsListModel
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingListMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumScreen
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingListScreen
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.extras.BooksListScreen
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondsRootScreen
import com.pickledgames.stardewvalleyguide.ui.extras.RaccoonListScreen
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsListScreen
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesListScreen
import com.pickledgames.stardewvalleyguide.ui.shell.CoopChromeKind
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-412: the sprint-4 Checklists on a co-op farm (host + Sam, a real [CoopPlayers] over a [RoomTestDb] store), ported
 * from iOS `CoopChromeTests.swift:76` (`testEachScreenShowsItsChromeOnlyOnACoopFarm`) and
 * `CoopSwitcherStorageTests.swift` (`testAFarmhandFishListResolvesThePlayerOnce`), plus the ticket's own cases. Every
 * write asks [CoopPlayers.viewedPlayerId] when it runs (the orchestrator's binding decision), never the player a screen
 * drew; the hosts therefore carry a [CoopPlayers], not a bare flow. No race is tested here (no lock is added).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class CoopChecklistsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("coop-checklists-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listOptions = ListDisplayOptionsStore(listPreferences)
    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    private val environment = ShellEnvironment(
        guideData, store, TestShell.composer, MutableStateFlow("Home Farm"), coop, coop.viewedPlayer(),
    )
    private val deps = ChecklistsDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = listOptions,
        sprite = { SpriteResolver.resolve(context, it) },
        openItem = {},
        push = {},
    )

    /** The checklist player as the shell hands it to a screen ([rememberChecklistPlayer]). */
    private val player = ChecklistPlayer(coop)

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    // The roster

    private fun addSam(): PlayerRecord = runBlocking {
        withTimeout(TIMEOUT) { PlayerRecord(id = SAM, name = "Sam").also { coop.addPlayer(home, it) } }
    }

    private fun view(id: String) {
        assertTrue(runBlocking { withTimeout(TIMEOUT) { coop.setViewedPlayer(home, id) } })
        // The shell's flow (what the screens re-key on) follows the switch.
        runBlocking { withTimeout(TIMEOUT) { environment.viewedPlayer.first { it == PlayerRecord.progressPlayerId(id, home) } } }
    }

    private fun farm(): StoredFarm = runBlocking { withTimeout(TIMEOUT) { store.farms().first().single { it.id == home } } }

    /** `domain/entity/player` of every completed row of [domain] on the farm, sorted. */
    private fun completed(domain: String): List<String> = runBlocking {
        // Room's thread is the store's: a read after the write's own work drained.
        withTimeout(TIMEOUT) { store.completedIds(home, domain).first() }
        db.getTrackerProgressDao().allRows(home).filter { it.domain == domain && it.completed }
            .map { "${it.domain}/${it.entityId}/${it.playerId}" }.sorted()
    }

    // Hosting

    private var shown by mutableStateOf<CoopScreen?>(null)

    /** Each root screen this ticket mounts the co-op item on, keyed by its [CoopScreen]. */
    @Composable
    private fun Root(screen: CoopScreen) {
        when (screen) {
            CoopScreen.COOKING -> CookingScreen(deps)
            CoopScreen.FISHING -> FishingScreen(deps, ShellTab.Checklists)
            CoopScreen.CRAFTING -> CraftingListScreen(deps)
            CoopScreen.SECRET_NOTES -> SecretNotesListScreen(deps, ShellTab.Checklists)
            CoopScreen.BOOKS -> BooksListScreen(deps)
            CoopScreen.QUESTS -> QuestsListScreen(deps, ShellTab.Checklists)
            CoopScreen.COMMUNITY_CENTER -> CommunityCenterScreen(deps, ShellTab.Checklists)
            CoopScreen.MUSEUM -> MuseumScreen(deps, ShellTab.Checklists)
            CoopScreen.RACCOON -> RaccoonListScreen(deps)
            CoopScreen.FISH_PONDS -> FishPondsRootScreen(deps, ShellTab.Farm)
            else -> error("ASV-412 mounts nothing on $screen")
        }
    }

    private fun host() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    shown?.let { screen -> key(screen) { Root(screen) } }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun show(screen: CoopScreen) {
        compose.runOnUiThread { shown = screen }
        compose.waitForIdle()
    }

    /** Runs every query Room was handed (its one thread is the store's), then lets the screen recompose. */
    private fun settle() {
        runBlocking { withTimeout(TIMEOUT) { withContext(room.io) {} } }
        compose.waitForIdle()
    }

    private fun count(tag: String): Int = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    /** Waits until the bar shows [chips] switchers and [badges] Shared badges (null-safe: counts, never one node). */
    private fun waitForChrome(chips: Int, badges: Int) {
        compose.waitUntil(TIMEOUT) {
            count(StardewPlayerSwitcherMetric.TEST_TAG) == chips && count(StardewSharedBadgeMetric.TEST_TAG) == badges
        }
    }

    // iOS CoopChromeTests:76

    /**
     * The six per-player screens carry the switcher and the four shared ones the Shared badge, only on a co-op farm; a
     * host-only farm's bars are as before.
     */
    @Test
    fun testEachScreenShowsItsChromeOnlyOnACoopFarm() {
        assertEquals(SWITCHER_SCREENS.toSet(), MOUNTED.filter { it.chrome == CoopChromeKind.SWITCHER }.toSet())
        assertEquals(BADGE_SCREENS.toSet(), MOUNTED.filter { it.chrome == CoopChromeKind.SHARED_BADGE }.toSet())
        host()
        for (screen in MOUNTED) {
            show(screen)
            // The bar has drawn: the screen's own title is there, so a missing chrome is not a frame too early.
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(TITLES.getValue(screen), substring = true)).fetchSemanticsNodes().isNotEmpty() }
            // The roster has loaded (one player) and every Room read the bar handed off has run: a missing chrome is the
            // host-only rule, not a roster still on its way.
            assertEquals(1, runBlocking { withTimeout(TIMEOUT) { coop.players(home).first() } }.size)
            settle()
            assertEquals("$screen: no switcher on a host-only farm", 0, count(StardewPlayerSwitcherMetric.TEST_TAG))
            assertEquals("$screen: no badge on a host-only farm", 0, count(StardewSharedBadgeMetric.TEST_TAG))
        }

        addSam()
        for (screen in MOUNTED) {
            show(screen)
            if (screen in SWITCHER_SCREENS) waitForChrome(chips = 1, badges = 0) else waitForChrome(chips = 0, badges = 1)
        }
    }

    // iOS CoopSwitcherStorageTests

    /** A fish caught with Sam viewed is Sam's only: the write looks Sam up once, at write time; the host's list is bare. */
    @Test
    fun testAFarmhandFishListResolvesThePlayerOnce() = runBlocking {
        addSam()
        view(SAM)
        val rows = guideData.fish().rows
        val model = FishingModel(rows, store, listOptions, farm().context.season, player)
        model.toggle(home, PUFFERFISH)

        assertEquals(listOf("${TrackerDomains.FISH}/$PUFFERFISH/$SAM"), completed(TrackerDomains.FISH))
        assertEquals(setOf(PUFFERFISH), withTimeout(TIMEOUT) { model.caught(home).first { it.isNotEmpty() } })
        view(PlayerRecord.hostId(home))
        assertEquals("the host caught nothing", emptySet<String>(), withTimeout(TIMEOUT) { model.caught(home).first { it.isEmpty() } })
    }

    // The ticket's cases

    /** A shared domain: a donation made with Sam viewed is stored under the host and shows whoever is viewed. */
    @Test
    fun aMuseumDonationShowsForEveryPlayer() = runBlocking {
        addSam()
        view(SAM)
        val museum = MuseumModel(store, guideData)
        val row = withTimeout(TIMEOUT) { museum.snapshot(farm()).first() }.entries.first()
        museum.toggle(farm(), row.id)

        assertEquals(listOf("${TrackerDomains.MUSEUM}/${row.id}/${ProgressScope.HOST}"), completed(TrackerDomains.MUSEUM))
        assertTrue(withTimeout(TIMEOUT) { museum.snapshot(farm()).first { s -> s.entries.first { it.id == row.id }.isCompleted } }.entries.isNotEmpty())
        view(PlayerRecord.hostId(home))
        assertTrue(museum.snapshot(farm()).first().entries.first { it.id == row.id }.isCompleted)
    }

    /** Crafting's box and a quest's box, ticked with Sam viewed, land on Sam's rows; the host's stay empty. */
    @Test
    fun aCraftingTickAndAQuestTickWithSamViewedLandOnSamsRows() = runBlocking {
        addSam()
        view(SAM)
        val scope = room.scope()
        val recipe = guideData.craftingRecipeRows().first().id
        val crafting = CraftingListModel.forCurrentFarm(guideData, store, listOptions, scope, player)
        withTimeout(TIMEOUT) { crafting.state.first { it.isLoaded } }
        crafting.toggleCrafted(recipe)
        assertEquals(listOf("${CraftingProgress.CRAFTING}/$recipe/$SAM"), completed(CraftingProgress.CRAFTING))

        val quests = QuestsListModel(QuestsSource.load(guideData, store, scope, player), listOptions, scope)
        withTimeout(TIMEOUT) { quests.state.first { it.isLoaded } }
        quests.toggle(INTRODUCTIONS)
        assertEquals(listOf("${QuestsDomains.QUEST}/$INTRODUCTIONS/$SAM"), completed(QuestsDomains.QUEST))
    }

    /**
     * Cooking's box after a switch to Sam: with the host viewed (Fried Egg cooked), switch to Sam, wait until the screen
     * shows Sam's values (Fried Egg not cooked), then tick it: the write lands on Sam's row, the host's is unchanged
     * (iOS: the rebuilt screen writes through the active-player store). Deterministic: it waits on what the screen shows.
     */
    @Test
    fun aCheckOffAfterASwitchToSam_landsOnSam() {
        addSam()
        runBlocking { withTimeout(TIMEOUT) { store.setCompleted(home, TrackerDomains.COOKED_DISHES, FRIED_EGG, true) } }
        host()
        show(CoopScreen.COOKING)
        compose.waitUntil(TIMEOUT) { friedEgg(cooked = true) }

        view(SAM)
        compose.waitUntil(TIMEOUT) { friedEgg(cooked = false) }
        compose.onNode(friedEggRow()).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
        compose.waitUntil(TIMEOUT) { friedEgg(cooked = true) }

        assertEquals(
            listOf("${TrackerDomains.COOKED_DISHES}/$FRIED_EGG/", "${TrackerDomains.COOKED_DISHES}/$FRIED_EGG/$SAM"),
            completed(TrackerDomains.COOKED_DISHES),
        )
    }

    /**
     * The helper a source is built with while the host is viewed (ASV-496: no shell flow at all). A write that took the
     * player captured when the source was built, or the player a read keyed on, lands on the host; one that asks
     * [CoopPlayers.viewedPlayerId] when it runs ([ChecklistPlayer.forWrite]) lands on Sam.
     */
    private val builtForHost = ChecklistPlayer(coop)

    /**
     * Cooking's write path, with no recomposition: the model is built and read with the host viewed, then Sam is viewed
     * (the stored preference only: nothing redraws), then the write runs. It
     * lands on Sam's row: the write looks the player up when it runs (iOS `farmhandID()` at write time,
     * `SDTrackerProgressService.swift:174-193, 233-250`), never the player the source or the screen was built with, and
     * never `viewedPlayer.value`.
     */
    @Test
    fun aCheckOffReadsTheViewedPlayerAtWriteTime() = runBlocking {
        addSam()
        val model = CookingModel(store, guideData, listOptions, builtForHost)
        val egg = withTimeout(TIMEOUT) { model.state(farm()).first() }.all.single { it.entityId == FRIED_EGG }
        assertFalse(egg.isCompleted)

        // The preference alone: no frame, no re-keyed read.
        assertTrue(coop.setViewedPlayer(home, SAM))
        model.toggle(farm(), egg)

        assertEquals(listOf("${TrackerDomains.COOKED_DISHES}/$FRIED_EGG/$SAM"), completed(TrackerDomains.COOKED_DISHES))
    }

    /** As [aCheckOffReadsTheViewedPlayerAtWriteTime], for Crafting's box (through its source's progress, `forWrite`). */
    @Test
    fun aCraftingTickReadsTheViewedPlayerAtWriteTime() = runBlocking {
        addSam()
        val recipe = guideData.craftingRecipeRows().first().id
        val crafting = CraftingListModel.forCurrentFarm(guideData, store, listOptions, room.scope(), builtForHost)
        withTimeout(TIMEOUT) { crafting.state.first { it.isLoaded } }

        assertTrue(coop.setViewedPlayer(home, SAM))
        crafting.toggleCrafted(recipe)

        assertEquals(listOf("${CraftingProgress.CRAFTING}/$recipe/$SAM"), completed(CraftingProgress.CRAFTING))
    }

    /** As [aCheckOffReadsTheViewedPlayerAtWriteTime], for a quest's box (the source's locked write, `forWrite`). */
    @Test
    fun aQuestTickReadsTheViewedPlayerAtWriteTime() = runBlocking {
        addSam()
        val scope = room.scope()
        val quests = QuestsListModel(QuestsSource.load(guideData, store, scope, builtForHost), listOptions, scope)
        withTimeout(TIMEOUT) { quests.state.first { it.isLoaded } }

        assertTrue(coop.setViewedPlayer(home, SAM))
        quests.toggle(INTRODUCTIONS)

        assertEquals(listOf("${QuestsDomains.QUEST}/$INTRODUCTIONS/$SAM"), completed(QuestsDomains.QUEST))
    }

    /**
     * Review of #244: a screen group's source lives in a `ViewModel`, which outlives an activity recreation (rotation, a
     * dark-mode or font change), while the shell's viewed-player `StateFlow` runs in the old activity's scope and
     * freezes with it. After a recreation, a switch must still re-key the Quests list: Sam's done quest shows ticked.
     */
    @Test
    fun aGroupSourceFollowsASwitchAfterTheActivityIsRecreated() {
        addSam()
        runBlocking { withTimeout(TIMEOUT) { store.setCompleted(home, QuestsDomains.QUEST, INTRODUCTIONS, true, SAM) } }
        // The first activity: its co-op service's shell flow runs in a scope that dies with it.
        val firstActivity = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val firstCoop = CoopPlayers(store, ActivePlayerPreference(preferences), firstActivity)
        var shell by mutableStateOf(
            ShellEnvironment(guideData, store, TestShell.composer, MutableStateFlow("Home Farm"), firstCoop, firstCoop.viewedPlayer()),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides shell) { QuestsListScreen(deps, ShellTab.Checklists) }
            }
        }
        compose.waitUntil(TIMEOUT) { introductions(done = false) }

        // Recreated: the old scope is gone, a new shell (new co-op service, new flow) is provided; the holder stays.
        firstActivity.cancel()
        val secondCoop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        compose.runOnUiThread {
            shell = ShellEnvironment(
                guideData, store, TestShell.composer, MutableStateFlow("Home Farm"), secondCoop, secondCoop.viewedPlayer(),
            )
        }
        compose.waitForIdle()

        assertTrue(runBlocking { withTimeout(TIMEOUT) { secondCoop.setViewedPlayer(home, SAM) } })
        compose.waitUntil(TIMEOUT) { introductions(done = true) }
    }

    private fun introductions(done: Boolean): Boolean {
        val row = hasTestTag("tracker.quests.$INTRODUCTIONS")
        return compose.onAllNodes(if (done) row and isSelected() else row and !isSelected()).fetchSemanticsNodes().isNotEmpty()
    }

    private fun friedEggRow() = hasTestTag(CookingListMetric.ROW_TAG) and hasContentDescription("Fried Egg, ", substring = true)

    private fun friedEgg(cooked: Boolean): Boolean {
        val matcher = if (cooked) friedEggRow() and isSelected() else friedEggRow() and !isSelected()
        return compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Sam's record id, and the `playerId` of Sam's progress rows. */
        const val SAM = "player-SAM"

        const val PUFFERFISH = "(O)128"
        const val INTRODUCTIONS = "introductions"

        /** Fried Egg's `legacyKey`, its `eventIds` entity. */
        const val FRIED_EGG = "28"

        val SWITCHER_SCREENS = listOf(
            CoopScreen.COOKING, CoopScreen.FISHING, CoopScreen.CRAFTING, CoopScreen.SECRET_NOTES, CoopScreen.BOOKS,
            CoopScreen.QUESTS,
        )
        val BADGE_SCREENS = listOf(CoopScreen.COMMUNITY_CENTER, CoopScreen.MUSEUM, CoopScreen.RACCOON, CoopScreen.FISH_PONDS)
        val MOUNTED = SWITCHER_SCREENS + BADGE_SCREENS

        /** Each root screen's bar title, which its bar's TalkBack label starts with. */
        val TITLES = mapOf(
            CoopScreen.COOKING to "Cooking",
            CoopScreen.FISHING to "Fishing",
            CoopScreen.CRAFTING to "Crafting",
            CoopScreen.SECRET_NOTES to "Secret Notes",
            CoopScreen.BOOKS to "Books",
            CoopScreen.QUESTS to "Quests",
            CoopScreen.COMMUNITY_CENTER to "Community Center",
            CoopScreen.MUSEUM to "Museum",
            CoopScreen.RACCOON to "Raccoon Requests",
            CoopScreen.FISH_PONDS to "Fish Ponds",
        )
    }
}
