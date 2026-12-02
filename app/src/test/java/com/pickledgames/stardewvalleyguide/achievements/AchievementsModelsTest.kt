package com.pickledgames.stardewvalleyguide.achievements

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
import java.util.Collections

/**
 * [AchievementsListModel] and [AchievementPageModel] (ASV-310) over one [AchievementsSource] on a Room in-memory
 * [FarmStore]: iOS `AchievementsViewModelTests` (`AchievementsFeatureTests/AchievementsViewModelTests.swift` at
 * `034ccf35`), its 9 cases ported by name over iOS's six fixture achievements and a fake [AchievementCounts]
 * (`AchievementsTestBed.swift`); hat names come from the bundled item graph.
 *
 * iOS counts the writes that reach the host's check-off hook; Android has none, so a check-off here is a row with its
 * completion flag set ([completions]), and any other stored row is an edit ([allRows]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AchievementsModelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("achievements-models-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), trackerDao, preferences, room.io)
    private val optionsPreferences = context.getSharedPreferences("achievements-models-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val scope = room.scope()
    private val guideData = GuideDataTestFiles.guideData()
    private val items = runBlocking { guideData.itemGraph() }
    private val counts = FakeCounts()

    init {
        selectFarm(farmA)
    }

    @After
    fun close() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    /** iOS `bed.switchFarm`. */
    private fun selectFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun source(
        achievements: List<AchievementRow> = FIXTURES,
        counter: AchievementCounts = counts,
    ) = AchievementsSource.forCurrentFarm(achievements, store, counter, scope, { id -> items.item(id)?.name })

    private fun list(source: AchievementsSource = source()) = AchievementsListModel(source, displayOptions, scope)

    private fun page(id: String, source: AchievementsSource = source()) = AchievementPageModel.of(id, source, scope)!!

    /** iOS `bed.memory.isCompleted(.achievement, id:)` on farm A. */
    private fun isManual(id: String, farm: Long = farmA): Boolean =
        trackerDao.allRows(farm).any { it.domain == AchievementsDomains.ACHIEVEMENT && it.entityId == id && it.completed }

    private fun allRows() = trackerDao.allRows(farmA) + trackerDao.allRows(farmB)

    /** Every completion flag on either farm (iOS `bed.store.checkOffs`). */
    private fun completions(): List<String> = allRows().filter { it.completed }.map { "${it.domain}/${it.entityId}" }

    private fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S =
        runBlocking { withTimeout(10_000) { first(predicate) } }

    private fun AchievementsListModel.awaitState(predicate: (AchievementsListState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun AchievementPageModel.awaitState(predicate: (AchievementPageState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun AchievementsListModel.row(id: String, predicate: (AchievementTrackerRow) -> Boolean = { true }) =
        awaitState { state -> state.row(id)?.let(predicate) == true }.row(id)!!

    @Test
    fun testAFishCountOf24CompletesThe24GoalAndShows24Of30OnThe30Goal() {
        counts.set(AchievementMetricKind.FISH_SPECIES, 24)
        val model = list()
        val reached = model.row("fish-24")
        assertTrue(reached.isCompleted)
        assertEquals("Computed", reached.badge)
        assertEquals("24 / 24", reached.trailingText)
        val short = model.row("fish-30")
        assertFalse(short.isCompleted)
        assertEquals("24 / 30", short.trailingText)
        assertNull("Computed below the threshold", short.badge)
        assertFalse("the computed completion was stored", isManual("fish-24"))
    }

    @Test
    fun testAComputedRowIsCompletedWithTheManualFlagOffAndItsBoxStaysEnabled() = runBlocking {
        counts.set(AchievementMetricKind.FISH_SPECIES, 30)
        val model = list()
        assertFalse(isManual("fish-30"))
        assertTrue(model.row("fish-30").isCompleted)
        assertTrue("the computed row's box is disabled", model.row("fish-30").isToggleable)
        model.toggle("fish-30")
        assertTrue("the tap did not toggle the manual flag", isManual("fish-30"))
        assertTrue(model.row("fish-30").isCompleted)
        model.toggle("fish-30")
        assertFalse(isManual("fish-30"))
        assertTrue("computed completion follows the count, not the flag", model.row("fish-30").isCompleted)
        // The count dropping below the threshold shows the hand flag again.
        model.toggle("fish-30")
        counts.set(AchievementMetricKind.FISH_SPECIES, 10)
        assertEquals("10 / 30", model.row("fish-30") { it.trailingText == "10 / 30" }.trailingText)
        assertTrue(model.row("fish-30").isCompleted)
        assertNull(model.row("fish-30").badge)
    }

    @Test
    fun testBelowTheThresholdTheRowFollowsTheManualFlag() = runBlocking {
        counts.set(AchievementMetricKind.FISH_SPECIES, 24)
        val model = list()
        assertFalse(model.row("fish-30").isCompleted)
        model.toggle("fish-30")
        assertTrue("a hand tick below the threshold is not completed", model.row("fish-30") { it.isCompleted }.isCompleted)
        assertEquals("24 / 30", model.row("fish-30").trailingText)
        assertNull(model.row("fish-30").badge)
        model.toggle("fish-30")
        assertFalse(model.row("fish-30") { !it.isCompleted }.isCompleted)
    }

    @Test
    fun testANilCountUsesTheManualFlagPerFarm() = runBlocking {
        counts.set(AchievementMetricKind.FISH_SPECIES, 24)
        val model = list()
        for (id in listOf("quests", "summit")) {
            val row = model.row(id)
            assertNull("$id shows a figure", row.trailingText)
            assertNull(row.badge)
            assertFalse(row.isCompleted)
        }
        model.toggle("quests")
        assertTrue(model.row("quests") { it.isCompleted }.isCompleted)
        assertEquals(listOf("achievement/quests"), completions())
        selectFarm(farmB)
        assertFalse("farm A's flag shows on farm B", model.row("quests") { !it.isCompleted }.isCompleted)
        assertFalse(isManual("quests", farmB))
        selectFarm(farmA)
        assertTrue("farm A's flag is gone", model.row("quests") { it.isCompleted }.isCompleted)
    }

    @Test
    fun testAComputedCompletionNeverFiresACheckOff() = runBlocking {
        counts.set(AchievementMetricKind.FISH_SPECIES, 72)
        counts.set(AchievementMetricKind.DISHES_COOKED, 81)
        val model = list()
        assertTrue(model.row("fish-24").isCompleted)
        assertTrue(model.row("dishes").isCompleted)
        model.search.value = "Name"
        model.awaitState { it.search == "Name" }
        model.menu.update { it.copy(showCompleted = false) }
        model.awaitState { !it.options.showCompleted }
        selectFarm(farmB)
        model.awaitState()
        selectFarm(farmA)
        model.awaitState()
        val page = page("dishes")
        assertTrue(page.awaitState { it.status.isCompleted }.status.isCompleted)
        assertEquals("a computed completion reached the check-off hook", emptyList<String>(), completions())
        assertEquals("a computed completion wrote the store", 0, allRows().size)
        model.toggle("fish-24")
        assertEquals("only the box tap is a check-off", listOf("achievement/fish-24"), completions())
    }

    @Test
    fun testOnlyMetricKindsAreAskedAndTheRowsFollowTheInGameOrder() {
        val model = list()
        val state = model.awaitState()
        assertEquals(
            setOf(
                AchievementMetricKind.FISH_SPECIES, AchievementMetricKind.QUESTS_COMPLETED,
                AchievementMetricKind.DISHES_COOKED,
            ),
            counts.asked.toSet(),
        )
        assertEquals(listOf("fish-24", "fish-30", "quests", "summit", "dishes", "missing-hat"), state.rows.map { it.id })
        assertEquals("Requirement fish-24.", state.row("fish-24")?.subtitle)
        assertEquals("Name fish-24", state.row("fish-24")?.title)
    }

    @Test
    fun testListIDPlaceholderAndPlank() = runBlocking {
        assertEquals("achievements", AchievementsListModel.LIST_ID)
        assertEquals("Search achievements", AchievementsListModel.PLACEHOLDER)
        counts.set(AchievementMetricKind.FISH_SPECIES, 24)
        val model = list()
        model.toggle("summit")
        val state = model.awaitState { it.row("summit")?.isCompleted == true }
        assertEquals(listOf("fish-24", "summit"), state.rows.filter { it.isCompleted }.map { it.id })
        val plank = state.progress!!
        assertEquals("Achievements", plank.title)
        assertEquals(2, plank.numerator)
        assertEquals(6, plank.denominator)
        // An id the table does not hold writes nothing.
        model.toggle("nope")
        assertEquals(listOf("achievement/summit"), completions())
    }

    @Test
    fun testThePageShowsTheCountTheHatsAndItsBoxTogglesTheManualFlag() = runBlocking {
        counts.set(AchievementMetricKind.DISHES_COOKED, 40)
        val opened = mutableListOf<String>()
        val source = source()
        val page = page("dishes", source).also { it.openItem = { id -> opened += id } }
        assertEquals("Name dishes", page.title)
        assertEquals("Requirement dishes.", page.requirement)
        val state = page.awaitState { it.status.count == 40 }
        assertEquals("Progress: 40 / 81", state.progressLine)
        assertEquals("Progress: 40 / 81", state.progressCardText)
        assertEquals("40 / 81", state.doneSubtitle)
        assertFalse(state.status.isCompleted)
        assertEquals(listOf("Archer's Cap", "Chef Hat"), page.hats.map { it.name })
        assertEquals(listOf(true, true), page.hats.map { it.opens })
        page.open(page.hats[1])
        assertEquals(listOf(CHEF_HAT), opened)
        page.toggle()
        assertTrue(page.awaitState { it.status.isCompleted }.status.isCompleted)
        assertTrue(isManual("dishes"))
        assertEquals(listOf("achievement/dishes"), completions())

        // Reached: "Computed" on the Done row and the note on the progress card.
        counts.set(AchievementMetricKind.DISHES_COOKED, 81)
        val reached = page.awaitState { it.status.isComputed }
        assertEquals("81 / 81 · Computed", reached.doneSubtitle)
        assertEquals("Progress: 81 / 81. Computed from your checklists.", reached.progressCardText)

        val missing = page("missing-hat", source).also { it.openItem = { id -> opened += id } }
        val missingState = missing.awaitState()
        assertNull(missingState.progressLine)
        assertNull(missingState.doneSubtitle)
        assertEquals(listOf(MISSING_HAT), missing.hats.map { it.name })
        assertEquals(listOf(false), missing.hats.map { it.opens })
        missing.open(missing.hats[0])
        assertEquals("a hat the graph lacks opened an item", listOf(CHEF_HAT), opened)
        assertNull(AchievementPageModel.of("nope", source, scope))
    }

    @Test
    fun testTheBundledTableLoads() = runBlocking {
        val bundled = AchievementsTables(guideData).achievements()
        val model = list(source(bundled, AchievementCounter(store, guideData)))
        val state = model.awaitState()
        assertEquals(39, state.rows.size)
        assertEquals((1..39).toList(), state.rows.map { it.inGameOrder })
        // Every hat is named by the graph or shown as text.
        for (achievement in bundled) {
            val hats = page(achievement.id, source(bundled)).hats
            assertEquals(achievement.rewardHatItemIds, hats.map { it.itemId })
            hats.forEach { assertEquals(items.item(it.itemId)?.name ?: it.itemId, it.name) }
        }
        // Exactly 11 rows can compute: every one shows a figure on a fresh farm, the other 28 none.
        assertEquals(11, state.rows.count { it.trailingText != null })
        assertEquals(
            listOf(
                AchievementMetricKind.FISH_SPECIES, AchievementMetricKind.DISHES_COOKED,
                AchievementMetricKind.MUSEUM_DONATIONS, AchievementMetricKind.CRAFTED_ITEMS,
            ).toSet(),
            bundled.filter { row -> state.row(row.id)?.trailingText != null }.mapNotNull { it.metric?.kind }.toSet(),
        )
        assertNotNull(state.row("greenhorn"))
    }

    /** ASV-311 (review of ASV-310): the hand flag is per player (`ProgressScope`), so a farmhand's box is its own. */
    @Test
    fun theHandFlagIsStoredPerPlayer() = runBlocking {
        val host = AchievementsProgress(store, farmA)
        val farmhand = AchievementsProgress(store, farmA, playerId = FARMHAND)
        host.toggle("greenhorn")
        assertEquals(setOf("greenhorn"), host.manualIds().first())
        assertEquals(emptySet<String>(), farmhand.manualIds().first())
        farmhand.toggle("cowpoke")
        assertEquals(setOf("greenhorn"), host.manualIds().first())
        assertEquals(setOf("cowpoke"), farmhand.manualIds().first())
    }

    /** iOS `FakeAchievementProgress`: the counts a test sets, the same on every farm; records the kinds asked. */
    private class FakeCounts : AchievementCounts {
        private val counts = MutableStateFlow<Map<AchievementMetricKind, Int>>(emptyMap())
        val asked: MutableList<AchievementMetricKind> = Collections.synchronizedList(mutableListOf())

        fun set(kind: AchievementMetricKind, count: Int) {
            counts.value = counts.value + (kind to count)
        }

        override fun count(farmId: Long, kind: AchievementMetricKind): Flow<Int?> {
            asked += kind
            return counts.map { it[kind] }
        }
    }

    private companion object {
        const val OFFICIAL_CAP = "(H)5"
        const val ARCHERS_CAP = "(H)35"
        const val CHEF_HAT = "(H)61"
        const val MISSING_HAT = "(UNSOURCED)NoSuchHat"
        const val FARMHAND = "farmhand-1"

        fun achievement(
            id: String,
            order: Int,
            kind: AchievementMetricKind?,
            threshold: Int = 1,
            hats: List<String> = emptyList(),
        ) = AchievementRow(
            id = id, name = "Name $id", inGameOrder = order, platform = AchievementPlatform.IN_GAME,
            requirement = "Requirement $id.", rewardHatItemIds = hats,
            metric = kind?.let { AchievementMetric(it, threshold) },
        )

        /**
         * iOS `AchievementsFixtures.achievements`: two fish goals sharing one count, a quest goal (no count), a goal
         * with no metric, a dish goal with two hats and one whose hat the graph lacks; not in the in-game order.
         */
        val FIXTURES = listOf(
            achievement("fish-30", order = 2, kind = AchievementMetricKind.FISH_SPECIES, threshold = 30),
            achievement("fish-24", order = 1, kind = AchievementMetricKind.FISH_SPECIES, threshold = 24, hats = listOf(OFFICIAL_CAP)),
            achievement("quests", order = 3, kind = AchievementMetricKind.QUESTS_COMPLETED, threshold = 10),
            achievement("summit", order = 4, kind = null),
            achievement("dishes", order = 5, kind = AchievementMetricKind.DISHES_COOKED, threshold = 81, hats = listOf(ARCHERS_CAP, CHEF_HAT)),
            achievement("missing-hat", order = 6, kind = null, hats = listOf(MISSING_HAT)),
        )
    }
}
