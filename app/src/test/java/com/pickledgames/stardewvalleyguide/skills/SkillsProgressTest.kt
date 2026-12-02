package com.pickledgames.stardewvalleyguide.skills

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
 * [SkillsProgress] over a Room in-memory [FarmStore] (ASV-305): a port of iOS `SkillsProgressTests`
 * (`SkillsFeatureTests/SkillsProgressTests.swift` at `034ccf35`), case by case, with the iOS fixture tree
 * ([SkillsFixtures]); plus the domains' scope and the choice lock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SkillsProgressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val trackerDao = db.getTrackerProgressDao()
    private val store = FarmStore(
        db.getFarmDao(), trackerDao, context.getSharedPreferences("skills-progress-test", Context.MODE_PRIVATE), room.io,
    )
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val progress = SkillsProgress(store, farmA, SkillsFixtures.professions)

    /** Chosen profession ids on farm A, in [ProfessionToggle] order (iOS `bed.chosen`). */
    private fun chosen(farm: Long = farmA): List<String> {
        val texts = trackerDao.allRows(farm).filter { it.domain == SkillsDomains.PROFESSION_TOGGLES }
            .associate { it.entityId to it.textValue }
        return ProfessionToggle.entries.map { it.raw }.filter { texts[it] == ProfessionToggle.ON_VALUE }
    }

    private fun storedLevel(skillId: String): Int? =
        trackerDao.allRows(farmA).firstOrNull { it.domain == SkillsDomains.SKILL_LEVEL && it.entityId == skillId }?.intValue

    @Test
    fun domainsArePinnedAndPerPlayerAsOnIos() {
        assertEquals("skillLevel", SkillsDomains.SKILL_LEVEL)
        assertEquals("professionToggles", SkillsDomains.PROFESSION_TOGGLES)
        assertEquals("mastery", SkillsDomains.MASTERY)
        assertEquals("on", ProfessionToggle.ON_VALUE)
        listOf(SkillsDomains.SKILL_LEVEL, SkillsDomains.PROFESSION_TOGGLES, SkillsDomains.MASTERY).forEach {
            assertTrue(it, ProgressScope.isClassified(it))
            assertEquals(it, ProgressScope.PER_PLAYER, ProgressScope.of(it))
        }
    }

    /** iOS `TrackerProgress.swift:64-70`: 30 ids, `artisan` and `tiller` first, then the game's order. */
    @Test
    fun theToggleIdsAreIosOrder() {
        assertEquals(
            listOf(
                "artisan", "tiller", "rancher", "coopmaster", "shepherd", "agriculturist",
                "miner", "blacksmith", "prospector", "geologist", "excavator", "gemologist",
                "forester", "lumberjack", "tapper", "gatherer", "botanist", "tracker",
                "fisher", "angler", "pirate", "trapper", "mariner", "luremaster",
                "fighter", "brute", "defender", "scout", "acrobat", "desperado",
            ),
            ProfessionToggle.entries.map { it.raw },
        )
    }

    @Test
    fun testFarmerLevelIsHalfTheSumRoundedDown() {
        assertEquals(25, SkillsProgress.farmerLevel(listOf(10, 10, 10, 10, 10)))
        assertEquals(3, SkillsProgress.farmerLevel(listOf(3, 4, 0, 0, 0)))
        assertEquals(0, SkillsProgress.farmerLevel(listOf(1, 0, 0, 0, 0)))
        assertEquals("levels are clamped to 0…10", 5, SkillsProgress.farmerLevel(listOf(12, -3, 0, 0, 0)))
    }

    @Test
    fun testTheLevelIsAClampedValueAndZeroIsNoValue() = runBlocking {
        progress.setLevel("farming", 14)
        assertEquals(10, storedLevel("farming"))
        progress.setLevel("farming", 4)
        assertEquals(4, progress.level("farming").first())
        progress.setLevel("farming", -1)
        assertNull(storedLevel("farming"))
        assertTrue("level 0 leaves no row", trackerDao.allRows(farmA).isEmpty())
        assertEquals(0, progress.level("farming").first())
    }

    /** Gate G2: choosing Rancher after Tiller (+Artisan) leaves Rancher chosen, Tiller and Artisan not. */
    @Test
    fun testChoosingRancherAfterTillerAndArtisanClearsBoth() = runBlocking {
        progress.choose("tiller")
        progress.choose("artisan")
        assertEquals(listOf("artisan", "tiller"), chosen())
        progress.choose("rancher")
        assertEquals(listOf("rancher"), chosen())
        assertTrue(progress.isChosen("rancher").first())
        assertFalse(progress.isChosen("tiller").first())
        assertFalse(progress.isChosen("artisan").first())
    }

    /** G2: a level-10 choice sets its parent, clears its sibling and the other branch. */
    @Test
    fun testALevel10ChoiceSetsItsParentAndClearsItsSiblingAndTheOtherBranch() = runBlocking {
        progress.choose("rancher")
        progress.choose("coopmaster")
        progress.choose("artisan")
        assertEquals("Artisan did not bring Tiller, or Rancher's branch stayed", listOf("artisan", "tiller"), chosen())
        progress.choose("agriculturist")
        assertEquals("the sibling stayed", listOf("tiller", "agriculturist"), chosen())
    }

    @Test
    fun testUnchoosingALevel5ClearsItsChildrenAndALevel10KeepsItsParent() = runBlocking {
        progress.choose("artisan")
        progress.unchoose("artisan")
        assertEquals(listOf("tiller"), chosen())
        progress.choose("agriculturist")
        progress.unchoose("tiller")
        assertEquals(emptyList<String>(), chosen())
    }

    /**
     * R21 / gate G1: every write here but the mastery box is an edit; the box is the one check-off. Android has no
     * check-off hook: a check-off is a completion flag, so no row may hold one until the box is tapped.
     */
    @Test
    fun testChoosingAndLevelsFireNoCheckOffAndTheMasteryBoxDoes() = runBlocking {
        progress.setLevel("farming", 10)
        progress.choose("tiller")
        progress.choose("artisan")
        progress.choose("rancher")
        progress.unchoose("rancher")
        assertEquals("an edit wrote a completion", emptyList<String>(), completions())
        assertTrue(
            "a profession was stored as a completion",
            store.completedIds(farmA, SkillsDomains.PROFESSION_TOGGLES).first().isEmpty(),
        )
        progress.toggleMastery("farming")
        assertEquals(listOf("mastery/farming"), completions())
        assertTrue(progress.isMastered("farming").first())
    }

    private fun completions(): List<String> =
        trackerDao.allRows(farmA).filter { it.completed }.map { "${it.domain}/${it.entityId}" }

    /** AC: skill levels, chosen professions and the mastery claim on farm A are absent on farm B. */
    @Test
    fun testLevelsProfessionsAndMasteryOnFarmAAreAbsentOnFarmB() = runBlocking {
        progress.setLevel("farming", 5)
        progress.choose("tiller")
        progress.toggleMastery("farming")
        val onB = SkillsProgress(store, farmB, SkillsFixtures.professions)
        assertEquals(0, onB.level("farming").first())
        assertFalse(onB.isChosen("tiller").first())
        assertFalse(onB.isMastered("farming").first())
        assertTrue(trackerDao.allRows(farmB).isEmpty())
        assertEquals(5, progress.level("farming").first())
        assertTrue(progress.isChosen("tiller").first())
        assertTrue(progress.isMastered("farming").first())
    }

    /** Per-player (iOS `ProgressScope`): a farmhand's levels, professions and claims are their own. */
    @Test
    fun aFarmhandsSkillsAreTheirOwn() = runBlocking {
        val farmhand = SkillsProgress(store, farmA, SkillsFixtures.professions, "p2")
        farmhand.setLevel("farming", 7)
        farmhand.choose("tiller")
        farmhand.toggleMastery("farming")
        assertEquals(setOf("p2"), trackerDao.allRows(farmA).map { it.playerId }.toSet())
        assertEquals(0, progress.level("farming").first())
        assertFalse(progress.isChosen("tiller").first())
        assertFalse(progress.isMastered("farming").first())
        assertEquals(7, farmhand.level("farming").first())
    }

    /**
     * R20: the bundled professions are exactly the [ProfessionToggle] ids (5 skills, 30 professions: 10 at level 5,
     * 20 at level 10), and every level-10 profession's parent is a level-5 one of its skill.
     */
    @Test
    fun testTheBundledProfessionsAreTheToggleIds() = runBlocking {
        val tables = SkillsTables(GuideDataTestFiles.guideData())
        val professions = tables.professions()
        assertEquals(ProfessionToggle.entries.map { it.raw }.toSet(), professions.map { it.id }.toSet())
        assertEquals(10, professions.count { it.level == 5 })
        assertEquals(20, professions.count { it.level == 10 })
        assertEquals(5, tables.skills().size)
        assertEquals(5, tables.masteries().size)
        for (ten in professions.filter { it.level == 10 }) {
            val parent = professions.firstOrNull { it.id == ten.parentId }
            assertEquals(ten.id, 5, parent?.level)
            assertEquals(ten.id, ten.skillId, parent?.skillId)
        }
    }

    /**
     * The lock: two opposite choices started together run one after the other, so the later one wins and only one
     * branch is chosen. Without the [SkillsProgress] mutex both read "nothing chosen", each writes only its own `on`,
     * and Tiller and Rancher end up chosen together.
     */
    @Test
    fun twoConcurrentOppositeChoicesLeaveOneBranch() = runBlocking {
        repeat(10) { round ->
            progress.unchoose("tiller")
            progress.unchoose("rancher")
            val (first, second) = if (round % 2 == 0) "rancher" to "tiller" else "tiller" to "rancher"
            coroutineScope {
                launch { progress.choose(first) }
                launch { progress.choose(second) }
            }
            assertEquals("round $round", listOf(second), chosen())
        }
    }

    /**
     * ASV-306 (review of #157, finding 1): the lock is the farm's and player's, not the instance's. A screen group that
     * builds a new [SkillsProgress] on a farm-flow emission (a day change) has two live instances for one farm; their
     * opposite choices must still run one after the other. With a per-instance `Mutex` both read "nothing chosen" and
     * Tiller and Rancher end up chosen together.
     */
    @Test
    fun twoInstancesForOneFarmAndPlayerShareTheLock() = runBlocking {
        val other = SkillsProgress(store, farmA, SkillsFixtures.professions)
        repeat(10) { round ->
            progress.unchoose("tiller")
            progress.unchoose("rancher")
            val (first, second) = if (round % 2 == 0) progress to other else other to progress
            coroutineScope {
                launch { first.choose("rancher") }
                launch { second.choose("tiller") }
            }
            assertEquals("round $round", listOf("tiller"), chosen())
        }
    }

    /**
     * ASV-306 (review of #157, finding 2): a card's tap is iOS's "un-choose if chosen, else choose", decided under the
     * lock. Two quick taps on Tiller choose it and then un-choose it. Deciding outside the lock (`isChosen` then
     * `choose`), both taps read "not chosen", both choose, and Tiller stays chosen: the second tap is lost.
     */
    @Test
    fun aQuickDoubleTapChoosesThenUnchooses() = runBlocking {
        repeat(5) { round ->
            coroutineScope {
                launch { progress.toggle("tiller") }
                launch { progress.toggle("tiller") }
            }
            assertEquals("round $round", emptyList<String>(), chosen())
        }
        progress.toggle("artisan")
        assertEquals("a tap on a level-10 card chooses it with its parent", listOf("artisan", "tiller"), chosen())
        progress.toggle("tiller")
        assertEquals("a tap on a chosen level-5 card clears it and its children", emptyList<String>(), chosen())
    }
}
