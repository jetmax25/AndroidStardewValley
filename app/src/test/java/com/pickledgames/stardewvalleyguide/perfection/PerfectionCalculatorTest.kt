package com.pickledgames.stardewvalleyguide.perfection

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.buildings.BuildingsDomains
import com.pickledgames.stardewvalleyguide.buildings.BuildingsTables
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.FARMER_LEVEL
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.FISH_CAUGHT
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GOLDEN_CLOCK
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GOLDEN_WALNUTS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GREAT_FRIENDS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.MONSTER_SLAYER
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.OBELISKS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.PRODUCE_SHIPPED
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.STARDROPS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.COOKING_RECIPES
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.CRAFTING_RECIPES
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-318: [PerfectionCalculator] and [PerfectionSummary] over the bundled tables and a Room in-memory [FarmStore].
 * Ports, by name, the iOS `PerfectionCalculatorTests`, `PerfectionProgressTests` and `PerfectionOverallPercentTests`
 * cases ASV-317 and ASV-309 did not port (`Packages/PerfectionFeature/Tests/PerfectionFeatureTests/` at `034ccf35`).
 * iOS's harness wires all 11 providers to fakes. Obelisks and the Golden Clock read the farm's `building` flags
 * (ASV-473), Golden Walnuts its `walnuts` flags (ASV-589), so every category is tracked and the tracked weight is 100.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PerfectionCalculatorTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("perfection-calculator-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val data = runBlocking { PerfectionData.load(guideData) }
    private val calculator = PerfectionCalculator(store, guideData, data)
    private val bundled = data.categories

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private suspend fun farm(remixed: Boolean = false): StoredFarm {
        val id = farmDao.insertFarm(Farm("Farm", FarmType.Standard))
        if (remixed) store.updateContext(id, FarmContext(remixedBundles = true))
        return store.farms().first().single { it.id == id }
    }

    private suspend fun summary(farm: StoredFarm, calc: PerfectionCalculator = calculator) = calc.summary(farm).first()

    private fun PerfectionSummary.count(kind: PerfectionCategoryKind) = progress(kind)?.count

    // MARK: pure summary (iOS fixtures: every kind counted, `PerfectionFixtures.providers`)

    /** Every kind [base], [overriding] some (iOS `PerfectionFixtures.providers(_:overriding:)`). */
    private fun counts(base: ProgressCount? = ProgressCount(0, 10), overriding: Map<PerfectionCategoryKind, ProgressCount?> = emptyMap()) =
        PerfectionCategoryKind.entries.associateWith { base } + overriding

    private fun overall(
        overriding: Map<PerfectionCategoryKind, ProgressCount?>,
        categories: List<PerfectionCategoryRow> = bundled,
    ): Double = PerfectionSummary.of(categories, counts(overriding = overriding), emptyList()).overallTrackedFraction!!

    private fun category(kind: PerfectionCategoryKind) = bundled.single { it.kind == kind }

    /** iOS `testWithEveryProviderWiredAllElevenCategoriesHaveACount`. */
    @Test
    fun withEveryProviderWiredAllElevenCategoriesHaveACount() {
        val summary = PerfectionSummary.of(bundled, counts(), emptyList())
        assertEquals(11, summary.categories.size)
        summary.categories.forEach { assertNotNull("${it.category.kind} has no count", it.count) }
        assertEquals(11, summary.trackedCategories.size)
        assertEquals(100, summary.trackedWeight)
    }

    /** iOS `testTheCategoriesFollowTheTablesOrderTitlesAndTargets`: `inGameOrder`, not the input's order. */
    @Test
    fun theCategoriesFollowTheTablesOrderTitlesAndTargets() {
        val summary = PerfectionSummary.of(bundled.reversed(), counts(), emptyList())
        assertEquals(PerfectionCategoryKind.entries.toList(), summary.categories.map { it.category.kind })
        assertEquals("Golden Walnuts found", summary.progress(GOLDEN_WALNUTS)?.category?.name)
        assertEquals(154, summary.progress(PRODUCE_SHIPPED)?.category?.wikiTotal)
    }

    /**
     * iOS `testWeightsComeFromTheDecodedFixture` (ASV-318 amendment (b)): the overall percent reads the table's
     * weights. Fish 10 / 10 with every other kind 0 / 10: fish weight 10 gives 10 / 100; weight 30 gives 30 / 120.
     */
    @Test
    fun weightsComeFromTheDecodedFixture() {
        fun overall(fishWeight: Int): Double {
            val categories = bundled.map { if (it.kind == FISH_CAUGHT) it.copy(weight = fishWeight) else it }
            return overall(mapOf(FISH_CAUGHT to ProgressCount(10, 10)), categories)
        }
        assertEquals(10.0 / 100.0, overall(10), 1e-9)
        assertEquals(30.0 / 120.0, overall(30), 1e-9)
    }

    /** iOS `testThreeOfSevenStardropsLeaveTheOverallUnchanged` (all-or-nothing, G7). */
    @Test
    fun threeOfSevenStardropsLeaveTheOverallUnchanged() {
        assertEquals(overall(mapOf(STARDROPS to ProgressCount(0, 7))), overall(mapOf(STARDROPS to ProgressCount(3, 7))), 1e-12)
    }

    /** iOS `testSevenOfSevenStardropsAddTheirWholeWeight`: 7 / 7 adds 10. */
    @Test
    fun sevenOfSevenStardropsAddTheirWholeWeight() {
        val before = overall(mapOf(STARDROPS to ProgressCount(6, 7)))
        val after = overall(mapOf(STARDROPS to ProgressCount(7, 7)))
        assertEquals(10.0 / 100.0, after - before, 1e-9)
    }

    /** iOS `testElevenOfTwelveMonsterGoalsScoreNothing`: 11 / 12 adds 0. */
    @Test
    fun elevenOfTwelveMonsterGoalsScoreNothing() {
        assertEquals(0.0, overall(mapOf(MONSTER_SLAYER to ProgressCount(11, 12))), 1e-12)
        assertEquals(0.10, overall(mapOf(MONSTER_SLAYER to ProgressCount(12, 12))), 1e-9)
    }

    /** iOS `testObelisksAndPerUnitKindsScorePerUnit`; the stardrop row still shows n / total (1 / 7). */
    @Test
    fun obelisksAndPerUnitKindsScorePerUnit() = runBlocking {
        assertEquals(0.01, overall(mapOf(OBELISKS to ProgressCount(1, 4))), 1e-9)
        assertEquals(0.055, overall(mapOf(GREAT_FRIENDS to ProgressCount(17, 34))), 1e-9)
        assertEquals(setOf(STARDROPS, MONSTER_SLAYER, GOLDEN_CLOCK), ALL_OR_NOTHING_KINDS)
        val farm = farm()
        StardropProgress(store, farm.id).toggle("mines-floor-100")
        assertEquals(ProgressCount(1, 7), summary(farm).count(STARDROPS))
    }

    /** iOS `testATotalOfZeroIsUnavailableNotZeroPercent` (G3): 0 / 0 reads null; the overall is over the other 90. */
    @Test
    fun aTotalOfZeroIsUnavailableNotZeroPercent() {
        val summary = PerfectionSummary.of(bundled, counts(overriding = mapOf(STARDROPS to ProgressCount(0, 0))), emptyList())
        assertNull(summary.count(STARDROPS))
        assertEquals(90, summary.trackedWeight)
    }

    /**
     * iOS `testOverallUsesOnlyTrackedCategoriesWeightedByWiki`: only fish (1 / 3) and cooking (2 / 4) have a count;
     * both weigh 10, so the overall is their plain average, 41 %.
     */
    @Test
    fun overallUsesOnlyTrackedCategoriesWeightedByWiki() {
        val summary = PerfectionSummary.of(
            bundled,
            mapOf(FISH_CAUGHT to ProgressCount(1, 3), COOKING_RECIPES to ProgressCount(2, 4)),
            listOf(ChecklistGoalProgress(PerfectionText.MUSEUM_DONATIONS, ProgressCount(1, 3))),
        )
        assertEquals((1.0 / 3.0 + 2.0 / 4.0) / 2, summary.overallTrackedFraction!!, 1e-9)
        assertEquals(41, summary.overallTrackedWholePercent)
    }

    /** iOS `testOverallIsWeightedAverageOfTrackedCategories`: (15 × 0 + 10 × 1) / 25; the untracked 11 is ignored. */
    @Test
    fun overallIsWeightedAverageOfTrackedCategories() {
        val summary = PerfectionSummary(
            listOf(
                PerfectionCategoryProgress(category(PRODUCE_SHIPPED), ProgressCount(0, 10)),
                PerfectionCategoryProgress(category(FISH_CAUGHT), ProgressCount(10, 10)),
                PerfectionCategoryProgress(category(GREAT_FRIENDS), null),
            ),
            emptyList(),
        )
        assertEquals(25, summary.trackedWeight)
        assertEquals(0.4, summary.overallTrackedFraction!!, 1e-9)
    }

    /** iOS `testOverallIsNilWhenNothingIsTracked`. */
    @Test
    fun overallIsNilWhenNothingIsTracked() {
        val summary = PerfectionSummary.of(bundled, emptyMap(), emptyList())
        assertNull(summary.overallTrackedFraction)
        assertNull(summary.overallTrackedWholePercent)
        assertEquals("0 of 11 categories tracked in this app", summary.trackedCaption)
    }

    /**
     * The words of iOS `testTheScreenSaysUnavailableForANilCategory` (the screen itself is ASV-320's): a null count
     * reads "Unavailable", never 0 %; a count reads "c / t · p%" rounded down; the caption is the weight.
     */
    @Test
    fun aNilCategoryReadsUnavailable() {
        assertEquals("Unavailable", PerfectionCategoryProgress(category(GREAT_FRIENDS), null).valueText)
        val stardrops = PerfectionCategoryProgress(category(STARDROPS), ProgressCount(3, 7))
        assertEquals("3 / 7 · 42%", stardrops.valueText)
        assertEquals("10% of Perfection", stardrops.weightCaption)
        assertEquals("71 / 72 · 98%", PerfectionText.count(ProgressCount(71, 72)))
    }

    // MARK: the calculator over a farm

    /** iOS `testListsAllElevenWikiCategoriesWithWeightsSummingTo100`. */
    @Test
    fun listsAllElevenWikiCategoriesWithWeightsSummingTo100() = runBlocking {
        val summary = summary(farm())
        assertEquals(11, summary.categories.size)
        assertEquals(PerfectionCategoryKind.entries.toList(), summary.categories.map { it.category.kind })
        assertEquals(100, summary.categories.sumOf { it.category.weight })
    }

    /**
     * Ticket criterion 2 and iOS `testEmptyFarmCountsPerCategory` (over the bundled tables, not iOS's 5-fish fixture):
     * Obelisks read 0 / 4 and the Golden Clock 0 / 1 (the `building` flags, ASV-473) and Golden Walnuts 0 / 130 (the
     * `walnuts` flags, ASV-589): every category is tracked, so the tracked weight is 100 (95 + 5, the table's weights),
     * "11 of 11", overall 0 %.
     */
    @Test
    fun emptyFarmCountsPerCategory() = runBlocking {
        val summary = summary(farm())
        assertEquals(ProgressCount(0, 4), summary.count(OBELISKS))
        assertEquals(ProgressCount(0, 1), summary.count(GOLDEN_CLOCK))
        assertEquals(ProgressCount(0, 130), summary.count(GOLDEN_WALNUTS))
        assertEquals(emptyList<PerfectionCategoryKind>(), summary.categories.filter { !it.isTracked }.map { it.category.kind })
        assertEquals(4, category(OBELISKS).weight)
        assertEquals(10, category(GOLDEN_CLOCK).weight)
        assertEquals(5, category(GOLDEN_WALNUTS).weight)
        assertEquals(100, summary.trackedWeight)
        assertEquals(11, summary.trackedCategories.size)
        assertEquals("11 of 11 categories tracked in this app", summary.trackedCaption)
        assertEquals(0, summary.overallTrackedWholePercent)
        assertEquals(ProgressCount(0, 154), summary.count(PRODUCE_SHIPPED))
        assertEquals(ProgressCount(0, 12), summary.count(MONSTER_SLAYER))
        assertEquals(ProgressCount(0, 34), summary.count(GREAT_FRIENDS))
        assertEquals(ProgressCount(0, 25), summary.count(FARMER_LEVEL))
        assertEquals(ProgressCount(0, 7), summary.count(STARDROPS))
        assertEquals(ProgressCount(0, 81), summary.count(COOKING_RECIPES))
        assertEquals(ProgressCount(0, 149), summary.count(CRAFTING_RECIPES))
        assertEquals(ProgressCount(0, 72), summary.count(FISH_CAUGHT))
        assertEquals(
            listOf(PerfectionText.COMMUNITY_CENTER_BUNDLES, PerfectionText.MUSEUM_DONATIONS, PerfectionText.LOST_BOOKS),
            summary.otherGoals.map { it.title },
        )
        assertEquals(ProgressCount(0, 31), summary.goal(PerfectionText.COMMUNITY_CENTER_BUNDLES)?.count)
        assertEquals(ProgressCount(0, 95), summary.goal(PerfectionText.MUSEUM_DONATIONS)?.count)
        assertEquals(ProgressCount(0, 21), summary.goal(PerfectionText.LOST_BOOKS)?.count)
    }

    /**
     * iOS `testCompletedItemsAreCountedPerCategory` (`PerfectionProgressTests.swift:100-116`, which cooks dish 3),
     * through the checklists' own write paths: a fish, a dish (the Cooking list's [CookingModel.toggle], ASV-448), a
     * mineral, a Lost Book, one whole bundle and one item of another (1 bundle of 31).
     */
    @Test
    fun completedItemsAreCountedPerCategory() = runBlocking {
        val farm = farm()
        val fish = guideData.fish().rows.first { it.name !in PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION }.id
        store.setCompleted(farm.id, TrackerDomains.FISH, fish, true)
        val cooking = CookingModel(store, guideData, ListDisplayOptionsStore.create(context))
        cooking.toggle(farm, Dish.of(CookingModel.dishRows(guideData)[2], isCompleted = false))
        val museum = MuseumModel(store, guideData)
        museum.toggle(farm, guideData.museum().rows.first { it.kind == "mineral" }.id)
        museum.toggle(farm, guideData.museum().rows.first { it.kind == "lostBook" }.id)
        val cc = CommunityCenterRooms(store, guideData)
        val bundles = cc.rooms(farm).first().flatMap { it.bundles }
        val whole = bundles.first()
        val other = bundles.first { it != whole && it.needed > 1 }
        whole.items.forEach { cc.toggle(farm, it) }
        cc.toggle(farm, other.items.first())

        val summary = summary(farm)
        assertEquals(ProgressCount(1, 72), summary.count(FISH_CAUGHT))
        assertEquals(ProgressCount(1, 81), summary.count(COOKING_RECIPES))
        assertEquals(ProgressCount(1, 31), summary.goal(PerfectionText.COMMUNITY_CENTER_BUNDLES)?.count)
        assertEquals(ProgressCount(1, 95), summary.goal(PerfectionText.MUSEUM_DONATIONS)?.count)
        assertEquals(ProgressCount(1, 21), summary.goal(PerfectionText.LOST_BOOKS)?.count)
    }

    /**
     * BACKLOG 11.0.1 (The Developer chose "Match iOS", 2026-12-03; ASV-448): a remixed farm's Community Center row
     * counts the **standard** set, as iOS's `otherGoals()` does (`PerfectionProgress.swift:231-240` over the seeded
     * standard bundles, `ContentFarmSeeder.swift:47-55`). A remixed-only bundle ticked whole counts nothing; a standard
     * bundle ticked whole on the remixed screen counts 1 of 31. (Replaces ASV-318's `aRemixedFarmCountsItsRemixedBundleSet`,
     * which pinned the farm's own set; on the old calculator this reads 2 of the remixed set's size.)
     */
    @Test
    fun aRemixedFarmCountsTheStandardBundleSet() = runBlocking {
        val farm = farm(remixed = true)
        val cc = CommunityCenterRooms(store, guideData)
        val bundles = cc.rooms(farm).first().flatMap { it.bundles }
        val remixedOnly = bundles.first { it.bundleId == "remixed-adventurers-bundle" }
        assertEquals("a remixed-only bundle's rows live in ccRemixed", TrackerDomains.CC_REMIXED, remixedOnly.items.first().key.domain)
        remixedOnly.items.forEach { cc.toggle(farm, it) }
        val standardOnRemixed = bundles.first { it.slotId != null && it.items.first().key.domain == TrackerDomains.CC_STANDARD }
        standardOnRemixed.items.forEach { cc.toggle(farm, it) }

        assertEquals(ProgressCount(1, 31), summary(farm).goal(PerfectionText.COMMUNITY_CENTER_BUNDLES)?.count)
        val standardFarm = farm()
        assertEquals(ProgressCount(0, 31), summary(standardFarm).goal(PerfectionText.COMMUNITY_CENTER_BUNDLES)?.count)
    }

    /** iOS `testAnEmptyFriendshipTableIsUnavailableAndLeftOutOfTheOverall`: here 100 − 11 = 89 over 10 categories. */
    @Test
    fun anEmptyFriendshipTableIsUnavailableAndLeftOutOfTheOverall() = runBlocking {
        val summary = summary(farm(), PerfectionCalculator(store, guideData, data.copy(friendship = emptyList())))
        assertNull(summary.count(GREAT_FRIENDS))
        assertEquals(89, summary.trackedWeight)
        assertEquals(10, summary.trackedCategories.size)
    }

    /**
     * iOS `testEmptyPerfectionTablesAreUnavailable`: empty stardrop, shipping, goal and skill tables read null, as do
     * Obelisks and the Golden Clock over a Buildings table with none of their ids (iOS `buildingCount`: "nil when the
     * Buildings table has none of them") and Golden Walnuts over an empty walnut table (the empty-loader half of
     * `PerfectionWiringTests.swift:28`, ASV-589). (Crafting reads the bundled `CraftingRecipes.json` through ASV-309 and has no table
     * to empty here: its empty case is `PerfectionCountingTest.countedOfZeroIsNull`.)
     */
    @Test
    fun emptyPerfectionTablesAreUnavailable() = runBlocking {
        val empty = data.copy(
            stardrops = emptyList(), shipping = emptyList(), eradicationGoals = emptyList(), skills = emptyList(),
            buildingIds = emptySet(), walnuts = emptyList(),
        )
        val farm = farm()
        store.setCompleted(farm.id, BuildingsDomains.BUILDING, PerfectionBuildings.GOLD_CLOCK_ID, true)
        val summary = summary(farm, PerfectionCalculator(store, guideData, empty))
        for (kind in listOf(STARDROPS, PRODUCE_SHIPPED, OBELISKS, GOLDEN_CLOCK, MONSTER_SLAYER, FARMER_LEVEL, GOLDEN_WALNUTS)) {
            assertNull("$kind should be Unavailable", summary.count(kind))
        }
    }

    /** Monster Slayer Hero counts goals whose kills reach `killTarget`; a claimed reward is not a kill. */
    @Test
    fun monsterSlayerCountsKillsAtTheTargetNotClaims() = runBlocking {
        val farm = farm()
        val (bats, insects) = data.eradicationGoals.let { goals -> goals.single { it.id == "bats" } to goals.single { it.id == "cave-insects" } }
        val progress = EradicationProgress(store, farm.id)
        progress.setKills(bats.id, bats.killTarget - 1)
        progress.toggleClaimed(insects.id)
        assertEquals(ProgressCount(0, 12), summary(farm).count(MONSTER_SLAYER))
        progress.setKills(bats.id, bats.killTarget)
        assertEquals(ProgressCount(1, 12), summary(farm).count(MONSTER_SLAYER))
    }

    /** Farmer level: (Σ levels) / 2 of 25 (every skill at 10, halved). */
    @Test
    fun farmerLevelIsOverTwentyFive() = runBlocking {
        val farm = farm()
        store.setValue(farm.id, SkillsDomains.SKILL_LEVEL, "farming", 10)
        store.setValue(farm.id, SkillsDomains.SKILL_LEVEL, "mining", 5)
        assertEquals(ProgressCount(7, 25), summary(farm).count(FARMER_LEVEL))
    }

    /**
     * iOS `testValuesUpdateAfterItemIsCheckedAndUnchecked`: one flow re-emits on each check-off. Fish 1 / 72 alone is
     * 10 × (1 / 72) / 100 of the tracked weight.
     */
    @Test
    fun valuesUpdateAfterItemIsCheckedAndUnchecked() = runBlocking {
        val farm = farm()
        val fish = guideData.fish().rows.first { it.name == "Pufferfish" }.id
        val dish = Dish.of(CookingModel.dishRows(guideData).first(), isCompleted = false).entityId
        assertEquals(0, summary(farm).count(FISH_CAUGHT)?.completed)

        store.toggleCompleted(farm.id, TrackerDomains.FISH, fish)
        val afterCheck = calculator.summary(farm).first { it.count(FISH_CAUGHT)?.completed == 1 }
        assertEquals(10.0 * (1.0 / 72.0) / 100.0, afterCheck.overallTrackedFraction!!, 1e-12)

        store.toggleCompleted(farm.id, TrackerDomains.COOKED_DISHES, dish)
        assertEquals(1, summary(farm).count(COOKING_RECIPES)?.completed)

        store.toggleCompleted(farm.id, TrackerDomains.FISH, fish)
        assertEquals(0, summary(farm).count(FISH_CAUGHT)?.completed)
    }

    /**
     * iOS `testTheOverallPercentIsTheScreensSummary` (`PerfectionOverallPercentTests`; the widget consumer is S8):
     * shipping 40 slots moves the overall whole percent.
     */
    @Test
    fun theOverallPercentIsTheScreensSummary() = runBlocking {
        val farm = farm()
        val before = summary(farm).overallTrackedWholePercent!!
        data.shipping.take(40).forEach { store.setCompleted(farm.id, PerfectionTrackers.SHIPPED, it.id, true) }
        val after = summary(farm)
        assertEquals(ProgressCount(40, 154), after.count(PRODUCE_SHIPPED))
        assertEquals(ProgressCount.wholePercent(15.0 * 40 / 154 / 100), after.overallTrackedWholePercent)
        assertTrue("shipping 40 items moves the figure", after.overallTrackedWholePercent!! > before)
    }

    /**
     * ASV-414: on a co-op farm Monster Slayer Hero (all-or-nothing) scores the player who completed it: the host's
     * 11 / 12 scores nothing, the farmhand's 12 / 12 the whole weight, so the category reads 12 / 12 and adds 10 of the
     * tracked 100.
     */
    @Test
    fun aFarmhandsCompletedMonsterSlayerScoresOneWhileTheHostHasElevenOfTwelve() = runBlocking {
        val farm = farm()
        val goals = data.eradicationGoals
        val host = EradicationProgress(store, farm.id)
        goals.take(11).forEach { host.setKills(it.id, it.killTarget) }
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val farmhand = coop.addPlayer(farm.id, "Abigail").id
        val theirs = EradicationProgress(store, farm.id, farmhand)
        goals.forEach { theirs.setKills(it.id, it.killTarget) }

        val summary = summary(farm)
        val slayer = summary.progress(MONSTER_SLAYER)!!
        assertEquals(ProgressCount(12, 12), slayer.count)
        assertEquals(1.0, slayer.scoredFraction, 0.0)
        assertEquals(10.0 / 100.0, summary.overallTrackedFraction!!, 1e-9)
    }

    // MARK: Obelisks and the Golden Clock (ASV-473)

    /**
     * iOS `testObelisksAndTheGoldClockReadTheBuildingFlags` (`PerfectionWiringTests.swift:106`) through the calculator:
     * `earthObelisk` and `goldClock` ticked read Obelisks 1 / 4 and Golden Clock 1 / 1. Obelisks score per obelisk (4 %
     * × 1 / 4) and the complete Gold Clock its whole 10 %: 11 of the tracked 100.
     */
    @Test
    fun obelisksAndTheGoldClockReadTheBuildingFlags() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            store.setCompleted(farm.id, BuildingsDomains.BUILDING, "earthObelisk", true)
            store.setCompleted(farm.id, BuildingsDomains.BUILDING, "goldClock", true)
            val summary = summary(farm)
            assertEquals(ProgressCount(1, 4), summary.count(OBELISKS))
            assertEquals(ProgressCount(1, 1), summary.count(GOLDEN_CLOCK))
            assertEquals(11.0 / 100.0, summary.overallTrackedFraction!!, 1e-9)
            assertEquals("another farm's buildings are not counted", ProgressCount(0, 4), summary(farm()).count(OBELISKS))
        }
    }

    /**
     * iOS `PerfectionCalculatorTests.swift:198`'s half of that case: an id the Buildings table lacks is left out of both
     * numbers (Obelisks 1 / 3 with no `islandObelisk` row, though its flag is set).
     */
    @Test
    fun anObeliskMissingFromTheTableIsLeftOutOfBothNumbers() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            store.setCompleted(farm.id, BuildingsDomains.BUILDING, "earthObelisk", true)
            store.setCompleted(farm.id, BuildingsDomains.BUILDING, "islandObelisk", true)
            val withoutIsland = PerfectionCalculator(store, guideData, data.copy(buildingIds = data.buildingIds - "islandObelisk"))
            val summary = summary(farm, withoutIsland)
            assertEquals(ProgressCount(1, 3), summary.count(OBELISKS))
            assertEquals(ProgressCount(0, 1), summary.count(GOLDEN_CLOCK))
        }
    }

    /**
     * Sprint 6b README decision 9: the raw flag, no tier logic. Obelisks and the Gold Clock are no tier of any chain
     * in the bundled table, and ticking every other building (later tiers included) moves neither count.
     */
    @Test
    fun onlyTheirOwnBuildingFlagsCount() = runBlocking {
        withTimeout(TIMEOUT) {
            val buildings = BuildingsTables.of(guideData).buildings
            val counted = (PerfectionBuildings.OBELISK_IDS + PerfectionBuildings.GOLD_CLOCK_ID).toSet()
            assertEquals(buildings.map { it.id }.toSet(), data.buildingIds)
            assertTrue(buildings.none { it.id in counted && it.upgradesFromId != null })
            assertTrue(buildings.none { it.upgradesFromId in counted })
            val farm = farm()
            buildings.filter { it.id !in counted }.forEach { store.setCompleted(farm.id, BuildingsDomains.BUILDING, it.id, true) }
            val summary = summary(farm)
            assertEquals(ProgressCount(0, 4), summary.count(OBELISKS))
            assertEquals(ProgressCount(0, 1), summary.count(GOLDEN_CLOCK))
        }
    }

    /**
     * A tick on Buildings updates Perfection at once: one collection of [PerfectionCalculator.summary], started before
     * the write, re-emits with the new count (no rebuild), for a tick, a second building and an untick.
     */
    @Test
    fun aTickOnBuildingsUpdatesThePerfectionSummary() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            val seen = MutableStateFlow<List<PerfectionSummary>>(emptyList())
            val collector = room.scope().launch { calculator.summary(farm).collect { summary -> seen.update { it + summary } } }
            try {
                val first = seen.first { it.isNotEmpty() }.last()
                assertEquals(ProgressCount(0, 4), first.count(OBELISKS))
                assertEquals(ProgressCount(0, 1), first.count(GOLDEN_CLOCK))

                store.toggleCompleted(farm.id, BuildingsDomains.BUILDING, "desertObelisk")
                val afterObelisk = seen.first { it.last().count(OBELISKS) == ProgressCount(1, 4) }.last()
                assertEquals(ProgressCount(0, 1), afterObelisk.count(GOLDEN_CLOCK))
                assertEquals(1.0 / 100.0, afterObelisk.overallTrackedFraction!!, 1e-9)

                store.toggleCompleted(farm.id, BuildingsDomains.BUILDING, PerfectionBuildings.GOLD_CLOCK_ID)
                val afterClock = seen.first { it.last().count(GOLDEN_CLOCK) == ProgressCount(1, 1) }.last()
                assertEquals(ProgressCount(1, 4), afterClock.count(OBELISKS))
                assertEquals(11.0 / 100.0, afterClock.overallTrackedFraction!!, 1e-9)

                store.toggleCompleted(farm.id, BuildingsDomains.BUILDING, "desertObelisk")
                val afterUntick = seen.first { it.last().count(OBELISKS) == ProgressCount(0, 4) && it.size >= 4 }.last()
                assertEquals(ProgressCount(1, 1), afterUntick.count(GOLDEN_CLOCK))
                assertEquals("one emission per write, on the one collection", 4, seen.value.size)
            } finally {
                collector.cancelAndJoin()
            }
        }
    }

    /** A write to a domain Perfection does not read re-emits nothing (LANES rule 3: no rebuild on unrelated changes). */
    @Test
    fun aBuildingPlanOrToolUpgradeWriteReEmitsNothing() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            val seen = MutableStateFlow<List<PerfectionSummary>>(emptyList())
            val collector = room.scope().launch { calculator.summary(farm).collect { summary -> seen.update { it + summary } } }
            try {
                seen.first { it.isNotEmpty() }
                store.setText(farm.id, BuildingsDomains.BUILDING_PLAN, "building:goldClock", "on")
                store.setValue(farm.id, BuildingsDomains.TOOL_UPGRADE, "pickaxe", 4)
                store.setCompleted(farm.id, BuildingsDomains.RENOVATION, "addAttic", true)
                // The marker write below is read by the collection, so every earlier write has been seen by then.
                store.setCompleted(farm.id, BuildingsDomains.BUILDING, "waterObelisk", true)
                seen.first { it.last().count(OBELISKS) == ProgressCount(1, 4) }
                assertEquals(2, seen.value.size)
            } finally {
                collector.cancelAndJoin()
            }
        }
    }

    /**
     * Co-op (A20; `building` is a shared domain): on a farm with a farmhand, the summary as the farmhand sees it reads
     * the host's `building` rows. A box ticked as the host and one ticked as the farmhand both land on the host's rows
     * and count once, the same for either viewer, on the co-op path ([CoopPerfection.highest] over two players).
     */
    @Test
    fun aFarmhandReadsTheHostsBuildingFlags() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
            val farmhand = coop.addPlayer(farm.id, "Abigail").id
            val asFarmhand = PerfectionCalculator(store, guideData, data, farmhand)
            assertEquals(ProgressCount(0, 4), summary(farm, asFarmhand).count(OBELISKS))
            assertEquals(ProgressCount(0, 1), summary(farm, asFarmhand).count(GOLDEN_CLOCK))

            store.setCompleted(farm.id, BuildingsDomains.BUILDING, "earthObelisk", true)
            store.setCompleted(farm.id, BuildingsDomains.BUILDING, PerfectionBuildings.GOLD_CLOCK_ID, true, playerId = farmhand)
            store.setCompleted(farm.id, BuildingsDomains.BUILDING, "waterObelisk", true, playerId = farmhand)
            assertEquals(
                "every building row is the host's",
                setOf(ProgressScope.HOST),
                room.db.getTrackerProgressDao().allRows(farm.id).filter { it.domain == BuildingsDomains.BUILDING }.map { it.playerId }.toSet(),
            )
            for (viewer in listOf(calculator, asFarmhand)) {
                val summary = summary(farm, viewer)
                assertEquals(ProgressCount(2, 4), summary.count(OBELISKS))
                assertEquals(ProgressCount(1, 1), summary.count(GOLDEN_CLOCK))
                assertEquals(ProgressCount(0, 130), summary.count(GOLDEN_WALNUTS))
                assertEquals(100, summary.trackedWeight)
                assertEquals((4 * 2.0 / 4 + 10) / 100.0, summary.overallTrackedFraction!!, 1e-9)
            }
        }
    }

    /** The co-op path re-emits on a `building` write too: one collection, started before the tick. */
    @Test
    fun aTickOnBuildingsUpdatesACoopFarmsSummary() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            CoopPlayers(store, ActivePlayerPreference(preferences), room.scope()).addPlayer(farm.id, "Abigail")
            val seen = MutableStateFlow<List<PerfectionSummary>>(emptyList())
            val collector = room.scope().launch { calculator.summary(farm).collect { summary -> seen.update { it + summary } } }
            try {
                assertEquals(ProgressCount(0, 1), seen.first { it.isNotEmpty() }.last().count(GOLDEN_CLOCK))
                store.toggleCompleted(farm.id, BuildingsDomains.BUILDING, PerfectionBuildings.GOLD_CLOCK_ID)
                val after = seen.first { it.last().count(GOLDEN_CLOCK) == ProgressCount(1, 1) }.last()
                assertEquals(ProgressCount(0, 4), after.count(OBELISKS))
                assertEquals(2, seen.value.size)
            } finally {
                collector.cancelAndJoin()
            }
        }
    }

    // MARK: Golden Walnuts (ASV-589)

    /** The first walnut of the bundled table whose `count` is 1 (iOS `testGoldenWalnutsReadTheWalnutTracker`'s one walnut). */
    private val oneWalnut get() = data.walnuts.first { it.count == 1 }

    /**
     * iOS `testGoldenWalnutsReadTheWalnutTracker` (`PerfectionWiringTests.swift:59`): one count-1 walnut ticked reads
     * 1 / 130, and the row's text carries the percent. The table's own total is 130 (iOS `:37`).
     */
    @Test
    fun goldenWalnutsReadTheWalnutTracker() = runBlocking {
        withTimeout(TIMEOUT) {
            assertEquals(130, data.walnuts.sumOf { it.count })
            val farm = farm()
            assertEquals(ProgressCount(0, 130), summary(farm).count(GOLDEN_WALNUTS))
            store.setCompleted(farm.id, IslandDomains.WALNUTS, oneWalnut.id, true)
            val summary = summary(farm)
            assertEquals(ProgressCount(1, 130), summary.count(GOLDEN_WALNUTS))
            assertEquals("1 / 130 · 0%", summary.progress(GOLDEN_WALNUTS)?.valueText)
            assertEquals("another farm's walnuts are not counted", ProgressCount(0, 130), summary(farm()).count(GOLDEN_WALNUTS))
        }
    }

    /** A walnut worth several counts adds all of them (`IslandCounter.found` is the sum of `count`, not the number of rows). */
    @Test
    fun aWalnutWorthSeveralCountsAddsThemAll() = runBlocking {
        withTimeout(TIMEOUT) {
            val several = data.walnuts.first { it.count > 1 }
            val farm = farm()
            store.setCompleted(farm.id, IslandDomains.WALNUTS, several.id, true)
            assertEquals(ProgressCount(several.count, 130), summary(farm).count(GOLDEN_WALNUTS))
        }
    }

    /**
     * Golden Walnuts earn per walnut (not all-or-nothing): 5 % x 1 / 130 of the tracked 100, and the island's other
     * domains are not read (a bought Parrot unlock subtracts nothing from the count).
     */
    @Test
    fun goldenWalnutsScorePerWalnutAndIgnoreSpentOnes() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            store.setCompleted(farm.id, IslandDomains.WALNUTS, oneWalnut.id, true)
            store.setCompleted(farm.id, IslandDomains.PARROT_UNLOCKS, IslandTables.of(guideData).parrotUnlocks.first().id, true)
            val summary = summary(farm)
            assertEquals(ProgressCount(1, 130), summary.count(GOLDEN_WALNUTS))
            assertEquals(5.0 * (1.0 / 130.0) / 100.0, summary.overallTrackedFraction!!, 1e-12)
        }
    }

    /**
     * A walnut tick updates Perfection at once: one collection of [PerfectionCalculator.summary], started before the
     * write, re-emits with the new count (no rebuild), for a tick and an untick.
     */
    @Test
    fun aWalnutTickUpdatesThePerfectionSummary() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            val seen = MutableStateFlow<List<PerfectionSummary>>(emptyList())
            val collector = room.scope().launch { calculator.summary(farm).collect { summary -> seen.update { it + summary } } }
            try {
                assertEquals(ProgressCount(0, 130), seen.first { it.isNotEmpty() }.last().count(GOLDEN_WALNUTS))
                store.toggleCompleted(farm.id, IslandDomains.WALNUTS, oneWalnut.id)
                val after = seen.first { it.last().count(GOLDEN_WALNUTS) == ProgressCount(1, 130) }.last()
                assertEquals(ProgressCount(0, 4), after.count(OBELISKS))
                store.toggleCompleted(farm.id, IslandDomains.WALNUTS, oneWalnut.id)
                seen.first { it.last().count(GOLDEN_WALNUTS) == ProgressCount(0, 130) && it.size >= 3 }
                assertEquals("one emission per write, on the one collection", 3, seen.value.size)
            } finally {
                collector.cancelAndJoin()
            }
        }
    }

    /**
     * A write to another island domain adds no summary emission. Equal summaries are dropped
     * (`distinctUntilChanged`), so a rebuild that changes no count is not seen here.
     */
    @Test
    fun aTickOnAnotherIslandDomainReEmitsNothingForWalnuts() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            val tables = IslandTables.of(guideData)
            val seen = MutableStateFlow<List<PerfectionSummary>>(emptyList())
            val collector = room.scope().launch { calculator.summary(farm).collect { summary -> seen.update { it + summary } } }
            try {
                seen.first { it.isNotEmpty() }
                store.setCompleted(farm.id, IslandDomains.PARROT_UNLOCKS, tables.parrotUnlocks.first().id, true)
                store.setCompleted(farm.id, IslandDomains.FIELD_OFFICE, "unused.slot", true)
                store.setCompleted(farm.id, IslandDomains.JOURNAL_SCRAPS, tables.journalScraps.first().id, true)
                // The marker write below is read by the collection, so every earlier write has been seen by then.
                store.setCompleted(farm.id, IslandDomains.WALNUTS, oneWalnut.id, true)
                seen.first { it.last().count(GOLDEN_WALNUTS) == ProgressCount(1, 130) }
                assertEquals(2, seen.value.size)
            } finally {
                collector.cancelAndJoin()
            }
        }
    }

    /**
     * Co-op (A20; `walnuts` is a shared domain): a walnut ticked while viewing a farmhand lands on the host's row, and
     * every player's summary reads it once, on the co-op path ([CoopPerfection.highest] is not applied to it).
     */
    @Test
    fun aFarmhandReadsTheHostsWalnuts() = runBlocking {
        withTimeout(TIMEOUT) {
            val farm = farm()
            val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
            val farmhand = coop.addPlayer(farm.id, "Abigail").id
            val asFarmhand = PerfectionCalculator(store, guideData, data, farmhand)
            val other = data.walnuts.first { it.count == 1 && it.id != oneWalnut.id }
            store.setCompleted(farm.id, IslandDomains.WALNUTS, oneWalnut.id, true)
            store.setCompleted(farm.id, IslandDomains.WALNUTS, other.id, true, playerId = farmhand)
            assertEquals(
                "every walnut row is the host's",
                setOf(ProgressScope.HOST),
                room.db.getTrackerProgressDao().allRows(farm.id).filter { it.domain == IslandDomains.WALNUTS }.map { it.playerId }.toSet(),
            )
            for (viewer in listOf(calculator, asFarmhand)) {
                assertEquals(ProgressCount(2, 130), summary(farm, viewer).count(GOLDEN_WALNUTS))
            }
        }
    }

    private companion object {
        const val TIMEOUT = 20_000L
    }
}
