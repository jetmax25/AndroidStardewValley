package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress

/**
 * ASV-414: Perfection on a co-op farm, a port of iOS `PerfectionCounting.highest` (`PerfectionProgress.swift`, SVG-541)
 * and `PerfectionProviders.scoredCounts` (`PerfectionFeature.swift`), at `034ccf35`.
 *
 * The wiki's rule ("Perfection", §Multiplayer): each category shows the highest score any one player reached, and the
 * scores are never split amongst players. [PerfectionCalculator.summary] takes [highest] of every player's count per
 * category on a farm with two or more players; a single-player farm is scored as before.
 */
object CoopPerfection {

    /**
     * One category's count on a co-op farm, from each player's count in roster order (the host first): the highest
     * score any one player reached. An all-or-nothing kind ([ALL_OR_NOTHING_KINDS]) scores 1 only when one player
     * completed it, then by its fraction; every other kind by its fraction. Strictly greater wins, so a tie keeps the
     * earlier player. Shared categories read the same count for every player, so they count once. Null when no player
     * has a count.
     */
    fun highest(counts: List<ProgressCount?>, kind: PerfectionCategoryKind): ProgressCount? {
        val allOrNothing = kind in ALL_OR_NOTHING_KINDS
        fun score(count: ProgressCount): Pair<Double, Double> =
            (if (allOrNothing) (if (count.isComplete) 1.0 else 0.0) else count.fraction) to count.fraction
        var best: ProgressCount? = null
        for (count in counts.filterNotNull()) {
            val current = best
            if (current == null || isGreater(score(count), score(current))) best = count
        }
        return best
    }

    /** Swift's tuple `>`: the first element decides, the second breaks its tie. */
    private fun isGreater(a: Pair<Double, Double>, b: Pair<Double, Double>): Boolean =
        a.first > b.first || (a.first == b.first && a.second > b.second)

    /**
     * Every domain one player's counts read ([playerCounts]): one [com.pickledgames.stardewvalleyguide.farm.FarmStore.progressByDomain]
     * query per player (ASV-448's shape), each domain in its own scope (the museum is shared, so every player reads the
     * host's donations).
     */
    val DOMAINS: List<String> = listOf(
        PerfectionTrackers.STARDROP, PerfectionTrackers.SHIPPED, TrackerDomains.FRIENDSHIP_HEARTS, TrackerDomains.SPOUSE,
        TrackerDomains.FISH, TrackerDomains.COOKED_DISHES, TrackerDomains.MUSEUM, CraftingProgress.CRAFTING,
        EradicationProgress.DOMAIN, SkillsDomains.SKILL_LEVEL,
    )

    /**
     * One player's count of every per-player category from that player's [DOMAINS] rows ([byDomain], by domain then
     * entity id), derived as [PerfectionCalculator]'s single-player readers derive them:
     * - fish, dishes, museum: [PerfectionCounting.count] over [tables]' ids;
     * - crafting: [CraftingProgress.craftedCount] over the completed [CraftingProgress.CRAFTING] ids;
     * - stardrops: [StardropProgress.status] over the hand ticks, the museum count and every counted fish;
     * - shipped: the [data] shipping rows shipped;
     * - Great Friends: as [greatFriendsCount], hearts clamped to 14 for the spouse or roommate, else 10;
     * - Monster Slayer Hero: the goals whose kills ([EradicationProgress.kills]) reach their target;
     * - farmer level: [SkillsProgress.farmerLevel] over the clamped levels.
     * Obelisks, the Gold Clock and Golden Walnuts are shared and not counted here.
     */
    fun playerCounts(
        data: PerfectionData,
        tables: PerfectionCounting.Tables,
        byDomain: Map<String, Map<String, TrackerSlots>>,
    ): Map<PerfectionCategoryKind, ProgressCount?> {
        fun slots(domain: String): Map<String, TrackerSlots> = byDomain[domain].orEmpty()
        fun done(domain: String): Set<String> = slots(domain).filterValues { it.completed }.keys

        val fish = PerfectionCounting.count(tables.countedFish, done(TrackerDomains.FISH))
        val museum = PerfectionCounting.count(tables.museumIds, done(TrackerDomains.MUSEUM))
        val ticked = done(PerfectionTrackers.STARDROP)
        val stardrops = data.stardrops.count {
            StardropProgress.status(it, ticked, museum?.completed ?: 0, museum?.total ?: 0, fish?.isComplete == true).done
        }
        val shipped = done(PerfectionTrackers.SHIPPED)
        val hearts = slots(TrackerDomains.FRIENDSHIP_HEARTS)
        val spouse = slots(TrackerDomains.SPOUSE)[FriendshipProgress.SPOUSE_ENTRY_ID]?.textValue
        val friends = data.friendship.count { row ->
            val cap = if (row.villagerId == spouse) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS
            (hearts[row.villagerId]?.intValue?.coerceIn(0, cap) ?: 0) >= row.hearts
        }
        val kills = slots(EradicationProgress.DOMAIN).mapNotNull { (id, slot) ->
            slot.intValue?.takeUnless { id.startsWith(EradicationProgress.CLAIMED_PREFIX) }?.let { id to maxOf(0, it) }
        }.toMap()
        val levels = slots(SkillsDomains.SKILL_LEVEL).mapNotNull { (id, s) -> s.intValue?.let { id to SkillsProgress.clamp(it) } }.toMap()
        val (crafted, craftable) = CraftingProgress.craftedCount(tables.craftingRecipes, done(CraftingProgress.CRAFTING))
        val goals = data.eradicationGoals
        val skills = data.skills
        return mapOf(
            PerfectionCategoryKind.FISH_CAUGHT to fish,
            PerfectionCategoryKind.STARDROPS to ProgressCount.counted(stardrops, data.stardrops.size),
            PerfectionCategoryKind.PRODUCE_SHIPPED to ProgressCount.counted(data.shipping.count { it.id in shipped }, data.shipping.size),
            PerfectionCategoryKind.GREAT_FRIENDS to ProgressCount.counted(friends, data.friendship.size),
            PerfectionCategoryKind.COOKING_RECIPES to PerfectionCounting.count(tables.dishIds, done(TrackerDomains.COOKED_DISHES)),
            PerfectionCategoryKind.CRAFTING_RECIPES to ProgressCount.counted(crafted, craftable),
            PerfectionCategoryKind.MONSTER_SLAYER to
                ProgressCount.counted(goals.count { (kills[it.id] ?: 0) >= it.killTarget }, goals.size),
            PerfectionCategoryKind.FARMER_LEVEL to ProgressCount.counted(
                SkillsProgress.farmerLevel(skills.map { levels[it.id] ?: 0 }),
                SkillsProgress.farmerLevel(skills.map { SkillsProgress.MAX_LEVEL }),
            ),
        )
    }
}
