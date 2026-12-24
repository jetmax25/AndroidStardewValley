package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.search.DrawnText
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Heart events in global search. Port of iOS `HeartEventsSearchProvider`
 * (`Packages/EventsFeature/Sources/EventsFeature/HeartEventsSearchProvider.swift` at `034ccf35`): one `heartEvent`
 * entity per Villagers event, id `heartEvent:<event id>`, title "<Villager>: <n> hearts" ("1 heart" for one), subtitle
 * the trigger, keywords "Heart event" and the villager, no item.
 *
 * Every event is listed, 14-heart ones included: search finds what the guide holds; the gating (spouse, Ginger Island,
 * hearts) belongs to the Heart Events list (`villagers/HeartEventsModel`). The events are the same typed `Villagers`
 * events that model reads, in iOS `GDVillager` order: villagers in file order, each one's events by hearts, ties in
 * file order (`PipelineRows.swift:143-146`).
 *
 * The table is read only when search reads the entities.
 */
class HeartEventsSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.villagers().rows)

    companion object {
        const val ID_PREFIX = "heartEvent:"
        const val KEYWORD = "Heart event"

        fun entities(villagers: List<VillagerRow>): List<SearchEntity> = villagers.flatMap { villager ->
            // sortedBy is stable: ties keep file order, as iOS's offset tiebreak.
            villager.events.sortedBy { it.hearts }.map { event ->
                SearchEntity(
                    ID_PREFIX + event.id, SearchKind.HEART_EVENT, title(villager.name, event.hearts), event.trigger,
                    listOf(KEYWORD, villager.name), null,
                    drawnTitle = DrawnText.Hearts(villager.name, event.hearts),
                )
            }
        }

        /** "Abigail: 4 hearts"; "Linus: 1 heart" (the iOS catalog's English plural of "%@: %lld hearts"). */
        fun title(villager: String, hearts: Int): String =
            "$villager: $hearts ${if (hearts == 1) "heart" else "hearts"}"

        /** The event id a result's entity id names (the prefix dropped once), or null for another kind's or a non-number. */
        fun eventId(fromEntityId: String): Int? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX).toIntOrNull() else null
    }
}
