package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Achievements in global search. Port of iOS `AchievementsSearchProvider`
 * (`Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsSearchProvider.swift` at `034ccf35`): one
 * `achievement` entity per achievement, id `achievement:<id>`, title its name, subtitle its requirement, keyword
 * "Achievement", no item.
 *
 * The table is read only when search reads the entities.
 */
class AchievementsSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.achievementSearchRows())

    companion object {
        const val ID_PREFIX = "achievement:"
        const val KEYWORD = "Achievement"

        internal fun entities(achievements: List<AchievementSearchRow>): List<SearchEntity> = achievements.map { achievement ->
            SearchEntity(
                ID_PREFIX + achievement.id, SearchKind.ACHIEVEMENT, achievement.name, achievement.requirement,
                listOf(KEYWORD), null,
            )
        }

        /** The achievement id a result's entity id names (the prefix dropped once), or null for another kind's. */
        fun achievementId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
