package com.pickledgames.stardewvalleyguide.perfection

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.COOKING_RECIPES
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.CRAFTING_RECIPES
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.FARMER_LEVEL
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.FISH_CAUGHT
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GOLDEN_CLOCK
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GOLDEN_WALNUTS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.GREAT_FRIENDS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.MONSTER_SLAYER
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.OBELISKS
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.PRODUCE_SHIPPED
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind.STARDROPS
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-414: Perfection on a co-op farm. Ports, by name, iOS `CoopPerfectionTests` (SVG-541,
 * `Packages/PerfectionFeature/Tests/PerfectionFeatureTests/CoopPerfectionTests.swift` at `034ccf35`): each category
 * scores the highest any one player reached (the wiki's "Perfection" §Multiplayer); shared categories count once.
 *
 * iOS's harness fakes Golden Walnuts at 65 / 130 for both players; here both players tick walnuts summing 65, which the
 * shared `walnuts` domain stores once on the host's rows (ASV-589), so the figures are iOS's, over the tracked weight
 * 100. (Obelisks and the Gold Clock read the `building` flags since ASV-473, 0 here.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CoopPerfectionTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("coop-perfection-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val guideData = GuideDataTestFiles.guideData()
    private val data = runBlocking { PerfectionData.load(guideData) }
    private val calculator = PerfectionCalculator(store, guideData, data)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private suspend fun farm(): StoredFarm {
        val id = farmDao.insertFarm(Farm("Farm", FarmType.Standard))
        return store.farms().first().single { it.id == id }
    }

    private fun PerfectionSummary.count(kind: PerfectionCategoryKind) = progress(kind)?.count

    /** The first [count] skills at level 10, as [playerId]: a farmer level of 5 × [count] of 25. */
    private suspend fun levels(farm: StoredFarm, count: Int, playerId: String) =
        data.skills.take(count).forEach { store.setValue(farm.id, SkillsDomains.SKILL_LEVEL, it.id, 10, playerId) }

    /** The first [count] eradication goals at their kill target, as [playerId]. */
    private suspend fun slayed(farm: StoredFarm, count: Int, playerId: String) {
        val progress = EradicationProgress(store, farm.id, playerId)
        data.eradicationGoals.take(count).forEach { progress.setKills(it.id, it.killTarget) }
    }

    /** Every recipe that counts for Perfection crafted, as [playerId]. */
    private suspend fun craftedAll(farm: StoredFarm, playerId: String) =
        guideData.craftingRecipes().rows.filter { it.countsForPerfection }
            .forEach { store.setCompleted(farm.id, CraftingProgress.CRAFTING, it.id, true, playerId) }

    /**
     * Walnuts summing 65 found, as both players tick them (iOS fakes 65 / 130 for each): `walnuts` is shared, so both
     * writes land on the host's one row per walnut and the 65 is counted once.
     */
    private suspend fun walnuts(farm: StoredFarm, vararg playerIds: String) {
        var sum = 0
        for (walnut in data.walnuts) {
            if (sum + walnut.count > 65) continue
            sum += walnut.count
            playerIds.forEach { store.setCompleted(farm.id, IslandDomains.WALNUTS, walnut.id, true, it) }
        }
        assertEquals(65, sum)
    }

    /**
     * iOS's `players()`: the host at farmer level 20 / 25, Monster Slayer 11 / 12, crafting 0; the farmhand Sam at
     * farmer level 10 / 25, Monster Slayer 6 / 12, every recipe crafted and every counted fish caught; both with 65
     * walnuts ([walnuts]). Returns Sam's progress id.
     */
    private suspend fun players(farm: StoredFarm): String {
        levels(farm, 4, HOST)
        slayed(farm, 11, HOST)
        val sam = coop.addPlayer(farm.id, "Sam").id
        walnuts(farm, HOST, sam)
        levels(farm, 2, sam)
        slayed(farm, 6, sam)
        craftedAll(farm, sam)
        PerfectionCounting.countedFishIds(guideData).forEach { store.setCompleted(farm.id, TrackerDomains.FISH, it, true, sam) }
        return sam
    }

    /** iOS `testTheBundledWeightsAreTheOnesTheExpectedPercentsUse`: the bundled `PerfectionCategories.json` weights. */
    @Test
    fun theBundledWeightsAreTheOnesTheExpectedPercentsUse() {
        assertEquals(
            mapOf(
                COOKING_RECIPES to 10, CRAFTING_RECIPES to 10, FARMER_LEVEL to 5, FISH_CAUGHT to 10, GOLDEN_CLOCK to 10,
                GOLDEN_WALNUTS to 5, GREAT_FRIENDS to 11, MONSTER_SLAYER to 10, OBELISKS to 4, PRODUCE_SHIPPED to 15,
                STARDROPS to 10,
            ),
            data.categories.associate { it.kind to it.weight },
        )
    }

    /**
     * iOS `testACoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached`: farmer level max(20, 10) / 25 × 5 = 4;
     * crafting max(0, 149) / 149 × 10 = 10; fish max(0, all) × 10 = 10; walnuts (shared, the same for both) 65 / 130 × 5
     * = 2.5; Monster Slayer (all-or-nothing) 11 / 12 and 6 / 12, never summed to 17 / 12, so 0; everything else 0 for
     * both. (4 + 10 + 10 + 2.5) / 100 = 26.5 % → 26 (rounded down).
     */
    @Test
    fun aCoopFarmScoresEachCategoryAtTheHighestAnyOnePlayerReached() = runBlocking {
        val farm = farm()
        players(farm)
        val summary = calculator.summary(farm).first()
        assertEquals(26, summary.overallTrackedWholePercent)
        assertEquals(0.265, summary.overallTrackedFraction!!, 1e-9)
        assertEquals("the host's", ProgressCount(20, 25), summary.count(FARMER_LEVEL))
        assertEquals("the farmhand's", ProgressCount(149, 149), summary.count(CRAFTING_RECIPES))
        val slayer = summary.count(MONSTER_SLAYER)!!
        assertEquals("never split: 11 + 6 is not 17", ProgressCount(11, 12), slayer)
        assertFalse(slayer.isComplete)
        assertEquals("counted once", ProgressCount(65, 130), summary.count(GOLDEN_WALNUTS))
        assertTrue(summary.count(FISH_CAUGHT)!!.isComplete)
    }

    /**
     * iOS `testASinglePlayerFarmScoresAsBefore`: a farm with one player is scored exactly as before. Hand-computed for
     * the host alone: farmer level 20 / 25 × 5 = 4 + walnuts 65 / 130 × 5 = 2.5 = 6.5 % → 6.
     */
    @Test
    fun aSinglePlayerFarmScoresAsBefore() = runBlocking {
        val farm = farm()
        levels(farm, 4, HOST)
        slayed(farm, 11, HOST)
        walnuts(farm, HOST)
        val before = calculator.summary(farm, flowOf(emptyList())).first()
        assertEquals(6, before.overallTrackedWholePercent)
        assertEquals(0.065, before.overallTrackedFraction!!, 1e-9)
        assertEquals("no roster rows: the derived host alone", before, calculator.summary(farm).first())
        assertEquals(before, calculator.summary(farm, flowOf(listOf(PlayerRecord.host(farm.id)))).first())
    }

    /** iOS `testTheHighestCountKeepsTheEarlierPlayerOnATieAndNilWhenNoneCounts`. */
    @Test
    fun theHighestCountKeepsTheEarlierPlayerOnATieAndNilWhenNoneCounts() {
        val a = ProgressCount(3, 6)
        val b = ProgressCount(6, 12)
        assertEquals(a, CoopPerfection.highest(listOf(a, b), FISH_CAUGHT))
        assertEquals(b, CoopPerfection.highest(listOf(null, b), FISH_CAUGHT))
        assertNull(CoopPerfection.highest(listOf(null, null), FISH_CAUGHT))
        assertEquals(
            ProgressCount(7, 7),
            CoopPerfection.highest(listOf(ProgressCount(6, 7), ProgressCount(7, 7)), STARDROPS),
        )
    }

    /**
     * LANES rule 3 and ASV-405's remove: the summary follows the roster on one subscription. Adding a farmhand whose
     * rows are already stored adds their counts to the next emission; removing them (their rows deleted, the roster
     * row tombstoned) drops their counts from the next emission, back to the host alone.
     */
    @Test
    fun removingAFarmhandDropsItsCountsFromTheNextEmission() = runBlocking {
        val farm = farm()
        levels(farm, 4, HOST)
        val sam = PlayerRecord(id = PlayerRecord.newFarmhandId(), name = "Sam")
        craftedAll(farm, sam.id)
        val emissions = Channel<PerfectionSummary>(Channel.UNLIMITED)
        val collector = CoroutineScope(Dispatchers.Default)
        collector.launch { calculator.summary(farm).collect { emissions.send(it) } }
        try {
            val hostAlone = withTimeout(TIMEOUT_MS) { emissions.receive() }
            assertEquals(ProgressCount(0, 149), hostAlone.count(CRAFTING_RECIPES))

            coop.addPlayer(farm.id, sam)
            val added = withTimeout(TIMEOUT_MS) { emissions.receive() }
            assertEquals("the farmhand's, from the next emission", ProgressCount(149, 149), added.count(CRAFTING_RECIPES))

            coop.removePlayer(farm.id, sam.id)
            val next = withTimeout(TIMEOUT_MS) { emissions.receive() }
            assertEquals(ProgressCount(0, 149), next.count(CRAFTING_RECIPES))
            assertEquals(ProgressCount(20, 25), next.count(FARMER_LEVEL))
            assertEquals(hostAlone, next)
        } finally {
            collector.cancel()
        }
    }

    /**
     * Each player's count from one query ([CoopPerfection.playerCounts]) is the count the single-player calculator
     * reads as that player, in every category: a farmhand with a stardrop ticked, slots shipped, a spouse and a friend
     * at 12 hearts (clamped to 14 and 10) and one at 3, a dish cooked, a goal killed and one claimed but not killed, a
     * skill level, a recipe crafted and a fish caught; the host has nothing, so the farmhand's counts win or tie.
     */
    @Test
    fun eachPlayersCountsAreTheOnesTheSinglePlayerCalculatorReads() = runBlocking {
        val farm = farm()
        val sam = coop.addPlayer(farm.id, "Sam").id
        StardropProgress(store, farm.id, sam).toggle(data.stardrops.first().id)
        data.shipping.take(5).forEach { store.setCompleted(farm.id, PerfectionTrackers.SHIPPED, it.id, true, sam) }
        val (spouse, friend) = data.friendship.filter { it.hearts == 10 }.let { it[0] to it[1] }
        FriendshipProgress(store, farm.id, sam) { sam }.setSpouse(spouse.villagerId)
        store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, spouse.villagerId, 12, sam)
        store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, friend.villagerId, 12, sam)
        store.setValue(farm.id, TrackerDomains.FRIENDSHIP_HEARTS, data.friendship.last().villagerId, 3, sam)
        val dish = Dish.of(CookingModel.dishRows(guideData).first(), isCompleted = false).entityId
        store.setCompleted(farm.id, TrackerDomains.COOKED_DISHES, dish, true, sam)
        val eradication = EradicationProgress(store, farm.id, sam)
        eradication.setKills(data.eradicationGoals[0].id, data.eradicationGoals[0].killTarget)
        eradication.toggleClaimed(data.eradicationGoals[1].id)
        store.setValue(farm.id, SkillsDomains.SKILL_LEVEL, data.skills.first().id, 7, sam)
        store.setCompleted(farm.id, CraftingProgress.CRAFTING, guideData.craftingRecipes().rows.first { it.countsForPerfection }.id, true, sam)
        store.setCompleted(farm.id, TrackerDomains.FISH, PerfectionCounting.countedFishIds(guideData).first(), true, sam)
        store.setCompleted(farm.id, TrackerDomains.MUSEUM, PerfectionCounting.museumDonationIds(guideData).first(), true)

        val coopSummary = calculator.summary(farm).first()
        val asSam = PerfectionCalculator(store, guideData, data, sam).summary(farm, flowOf(emptyList())).first()
        assertEquals(asSam, coopSummary)
        assertEquals(ProgressCount(2, 34), coopSummary.count(GREAT_FRIENDS))
        assertEquals(ProgressCount(1, 7), coopSummary.count(STARDROPS))
        assertEquals(ProgressCount(5, 154), coopSummary.count(PRODUCE_SHIPPED))
        assertEquals(ProgressCount(1, 12), coopSummary.count(MONSTER_SLAYER))
        assertNotEquals("the host alone reads none of it", asSam, calculator.summary(farm, flowOf(emptyList())).first())
    }

    private companion object {
        const val HOST = ""
        const val TIMEOUT_MS = 10_000L
    }
}
