package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Festivals in global search: one [SearchKind.FESTIVAL] entity per festival, id `festival:<id>`, its dates as the
 * subtitle ("Summer 11"), no item. Port of iOS `FestivalSearchProvider` (`Packages/CalendarFeature/Sources/
 * CalendarFeature/FestivalSearchProvider.swift` at `034ccf35`). The table is read only when search reads the entities.
 */
class FestivalSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.festivalRows())

    companion object {
        const val ID_PREFIX = "festival:"

        fun entities(festivals: List<FestivalRow>): List<SearchEntity> = festivals.map { festival ->
            SearchEntity(ID_PREFIX + festival.id, SearchKind.FESTIVAL, festival.name, dates(festival), listOf("Festival"), null)
        }

        /** iOS `FestivalText.dates` (`FestivalText.swift:44-49`): "Summer 11"; several days "Spring 15–17". */
        fun dates(festival: FestivalRow): String {
            val season = season(festival.season)
            val first = festival.days.firstOrNull() ?: return season
            val last = festival.days.last()
            return if (last != first) "$season $first–$last" else "$season $first"
        }

        /** iOS `CalendarText.season` (`CalendarText.swift:9-16`); `festivalRows()` has dropped any other season. */
        private fun season(raw: String): String = when (raw) {
            "spring" -> "Spring"
            "summer" -> "Summer"
            "fall" -> "Fall"
            "winter" -> "Winter"
            else -> error("unknown season '$raw'")
        }

        /** The festival id a result's entity id names, or null for another kind's. */
        fun festivalId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
