package com.pickledgames.stardewvalleyguide.skills

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crops.CropsDomains
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * [SkillsProgress] over a Room in-memory [FarmStore] (ASV-305): a port of iOS `SkillsProgressTests`
 * (`SkillsFeatureTests/SkillsProgressTests.swift` at `034ccf35`), case by case, with the iOS fixture tree
 * ([SkillsFixtures]); plus the domains' scope, the choice lock and the stepper (ASV-446).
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

    // The stepper (ASV-446)

    /** Writes through [countingStore]: [FarmStore] reads its clock once per write. */
    private val writeCount = AtomicInteger(0)
    private val countingStore = FarmStore(
        db.getFarmDao(),
        trackerDao,
        context.getSharedPreferences("skills-progress-test", Context.MODE_PRIVATE),
        room.io,
        clock = { writeCount.incrementAndGet().toLong() },
    )
    private val counted = SkillsProgress(countingStore, farmA, SkillsFixtures.professions)

    /** At level 10 "up" stays at 10 and writes nothing. */
    @Test
    fun steppingUpAt10_writesNothing() = runBlocking {
        counted.setLevel("farming", 10)
        val before = writeCount.get()
        assertEquals(10, counted.step("farming", up = true))
        assertEquals(10, storedLevel("farming"))
        assertEquals("a write past the top", before, writeCount.get())
    }

    /** At level 1 "down" stores no value: level 0 is no row. */
    @Test
    fun steppingDownAt1_storesNoValue() = runBlocking {
        counted.setLevel("farming", 1)
        assertEquals(0, counted.step("farming", up = false))
        assertNull(storedLevel("farming"))
        assertTrue("level 0 leaves no row", trackerDao.allRows(farmA).isEmpty())
        assertEquals(0, counted.level("farming").first())
    }

    /** At level 0 "down" stays at 0 and writes nothing. */
    @Test
    fun steppingDownAt0_writesNothing() = runBlocking {
        assertEquals(0, counted.step("farming", up = false))
        assertEquals("a write past the bottom", 0, writeCount.get())
        assertTrue(trackerDao.allRows(farmA).isEmpty())
    }

    /** A step builds on the level stored now: one written from outside between two steps is the next step's start. */
    @Test
    fun aStepReadsTheLevelInsideTheLock() = runBlocking {
        assertEquals(1, progress.step("farming", up = true))
        SkillsProgress(store, farmA, SkillsFixtures.professions).setLevel("farming", 7)
        assertEquals(8, progress.step("farming", up = true))
        assertEquals(8, storedLevel("farming"))
        SkillsProgress(store, farmA, SkillsFixtures.professions).setLevel("farming", 3)
        assertEquals(2, progress.step("farming", up = false))
        assertEquals(2, storedLevel("farming"))
    }

    /**
     * BACKLOG 11.3.1, LANES rule 2: two pages of one skill (two tabs, each its own source, so two [SkillsProgress] of
     * one farm and player) each step up 5 times from 0 on two real threads, and the level ends at 10. A query callback
     * holds each round's first level read until both pages have read (as `HeartEventsModelRoomTest`
     * `twoTogglesOnTwoThreadsEndWhereTheyBegan`), so without the shared lock both read 0 and both write 1: a lost step,
     * the level ends at 9 or lower. Under [SkillsProgress.lockFor] the second page cannot read until the first has
     * written, so the held read is let go at the gate's timeout and the second page then builds on the first's step.
     *
     * Its own database (not [RoomTestDb], whose one thread queues the second writer behind the first), with the store's
     * writes on [Dispatchers.IO] and the pages on a two-thread pool; nothing collects from it, and it closes after both
     * pages have returned.
     */
    @Test
    fun twoPagesSteppingOnTwoThreads_neverLoseAStep() {
        val gate = AtomicReference(CountDownLatch(0))
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                val reads = gate.get()
                if (sql.startsWith(LEVEL_READ) && SkillsDomains.SKILL_LEVEL in args && reads.count > 0) {
                    reads.countDown()
                    reads.await(GATE_MILLIS, TimeUnit.MILLISECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val racingStore = FarmStore(
                racing.getFarmDao(),
                racing.getTrackerProgressDao(),
                context.getSharedPreferences("skills-progress-race-test", Context.MODE_PRIVATE),
                Dispatchers.IO,
            )
            val pages = List(2) { SkillsProgress(racingStore, farm, SkillsFixtures.professions) }
            repeat(RACE_ROUNDS) { round ->
                runBlocking { pages[0].setLevel("farming", 0) }
                gate.set(CountDownLatch(2))
                val start = CountDownLatch(1)
                val calls = pages.map { page ->
                    pool.submit<Unit> {
                        start.await()
                        runBlocking { repeat(SkillsProgress.MAX_LEVEL / 2) { page.step("farming", up = true) } }
                    }
                }
                start.countDown()
                calls.forEach { it.get(30, TimeUnit.SECONDS) }
                assertEquals("round $round: a step was lost", 10, runBlocking { pages[1].level("farming").first() })
            }
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    // One toggle at a time (ASV-422): the Crops calculator's Artisan and Tiller

    /**
     * Sprint 6a README decision 6 (iOS `ProfessionToggle.set`, `TrackerProgress.swift:82-85`): one text write, `on` or
     * absent, with no parent or branch rule. Artisan on with no Tiller stays alone; Artisan beside Rancher clears
     * neither; Tiller off leaves its child Artisan. The stored text is read fresh: setting what is stored writes nothing.
     */
    @Test
    fun setToggleWritesOneToggleWithNoBranchRule() = runBlocking {
        progress.setToggle(ProfessionToggle.ARTISAN, true)
        assertEquals("Artisan brought its parent", listOf("artisan"), chosen())
        progress.setToggle(ProfessionToggle.TILLER, true)
        assertEquals(listOf("artisan", "tiller"), chosen())
        progress.setToggle(ProfessionToggle.TILLER, false)
        assertEquals("un-setting Tiller cleared its child", listOf("artisan"), chosen())
        progress.choose("rancher")
        progress.setToggle(ProfessionToggle.ARTISAN, true)
        assertEquals("a single write cleared the other branch", listOf("artisan", "rancher"), chosen())
        progress.setToggle(ProfessionToggle.ARTISAN, false)
        assertEquals(listOf("rancher"), chosen())
        assertTrue(
            "a toggle was stored as a completion",
            store.completedIds(farmA, SkillsDomains.PROFESSION_TOGGLES).first().isEmpty(),
        )

        counted.setToggle(ProfessionToggle.TILLER, true)
        val before = writeCount.get()
        counted.setToggle(ProfessionToggle.TILLER, true)
        assertEquals("a write of the text already stored", before, writeCount.get())
        counted.setToggle(ProfessionToggle.TILLER, false)
        assertEquals(before + 1, writeCount.get())
    }

    /** Per player: a farmhand's toggle is their own. */
    @Test
    fun setToggleIsThePlayersOwn() = runBlocking {
        SkillsProgress(store, farmA, emptyList(), "p2").setToggle(ProfessionToggle.ARTISAN, true)
        assertFalse("the host's Artisan", progress.isChosen("artisan").first())
        assertEquals(listOf("p2" to "artisan"), trackerDao.allRows(farmA).map { it.playerId to it.entityId })
    }

    /**
     * iOS `CropsWiringTests.testHarvestedIsACheckOffAndAddingAndProfessionsAreNot` (conformance row 10): adding a
     * planting and the Artisan toggle are edits; "Harvested" is the check-off; removing a harvested planting is an edit.
     * Android has no ad hook: a check-off is a completion flag, so none may exist until Harvested is set.
     */
    @Test
    fun testHarvestedIsACheckOffAndAddingAndProfessionsAreNot() = runBlocking {
        val plantings = PlantingsStore(store)
        val planting = Planting(
            id = Planting.newId(), cropItemId = "(O)190",
            plantedOn = Planting.PlantedOn(FarmDate(day = 1, season = Season.SPRING)),
            modifiers = Planting.Modifiers(fertilizerId = null, agriculturist = false, paddyNearWater = false),
            location = "outdoor", quantity = 1,
        )
        plantings.add(farmA, planting)
        SkillsProgress(store, farmA, emptyList()).setToggle(ProfessionToggle.ARTISAN, true)
        assertEquals("an edit wrote a completion", emptyList<String>(), completions())
        assertEquals(listOf(planting), plantings.plantings(farmA).first())
        assertEquals("on", store.slots(farmA, SkillsDomains.PROFESSION_TOGGLES, "artisan").textValue)

        plantings.setHarvested(farmA, planting.id, true)
        assertEquals("Harvested is a check-off", listOf("plantings/${planting.id}"), completions())
        assertTrue(plantings.isHarvested(farmA, planting.id).first())

        plantings.remove(farmA, planting.id)
        assertEquals("removing a planting is an edit", listOf("plantings/${planting.id}"), completions())
        assertNull(store.slots(farmA, CropsDomains.PLANTINGS, planting.id).textValue)
        assertEquals(emptyList<Planting>(), plantings.plantings(farmA).first())
    }

    /**
     * LANES rule 2: a single toggle waits for a choice underway on another page. The Skills page chooses Rancher on one
     * thread; a query callback holds that choice's fresh read (so it holds the farm's and player's lock) while the
     * calculator sets Artisan on a second thread. Under [SkillsProgress.lockFor] nothing is written while the choice is
     * held, and Artisan lands after Rancher. Without the lock in [SkillsProgress.setToggle] Artisan is written in the
     * middle of the choice (and the choice, deciding from its read, then clears it again).
     *
     * Its own database with the store's writes on [Dispatchers.IO] (never [RoomTestDb.io], whose one thread would queue
     * the second writer behind the first), closed after both writers return.
     */
    @Test
    fun aToggleWaitsForAChoiceUnderwayOnAnotherPage() {
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        val holding = AtomicBoolean(true)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (sql.startsWith(LEVEL_READ) && SkillsDomains.PROFESSION_TOGGLES in args && holding.compareAndSet(true, false)) {
                    held.countDown()
                    release.await(GATE_MILLIS * 10, TimeUnit.MILLISECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val racingStore = FarmStore(
                racing.getFarmDao(),
                racing.getTrackerProgressDao(),
                context.getSharedPreferences("skills-progress-toggle-race-test", Context.MODE_PRIVATE),
                Dispatchers.IO,
            )
            val skillsPage = SkillsProgress(racingStore, farm, SkillsFixtures.professions)
            val calculator = SkillsProgress(racingStore, farm, emptyList())
            val choice = pool.submit<Unit> { runBlocking { skillsPage.choose("rancher") } }
            assertTrue("the choice never read", held.await(30, TimeUnit.SECONDS))
            val toggle = pool.submit<Unit> { runBlocking { calculator.setToggle(ProfessionToggle.ARTISAN, true) } }
            Thread.sleep(GATE_MILLIS)
            val during = racing.getTrackerProgressDao().allRows(farm).filter { it.domain == SkillsDomains.PROFESSION_TOGGLES }
            release.countDown()
            choice.get(30, TimeUnit.SECONDS)
            toggle.get(30, TimeUnit.SECONDS)
            assertEquals("the toggle wrote during the choice", emptyList<String>(), during.map { it.entityId })
            val texts = racing.getTrackerProgressDao().allRows(farm)
                .filter { it.domain == SkillsDomains.PROFESSION_TOGGLES && it.textValue == ProfessionToggle.ON_VALUE }
                .map { it.entityId }
            assertEquals("Artisan did not land after the choice", listOf("artisan", "rancher"), texts.sorted())
        } finally {
            release.countDown()
            pool.shutdownNow()
            racing.close()
        }
    }

    /**
     * ASV-423 (the ASV-422 review's lock gap): the same race starting from a **stored** toggle. Artisan is on; the Skills
     * page turns it off on one thread while the calculator turns it on on a second, started after the first has read.
     * A query callback holds the first writer's fresh read until a second read comes (or [GATE_MILLIS] pass). Under
     * [SkillsProgress.lockFor], with the read inside the lock, the second writer cannot read until the first has
     * written, so it reads "off" and writes "on": Artisan ends on, as the later tap asked. With the read moved outside
     * the lock (or no lock) the second writer reads the stale "on", skips its write as already stored, and Artisan ends
     * off: the assertion fails.
     *
     * Its own database with the store's writes on [Dispatchers.IO] (never [RoomTestDb.io]).
     */
    @Test
    fun aToggleFromAStoredValue_readsInsideTheLock() {
        val firstRead = CountDownLatch(1)
        val secondRead = CountDownLatch(1)
        val reads = AtomicInteger(0)
        val gated = AtomicBoolean(false)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (gated.get() && sql.startsWith(LEVEL_READ) && SkillsDomains.PROFESSION_TOGGLES in args) {
                    if (reads.incrementAndGet() == 1) {
                        firstRead.countDown()
                        secondRead.await(GATE_MILLIS, TimeUnit.MILLISECONDS)
                    } else {
                        secondRead.countDown()
                    }
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val racingStore = FarmStore(
                racing.getFarmDao(),
                racing.getTrackerProgressDao(),
                context.getSharedPreferences("skills-progress-stored-toggle-race-test", Context.MODE_PRIVATE),
                Dispatchers.IO,
            )
            val skillsPage = SkillsProgress(racingStore, farm, emptyList())
            val calculator = SkillsProgress(racingStore, farm, emptyList())
            runBlocking { skillsPage.setToggle(ProfessionToggle.ARTISAN, true) }
            gated.set(true)
            val off = pool.submit<Unit> { runBlocking { withTimeout(RACE_TIMEOUT) { skillsPage.setToggle(ProfessionToggle.ARTISAN, false) } } }
            assertTrue("the first writer never read", firstRead.await(30, TimeUnit.SECONDS))
            val on = pool.submit<Unit> { runBlocking { withTimeout(RACE_TIMEOUT) { calculator.setToggle(ProfessionToggle.ARTISAN, true) } } }
            off.get(30, TimeUnit.SECONDS)
            on.get(30, TimeUnit.SECONDS)
            val artisan = racing.getTrackerProgressDao().allRows(farm)
                .firstOrNull { it.domain == SkillsDomains.PROFESSION_TOGGLES && it.entityId == ProfessionToggle.ARTISAN.raw }
            assertEquals("the later write decided from a stale read", ProfessionToggle.ON_VALUE, artisan?.textValue)
        } finally {
            secondRead.countDown()
            pool.shutdownNow()
            racing.close()
        }
    }

    // The switches' flip (ASV-497): the stored value decides, never the drawn one

    /**
     * [SkillsProgress.flipToggle]: one toggle flips from its stored value (off → on → off), one text write each, `on` or
     * absent, with no parent or branch rule (Artisan on with no Tiller stays alone; Rancher is left as it is), for the
     * player's own row only. Returns the value now stored.
     */
    @Test
    fun flipToggleFlipsTheStoredValueAloneForThePlayer() = runBlocking {
        withTimeout(RACE_TIMEOUT) {
            progress.choose("rancher")
            assertTrue(progress.flipToggle(ProfessionToggle.ARTISAN))
            assertEquals("a flip brought a parent or cleared a branch", listOf("artisan", "rancher"), chosen())
            assertEquals("on", store.slots(farmA, SkillsDomains.PROFESSION_TOGGLES, "artisan").textValue)
            assertFalse(progress.flipToggle(ProfessionToggle.ARTISAN))
            assertNull("off is no text", store.slots(farmA, SkillsDomains.PROFESSION_TOGGLES, "artisan").textValue)
            assertEquals(listOf("rancher"), chosen())

            val before = writeCount.get()
            assertTrue(counted.flipToggle(ProfessionToggle.TILLER))
            assertEquals("a flip is one write", before + 1, writeCount.get())

            assertTrue(SkillsProgress(store, farmA, emptyList(), "p2").flipToggle(ProfessionToggle.ARTISAN))
            assertFalse("the host's Artisan", progress.isChosen("artisan").first())
            assertEquals("on", store.slots(farmA, SkillsDomains.PROFESSION_TOGGLES, "artisan", "p2").textValue)
            assertTrue(
                "a flip was stored as a completion",
                store.completedIds(farmA, SkillsDomains.PROFESSION_TOGGLES).first().isEmpty(),
            )
        }
    }

    /**
     * ASV-497 (BACKLOG 13.0.2, LANES rule 2): two flips of Artisan at once from a stored `on`, each a coroutine on its own
     * thread of a two-thread pool, with the store's writes on [Dispatchers.IO] over a database this test opens (never
     * [RoomTestDb.io], whose one thread would queue the second writer behind the first). A query callback holds the
     * first writer's fresh read, made inside the farm's and player's lock, until a second read comes (or [GATE_MILLIS]
     * pass). Under the lock the second writer cannot read until the first has written "off", so it reads "off" and
     * writes "on": two flips end where they began. With the read moved outside the lock, or with the flip written as
     * `setToggle(!drawn)`, both writers read the stored "on" before either writes, both write "off", and one flip is
     * lost: the assertion fails (recorded in the ticket's close-out).
     */
    @Test
    fun twoFlipsOnTwoThreads_endWhereTheyBegan() {
        val firstRead = CountDownLatch(1)
        val secondRead = CountDownLatch(1)
        val reads = AtomicInteger(0)
        val gated = AtomicBoolean(false)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (gated.get() && sql.startsWith(LEVEL_READ) && SkillsDomains.PROFESSION_TOGGLES in args) {
                    if (reads.incrementAndGet() == 1) {
                        firstRead.countDown()
                        secondRead.await(GATE_MILLIS, TimeUnit.MILLISECONDS)
                    } else {
                        secondRead.countDown()
                    }
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        var farm = 0L
        try {
            farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val racingStore = FarmStore(
                racing.getFarmDao(),
                racing.getTrackerProgressDao(),
                context.getSharedPreferences("skills-progress-flip-race-test", Context.MODE_PRIVATE),
                Dispatchers.IO,
            )
            val calculator = SkillsProgress(racingStore, farm, emptyList())
            val otherTab = SkillsProgress(racingStore, farm, emptyList())
            runBlocking { withTimeout(RACE_TIMEOUT) { calculator.setToggle(ProfessionToggle.ARTISAN, true) } }
            gated.set(true)
            val first = pool.submit<Boolean> { runBlocking { withTimeout(RACE_TIMEOUT) { calculator.flipToggle(ProfessionToggle.ARTISAN) } } }
            assertTrue("the first writer never read", firstRead.await(30, TimeUnit.SECONDS))
            val second = pool.submit<Boolean> { runBlocking { withTimeout(RACE_TIMEOUT) { otherTab.flipToggle(ProfessionToggle.ARTISAN) } } }
            val results = listOf(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS))
            val artisan = racing.getTrackerProgressDao().allRows(farm)
                .firstOrNull { it.domain == SkillsDomains.PROFESSION_TOGGLES && it.entityId == ProfessionToggle.ARTISAN.raw }
            assertEquals("a flip was lost", ProfessionToggle.ON_VALUE, artisan?.textValue)
            assertEquals("each flip returns what it wrote", listOf(false, true), results)
        } finally {
            secondRead.countDown()
            pool.shutdownNow()
            runBlocking { withTimeout(RACE_TIMEOUT) { SkillsProgress.lockFor(farm, ProgressScope.HOST).withLock { } } }
            racing.close()
        }
    }

    /** Every lock this class's farms write under is free before the next test (a raced writer never outlives its test). */
    @After
    fun waitForTheLocks() = runBlocking {
        withTimeout(RACE_TIMEOUT) {
            listOf(farmA, farmB).forEach { farm ->
                listOf(ProgressScope.HOST, "p2").forEach { SkillsProgress.lockFor(farm, it).withLock { } }
            }
        }
    }

    private companion object {
        /** `TrackerProgressDao.observeDomain`: the fresh level read [SkillsProgress.step] makes under the lock. */
        const val LEVEL_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?"

        /** How long the gate holds a read for the other page's (under the lock that read never comes in time). */
        const val GATE_MILLIS = 500L

        const val RACE_ROUNDS = 5

        /** How long a raced writer may take before the test fails instead of hanging. */
        const val RACE_TIMEOUT = 30_000L
    }
}
