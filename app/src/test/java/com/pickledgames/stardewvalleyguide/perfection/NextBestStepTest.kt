package com.pickledgames.stardewvalleyguide.perfection

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-353: ports of iOS `NextBestStepTests` (`Packages/PerfectionFeature/Tests/PerfectionFeatureTests/` at `034ccf35`)
 * that ASV-317 did not port (its seven doable-now gate tests are in [PerfectionTrackersTest]). [NextBestStep.suggest] is
 * pure over a summary of injected counts (iOS `summary(_:)`, every category 10 / 10 unless overridden); the candidate
 * and fresh-farm cases run the production feed over a Room in-memory [FarmStore] and the bundled tables.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NextBestStepTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("next-best-step-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val data = runBlocking { PerfectionData.load(guideData) }
    private val fish: List<FishRow> = runBlocking { guideData.fish().rows }
    private val festivals = runBlocking { guideData.festivals().rows }
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    /** iOS `summary(_:)`: the bundled categories, each 10 / 10 unless [counts] overrides it (null = Unavailable). */
    private fun summary(counts: Map<PerfectionCategoryKind, ProgressCount?>): PerfectionSummary {
        val all = PerfectionCategoryKind.entries.associateWith { counts[it] ?: ProgressCount(10, 10) } +
            counts.filterValues { it == null }
        return PerfectionSummary.of(data.categories, all, emptyList())
    }

    private fun candidate(kind: PerfectionCategoryKind) =
        NextBestStepCandidate(kind, "Do ${kind.raw}", NextBestStepTarget.Category)

    private val everyCategory: List<NextBestStepCandidate> get() = PerfectionCategoryKind.entries.map(::candidate)

    private fun date(season: Season, day: Int, island: Boolean = false) =
        FarmContext(day = day, season = season, year = 1, gingerIslandUnlocked = island)

    private fun doable(context: FarmContext) = PerfectionDoableNow(context, null, 0, festivals)

    private val feed = NextBestStepFeed(store, guideData, PerfectionCalculator(store, guideData, data))

    /** The production candidates on the test farm at [context]. */
    private suspend fun candidates(context: FarmContext): List<NextBestStepCandidate> =
        NextBestStep.candidates(data, feed.state(farm).first(), context)

    // MARK: G5 replacement criterion

    /**
     * iOS `testAFreshFarmsNextStepIsNotTheGoldClock`: a fresh farm (production source, bundled tables, Spring 1 Y1, no
     * island) suggests a villager at Great Friends (11 / 34), ahead of farmer level (5 / 25) and fish (10 / 72): one
     * stardrop or one monster goal adds nothing until its category is complete (G7).
     */
    @Test
    fun aFreshFarmsNextStepIsNotTheGoldClock() = runBlocking {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
        val source = PerfectionSource.load(guideData, store, room.scope())
        val step = withTimeout(10_000) { source.nextBestStep.first { it != null } }!!
        assertNotEquals(PerfectionCategoryKind.GOLDEN_CLOCK, step.kind)
        assertNotEquals(PerfectionCategoryKind.OBELISKS, step.kind)
        assertFalse(step.text, step.text.contains("Gold Clock"))
        assertEquals(PerfectionCategoryKind.GREAT_FRIENDS, step.kind)
        assertEquals(NextBestStepTarget.Category, step.target)
        assertEquals("Befriend another villager (+0.32%)", step.text)
    }

    /** iOS `testOnlyTheGoldClockLeftSuggestsTheGoldClock` (G5). Counts are injected: no Buildings writer is needed. */
    @Test
    fun onlyTheGoldClockLeftSuggestsTheGoldClock() {
        val step = NextBestStep.suggest(
            summary(mapOf(PerfectionCategoryKind.GOLDEN_CLOCK to ProgressCount(0, 1))), everyCategory,
        )!!
        assertEquals(PerfectionCategoryKind.GOLDEN_CLOCK, step.kind)
        assertEquals(10.0, step.gainPercent, 1e-9)
    }

    /** iOS `testEverythingCompleteSuggestsNothing` (G5). */
    @Test
    fun everythingCompleteSuggestsNothing() {
        assertNull(NextBestStep.suggest(summary(emptyMap()), everyCategory))
    }

    // MARK: scoring

    /** iOS `testTheHighestGainWinsAndTheGoldClockWaits`: fish 10 / 72 beats cooking 10 / 81; the Gold Clock waits. */
    @Test
    fun theHighestGainWinsAndTheGoldClockWaits() {
        val step = NextBestStep.suggest(
            summary(
                mapOf(
                    PerfectionCategoryKind.GOLDEN_CLOCK to ProgressCount(0, 1),
                    PerfectionCategoryKind.FISH_CAUGHT to ProgressCount(0, 72),
                    PerfectionCategoryKind.COOKING_RECIPES to ProgressCount(0, 81),
                ),
            ),
            everyCategory,
        )!!
        assertEquals(PerfectionCategoryKind.FISH_CAUGHT, step.kind)
        assertEquals(10.0 / 72.0, step.gainPercent, 1e-9)
        assertEquals("Do fishCaught (+0.14%)", step.text)
    }

    /** iOS `testATieGoesToTheTrackersOrder`: cooking (8th) before fish (10th), both 10 / 10. */
    @Test
    fun aTieGoesToTheTrackersOrder() {
        val step = NextBestStep.suggest(
            summary(
                mapOf(
                    PerfectionCategoryKind.FISH_CAUGHT to ProgressCount(0, 10),
                    PerfectionCategoryKind.COOKING_RECIPES to ProgressCount(0, 10),
                ),
            ),
            listOf(candidate(PerfectionCategoryKind.FISH_CAUGHT), candidate(PerfectionCategoryKind.COOKING_RECIPES)),
        )!!
        assertEquals(PerfectionCategoryKind.COOKING_RECIPES, step.kind)
    }

    // MARK: all-or-nothing kinds (G7)

    /** iOS `testAnAllOrNothingKindGainsItsWeightOnlyOnTheLastUnit`: an earlier stardrop says so, never "+x%". */
    @Test
    fun anAllOrNothingKindGainsItsWeightOnlyOnTheLastUnit() {
        val stardrops = listOf(candidate(PerfectionCategoryKind.STARDROPS))
        val last = NextBestStep.suggest(summary(mapOf(PerfectionCategoryKind.STARDROPS to ProgressCount(6, 7))), stardrops)!!
        assertEquals(10.0, last.gainPercent, 1e-9)
        assertEquals("Do stardrops (+10.00%)", last.text)
        val early = NextBestStep.suggest(summary(mapOf(PerfectionCategoryKind.STARDROPS to ProgressCount(3, 7))), stardrops)!!
        assertEquals(0.0, early.gainPercent, 0.0)
        assertEquals("Do stardrops (4 left for +10%)", early.text)
        val monsters = PerfectionCategoryRow(PerfectionCategoryKind.MONSTER_SLAYER, "", 10, 12, 4)
        assertEquals(0.0, NextBestStep.gain(monsters, ProgressCount(10, 12)), 0.0)
    }

    /** iOS `testAZeroGainCandidateRanksBelowAPerUnitGain`. */
    @Test
    fun aZeroGainCandidateRanksBelowAPerUnitGain() {
        val step = NextBestStep.suggest(
            summary(
                mapOf(
                    PerfectionCategoryKind.STARDROPS to ProgressCount(0, 7),
                    PerfectionCategoryKind.CRAFTING_RECIPES to ProgressCount(0, 149),
                ),
            ),
            listOf(candidate(PerfectionCategoryKind.STARDROPS), candidate(PerfectionCategoryKind.CRAFTING_RECIPES)),
        )!!
        assertEquals(PerfectionCategoryKind.CRAFTING_RECIPES, step.kind)
    }

    /** iOS `testOnlyCandidatesWithACountQualify`: no doable-now candidate, or an Unavailable category, is skipped. */
    @Test
    fun onlyCandidatesWithACountQualify() {
        val counts = mapOf(
            PerfectionCategoryKind.STARDROPS to ProgressCount(0, 7),
            PerfectionCategoryKind.FISH_CAUGHT to ProgressCount(0, 72),
        )
        val step = NextBestStep.suggest(summary(counts), listOf(candidate(PerfectionCategoryKind.FISH_CAUGHT)))!!
        assertEquals(PerfectionCategoryKind.FISH_CAUGHT, step.kind)
        val unavailable = summary(mapOf(PerfectionCategoryKind.GREAT_FRIENDS to null))
        assertNull(unavailable.progress(PerfectionCategoryKind.GREAT_FRIENDS)?.count)
        assertNull(NextBestStep.suggest(unavailable, listOf(candidate(PerfectionCategoryKind.GREAT_FRIENDS))))
    }

    // MARK: doable now: the fish gate (ASV-317's amendment: N1 was left to this ticket)

    /** iOS `testIslandOnlyFishNeedGingerIsland` (gate N1): every location on Ginger Island, and Lionfish. */
    @Test
    fun islandOnlyFishNeedGingerIsland() {
        for (name in listOf("Stingray", "Blue Discus", "Lionfish")) {
            val row = fish.single { it.name == name }
            val season = Season.entries.first { it.raw in row.seasons }
            assertFalse(name, doable(date(season, 1)).isDoable(row))
            assertTrue(name, doable(date(season, 1, island = true)).isDoable(row))
        }
        val pufferfish = fish.single { it.name == "Pufferfish" }
        assertTrue("a mainland fish needs no island", doable(date(Season.SUMMER, 1)).isDoable(pufferfish))
        assertFalse("out of season", doable(date(Season.WINTER, 1)).isDoable(pufferfish))
    }

    // MARK: candidates per category class

    /** iOS `testWalnutsAreACandidateOnlyWithGingerIsland`. */
    @Test
    fun walnutsAreACandidateOnlyWithGingerIsland() = runBlocking {
        assertFalse(candidates(date(Season.SPRING, 1)).any { it.kind == PerfectionCategoryKind.GOLDEN_WALNUTS })
        assertTrue(candidates(date(Season.SPRING, 1, island = true)).any { it.kind == PerfectionCategoryKind.GOLDEN_WALNUTS })
    }

    /** iOS `testTheStardropCandidateSkipsDoneAndGatedRows`: the first not-done stardrop doable today. */
    @Test
    fun theStardropCandidateSkipsDoneAndGatedRows() = runBlocking {
        StardropProgress(store, farm).toggle("mines-floor-100")
        val candidate = candidates(date(Season.SPRING, 1)).firstOrNull { it.kind == PerfectionCategoryKind.STARDROPS }
        assertEquals(
            "the Fair (before Fall 16) and the spouse (none) are not doable; floor 100 is done",
            NextBestStepTarget.Stardrop("old-master-cannoli"),
            candidate?.target,
        )
    }

    /** iOS `testTheShippingCandidateIsInSeason`: the first not-shipped row in season (winter: no spring crop). */
    @Test
    fun theShippingCandidateIsInSeason() = runBlocking {
        val candidate = candidates(date(Season.WINTER, 1)).single { it.kind == PerfectionCategoryKind.PRODUCE_SHIPPED }
        val target = candidate.target as NextBestStepTarget.Shipped
        val row = data.shipping.single { it.id == target.rowId }
        assertTrue(row.seasons.isEmpty() || Season.WINTER in row.seasons)
        assertFalse(row.islandOnly)
        assertEquals(row.itemId, target.itemId)
    }

    /** iOS `testTheFishCandidateIsInSeason`: an uncaught fish of the farm's season, never one of the Extended Family. */
    @Test
    fun theFishCandidateIsInSeason() = runBlocking {
        val candidate = candidates(date(Season.WINTER, 1)).single { it.kind == PerfectionCategoryKind.FISH_CAUGHT }
        val target = candidate.target as NextBestStepTarget.Fish
        val name = target.name
        val row = fish.single { it.name == name }
        assertTrue(name, Season.WINTER.raw in row.seasons)
        assertFalse(name, PerfectionDoableNow.isIslandOnly(row))
        assertFalse(name in PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION)
        assertEquals("Catch a $name", candidate.label)
        assertNotNull(target.itemId)
    }

    // MARK: ASV-448 (BACKLOG 11.6.2 second half, 11.9.4)

    /**
     * ASV-448: [NextBestStepFeed.state] reads its five domains through one [FarmStore.progressByDomain] query, so one
     * Room observer per farm. Counted on a database of the test's own with a query callback: until the first state,
     * every `tracker_progress` read is the one `domain IN (…)` query, run once; no single-domain `observeDomain` read.
     * (The old feed combined seven single-domain flows: seven reads, none of them `IN`.)
     */
    @Test
    fun readsItsDomainsInOneQuery() = runBlocking {
        val reads = CopyOnWriteArrayList<String>()
        val counted = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ -> if (sql.contains("FROM tracker_progress")) reads += sql }, Runnable::run)
            .build()
        try {
            val countedStore = FarmStore(counted.getFarmDao(), counted.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val id = counted.getFarmDao().insertFarm(Farm("Counted", FarmType.Standard))
            countedStore.setCompleted(id, TrackerDomains.FISH, fish.first().id, true)
            reads.clear()

            val state = withTimeout(10_000) {
                NextBestStepFeed(countedStore, guideData, PerfectionCalculator(countedStore, guideData, data)).state(id).first()
            }

            assertEquals(setOf(fish.first().id), state.caughtFish)
            assertEquals("one tracker read: $reads", 1, reads.size)
            assertTrue(reads.single(), reads.single().contains("domain IN ("))
        } finally {
            counted.close()
        }
    }

    // MARK: ASV-536 (BACKLOG 13.4.4)

    /**
     * ASV-536: the feed and the calculator build each stardrop's status by one rule
     * ([PerfectionCalculator.Companion.stardropStatuses]). Over a farm with every museum donation made, every counted fish
     * caught and one stardrop hand-ticked, the feed's statuses equal the calculator's, and both prove the museum and
     * Master Angler stardrops (so the comparison is not two all-false maps).
     */
    @Test
    fun theFeedsStardropStatuses_matchTheCalculators() = runBlocking {
        val museumIds = PerfectionCounting.museumDonationIds(guideData)
        val countedFish = PerfectionCounting.countedFishIds(guideData)
        store.applyImport(farm) {
            museumIds.forEach { setCompleted(TrackerDomains.MUSEUM, it, true) }
            countedFish.forEach { setCompleted(TrackerDomains.FISH, it, true) }
            setCompleted(PerfectionTrackers.STARDROP, "mines-floor-100", true)
        }
        val calculator = PerfectionCalculator(store, guideData, data)

        val fed = withTimeout(10_000) { NextBestStepFeed(store, guideData, calculator).state(farm).first().stardrops }
        val calculated = withTimeout(10_000) { calculator.stardropStatuses(farm).first() }

        assertEquals(calculated, fed)
        assertEquals(data.stardrops.map { it.id }.toSet(), fed.keys)
        assertTrue("the hand tick reads", fed["mines-floor-100"]?.handTicked == true)
        val proven = data.stardrops.filter { fed[it.id]?.computed == true }
        assertTrue(
            "the museum and Master Angler stardrops are proven: $proven",
            proven.any { it.museumDonations != null } &&
                proven.any { it.achievementId == StardropProgress.MASTER_ANGLER_ACHIEVEMENT_ID },
        )
    }

    /** Every Great Friends villager at their hearts and every skill at 10, so fish leads ([fishFarm]). */
    private suspend fun finishFriendsAndSkills(id: Long) {
        data.friendship.forEach { store.setValue(id, TrackerDomains.FRIENDSHIP_HEARTS, it.villagerId, it.hearts) }
        data.skills.forEach { store.setValue(id, SkillsDomains.SKILL_LEVEL, it.id, SkillsProgress.MAX_LEVEL) }
    }

    /**
     * A second farm on which fish is the best step (Great Friends and the farmer level complete, so their zero gain
     * drops them; fish 10 / 72 beats cooking 10 / 81), with the first fish [firstFish] the fresh farm would be told to
     * catch already caught, so it is told a different fish.
     */
    private suspend fun fishFarm(firstFish: String): Long {
        val id = farmDao.insertFarm(Farm("B", FarmType.Standard))
        finishFriendsAndSkills(id)
        store.setCompleted(id, TrackerDomains.FISH, fish.single { it.name == firstFish }.id, true)
        return id
    }

    private fun select(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    /** The fish candidate's name on a farm with [caught] at [context]. */
    private suspend fun fishCandidate(id: Long, context: FarmContext): String =
        (NextBestStep.candidates(data, feed.state(id).first(), context)
            .single { it.kind == PerfectionCategoryKind.FISH_CAUGHT }.target as NextBestStepTarget.Fish).name

    /**
     * ASV-448 (11.9.4): a farm switch pairs each suggestion with its own farm. Farm A (fresh) is told to befriend a
     * villager; farm B (fish leads, A's first fish caught) to catch the next fish. Over A → B → A every emission is
     * A's or B's own step, never B's summary with A's fish (which would read "Catch a <A's fish>").
     */
    @Test
    fun aFarmSwitch_pairsEachSuggestionWithItsOwnFarm() = runBlocking {
        val spring = date(Season.SPRING, 1)
        val firstFish = fishCandidate(farm, spring)
        val farmB = fishFarm(firstFish)
        val secondFish = fishCandidate(farmB, spring)
        assertNotEquals(firstFish, secondFish)
        val onA = "Befriend another villager (+0.32%)"
        val onB = "Catch a $secondFish (+0.14%)"

        select(farm)
        val source = PerfectionSource.load(guideData, store, room.scope())
        val emitted = CopyOnWriteArrayList<String?>()
        val watcher = room.scope().launch { source.nextBestStep.collect { emitted += it?.text } }
        withTimeout(10_000) { source.nextBestStep.first { it?.text == onA } }
        select(farmB)
        withTimeout(10_000) { source.nextBestStep.first { it?.text == onB } }
        select(farm)
        withTimeout(10_000) { source.nextBestStep.first { it?.text == onA } }
        watcher.cancel()

        val mixed = "Catch a $firstFish (+0.14%)"
        assertFalse("B's summary paired with A's trackers: $emitted", mixed in emitted)
        assertEquals("only each farm's own step (or none while one loads): $emitted", emptyList<String?>(), emitted.filter { it != null && it != onA && it != onB })
    }

    /**
     * ASV-448 (11.9.4): a day change re-picks the step without a reload. On the fish-led farm a season change
     * (Spring → Summer, one write to the farm row) changes which fish is doable, and the step follows.
     */
    @Test
    fun aDayChange_rePicksTheSuggestion() = runBlocking {
        finishFriendsAndSkills(farm)
        val springFish = fishCandidate(farm, date(Season.SPRING, 1))
        val summerFish = fishCandidate(farm, date(Season.SUMMER, 1))
        assertNotEquals(springFish, summerFish)

        select(farm)
        val source = PerfectionSource.load(guideData, store, room.scope())
        withTimeout(10_000) { source.nextBestStep.first { it?.text == "Catch a $springFish (+0.14%)" } }
        store.updateContext(farm) { it.copy(season = Season.SUMMER, day = 1) }
        withTimeout(10_000) { source.nextBestStep.first { it?.text == "Catch a $summerFish (+0.14%)" } }
        Unit
    }

    /**
     * ASV-448 (11.9.4): the gain label formats with `Locale.ROOT` (`NextBestStep.suggest`), so a comma-decimal default
     * locale (German) still reads "+0.32%", never "+0,32%".
     */
    @Test
    fun theGainLabel_usesLocaleRoot_underACommaDecimalLocale() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("0,50", String.format("%.2f", 0.5))
            val step = NextBestStep.suggest(
                summary(mapOf(PerfectionCategoryKind.GREAT_FRIENDS to ProgressCount(0, 34))),
                listOf(candidate(PerfectionCategoryKind.GREAT_FRIENDS)),
            )!!
            assertEquals("Do ${PerfectionCategoryKind.GREAT_FRIENDS.raw} (+0.32%)", step.text)
        } finally {
            Locale.setDefault(saved)
        }
    }
}
