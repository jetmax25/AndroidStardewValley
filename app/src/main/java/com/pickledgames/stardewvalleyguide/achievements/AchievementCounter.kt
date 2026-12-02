package com.pickledgames.stardewvalleyguide.achievements

import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCounting
import com.pickledgames.stardewvalleyguide.perfection.ProgressCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * What the app can count for an achievement's goal (iOS `AchievementProgressProviding`, `AchievementsProgress.swift:
 * 12-19` at `034ccf35`): the farm's current figure for a kind, re-emitted as it changes, or null when the app does not
 * track it (that row keeps only the hand box).
 */
fun interface AchievementCounts {
    fun count(farmId: Long, kind: AchievementMetricKind): Flow<Int?>
}

/**
 * The Achievements counts from the checklists the app ships (iOS `AppShellAchievementProgress`,
 * `Packages/AppShell/Sources/AppShell/AchievementProgressProvider.swift:27-43` at `034ccf35`), as [playerId] sees them.
 * Reads only.
 *
 * - [AchievementMetricKind.FISH_SPECIES], [AchievementMetricKind.DISHES_COOKED],
 *   [AchievementMetricKind.MUSEUM_DONATIONS]: Perfection's counting ([PerfectionCounting], ASV-309), never re-derived
 *   here. An empty table reads 0, as iOS's `.completed` does, where [ProgressCount.counted] gives Perfection no count.
 * - [AchievementMetricKind.CRAFTED_ITEMS]: every recipe ticked "Crafted" (`completedIds(crafting).count`), not
 *   [PerfectionCounting.craftedRecipes], which counts only the recipes that count toward Perfection.
 * - [AchievementMetricKind.SKILLS_MAXED]: the `Skills` table's skills whose [SKILL_LEVEL_DOMAIN] value is 10.
 * - Every other kind (quests, money, friendship, crops, other): null.
 */
class AchievementCounter(
    private val store: FarmStore,
    private val guideData: GuideData,
    private val playerId: String = ProgressScope.HOST,
) : AchievementCounts {

    private val counting = PerfectionCounting(store, guideData, playerId)

    override fun count(farmId: Long, kind: AchievementMetricKind): Flow<Int?> = when (kind) {
        AchievementMetricKind.FISH_SPECIES -> counting.fishCaught(farmId).completed()
        AchievementMetricKind.DISHES_COOKED -> counting.dishesCooked(farmId).completed()
        AchievementMetricKind.MUSEUM_DONATIONS -> counting.museumDonations(farmId).completed()
        AchievementMetricKind.CRAFTED_ITEMS ->
            store.completedIds(farmId, CraftingProgress.CRAFTING, playerId).map { it.size }.distinctUntilChanged()
        AchievementMetricKind.SKILLS_MAXED -> skillsMaxed(farmId)
        AchievementMetricKind.QUESTS_COMPLETED,
        AchievementMetricKind.MONEY_EARNED,
        AchievementMetricKind.FRIENDS_AT_5,
        AchievementMetricKind.FRIENDS_AT_10,
        AchievementMetricKind.CROPS_SHIPPED,
        AchievementMetricKind.OTHER,
        -> flowOf(null)
    }

    /** iOS `skills().filter { tracker.value(.skillLevel, id: $0.id) == 10 }.count`: a stored 10, not clamped. */
    private fun skillsMaxed(farmId: Long): Flow<Int?> = flow {
        val skillIds = guideData.typedTable(SKILLS, SkillIdJson::class.java).rows.map { it.id }
        emitAll(
            store.progress(farmId, SKILL_LEVEL_DOMAIN, playerId).map { slots ->
                skillIds.count { slots[it]?.intValue == MAX_SKILL_LEVEL }
            },
        )
    }.distinctUntilChanged()

    /** iOS `ProgressCount.completed`, 0 for an empty table. */
    private fun Flow<ProgressCount?>.completed(): Flow<Int?> = map { it?.completed ?: 0 }.distinctUntilChanged()

    /** `Skills.json` read for its ids only: this package does not import `skills/` (ASV-310 Scope). */
    internal data class SkillIdJson(val id: String)

    companion object {
        private const val SKILLS = "Skills"

        /** iOS `TrackerDomain.skillLevel` (the Skills screens' `SkillsDomains.SKILL_LEVEL`): the raw domain. */
        const val SKILL_LEVEL_DOMAIN = "skillLevel"

        /** A maxed skill's level. */
        const val MAX_SKILL_LEVEL = 10
    }
}
