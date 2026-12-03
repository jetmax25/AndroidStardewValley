package com.pickledgames.stardewvalleyguide.monsters

import android.app.Application
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [KillGoalsModel] (ASV-302) over [MonstersFixtures] and a Room in-memory store: ports of iOS
 * `EradicationViewModelTests` (`Packages/MonstersFeature/Tests/MonstersFeatureTests/EradicationViewModelTests.swift` at
 * `034ccf35`), named per test. The model's state is collected for the whole test (its scope is the bed's), so each
 * assertion waits for the store's change to reach it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class KillGoalsModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = MonstersTestBed(room, "kill-goals-model-test")
    private val opened = mutableListOf<String>()

    @After
    fun clear() = bed.clear()

    private fun model() = KillGoalsModel(bed.source(), bed.displayOptions, bed.scope).apply { openItem = { opened += it } }

    private fun KillGoalsModel.awaitState(predicate: (KillGoalsState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun KillGoalsModel.row(id: String, predicate: (KillGoalRow) -> Boolean = { true }): KillGoalRow =
        awaitState { s -> s.row(id)?.let(predicate) == true }.row(id)!!

    private fun storedKills(goalId: String, farmId: Long = bed.farmA) =
        bed.trackerDao.allRows(farmId).firstOrNull { it.entityId == goalId }?.intValue

    /** iOS `testTheKillCountPersistsPerFarm`. */
    @Test
    fun theKillCountPersistsPerFarm() = runBlocking {
        val model = model()
        model.add("slimes", 10)
        model.add("slimes", 1)
        assertEquals("11 / 500", model.row("slimes") { it.kills == 11 }.progressText)
        assertEquals("the stepper did not write the store", 11, storedKills("slimes"))

        bed.switchFarm(bed.farmB)
        assertEquals("farm A's count shows on farm B", "0 / 500", model.row("slimes") { it.kills == 0 }.progressText)
        model.add("slimes", 10)
        assertEquals("10 / 500", model.row("slimes") { it.kills == 10 }.progressText)
        assertEquals(10, storedKills("slimes", bed.farmB))

        bed.switchFarm(bed.farmA)
        assertEquals("11 / 500", model.row("slimes") { it.kills == 11 }.progressText)
        assertEquals("a fresh model (a relaunch) reads the same", "11 / 500", model().row("slimes").progressText)
    }

    /** iOS `testTheKillCountClampsAtZero`, with the ticket's Set kills cases (`" 12 "`, `"abc"`, `"-3"`). */
    @Test
    fun theKillCountClampsAtZeroAndSetKillsParsesTrimmedWholeNumbers() = runBlocking {
        val model = model()
        model.add("bats", -1)
        assertEquals(0, model.row("bats").kills)
        assertEquals("iOS stores 0, not nothing", 0, storedKills("bats"))
        model.add("bats", 5)
        model.row("bats") { it.kills == 5 }
        model.add("bats", -10)
        assertEquals("5 − 10 went below 0", 0, model.row("bats") { it.kills != 5 }.kills)
        assertTrue(model.setKills("bats", " 12 "))
        assertEquals("the spaces were not trimmed", 12, model.row("bats") { it.kills != 0 }.kills)
        assertFalse(model.setKills("bats", "abc"))
        assertFalse(model.setKills("bats", "1.5"))
        assertFalse(model.setKills("bats", ""))
        assertEquals("junk wrote a count", 12, storedKills("bats"))
        assertTrue(model.setKills("bats", "-3"))
        assertEquals("a negative number set below 0", 0, model.row("bats") { it.kills != 12 }.kills)
        assertEquals(0, storedKills("bats"))
        assertTrue(model.setKills("bats", "\t42 "))
        assertEquals(42, model.row("bats") { it.kills != 0 }.kills)
        assertFalse("past iOS's 64-bit Int is no number", model.setKills("bats", "99999999999999999999"))
        assertEquals(42, storedKills("bats"))
        // iOS stores a number past Int.MAX_VALUE; here it is clamped to the most a count holds (ASV-303).
        assertTrue("too big for an Int clamps", model.setKills("bats", "99999999999"))
        assertEquals(Int.MAX_VALUE, model.row("bats") { it.kills != 42 }.kills)
        assertEquals(Int.MAX_VALUE, storedKills("bats"))
        assertTrue(model.setKills("bats", "42"))
        assertEquals(42, model.row("bats") { it.kills != Int.MAX_VALUE }.kills)
        assertFalse("an unknown goal writes nothing", model.setKills("nope", "3"))
        assertNull(storedKills("nope"))
        bed.store.setValue(bed.farmA, EradicationProgress.DOMAIN, "bats", Int.MAX_VALUE)
        model.add("bats", 10)
        assertEquals("adding past Int.MAX_VALUE wrapped", Int.MAX_VALUE, storedKills("bats"))
    }

    /** iOS `testATarget500GoalIsCompleteAt500AndNotAt499`. */
    @Test
    fun target500CompleteAt500Not499() = runBlocking {
        val model = model()
        assertTrue(model.setKills("slimes", "499"))
        var slimes = model.row("slimes") { it.kills == 499 }
        assertFalse(slimes.isComplete)
        assertEquals("1 to go", slimes.stateText)
        assertEquals(499.0 / 500.0, slimes.fraction, 0.0001)

        model.add("slimes", 1)
        slimes = model.row("slimes") { it.kills == 500 }
        assertTrue(slimes.isComplete)
        assertEquals("Reward ready at the Guild", slimes.stateText)
        assertEquals(1.0, slimes.fraction, 0.0)

        model.add("slimes", 10)
        assertEquals("the bar overfills", 1.0, model.row("slimes") { it.kills == 510 }.fraction, 0.0)
        model.toggleClaimed("slimes")
        assertEquals("Reward claimed", model.row("slimes") { it.isClaimed }.stateText)
        assertEquals("510 / 500", model.row("slimes").progressText)
    }

    /** iOS `testRewardClaimedHidesTheGoalWhenHideCompletedIsOn`; the box ticks below the target (SVG-217). */
    @Test
    fun claimedHidesWhenHideCompleted() = runBlocking {
        val model = model()
        model.toggleClaimed("bats")
        assertTrue("shown while completed are shown", model.row("bats") { it.isClaimed }.isClaimed)
        assertTrue(
            "the box did not reach the store (claimed below the target)",
            bed.trackerDao.allRows(bed.farmA).single { it.entityId == "claimed.bats" }.completed,
        )

        select("Hide completed", model.menu)
        assertEquals(
            "the claimed goal is still listed",
            listOf("slimes", "void-spirits"),
            model.awaitState { !it.options.showCompleted }.rows.map { it.id },
        )
        assertFalse("the choice was not saved", bed.displayOptions.options(KillGoalsModel.LIST_ID).showCompleted)

        model.toggleClaimed("slimes")
        model.toggleClaimed("void-spirits")
        val empty = model.awaitState { it.rows.isEmpty() }
        assertEquals(ListEmptyState.AllDone, empty.emptyState)
        model.resolve(ListEmptyState.AllDone)
        assertEquals("the empty state's tap did not show completed", 3, model.awaitState { it.options.showCompleted }.rows.size)

        select("Hide completed", model.menu)
        model.toggleClaimed("slimes")
        assertEquals(listOf("slimes"), model.awaitState { !it.options.showCompleted && it.rows.size == 1 }.rows.map { it.id })
    }

    /** iOS `testClaimedIsPerFarm`. */
    @Test
    fun claimedIsPerFarm() = runBlocking {
        val model = model()
        model.toggleClaimed("bats")
        model.row("bats") { it.isClaimed }
        bed.switchFarm(bed.farmB)
        assertFalse("farm A's claim shows on farm B", model.row("bats") { !it.isClaimed }.isClaimed)
        bed.switchFarm(bed.farmA)
        assertTrue(model.row("bats") { it.isClaimed }.isClaimed)
    }

    /** iOS `testSortIsInGameOrAlphabeticalAndSaved`. */
    @Test
    fun sortInGameOrAlphabeticalSaved() {
        val model = model()
        assertEquals(listOf("Slimes", "Void Spirits", "Bats"), model.awaitState().rows.map { it.name })
        select("A–Z", model.menu)
        assertEquals(
            listOf("Bats", "Slimes", "Void Spirits"),
            model.awaitState { it.options.sort == ListSort.ALPHABETICAL }.rows.map { it.name },
        )
        assertEquals(ListSort.ALPHABETICAL, bed.displayOptions.options(KillGoalsModel.LIST_ID).sort)
        assertEquals(
            "device-wide: a new screen keeps the sort",
            listOf("Bats", "Slimes", "Void Spirits"),
            model().awaitState().rows.map { it.name },
        )
    }

    /**
     * iOS sort ties (`MonstersViewModels.swift:141-143`): in-game ties go by name; A–Z ties by in-game order. The table
     * lists `c` before `a` (ASV-445, review of #168), so neither half passes on a stable sort by one key alone: by
     * in-game order alone gives `c, a, b`, by name alone `b, a, c`.
     */
    @Test
    fun sortTiesAsIos() {
        val goals = listOf(
            EradicationGoalRow("b", "Same", 2, emptyList(), 1, EradicationReward.Text("x")),
            EradicationGoalRow("c", "Zed", 1, emptyList(), 1, EradicationReward.Text("x")),
            EradicationGoalRow("a", "Same", 1, emptyList(), 1, EradicationReward.Text("x")),
        )
        val source = bed.source(goals = goals)
        val inGame = KillGoalsModel.rows(source, MonstersSnapshot(), ListSort.IN_GAME).map { it.id }
        assertEquals("order 1 ties by name: Same before Zed", listOf("a", "c", "b"), inGame)
        val alphabetical = KillGoalsModel.rows(source, MonstersSnapshot(), ListSort.ALPHABETICAL).map { it.id }
        assertEquals("name ties by in-game order", listOf("a", "b", "c"), alphabetical)
    }

    /** iOS `testSearchMatchesTheGoalAndItsMonstersAndClearsFromTheEmptyState`. */
    @Test
    fun searchMatchesGoalAndMembers() {
        val model = model()
        model.awaitState()
        model.search.value = "brute"
        assertEquals("a member monster's name finds its goal", listOf("void-spirits"), model.awaitState { it.search == "brute" }.rows.map { it.id })
        model.search.value = "bat"
        assertEquals(listOf("bats"), model.awaitState { it.search == "bat" }.rows.map { it.id })
        model.search.value = "zzz"
        val none = model.awaitState { it.search == "zzz" }
        assertEquals(emptyList<KillGoalRow>(), none.rows)
        assertEquals(ListEmptyState.NoMatches, none.emptyState)
        // ASV-445 (review of #168): checked while this model's search is "zzz", so a saved search would show here (the
        // old check ran after the clear, when a saved search was "" too, and could not fail).
        val fresh = model()
        assertEquals("the search was saved (it is session state)", "", fresh.search.value)
        assertEquals(3, fresh.awaitState().rows.size)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        assertEquals(3, model.awaitState { it.search == "" }.rows.size)
    }

    /** iOS `testTheRowShowsMembersRewardAndActions`. */
    @Test
    fun rowShowsMembersRewardActions() {
        val model = model()
        val slimes = model.row("slimes")
        assertEquals("Monsters: Green Slime, Big Slime", slimes.membersText)
        assertEquals("Slime Charmer Ring", slimes.rewardTitle)
        assertEquals("Reward: Slime Charmer Ring", slimes.rewardText)
        assertEquals(
            listOf("Subtract 10", "Subtract 1", "Add 1", "Add 10", "Set kills", "Open Slime Charmer Ring"),
            slimes.actions.map { it.first },
        )
        assertEquals("0 / 500", slimes.progressText)
        assertEquals("500 to go", slimes.stateText)
        assertEquals(0.0, slimes.fraction, 0.0)
        assertEquals("Monster Musk ×2", model.row("bats").rewardTitle)
        val spirits = model.row("void-spirits")
        assertEquals("Marlon's phone number", spirits.rewardTitle)
        assertEquals(
            "a reward in words has no chip",
            listOf("Subtract 10", "Subtract 1", "Add 1", "Add 10", "Set kills"),
            spirits.actions.map { it.first },
        )
        assertEquals(
            "Slimes, 0 / 500 kills, Reward: Slime Charmer Ring, Monsters: Green Slime, Big Slime",
            slimes.accessibilityLabel,
        )
        val noName = KillGoalsModel(bed.source(names = { null }), bed.displayOptions, bed.scope).row("slimes")
        assertEquals("no item name falls back to the id", MonstersFixtures.RING, noName.rewardTitle)
    }

    /** iOS `testTheRewardChipOpensItsItem`. */
    @Test
    fun rewardChipOpensItem() = runBlocking {
        val model = model()
        for ((_, action) in model.row("bats").actions) model.perform(action, "bats")
        assertEquals(listOf(MonstersFixtures.MUSK), opened)
        assertEquals("from 0: −10 and −1 stop at 0, then +1 +10", 11, model.row("bats") { it.kills == 11 }.kills)
    }

    /** iOS `testTheStepperActionsAddAndRemove`. */
    @Test
    fun stepperAddRemove() = runBlocking {
        val model = model()
        model.perform(KillGoalAction.Add(10), "slimes")
        model.perform(KillGoalAction.Add(1), "slimes")
        model.perform(KillGoalAction.Add(-1), "slimes")
        model.perform(KillGoalAction.Add(10), "slimes")
        assertEquals(20, model.row("slimes") { it.kills == 20 }.kills)
        model.perform(KillGoalAction.Add(-10), "slimes")
        assertEquals(10, model.row("slimes") { it.kills == 10 }.kills)
        model.perform(KillGoalAction.SetKills, "slimes")
        assertEquals("Set kills writes only through its field", 10, storedKills("slimes"))
        assertEquals(emptyList<String>(), opened)
    }
}
