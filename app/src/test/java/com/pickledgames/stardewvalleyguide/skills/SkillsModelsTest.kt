package com.pickledgames.stardewvalleyguide.skills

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
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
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

/**
 * [SkillsRootModel], [SkillPageModel] and [MasteryListModel] (ASV-306) over one [SkillsSource] on a Room in-memory
 * [FarmStore]: iOS `SkillsViewModelTests` (`SkillsFeatureTests/SkillsViewModelTests.swift` at `034ccf35`), its 13
 * cases ported by name with the iOS fixture tables ([SkillsFixtures]); plus the `profession.<id>` route.
 *
 * iOS counts the writes that reach the host's check-off hook; Android has none, so a check-off here is a row with its
 * completion flag set ([completions]): an edit (level, profession) never sets one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SkillsModelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("skills-models-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), trackerDao, preferences, room.io)
    private val optionsPreferences = context.getSharedPreferences("skills-models-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val scope = room.scope()

    init {
        selectFarm(farmA)
    }

    @After
    fun close() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    private fun selectFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun source(data: SkillsData = SkillsFixtures.data) = SkillsSource.forCurrentFarm(data, store, scope)

    /** iOS `bed.memory` / `bed.progress`: a write straight to the store, outside the models. */
    private fun progress(data: SkillsData = SkillsFixtures.data, farm: Long = farmA) =
        SkillsProgress(store, farm, data.professions)

    private fun setLevel(skillId: String, level: Int, data: SkillsData = SkillsFixtures.data) =
        runBlocking { progress(data).setLevel(skillId, level) }

    private fun page(id: String = "farming", source: SkillsSource = source()) = SkillPageModel.of(id, source, scope)!!

    /** Chosen profession ids on farm A, in [ProfessionToggle] order (iOS `bed.chosen`). */
    private fun chosen(): List<String> {
        val texts = trackerDao.allRows(farmA).filter { it.domain == SkillsDomains.PROFESSION_TOGGLES }
            .associate { it.entityId to it.textValue }
        return ProfessionToggle.entries.map { it.raw }.filter { texts[it] == ProfessionToggle.ON_VALUE }
    }

    /** Every completion flag on either farm (iOS `bed.store.checkOffs`). */
    private fun completions(): List<String> = (trackerDao.allRows(farmA) + trackerDao.allRows(farmB))
        .filter { it.completed }.map { "${it.domain}/${it.entityId}" }

    private fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S =
        runBlocking { withTimeout(10_000) { first(predicate) } }

    private fun SkillsRootModel.awaitState(predicate: (SkillsRootState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun SkillPageModel.awaitState(predicate: (SkillPageState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun MasteryListModel.awaitState(predicate: (MasteryListState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    // Root

    @Test
    fun testTheRootListsEachSkillInGameOrderWithItsLevelAndProfessionsAndTheFarmerLevel() = runBlocking {
        setLevel("farming", 10)
        setLevel("mining", 3)
        progress().choose("artisan")
        val root = SkillsRootModel(source(), scope)
        val state = root.awaitState { it.farmerLevel == 6 && it.rows.first().subtitle.contains("Artisan") }
        assertEquals(listOf("Farming", "Mining", "Foraging", "Fishing", "Combat"), state.rows.map { it.title })
        assertEquals("Level 10 · Tiller, Artisan", state.rows.first().subtitle)
        assertEquals("Level 3 · No profession yet", state.rows[1].subtitle)
        assertEquals("Farmer level 6", state.farmerLevelText)
        assertEquals("0 of 2 claimed", state.masterySubtitle)
        val opened = mutableListOf<String>()
        var masteryOpens = 0
        root.openSkill = { opened += it }
        root.openMastery = { masteryOpens += 1 }
        root.open("mining")
        root.openMasteryList()
        assertEquals(listOf("mining"), opened)
        assertEquals(1, masteryOpens)
    }

    @Test
    fun testTheRootFollowsAFarmSwitch() {
        setLevel("farming", 8)
        val root = SkillsRootModel(source(), scope)
        assertEquals("Farmer level 4", root.awaitState { it.farmerLevel == 4 }.farmerLevelText)
        selectFarm(farmB)
        val state = root.awaitState { it.farmerLevel == 0 }
        assertEquals("Farmer level 0", state.farmerLevelText)
        assertEquals("Level 0 · No profession yet", state.rows.first().subtitle)
    }

    // A skill's page

    /**
     * Every checkbox doable in-game: below 5 nothing is offered (and a toggle is ignored); at 5 both level-5
     * professions with what they lead to; level 10 waits for level 10.
     */
    @Test
    fun testProfessionsAreOfferedOnlyAtTheirLevel() = runBlocking {
        val page = page()
        var state = page.awaitState()
        assertEquals("Farming level 0", state.levelText)
        assertEquals(emptyList<ProfessionCard>(), state.tier5)
        assertEquals("Reach level 5 to choose a profession.", state.lockedText)
        page.toggle("tiller")
        assertEquals("a profession was chosen below its level", emptyList<String>(), chosen())

        page.setLevel(5)
        state = page.awaitState { it.level == 5 }
        assertEquals(listOf("Rancher", "Tiller"), state.tier5.map { it.name })
        assertEquals(
            listOf("Leads to Coopmaster or Shepherd", "Leads to Artisan or Agriculturist"),
            state.tier5.map { it.relation },
        )
        assertEquals(emptyList<ProfessionCard>(), state.tier10)
        page.toggle("artisan")
        assertEquals("a level-10 profession was chosen at level 5", emptyList<String>(), chosen())
        page.toggle("tiller")
        state = page.awaitState { s -> s.tier5.any { it.isChosen } }
        assertEquals("At level 10, choose what Tiller leads to.", state.lockedText)
        assertEquals(listOf(false, true), state.tier5.map { it.isChosen })
        assertEquals(listOf("Choose", "Chosen"), state.tier5.map { it.stateText })
    }

    /** AC: the level-10 comparison for chosen Tiller lists exactly Artisan and Agriculturist (fixture data). */
    @Test
    fun testTheLevel10ComparisonForChosenTillerIsArtisanAndAgriculturist() = runBlocking {
        setLevel("farming", 10)
        progress().choose("tiller")
        val state = page().awaitState { it.level == 10 && it.tier10.size == 2 }
        assertEquals(listOf("Artisan", "Agriculturist"), state.tier10.map { it.name })
        assertEquals(listOf<String?>(null, null), state.tier10.map { it.relation })
        assertNull(state.lockedText)
    }

    /** Q2: at level 10 with no level-5 choice, all four show, each naming the one it needs; choosing one sets it. */
    @Test
    fun testWithNoLevel5ChoiceAllFourLevel10ProfessionsShowAndChoosingOneSetsItsParent() = runBlocking {
        setLevel("farming", 10)
        val page = page()
        var state = page.awaitState { it.level == 10 }
        assertEquals(listOf("Coopmaster", "Shepherd", "Artisan", "Agriculturist"), state.tier10.map { it.name })
        assertEquals(
            listOf("Needs Rancher", "Needs Rancher", "Needs Tiller", "Needs Tiller"),
            state.tier10.map { it.relation },
        )
        page.toggle("artisan")
        assertEquals(listOf("artisan", "tiller"), chosen())
        state = page.awaitState { it.tier10.size == 2 }
        assertEquals(listOf("Artisan", "Agriculturist"), state.tier10.map { it.name })
        assertEquals(listOf(false, true), state.tier5.map { it.isChosen })
    }

    /** D2: a chosen card's tap un-chooses it; the cards' choices follow G2; none is a check-off (R21). */
    @Test
    fun testTappingAChosenCardUnchoosesItAndNoTapIsACheckOff() = runBlocking {
        setLevel("farming", 10)
        val page = page()
        page.awaitState { it.level == 10 }
        page.toggle("tiller")
        page.toggle("artisan")
        page.toggle("rancher")
        assertEquals(listOf("rancher"), chosen())
        page.toggle("rancher")
        assertEquals(emptyList<String>(), chosen())
        page.setLevel(3)
        assertEquals(3, page.awaitState { it.level == 3 }.level)
        assertEquals("a card or the stepper wrote a completion", emptyList<String>(), completions())
    }

    /**
     * Review of #167: two quick taps on one card choose it and then un-choose it. The page passes the tap to
     * [SkillsProgress.toggle], which decides under the lock. A page that decided itself from its read (`isChosen` then
     * `choose`) would see "not chosen" twice, and Tiller would stay chosen.
     */
    @Test
    fun aQuickDoubleTapOnACardChoosesThenUnchooses() = runBlocking {
        setLevel("farming", 5)
        val page = page()
        page.awaitState { it.level == 5 }
        repeat(5) { round ->
            coroutineScope {
                launch { page.toggle("tiller") }
                launch { page.toggle("tiller") }
            }
            assertEquals("round $round", emptyList<String>(), chosen())
        }
    }

    /** D3: lowering the level keeps the chosen professions (Crops still reads them); the tier is just not offered. */
    @Test
    fun testLoweringTheLevelKeepsTheProfessions() = runBlocking {
        setLevel("farming", 10)
        val page = page()
        page.awaitState { it.level == 10 }
        page.toggle("artisan")
        page.setLevel(4)
        assertEquals(listOf("artisan", "tiller"), chosen())
        assertEquals(emptyList<ProfessionCard>(), page.awaitState { it.level == 4 }.tier5)
        assertTrue(progress().isChosen("artisan").first())
    }

    /**
     * R20: a card's figure is the table's: its own percent / max health, else the joined modifier, else
     * Agriculturist's growth row. The fixture numbers differ from the bundled ones.
     */
    @Test
    fun testACardsFigureComesFromTheTables() {
        setLevel("farming", 10)
        setLevel("combat", 5)
        val source = source()
        val farming = page(source = source).awaitState { it.level == 10 }
        assertEquals("+77%", farming.tier5.first { it.id == "tiller" }.figure)
        assertNull(farming.tier5.first { it.id == "rancher" }.figure)
        assertEquals("13% faster", farming.tier10.first { it.id == "agriculturist" }.figure)
        val combat = page("combat", source).awaitState { it.level == 5 }
        assertEquals(listOf("+10%, +15 max health", "+50%"), combat.tier5.map { it.figure })
        assertEquals(
            "no children in the fixture, so no \"Leads to\"",
            "Fighter, Effect of fighter., +10%, +15 max health",
            combat.tier5.first().spokenLabel,
        )
    }

    /** Scope 4: the Statue of Uncertainty line states the cost and place from SkillRules and that it applies overnight. */
    @Test
    fun testTheStatueLineReadsTheRespecCostFromData() = runBlocking {
        assertEquals(
            "The Statue of Uncertainty (The Sewers) changes this skill's professions for 12,345g. " +
                "The change applies overnight.",
            page().respecText,
        )
        val bundled = SkillPageModel.of("farming", source(SkillsData.load(GuideDataTestFiles.guideData())), scope)
        assertNotNull(bundled)
        val text = bundled!!.respecText
        assertEquals(text, true, text?.contains("10,000g"))
    }

    @Test
    fun testAnUnknownSkillHasNoPage() {
        assertNull(SkillPageModel.of("luck", source(), scope))
        assertNull("a profession the tables lack", SkillPageModel.of("profession.luck", source(), scope))
    }

    /** ASV-300's search route `skill/profession.tiller`: the page is the profession's skill's. */
    @Test
    fun aProfessionRouteOpensItsSkillsPage() {
        val page = SkillPageModel.of("profession.tiller", source(), scope)
        assertEquals("Farming", page?.title)
        assertEquals("farming", page?.skill?.id)
        assertEquals("combat", SkillPageModel.skillId("profession.fighter", SkillsFixtures.data))
        assertEquals("farming", SkillPageModel.skillId("farming", SkillsFixtures.data))
    }

    // Mastery

    /**
     * AC: mastery rows are not relevant-now with any skill below the cave's level and become relevant when all five
     * reach it (the fixture's 9; the bundled 10); no box until then.
     */
    @Test
    fun testMasteryRowsBecomeRelevantOnlyWhenEverySkillIsAtTheLevel() = runBlocking {
        val source = source()
        val list = MasteryListModel(source, displayOptions, scope)
        var state = list.awaitState()
        assertEquals(listOf("Farming Mastery", "Mining Mastery"), state.rows.map { it.title })
        assertEquals("Golden crackers. Gives the Iridium Scythe.", state.rows.first().subtitle)
        assertEquals("More gems.", state.rows[1].subtitle)
        assertEquals(listOf(false, false), state.rows.map { it.relevantNow })
        assertEquals(listOf(false, false), state.rows.map { it.isToggleable })
        list.toggle("farming")
        assertEquals("a perk was claimed before the cave opened", emptyList<String>(), completions())

        SkillsFixtures.skills.forEach { setLevel(it.id, 9) }
        setLevel("combat", 8)
        assertEquals("one skill below the level", listOf(false, false), freshRows(source).map { it.relevantNow })
        setLevel("combat", 9)
        state = list.awaitState { it.caveOpen }
        assertEquals(listOf(true, true), state.rows.map { it.relevantNow })
        assertEquals(listOf(true, true), state.rows.map { it.isToggleable })
        list.toggle("farming")
        assertEquals(listOf("mastery/farming"), completions())
        assertTrue(list.awaitState { it.row("farming")?.isCompleted == true }.rows[0].isCompleted)
    }

    @Test
    fun testTheBundledMasteryNeedsLevel10() = runBlocking {
        val data = SkillsData.load(GuideDataTestFiles.guideData())
        val source = source(data)
        val list = MasteryListModel(source, displayOptions, scope)
        assertEquals(5, list.awaitState().rows.size)
        data.skills.forEach { setLevel(it.id, 9, data) }
        assertTrue("levels written", levelsStored(9, 9, 9, 9, 9))
        // A fresh read after the writes: the list's state looks the same at "all 0" and "all 9", so waiting on it
        // proves nothing.
        val nine = freshRows(source, data)
        assertEquals(5, nine.size)
        assertTrue("the bundled cave opened at level 9", nine.all { it.relevantNow == false && !it.isToggleable })
        data.skills.forEach { setLevel(it.id, 10, data) }
        val ten = list.awaitState { it.caveOpen }
        assertTrue(ten.rows.all { it.relevantNow })
    }

    @Test
    fun testTheMasteryListIDAndPlaceholderAreTheFrozenNames() {
        assertEquals("skills.mastery", MasteryListModel.LIST_ID)
        assertEquals("Search mastery perks", MasteryListModel.PLACEHOLDER)
    }

    /** The list's plank and saved choices: "Claimed, N of 5"; Relevant now (on by default) hides perks before the cave. */
    @Test
    fun theMasteryPlankIsClaimedAndRelevantNowHidesPerksBeforeTheCave() {
        val list = MasteryListModel(source(), displayOptions, scope)
        val state = list.awaitState()
        assertEquals("Claimed", state.progress?.title)
        assertEquals(0 to 2, state.progress!!.numerator to state.progress.denominator)
        assertTrue(TrackerListState.relevantNow(state.options))
        assertEquals(emptyList<MasteryTrackerRow>(), state.visibleRows)
        assertEquals(ListEmptyState.NoMatches, state.emptyState)
        list.resolve(ListEmptyState.NoMatches)
        assertEquals(2, list.awaitState { it.visibleRows.size == 2 }.visibleRows.size)
        assertFalse(TrackerListState.relevantNow(displayOptions.options(MasteryListModel.LIST_ID)))
    }

    /** The Mastery rows from a fresh read of [source] (iOS `list.reload()`), not from a model's last state. */
    private suspend fun freshRows(source: SkillsSource, data: SkillsData = SkillsFixtures.data) =
        MasteryListModel.rows(data, source.snapshots().first())

    /** Whether farm A's stored levels, in [SkillsFixtures.skills]' in-game order, are [levels]. */
    private fun levelsStored(vararg levels: Int): Boolean {
        val stored = trackerDao.allRows(farmA).filter { it.domain == SkillsDomains.SKILL_LEVEL }
            .associate { it.entityId to it.intValue }
        return listOf("farming", "mining", "foraging", "fishing", "combat").map { stored[it] } == levels.toList()
    }
}
