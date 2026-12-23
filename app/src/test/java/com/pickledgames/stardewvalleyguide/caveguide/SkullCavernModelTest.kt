package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel.Count
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ASV-573: [SkullCavernModel] over a Room [FarmStore] and the shipped planner, Qi and rules tables. Ports iOS
 * `SkullCavernScreenTests` (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/SkullCavernScreenTests.swift` at
 * `034ccf35`) by name: the model cases at `:82-406` with iOS's figures and strings. iOS's rendered cases (the root's
 * rows, the card, the count row and the banner as VoiceOver elements) are the screen's (ASV-574). iOS's one store
 * switching farms is a model per farm id here; iOS's "not through the check-off store" assertions are
 * [SkullCavernProgressTest.noKitOrLuckWriteReportsACheckOff]'s. The loading state and the stepper-keeps-luck cases are Android's.
 *
 * iOS's writes reload synchronously; here a write lands through the store's flow, so every read of the state waits
 * ([settled]) until the state shows what the store holds now.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SkullCavernModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("skull-cavern-model-test-farm", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences("skull-cavern-model-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** A fresh display-options store per test (iOS `freshDisplayOptions()`). */
    private val displayOptions = ListDisplayOptionsStore(listPreferences)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm: Long = timed { store.createFarm("A", FarmType.Standard) }

    /** The items the rows asked the host to open, in order (iOS `opened`). */
    private val opened: MutableList<String> = CopyOnWriteArrayList()

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun model(
        tables: CaveGuideTables = REAL,
        farmId: Long = farm,
        scope: CoroutineScope = room.scope(Dispatchers.Default),
    ) = SkullCavernModel(
        tables = tables,
        store = store,
        farmId = farmId,
        displayOptions = displayOptions,
        scope = scope,
        openItem = { opened += it },
    )

    private fun storedKit(farmId: Long = farm): RunKit = timed { SkullCavernProgress(store, farmId).observe().first() }

    private fun storedDeepest(farmId: Long = farm): Int =
        timed { MinesProgress(store, farmId).observe().first() }.deepestFloor

    /**
     * The loaded state once it shows what the store and the list's choices hold now (iOS's synchronous `reload()`):
     * the stored kit clamped, the Mines banner for the stored deepest floor, the search and the sort.
     */
    private fun SkullCavernModel.settled(): SkullCavernState {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val kit = SkullCavernModel.clamped(storedKit(farmId))
            val locked = storedDeepest(farmId) < MinesState.MAX_FLOOR
            val value = state.value
            if (value.isLoaded && value.kit == kit && (value.lockedBanner != null) == locked &&
                value.search == search.value && value.options == menu.options.value
            ) {
                return value
            }
            if (System.currentTimeMillis() >= end) fail("never settled: $value")
            Thread.sleep(10)
        }
    }

    private val SkullCavernModel.now: SkullCavernState get() = settled()

    private fun SkullCavernModel.set(count: Count, value: Long) = timed { setCount(count, value) }

    private fun SkullCavernModel.up(count: Count) = timed { increment(count) }

    private fun SkullCavernModel.down(count: Count) = timed { decrement(count) }

    private fun SkullCavernModel.luck(tier: LuckTier) = timed { setLuck(tier) }

    private fun SkullCavernModel.searchFor(text: String) {
        search.value = text
    }

    private fun SkullCavernModel.selectAToZ() {
        menu.sections.first { it.title == "Sort" }.choices.first { it.title == "A–Z" }.select()
    }

    /** The demo kit: neutral luck, 10 staircases, 6 bombs. */
    private fun demoKit(model: SkullCavernModel) {
        model.luck(LuckTier.NEUTRAL)
        model.set(Count.STAIRCASES, 10)
        model.set(Count.BOMBS, 6)
    }

    // AC1: every stepper moves the estimate, the breakdown and the Qi badges

    @Test
    fun theDemoKitShowsFloor14WithItsBreakdownAndShortBadges() {
        val model = model()
        demoKit(model)
        val state = model.now
        assertEquals("Floor 14", state.estimate.floorText)
        assertEquals(
            listOf(
                "Staircases: 10 → 10 floors",
                "Explosives: 0 cherry bombs × 1 + 6 bombs × 2 + 0 mega bombs × 4 = 12 cherry-bomb equivalents",
                "12 ÷ 3 per floor (Ordinary luck) → 4 floors (rounded down)",
                "Estimate: 10 + 4 = floor 14",
                "Food (app heuristic, 1 serving per 10 floors): 2 recommended, 0 packed",
            ),
            state.estimate.breakdown,
        )
        assertEquals("Pack at least 2 servings of food for this depth", state.estimate.foodWarning)
        assertEquals(
            "the Skull Cavern's targets only, in the table's order",
            listOf("Qi's Challenge", "Qi's Hungry Challenge", "Skull Cavern Invasion"),
            state.qiRows.map { it.title },
        )
        assertEquals(listOf("Short", "Short", "Short"), state.qiRows.map { it.badge })
        assertEquals("Floor 25 · Quest · 10,000g, sent by mail the next day", state.qiRows.first().subtitle)
    }

    @Test
    fun eachStepperUpdatesTheEstimateAndBreakdownText() {
        val model = model()
        demoKit(model)
        // Each count's step, and the floor and breakdown line it must move.
        val steps = listOf(
            Step(Count.STAIRCASES, 11, "Floor 15", "Staircases: 11 → 11 floors"),
            Step(
                Count.CHERRY_BOMBS, 3, "Floor 16",
                "Explosives: 3 cherry bombs × 1 + 6 bombs × 2 + 0 mega bombs × 4 = 15 cherry-bomb equivalents",
            ),
            Step(
                Count.BOMBS, 9, "Floor 18",
                "Explosives: 3 cherry bombs × 1 + 9 bombs × 2 + 0 mega bombs × 4 = 21 cherry-bomb equivalents",
            ),
            Step(
                Count.MEGA_BOMBS, 3, "Floor 22",
                "Explosives: 3 cherry bombs × 1 + 9 bombs × 2 + 3 mega bombs × 4 = 33 cherry-bomb equivalents",
            ),
        )
        for ((count, value, floor, line) in steps) {
            val before = model.now.estimate.breakdown
            model.set(count, value)
            val state = model.now
            assertEquals("$count row did not follow", value, state.countRows.first { it.count == count }.value)
            assertEquals("$count did not move the estimate", floor, state.estimate.floorText)
            assertTrue("$count: ${state.estimate.breakdown}", line in state.estimate.breakdown)
            assertNotEquals(before, state.estimate.breakdown)
        }
        // Food moves the food line and the warning, not the floor.
        model.set(Count.FOOD_SERVINGS, 3)
        assertEquals("Floor 22", model.now.estimate.floorText)
        assertEquals(
            "Food (app heuristic, 1 serving per 10 floors): 3 recommended, 3 packed",
            model.now.estimate.breakdown.last(),
        )
        assertNull("three servings cover floor 22", model.now.estimate.foodWarning)
        model.down(Count.FOOD_SERVINGS)
        assertEquals("Pack at least 3 servings of food for this depth", model.now.estimate.foodWarning)
        // The increment and decrement the stepper calls.
        model.up(Count.STAIRCASES)
        assertEquals("Floor 23", model.now.estimate.floorText)
        model.down(Count.STAIRCASES)
        assertEquals("Floor 22", model.now.estimate.floorText)
        // Luck is an input too: very good luck takes 2 per floor.
        model.luck(LuckTier.VERY_GOOD)
        assertEquals("Floor 27", model.now.estimate.floorText)
        assertTrue("33 ÷ 2 per floor (Very lucky day) → 16 floors (rounded down)" in model.now.estimate.breakdown)
    }

    @Test
    fun theQiBadgesFollowTheSteppers() {
        val model = model()
        demoKit(model)
        assertEquals(listOf("Short", "Short", "Short"), model.now.qiRows.map { it.badge })
        model.set(Count.STAIRCASES, 16) // 20: 80% of 25
        assertEquals(listOf("Stretch", "Short", "Short"), model.now.qiRows.map { it.badge })
        model.set(Count.MEGA_BOMBS, 2) // 12 + 8 = 20 → 6 floors: 22
        assertEquals("Floor 22", model.now.estimate.floorText)
        model.set(Count.CHERRY_BOMBS, 7) // 27 → 9 floors: 25
        assertEquals(listOf("On track", "Short", "Short"), model.now.qiRows.map { it.badge })
        model.set(Count.STAIRCASES, 75) // 84: 80% of 100
        assertEquals(listOf("On track", "Stretch", "Stretch"), model.now.qiRows.map { it.badge })
        model.set(Count.BOMBS, 54) // 7 + 108 + 8 = 123 → 41: 116
        assertEquals(listOf("On track", "On track", "On track"), model.now.qiRows.map { it.badge })
        model.set(Count.STAIRCASES, 0)
        model.set(Count.BOMBS, 0)
        model.set(Count.MEGA_BOMBS, 0)
        model.set(Count.CHERRY_BOMBS, 0)
        assertEquals(listOf("Short", "Short", "Short"), model.now.qiRows.map { it.badge })
    }

    // Clamping (iOS SVG-495 delta)

    @Test
    fun countsClampAtTheScreenSoNoSaturatedFigureIsShown() {
        val model = model()
        model.set(Count.BOMBS, 5_000)
        assertEquals(999L, model.now.kit.bombs)
        assertEquals("the stored kit is not clamped", 999L, storedKit().bombs)
        model.set(Count.STAIRCASES, -3)
        assertEquals(0L, model.now.kit.staircases)
        model.down(Count.MEGA_BOMBS)
        assertEquals(0L, model.now.kit.megaBombs)

        // A kit stored past the range (by an older build, or by hand) reads back clamped.
        timed {
            SkullCavernProgress(store, farm).setLastKit(
                RunKit(
                    staircases = Long.MAX_VALUE, cherryBombs = Long.MAX_VALUE, bombs = Long.MAX_VALUE,
                    megaBombs = Long.MAX_VALUE, foodServings = Long.MAX_VALUE,
                ),
            )
        }
        val state = model.now
        assertEquals(listOf(999L, 999L, 999L, 999L, 999L), state.countRows.map { it.value })
        val text = (listOf(state.estimate.floorText) + state.estimate.breakdown).joinToString("\n")
        assertFalse(text, text.contains("${Long.MAX_VALUE}"))
        assertEquals("999 + (999 + 1998 + 3996) ÷ 3", "Floor 3330", state.estimate.floorText)
        // A step counts from the clamped stored value, not the raw one.
        model.down(Count.BOMBS)
        assertEquals("a step started from the raw stored count", 998L, storedKit().bombs)
    }

    // AC2: the locked banner

    @Test
    fun theLockedBannerShowsAtDeepest119AndHidesAt120() {
        val mines = MinesProgress(store, farm)
        timed { mines.setDeepestFloor(119) }
        val model = model()
        assertEquals("Reach the bottom of the Mines for the Skull Key", model.now.lockedBanner)
        val key = assertNotNullAndGet(model.skullKey)
        assertEquals("Skull Key", key.name)
        model.openItem(key.id)
        assertEquals(listOf("(UNSOURCED)SkullKey"), opened)
        demoKit(model)
        assertEquals("the planner is usable under the banner", "Floor 14", model.now.estimate.floorText)

        timed { mines.setDeepestFloor(120) }
        assertNull(model.now.lockedBanner)
        assertNull(model().now.lockedBanner)
        timed { mines.setDeepestFloor(119) }
        assertNotNull(model.now.lockedBanner)
    }

    // AC3: the number is never unlabelled

    @Test
    fun theEstimateTitleAndTheHeuristicDisclosureAreInTheOutputModel() {
        val model = model()
        demoKit(model)
        val card = model.now.estimate
        assertEquals("Estimate", card.title)
        assertEquals("An app heuristic, not game data", card.caption)
        assertEquals("How this is estimated", card.disclosureTitle)
        assertTrue(card.disclosureText.startsWith("This is an app heuristic, not game data."))
        assertEquals("Estimate: Floor 14", card.accessibilityLabel)
        // With nothing packed the card is still labelled.
        model.set(Count.STAIRCASES, 0)
        model.set(Count.BOMBS, 0)
        assertEquals("Estimate", model.now.estimate.title)
        assertEquals("Floor 0", model.now.estimate.floorText)
    }

    // Persistence: kit per farm, luck daily

    @Test
    fun theKitPersistsPerFarmAndLuckResetsOnTheDayAdvance() {
        DailyDomainRegistrations.registerAll()
        val model = model()
        demoKit(model)
        model.luck(LuckTier.VERY_GOOD)
        assertEquals("Very lucky day", model.now.luckText)
        assertNotNull(
            "the kit did not reach the farm's skullCavern row",
            timed { store.slots(farm, CaveGuideDomains.SKULL_CAVERN, SkullCavernProgress.LAST_KIT_ID).textValue },
        )
        assertEquals(
            "the luck did not reach the farm's skullLuck row",
            setOf("luck.veryGood"),
            timed { store.completedIds(farm, CaveGuideDomains.SKULL_LUCK).first() },
        )

        // A new screen (a relaunch) reads the kit and luck back.
        val again = model()
        assertEquals(RunKit(luck = LuckTier.VERY_GOOD, staircases = 10, bombs = 6), again.now.kit)
        assertEquals("Floor 16", again.now.estimate.floorText)

        // Farm B starts empty; A is intact.
        val farmB = timed { store.createFarm("B", FarmType.Standard) }
        val onFarmB = model(farmId = farmB)
        assertEquals("farm A's kit leaked to farm B", RunKit.EMPTY, onFarmB.now.kit)
        onFarmB.set(Count.BOMBS, 2)
        assertEquals("farm A lost its kit", 6L, model().now.kit.bombs)

        // The app's day advance: luck back to neutral, the counts stay.
        timed { store.advanceDay(farm) }
        val state = model.now
        assertEquals("the day advance left the luck", LuckTier.NEUTRAL, state.kit.luck)
        assertEquals("Ordinary luck", state.luckText)
        assertEquals("the day advance cleared the kit", 10L, state.kit.staircases)
        assertEquals("Floor 14", state.estimate.floorText)
    }

    @Test
    fun theLuckPickerOffersTheFiveTiersInTheTablesWords() {
        val model = model()
        assertEquals(
            listOf("Very lucky day", "Lucky day", "Ordinary luck", "Unlucky day", "Very unlucky day"),
            model.luckChoices.map { it.label },
        )
        assertEquals(
            listOf(LuckTier.VERY_GOOD, LuckTier.GOOD, LuckTier.NEUTRAL, LuckTier.BAD, LuckTier.VERY_BAD),
            model.luckChoices.map { it.tier },
        )
        for (choice in model.luckChoices) {
            model.luck(choice.tier)
            assertEquals(choice.label, model.now.luckText)
            assertEquals(choice.tier, storedKit().luck)
        }
    }

    /** iOS B1: the breakdown names the luck by the picker's own label, never the engine's tier name. */
    @Test
    fun theBreakdownNamesEachLuckTierByItsLabel() {
        val model = model()
        demoKit(model)
        // 12 cherry-bomb equivalents at each tier's divisor: 6 bombs × 2.
        val expected = listOf(
            Triple(LuckTier.VERY_GOOD, "Very lucky day", "12 ÷ 2 per floor (Very lucky day) → 6 floors (rounded down)"),
            Triple(LuckTier.GOOD, "Lucky day", "12 ÷ 2 per floor (Lucky day) → 6 floors (rounded down)"),
            Triple(LuckTier.NEUTRAL, "Ordinary luck", "12 ÷ 3 per floor (Ordinary luck) → 4 floors (rounded down)"),
            Triple(LuckTier.BAD, "Unlucky day", "12 ÷ 4 per floor (Unlucky day) → 3 floors (rounded down)"),
            Triple(
                LuckTier.VERY_BAD, "Very unlucky day", "12 ÷ 4 per floor (Very unlucky day) → 3 floors (rounded down)",
            ),
        )
        for ((tier, label, line) in expected) {
            model.luck(tier)
            val state = model.now
            assertEquals(label, state.luckText)
            assertTrue("$tier: ${state.estimate.breakdown}", line in state.estimate.breakdown)
            val text = state.estimate.breakdown.joinToString("\n")
            assertFalse("a raw tier name reached the screen: $text", text.contains("${tier.raw} luck"))
        }
    }

    /** iOS N3: a missing planner table plans with no weights, and shows no "÷ 0 per floor" line. */
    @Test
    fun aMissingPlannerTablePlansWithNoWeightsAndShowsNoZeroDivisor() {
        val model = model(tables = REAL.copy(caveAreas = REAL.caveAreas.copy(skullCavernPlannerConstants = null)))
        model.set(Count.STAIRCASES, 10)
        model.set(Count.BOMBS, 6)
        assertEquals("no weights: the bombs add no floors", "Floor 10", model.now.estimate.floorText)
        val text = model.now.estimate.breakdown.joinToString("\n")
        assertFalse(text, text.contains("÷"))
        assertFalse(text, text.contains("per floor"))
        assertEquals(
            listOf(
                "Staircases: 10 → 10 floors",
                "Estimate: 10 + 0 = floor 10",
                "Food (app heuristic, 1 serving per 10 floors): 1 recommended, 0 packed",
            ),
            model.now.estimate.breakdown,
        )
        // Weights but no divisor for today's luck: the explosives stay, the divisor line goes.
        val constants = REAL.caveAreas.skullCavernPlannerConstants!!.copy(
            cherryEquivalentsPerFloor = mapOf(LuckTier.GOOD to 2),
        )
        val partial =
            model(tables = REAL.copy(caveAreas = REAL.caveAreas.copy(skullCavernPlannerConstants = constants)))
        assertTrue(partial.now.estimate.breakdown.any { it.startsWith("Explosives:") })
        assertFalse(partial.now.estimate.breakdown.joinToString("").contains("÷"))
    }

    /** iOS B2: a search that leaves no target is `ListEmptyState.noMatches`; its tap clears the search. */
    @Test
    fun aSearchWithNoTargetShowsTheSharedNoMatchesStateAndItsTapClearsTheSearch() {
        val model = model()
        assertNull(model.now.qiEmptyState)
        model.searchFor("zzz")
        assertEquals(emptyList<SkullCavernModel.QiRow>(), model.now.qiRows)
        assertEquals(ListEmptyState.NoMatches, model.now.qiEmptyState)
        val state = assertNotNullAndGet(model.now.qiEmptyState)
        model.resolve(state)
        assertEquals("", model.search.value)
        assertNull(model.now.qiEmptyState)
        assertEquals(3, model.now.qiRows.size)
        model.searchFor("   ")
        assertNull("a blank search filters nothing", model.now.qiEmptyState)
    }

    // Item labels

    @Test
    fun eachExplosiveAndStaircaseLabelOpensItsItem() {
        val model = model()
        val rows = model.now.countRows
        assertEquals(listOf("Staircase", "Cherry Bomb", "Bomb", "Mega Bomb", "Food servings"), rows.map { it.title })
        for (row in rows) model.open(row)
        assertEquals("food opens nothing", listOf("(BC)71", "(O)286", "(O)287", "(O)288"), opened.toList())
        assertEquals(
            listOf(
                listOf("Open Staircase"), listOf("Open Cherry Bomb"), listOf("Open Bomb"), listOf("Open Mega Bomb"),
                emptyList(),
            ),
            rows.map { it.actionNames },
        )
    }

    // The Qi list (`Patterns/List`)

    @Test
    fun theQiListSortsAndSearchesUnderItsListId() {
        val model = model()
        assertEquals("caveGuide.qiTargets", SkullCavernModel.LIST_ID)
        assertEquals("Search targets", SkullCavernModel.PLACEHOLDER)
        assertEquals(
            "nothing completes, so no hide-completed section", listOf("Sort"), model.menu.sections.map { it.title },
        )
        model.selectAToZ()
        assertEquals(ListSort.ALPHABETICAL, displayOptions.options("caveGuide.qiTargets").sort)
        // The real rows' order is also A–Z; aToZOrdersByName pins the reordering.
        assertEquals(
            listOf("Qi's Challenge", "Qi's Hungry Challenge", "Skull Cavern Invasion"),
            model.now.qiRows.map { it.title },
        )
        val fresh = model()
        assertEquals("a new screen did not read the saved sort", ListSort.ALPHABETICAL, fresh.menu.options.value.sort)

        model.searchFor("invasion")
        assertEquals(listOf("Skull Cavern Invasion"), model.now.qiRows.map { it.title })
        model.searchFor("quest")
        assertEquals("the subtitle is searched", listOf("Qi's Challenge"), model.now.qiRows.map { it.title })
        model.searchFor("zzz")
        assertEquals(emptyList<SkullCavernModel.QiRow>(), model.now.qiRows)
        // Device-wide: another farm keeps the sort.
        val farmB = timed { store.createFarm("B", FarmType.Standard) }
        assertEquals(ListSort.ALPHABETICAL, model(farmId = farmB).menu.options.value.sort)
    }

    @Test
    fun aToZOrdersByName() {
        val targets = listOf(
            QiFloorTarget(
                id = "b", source = QiFloorTarget.Source.QUEST, sourceId = "Beta",
                cave = QiFloorTarget.Cave.SKULL_CAVERN, targetFloor = 10, dangerous = false, timeLimitDays = null,
                reward = "r",
            ),
            QiFloorTarget(
                id = "a", source = QiFloorTarget.Source.SPECIAL_ORDER, sourceId = "Alpha",
                cave = QiFloorTarget.Cave.SKULL_CAVERN, targetFloor = 20, dangerous = true, timeLimitDays = 7,
                reward = "r",
            ),
            QiFloorTarget(
                id = "c", source = QiFloorTarget.Source.QUEST, sourceId = "aardvark",
                cave = QiFloorTarget.Cave.SKULL_CAVERN, targetFloor = 30, dangerous = false, timeLimitDays = null,
                reward = "r",
            ),
        )
        val model = model(
            tables = REAL.copy(caveAreas = REAL.caveAreas.copy(skullCavernRules = null, qiFloorTargets = targets)),
        )
        assertEquals("in-game is the table's order", listOf("Beta", "Alpha", "aardvark"), model.now.qiRows.map { it.title })
        assertEquals("Floor 20 · Special order · Dangerous · 7 days · r", model.now.qiRows[1].subtitle)
        model.selectAToZ()
        // Case-sensitive, as Swift's `String <`: capitals sort before lowercase.
        assertEquals(listOf("Alpha", "Beta", "aardvark"), model.now.qiRows.map { it.title })
    }

    @Test
    fun factsAreTheRulesTables() {
        val model = model()
        assertEquals(REAL.caveAreas.skullCavernRules?.facts, model.facts)
        assertFalse(model.facts.isEmpty())
    }

    // Android's

    /** LANES rule 6: until the farm's rows are read once, the state says so and holds no rows (the header alone). */
    @Test
    fun theStateIsNotLoadedUntilTheFarmsRowsAreRead() {
        val dispatcher = StandardTestDispatcher()
        val model = model(scope = room.scope(dispatcher))
        val before = model.state.value
        assertFalse(before.isLoaded)
        assertEquals(emptyList<SkullCavernModel.CountRow>(), before.countRows)
        assertEquals(emptyList<SkullCavernModel.QiRow>(), before.qiRows)
        assertNull(before.lockedBanner)
        assertEquals("Floor 0", before.estimate.floorText)

        val end = System.currentTimeMillis() + TIMEOUT
        while (!model.state.value.isLoaded && System.currentTimeMillis() < end) {
            dispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(10)
        }
        val loaded = model.state.value
        assertTrue("never loaded", loaded.isLoaded)
        assertEquals(5, loaded.countRows.size)
        assertEquals(3, loaded.qiRows.size)
        assertEquals("Reach the bottom of the Mines for the Skull Key", loaded.lockedBanner)
        assertEquals("Ordinary luck", loaded.luckText)
    }

    /**
     * A stepper tap never resets today's luck: each step writes the count into the kit stored now and leaves the luck
     * rows alone. The model's state never loads here (its dispatcher is never run), so a step built from the drawn kit
     * would write the empty kit's neutral luck over today's, and two quick taps would step once.
     */
    @Test
    fun aStepperTapNeverResetsTodaysLuck() {
        val dispatcher = StandardTestDispatcher()
        val drawnNothing = model(scope = room.scope(dispatcher))
        drawnNothing.luck(LuckTier.VERY_GOOD)
        drawnNothing.up(Count.STAIRCASES)
        drawnNothing.up(Count.STAIRCASES)
        drawnNothing.set(Count.BOMBS, 6)
        drawnNothing.down(Count.BOMBS)
        assertFalse("the drawn state moved", drawnNothing.state.value.isLoaded)
        assertEquals(RunKit(luck = LuckTier.VERY_GOOD, staircases = 2, bombs = 5), storedKit())
        assertEquals(setOf("luck.veryGood"), timed { store.completedIds(farm, CaveGuideDomains.SKULL_LUCK).first() })

        // On a live screen too: the luck shown stays through every stepper.
        val model = model()
        model.luck(LuckTier.BAD)
        for (count in Count.entries) {
            model.up(count)
            model.down(count)
            model.set(count, 4)
            assertEquals("$count reset the luck", "Unlucky day", model.now.luckText)
        }
        assertEquals(LuckTier.BAD, storedKit().luck)
    }

    /**
     * ASV-630 (BACKLOG 16.3.4): two screens' steppers tapped at once, on two real threads over separate [FarmStore]s. A
     * Room query callback holds each tap's luck read (the read after the kit's text, [LUCK_READ]) until both have
     * arrived (or [GATE_SECONDS] pass), so both have read the kit's text before either writes it. Under the per-farm
     * lock the second tap reads only after the first wrote. With the lock removed both read the empty kit, and the
     * second write drops the first tap. The models' state is never collected (a dispatcher nothing runs), so no query of
     * theirs outlives the database.
     */
    @Test
    fun twoStepperTapsOnTwoThreadsBothLand() {
        val reads = CountDownLatch(2)
        val armed = AtomicBoolean(false)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback(
                { sql, args ->
                    if (armed.get() && sql.startsWith(LUCK_READ) && CaveGuideDomains.SKULL_LUCK in args && reads.count > 0) {
                        reads.countDown()
                        reads.await(GATE_SECONDS, TimeUnit.SECONDS)
                    }
                },
                Runnable::run,
            )
            .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingFarm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            fun racingStore() = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            fun racingModel() = SkullCavernModel(
                tables = REAL,
                store = racingStore(),
                farmId = racingFarm,
                displayOptions = displayOptions,
                scope = CoroutineScope(StandardTestDispatcher()),
                openItem = {},
            )
            val taps = listOf(Count.STAIRCASES, Count.BOMBS).map { racingModel() to it }
            armed.set(true)
            val writers = taps.map { (model, count) ->
                pool.submit { runBlocking(Dispatchers.IO) { model.increment(count) } }
            }
            writers.forEach { it.get(20, TimeUnit.SECONDS) }
            assertEquals("both taps reached the gate", 0L, reads.count)
            val stored = timed { SkullCavernProgress(racingStore(), racingFarm).observe().first() }
            assertEquals("a tap was lost: both read the empty kit", RunKit(staircases = 1, bombs = 1), stored)
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    private data class Step(val count: Count, val value: Long, val floor: String, val line: String)

    private fun <T : Any> assertNotNullAndGet(value: T?): T {
        assertNotNull(value)
        return value!!
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** `TrackerProgressDao.rowsOfDomainNow`, [SkullCavernProgress.update]'s read of the luck flags. */
        const val LUCK_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? ORDER BY entityId, playerId"

        /** How long the race gate holds a read, as `SkullCavernProgressTest`. */
        const val GATE_SECONDS = 3L

        val REAL: CaveGuideTables by lazy { runBlocking { CaveGuideTables.of(GuideDataTestFiles.guideData()) } }
    }
}
