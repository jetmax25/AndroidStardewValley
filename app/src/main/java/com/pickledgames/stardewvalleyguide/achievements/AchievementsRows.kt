package com.pickledgames.stardewvalleyguide.achievements

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-310: the Achievements table, typed through `GuideData.typedTable`. The types, the drop rules and the order are
// iOS `GDAchievement` (`Packages/GuideData/Sources/GuideData/GDAchievements.swift:6-51` at `034ccf35`) and its `dto`
// (`PipelineRows.swift:1637-1661`), read as `PipelineGuideDataLoader.cachedAchievements` reads them (`:733-734`).

/** Where an achievement counts (iOS `GDAchievement.Platform`). Every bundled row is [IN_GAME]. */
enum class AchievementPlatform(val raw: String) {
    IN_GAME("inGame");

    companion object {
        fun fromRaw(raw: String): AchievementPlatform? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * What a goal counts (iOS `GDAchievement.Metric.Kind`): every kind iOS decodes, so a row iOS keeps is never dropped
 * here. Raw values are the JSON's; never persisted.
 */
enum class AchievementMetricKind(val raw: String) {
    FISH_SPECIES("fishSpecies"),
    DISHES_COOKED("dishesCooked"),
    MUSEUM_DONATIONS("museumDonations"),
    QUESTS_COMPLETED("questsCompleted"),

    /** No bundled row uses it (iOS SVG-312's recorded deviation); kept for a later row, and counted ([AchievementCounter]). */
    SKILLS_MAXED("skillsMaxed"),
    MONEY_EARNED("moneyEarned"),
    FRIENDS_AT_5("friendsAt5"),
    FRIENDS_AT_10("friendsAt10"),
    CROPS_SHIPPED("cropsShipped"),
    CRAFTED_ITEMS("craftedItems"),
    OTHER("other"),
    ;

    companion object {
        fun fromRaw(raw: String): AchievementMetricKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** A countable goal (iOS `GDAchievement.Metric`): what is counted and how many are needed (above 0). */
data class AchievementMetric(val kind: AchievementMetricKind, val threshold: Int)

/**
 * One in-game achievement (iOS `GDAchievement`). [id] is the name's slug (`greenhorn`, `d-i-y`), persisted by the
 * Achievements tracker ([AchievementsDomains.ACHIEVEMENT]): never change one.
 */
data class AchievementRow(
    val id: String,
    val name: String,
    /** 1…39, the in-game order. */
    val inGameOrder: Int,
    val platform: AchievementPlatform,
    /** App-written: what to do, with the threshold when there is one. */
    val requirement: String,
    /** Hats the achievement unlocks at the Abandoned House (Gourmet Chef unlocks two). */
    val rewardHatItemIds: List<String>,
    /** Null when the goal is not a countable threshold ("Reach the Summit"). */
    val metric: AchievementMetric?,
)

/** The Achievements table in iOS `PipelineGuideDataLoader` order. */
class AchievementsTables(private val guideData: GuideData) {

    /**
     * iOS `achievements()`: a row with an unknown platform or metric kind is dropped; by `inGameOrder`. A file that
     * cannot be read or decoded throws here (the Android [GuideData] convention), where iOS reads no rows.
     */
    suspend fun achievements(): List<AchievementRow> =
        guideData.typedTable(ACHIEVEMENTS, AchievementJson::class.java).rows
            .mapNotNull(AchievementJson::toRow)
            .sortedBy { it.inGameOrder }

    /** `Achievements.json` as parsed: enums stay strings so an unknown one drops the row (iOS `dto` nil). */
    internal data class AchievementJson(
        val id: String,
        val name: String,
        val inGameOrder: Int,
        val platform: String,
        val requirement: String,
        val rewardHatItemIds: List<String>,
        val metric: MetricJson?,
    ) {
        data class MetricJson(val kind: String, val threshold: Int)

        fun toRow(): AchievementRow? {
            val platform = AchievementPlatform.fromRaw(platform) ?: return null
            val decoded = metric?.let { metric ->
                AchievementMetric(AchievementMetricKind.fromRaw(metric.kind) ?: return null, metric.threshold)
            }
            return AchievementRow(id, name, inGameOrder, platform, requirement, rewardHatItemIds, decoded)
        }
    }

    companion object {
        const val ACHIEVEMENTS = "Achievements"
    }
}
