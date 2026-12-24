package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.today.TodayRoute
import com.pickledgames.stardewvalleyguide.ui.today.TodayScreen
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules
import com.pickledgames.stardewvalleyguide.villagers.GiftsModel
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.Reaction
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-411: Today and the Villagers screens read and write the **viewed** player's rows (iOS `coop.tracker(for:)`,
 * `CoopPlayers.swift:317-323`), a write looking the player up when it runs (`CoopPlayers.viewedPlayerId`, iOS
 * `farmhandID()` in `SDTrackerProgressService.update`), and their root screens carry the co-op chrome (iOS
 * `CoopChromeTests.testEachScreenShowsItsChromeOnlyOnACoopFarm`, `CoopSwitcherStorageTests`), ported by name.
 *
 * Farm "Home" (current) with the host; Sam is added by a test that needs a co-op farm. The host is a real
 * [CoopPlayers] (the binding write-time rule needs one, not a bare flow), its viewed player the shell's
 * ([CoopPlayers.viewedPlayer]). Store writes run on [RoomTestDb.io] (no race is tested here). Tall, so every Friendship
 * row is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h6000dp-mdpi")
class CoopVillagersTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("coop-villagers-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val guide = GuideDataTestFiles.guideData()
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    private val environment = ShellEnvironment(
        guide, store, composer, farmName = MutableStateFlow(HOME_FARM), coop = coop, viewedPlayer = coop.viewedPlayer(),
    )
    private val listOptions = ListDisplayOptionsStore(
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() },
    )
    private val deps = VillagersDependencies(
        farmStore = store,
        guideData = guide,
        listDisplayOptions = listOptions,
        sprite = { 0 },
        openItem = {},
        farmName = environment.farmName,
        coop = coop,
    )

    /** Whether the screen is composed; [closeScreen] takes it away before the database closes. */
    private var composed by mutableStateOf(true)

    @After
    fun closeScreen() {
        // ASV-453 (as CoopChromeTest): no co-op write left holding the process-wide roster lock for the next test.
        compose.waitUntil(WAIT_MS) { !CoopPlayers.lockFor(home).isLocked }
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        preferences.edit().clear().commit()
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) { if (composed) content() }
            }
        }
        compose.waitForIdle()
    }

    private fun addSam(): PlayerRecord = timed { coop.addPlayer(home, "Sam") }

    /** Sam's progress `playerId` ([PlayerRecord.progressPlayerId]). */
    private fun PlayerRecord.pid(): String = PlayerRecord.progressPlayerId(id, home)

    private fun view(player: PlayerRecord) = timed { assertTrue(coop.setViewedPlayer(home, player.id)) }

    private fun setDate(day: Int, season: Season) = timed { store.updateContext(home, FarmContext(day = day, season = season)) }

    private fun hearts(playerId: String, villager: String = "Abigail"): Int? = db.getTrackerProgressDao().allRows(home)
        .singleOrNull { it.domain == TrackerDomains.FRIENDSHIP_HEARTS && it.entityId == villager && it.playerId == playerId }
        ?.intValue

    private fun switchers(): Int =
        compose.onAllNodes(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun badges(): Int =
        compose.onAllNodes(hasTestTag(StardewSharedBadgeMetric.TEST_TAG), useUnmergedTree = true).fetchSemanticsNodes().size

    /** The Friendship row of [id] as TalkBack reads it; null while it is not drawn. */
    private fun friendshipRow(id: String): String? =
        compose.onAllNodes(hasTestTag(FriendshipMetric.rowTag(id))).fetchSemanticsNodes().firstOrNull()
            ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    private fun editorHearts(): String? =
        compose.onAllNodes(hasTestTag(FriendshipEditorMetric.HEARTS_TAG)).fetchSemanticsNodes().singleOrNull()
            ?.config?.getOrNull(SemanticsProperties.StateDescription)

    /**
     * Waits (up to [WAIT_MS]) for [condition], running the Robolectric main looper each pass: Today's view model runs on
     * `Dispatchers.Main` (the looper), which the compose rule's own clock does not drive.
     */
    private fun awaitMain(condition: () -> Boolean) = compose.waitUntil(WAIT_MS) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    /** Opens the bar's switcher and chooses [player], as the user does. */
    private fun choose(player: PlayerRecord) {
        compose.waitUntil(WAIT_MS) { switchers() == 1 }
        compose.onNodeWithTag(StardewPlayerSwitcherMetric.TEST_TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(StardewPlayerSwitcherMetric.rowTag(player.id)).performClick()
        compose.waitForIdle()
        // ASV-453: the chip's switch holds the co-op lock on the main thread until its publish resumes there; return
        // only once it has let go and the farm views [player], so no blocking call of the test waits on it.
        compose.waitUntil(WAIT_MS) {
            !CoopPlayers.lockFor(home).isLocked && timed { coop.viewedPlayerId(home) } == player.pid()
        }
    }

    /** [block] on the test (main) thread, failing after [WAIT_MS] rather than blocking forever on a held lock (ASV-453). */
    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(WAIT_MS) { block() } }

    // iOS CoopSwitcherStorageTests

    /**
     * iOS `testSelectingBInTheSwitcherMakesTheFriendshipTrackerReadBsHearts`: Sam has 4 hearts with Abigail, the host
     * none. The tracker reads the host's ("Hearts not set"); choosing Sam in the bar's switcher re-reads Sam's (4 of 10);
     * choosing the host again reads the host's.
     */
    @Test
    fun testSelectingBInTheSwitcherMakesTheFriendshipTrackerReadBsHearts() {
        val sam = addSam()
        timed { FriendshipProgress(store, home, sam.pid()) { sam.pid() }.setHearts(4, "Abigail") }
        show { FriendshipScreen(deps, onOpenVillager = {}) }
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("Hearts not set") == true }

        choose(sam)
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("4 of 10 hearts") == true }

        choose(timed { coop.players(home).first() }.first { it.isHost })
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("Hearts not set") == true }
    }

    /** Sam's 4 hearts on Abigail never show while the host is viewed, and the host's 2 never while Sam is. */
    @Test
    fun samsFourHeartsOnAbigail_doNotShowForTheHost() {
        val sam = addSam()
        timed {
            FriendshipProgress(store, home, sam.pid()) { sam.pid() }.setHearts(4, "Abigail")
            FriendshipProgress(store, home) { ProgressScope.HOST }.setHearts(2, "Abigail")
        }
        show { FriendshipScreen(deps, onOpenVillager = {}) }
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("2 of 10 hearts") == true }
        assertFalse(friendshipRow("Abigail")!!.contains("4 of 10"))

        view(sam)
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("4 of 10 hearts") == true }
        assertFalse(friendshipRow("Abigail")!!.contains("2 of 10"))
    }

    /**
     * "Gave as gift today" on Abigail's page with Sam viewed writes one `friendshipGifts` stamp on Sam's row only; the
     * host's row is never written.
     */
    @Test
    fun gaveAsGiftToday_withSamViewed_writesSamsRowOnly() {
        setDate(5, Season.SUMMER)
        val sam = addSam()
        view(sam)
        show { VillagerDetailScreen("Abigail", deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {}) }
        val gift = timed { GiftsModel.load(guide) }.gifts("Abigail")[Reaction.LOVE].orEmpty().first().itemName
        val tile = compose.onNode(hasContentDescription(gift) and hasClickAction())
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription(gift) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        tile.performScrollTo()
        compose.waitForIdle()
        tile.performTouchInput { longClick() }
        try {
            compose.waitUntil(WAIT_MS) {
                compose.onAllNodes(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY)).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (_: ComposeTimeoutException) {
            fail("No menu after long-pressing $gift")
        }
        compose.onNode(hasText(VillagerDetailStrings.GAVE_GIFT_TODAY)).performClick()
        val today = FarmDate(5, Season.SUMMER, 1).absoluteDay
        compose.waitUntil(WAIT_MS) { giftRows().isNotEmpty() }
        compose.waitForIdle()
        assertEquals(listOf(sam.pid() to FriendshipRules.text(listOf(today))), giftRows())
    }

    private fun giftRows(): List<Pair<String, String?>> = db.getTrackerProgressDao().allRows(home)
        .filter { it.domain == TrackerDomains.FRIENDSHIP_GIFTS }.map { it.playerId to it.textValue }

    /**
     * Today's per-player reads follow the switch (iOS `reloadForPlayerSwitch` re-reads Today's root): on Alex's birthday
     * (Summer 13) Sam has already given Alex a gift, the host has not. Through the real host wiring
     * ([todayDependencies] with the helper's viewed player, ASV-496), Alex's birthday card offers a gift for the host, none for Sam,
     * and the host's again. (Android's Today has no talked-to count; its per-player friendship read is the gift log.)
     */
    @Test
    fun todaysFriendshipReadFollowsTheSwitch() {
        setDate(13, Season.SUMMER)
        val sam = addSam()
        val alex = timed { guide.villagers().rows.first { it.id == "Alex" } }
        val today = FarmDate(13, Season.SUMMER, 1).absoluteDay
        timed { assertTrue(FriendshipProgress(store, home, sam.pid()) { sam.pid() }.logGift(alex, today)) }
        // Held by a store the test clears, so the model's collectors stop before the database closes.
        val owner = ViewModelStore()
        val viewed = ChecklistPlayer(coop).viewed(store)
        val built = TodayViewModel(todayDependencies(store, guide, preferences, viewedPlayer = viewed) { null })
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = built as T
        }
        val model = ViewModelProvider(owner, factory)[TodayViewModel::class.java]
        try {
            fun alexCanGift(): Boolean? =
                model.state.value.snapshot?.birthdays?.firstOrNull { it.villagerId == "Alex" }?.canGiftToday
            // Today's screen draws the model's state, so the rule idles the main looper its collectors run on.
            show { TodayScreen(model) }
            awaitMain { alexCanGift() == true }

            view(sam)
            awaitMain { alexCanGift() == false }

            view(timed { coop.players(home).first() }.first { it.isHost })
            awaitMain { alexCanGift() == true }
        } finally {
            owner.clear()
        }
    }

    /**
     * PR #244 review: Today's view model outlives an activity re-creation, the shell's viewed-player flow does not (it is
     * kept hot in the old activity's `lifecycleScope`, which stops). Here the first shell's co-op service and flow live
     * in a scope the test then cancels, and a second shell (a new [CoopPlayers], a new flow) is provided to the same
     * Today root, as a rotation does. A switch made after that re-reads Today as Sam: the view model reads the farm's
     * own `CoopPlayers.viewedPlayer(farmId)` through the helper (ASV-496), never the frozen shell flow. With the first
     * shell's flow captured, Alex stayed giftable.
     */
    @Test
    fun afterARecreatedShell_aSwitchStillReloadsToday() {
        setDate(13, Season.SUMMER)
        val sam = addSam()
        val alex = timed { guide.villagers().rows.first { it.id == "Alex" } }
        timed {
            assertTrue(FriendshipProgress(store, home, sam.pid()) { sam.pid() }.logGift(alex, FarmDate(13, Season.SUMMER, 1).absoluteDay))
        }
        val oldScope = room.scope()
        val oldCoop = CoopPlayers(store, ActivePlayerPreference(preferences), oldScope)
        val oldShell = ShellEnvironment(guide, store, composer, coop = oldCoop, viewedPlayer = oldCoop.viewedPlayer())
        var shell by mutableStateOf(oldShell)
        var today: TodayViewModel? = null
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides shell) {
                    if (composed) {
                        val navController = rememberNavController()
                        TodayRoute(remember(navController) { ShellNavigator(navController) })
                        val model = androidx.lifecycle.viewmodel.compose.viewModel<TodayViewModel>(key = "today")
                        androidx.compose.runtime.SideEffect { today = model }
                    }
                }
            }
        }
        fun alexCanGift(): Boolean? =
            today?.state?.value?.snapshot?.birthdays?.firstOrNull { it.villagerId == "Alex" }?.canGiftToday
        awaitMain { alexCanGift() == true }

        // The re-creation: the old activity's scope stops (its flow freezes) and a new shell is drawn.
        compose.runOnIdle {
            oldScope.cancel()
            shell = environment
        }
        compose.waitForIdle()
        view(sam)
        awaitMain { alexCanGift() == false }
    }

    /**
     * The same re-creation on the Friendship tracker: its dependencies come from the shell drawn now
     * ([rememberVillagersDependencies]) and its source is remembered in the composition (no view model keeps the old
     * shell's flow), so a switch after the old shell's scope stopped re-reads the rows as Sam.
     */
    @Test
    fun afterARecreatedShell_aSwitchStillReloadsTheFriendshipRows() {
        val sam = addSam()
        timed { FriendshipProgress(store, home, sam.pid()) { sam.pid() }.setHearts(4, "Abigail") }
        val oldScope = room.scope()
        val oldCoop = CoopPlayers(store, ActivePlayerPreference(preferences), oldScope)
        var shell by mutableStateOf(
            ShellEnvironment(guide, store, composer, coop = oldCoop, viewedPlayer = oldCoop.viewedPlayer()),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides shell) {
                    if (composed) {
                        val navController = rememberNavController()
                        val navigator = remember(navController) { ShellNavigator(navController) }
                        FriendshipScreen(rememberVillagersDependencies(ShellTab.Villagers, navigator), onOpenVillager = {})
                    }
                }
            }
        }
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("Hearts not set") == true }

        compose.runOnIdle {
            oldScope.cancel()
            shell = environment
        }
        compose.waitForIdle()
        view(sam)
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("4 of 10 hearts") == true }
    }

    // The write looks the viewed player up when it runs (the binding orchestrator decision, iOS D1)

    /**
     * Friendship hearts stepper, deterministic: with the host viewed (2 hearts) the page shows the host's; the viewed
     * player becomes Sam (6 hearts) and the test waits until the page shows Sam's; then + writes 7 on Sam's row, and the
     * host's stays 2 (iOS: the rebuilt screen writes through the active-player store).
     */
    @Test
    fun aWriteAfterASwitchToSam_landsOnSam() {
        val sam = addSam()
        timed {
            FriendshipProgress(store, home) { ProgressScope.HOST }.setHearts(2, "Abigail")
            FriendshipProgress(store, home, sam.pid()) { sam.pid() }.setHearts(6, "Abigail")
        }
        show { FriendshipEditorScreen("Abigail", deps, onOpenVillager = {}) }
        compose.waitUntil(WAIT_MS) { editorHearts() == "2 of 10" }

        view(sam)
        compose.waitUntil(WAIT_MS) { editorHearts() == "6 of 10" }
        compose.onNodeWithTag(StardewHeartsStepper.PLUS_TAG, useUnmergedTree = true).performClick()

        compose.waitUntil(WAIT_MS) { hearts(sam.pid()) == 7 }
        compose.waitForIdle()
        assertEquals(7, hearts(sam.pid()))
        assertEquals(2, hearts(ProgressScope.HOST))
    }

    /**
     * The model's write path with no recomposition: the page's source is built with the host viewed (the key it drew),
     * then the viewed player becomes Sam with no screen to redraw, then the stepper writes. It lands on Sam's row, as
     * iOS's `farmhandID()` is read at write time (`SDTrackerProgressService.swift:174-193, 233-250`). A write that used
     * the player the source was built with (`FriendshipProgress(store, farm, playerId)` alone) landed on the host's.
     */
    @Test
    fun aWriteReadsTheViewedPlayerAtWriteTime() = timed {
        val sam = addSam()
        val abigail = guide.villagers().rows.first { it.id == "Abigail" }
        val model = FriendshipEditorModel(abigail, deps.friendshipProgress(home, ProgressScope.HOST))
        assertEquals(ProgressScope.HOST, coop.viewedPlayerId(home))

        assertTrue(coop.setViewedPlayer(home, sam.id))
        model.setStepper(4)

        assertEquals(4, hearts(sam.pid()))
        assertNull(hearts(ProgressScope.HOST))
    }

    // ASV-633: a box tapped before the list rebuilds for a switch

    /** The row's state as TalkBack reads it ("Done", "Not done"); null while it is not drawn. */
    private fun rowState(row: SemanticsMatcher): String? =
        compose.onAllNodes(row).fetchSemanticsNodes().singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    /**
     * A finger on the box at the row's leading edge (the row is one stop, so the box has no node of its own). Down and
     * up with no move between: a `click` would let a frame pass, and the list would rebuild before the tap lands.
     */
    private fun tapBox(row: SemanticsMatcher) = compose.onNode(row).performTouchInput {
        down(Offset((StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx(), centerY))
        up()
    }

    /**
     * Switches the viewed player to [player] with the screen's clock stopped, so the list on screen (and its model) is
     * still the one built for the old player when [whileStale] runs; then lets the screen rebuild.
     */
    private fun switchBeforeTheRebuild(player: PlayerRecord, whileStale: () -> Unit) {
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            view(player)
            whileStale()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    private fun completedRows(domain: String): Set<Pair<String, String>> = db.getTrackerProgressDao().allRows(home)
        .filter { it.domain == domain && it.completed }.mapTo(HashSet()) { it.playerId to it.entityId }

    /**
     * BACKLOG 15.12: the Friendship list drawn for the host, the viewed player becomes Sam, and the talked-to box is
     * tapped before the screen rebuilds. The tick lands on Sam's row only (iOS `farmhandID()` at write time). A list
     * that wrote for the player it was built with would tick the host's.
     */
    @Test
    fun theFriendshipListsBox_writesThePlayerViewedAtTapTime() {
        val sam = addSam()
        timed {
            FriendshipProgress(store, home) { ProgressScope.HOST }.setHearts(2, "Abigail")
            FriendshipProgress(store, home, sam.pid()) { sam.pid() }.setHearts(4, "Abigail")
        }
        show { FriendshipScreen(deps, onOpenVillager = {}) }
        val abigail = hasTestTag(FriendshipMetric.rowTag("Abigail"))
        compose.waitUntil(WAIT_MS) { friendshipRow("Abigail")?.contains("2 of 10 hearts") == true }

        switchBeforeTheRebuild(sam) {
            assertTrue("the list rebuilt before the tap", friendshipRow("Abigail")!!.contains("2 of 10 hearts"))
            tapBox(abigail)
        }

        compose.waitUntil(WAIT_MS) { completedRows(TrackerDomains.FRIENDSHIP_TALKED).isNotEmpty() }
        compose.waitForIdle()
        assertEquals(setOf(sam.pid() to "Abigail"), completedRows(TrackerDomains.FRIENDSHIP_TALKED))
        // And the rebuilt list is Sam's.
        compose.waitUntil(WAIT_MS) {
            friendshipRow("Abigail")?.contains("4 of 10 hearts") == true && rowState(abigail) == StardewComponentStrings.DONE
        }
    }

    /**
     * The same on the Heart events list: drawn for the host (who has seen Abigail's 4-heart event), the viewed player
     * becomes Sam, and the 2-heart event's box is tapped before the screen rebuilds. Only Sam gains a seen event.
     */
    @Test
    fun theHeartEventsListsBox_writesThePlayerViewedAtTapTime() {
        val sam = addSam()
        timed { HeartEventProgress(store, home, ProgressScope.HOST) { ProgressScope.HOST }.setSeen(134, true) }
        show { HeartEventsScreen(deps, onOpenEvent = {}) }
        fun eventRow(hearts: Int) =
            hasTestTag(HeartEventsMetric.ROW_TAG) and hasContentDescription("Abigail, $hearts hearts")
        compose.waitUntil(WAIT_MS) {
            rowState(eventRow(2)) == StardewComponentStrings.NOT_DONE && rowState(eventRow(4)) == StardewComponentStrings.DONE
        }

        switchBeforeTheRebuild(sam) {
            assertEquals("the list rebuilt before the tap", StardewComponentStrings.DONE, rowState(eventRow(4)))
            tapBox(eventRow(2))
        }

        val hostsOwn = ProgressScope.HOST to HeartEventProgress.entityId(134)
        compose.waitUntil(WAIT_MS) { completedRows(TrackerDomains.VILLAGER_EVENT_IDS) != setOf(hostsOwn) }
        compose.waitForIdle()
        assertEquals(
            setOf(hostsOwn, sam.pid() to HeartEventProgress.entityId(133)),
            completedRows(TrackerDomains.VILLAGER_EVENT_IDS),
        )
        // And the rebuilt list is Sam's.
        compose.waitUntil(WAIT_MS) { rowState(eventRow(4)) == StardewComponentStrings.NOT_DONE }
    }

    // iOS CoopChromeTests

    /**
     * iOS `testEachScreenShowsItsChromeOnlyOnACoopFarm`, for this ticket's screens: Today, Friendship and Heart events
     * (root screens) draw no co-op item on a single-player farm and the player switcher on a co-op farm, never the
     * Shared badge; the villager page, the Friendship page and one villager's events (pushed pages) draw none.
     */
    @Test
    fun testEachScreenShowsItsChromeOnlyOnACoopFarm() {
        var screen by mutableStateOf(Screen.TODAY)
        show {
            val navController = rememberNavController()
            val navigator = remember(navController) { ShellNavigator(navController) }
            when (screen) {
                Screen.TODAY -> TodayRoute(navigator)
                Screen.FRIENDSHIP -> FriendshipScreen(deps, onOpenVillager = {})
                Screen.HEART_EVENTS -> HeartEventsScreen(deps, onOpenEvent = {})
                Screen.VILLAGER -> VillagerDetailScreen("Abigail", deps, onOpenSchedule = {}, onOpenEvents = {}, onOpenChildren = {})
                Screen.FRIENDSHIP_PAGE -> FriendshipEditorScreen("Abigail", deps, onOpenVillager = {})
                Screen.VILLAGER_EVENTS -> HeartEventsScreen(deps, onOpenEvent = {}, villagerName = "Abigail")
            }
        }
        fun each(expected: (Screen) -> Int) = Screen.entries.forEach { shown ->
            compose.runOnIdle { screen = shown }
            if (expected(shown) == 1) compose.waitUntil(WAIT_MS) { switchers() == 1 }
            compose.waitForIdle()
            assertEquals("switcher on $shown", expected(shown), switchers())
            assertEquals("badge on $shown", 0, badges())
        }

        each { 0 }
        addSam()
        each { if (it.isRoot) 1 else 0 }
    }

    private enum class Screen(val isRoot: Boolean) {
        TODAY(true), FRIENDSHIP(true), HEART_EVENTS(true), VILLAGER(false), FRIENDSHIP_PAGE(false), VILLAGER_EVENTS(false)
    }

    private companion object {
        const val HOME_FARM = "Home Farm"
        const val WAIT_MS = 120_000L
    }
}
