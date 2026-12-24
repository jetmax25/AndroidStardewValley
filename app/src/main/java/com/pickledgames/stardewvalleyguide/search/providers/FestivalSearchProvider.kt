package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.DrawnText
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
            SearchEntity(
                ID_PREFIX + festival.id, SearchKind.FESTIVAL, festival.name, dates(festival), listOf("Festival"), null,
                drawnSubtitle = DrawnText.Joined(
                    listOfNotNull(DrawnText.Key(season(festival.season)), days(festival)), " ",
                ),
            )
        }

        /** iOS `FestivalText.dates` (`FestivalText.swift:44-49`): "Summer 11"; several days "Spring 15–17". */
        fun dates(festival: FestivalRow): String =
            listOfNotNull(season(festival.season), days(festival)).joinToString(" ")

        /** "11", "15–17"; null for a festival with no day. */
        private fun days(festival: FestivalRow): String? {
            val first = festival.days.firstOrNull() ?: return null
            val last = festival.days.last()
            return if (last != first) "$first–$last" else "$first"
        }

        /** iOS `CalendarText.season` (`CalendarText.swift:9-16`); `festivalRows()` has dropped any other season. */
        private fun season(raw: String): String = when (raw) {
            "spring" -> L("Spring")
            "summer" -> L("Summer")
            "fall" -> L("Fall")
            "winter" -> L("Winter")
            else -> error("unknown season '$raw'")
        }

        /** The festival id a result's entity id names, or null for another kind's. */
        fun festivalId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
