package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.DrawnText
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Story quests and special orders in global search. Port of iOS `QuestsSearchProvider`
 * (`Packages/QuestsFeature/Sources/QuestsFeature/QuestsSearchProvider.swift` at `034ccf35`): one `quest` entity per
 * quest and per order, id `quest:<id>` (the two tables share one id space), the subtitle saying which ("Story quest ·
 * From Robin", "Town special order · Wizard", "Qi special order"), no item.
 *
 * The tables are read only when search reads the entities.
 */
class QuestsSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> =
        entities(guideData.questSearchRows(), guideData.specialOrderSearchRows())

    companion object {
        const val ID_PREFIX = "quest:"

        internal fun entities(quests: List<QuestSearchRow>, specialOrders: List<SpecialOrderSearchRow>): List<SearchEntity> =
            quests.map { quest ->
                SearchEntity(
                    ID_PREFIX + quest.id, SearchKind.QUEST, quest.name,
                    quest.giverName?.let { "Story quest · From $it" } ?: "Story quest",
                    listOf("Quest", "Story quest"), null,
                    drawnSubtitle = quest.giverName?.let { DrawnText.Key(L("Story quest · From %@"), listOf(it)) }
                        ?: DrawnText.Key(L("Story quest")),
                )
            } + specialOrders.map { order ->
                val head = boardSingular(order.board)
                SearchEntity(
                    ID_PREFIX + order.id, SearchKind.QUEST, order.name,
                    if (order.board == "town") "$head · ${order.requesterName}" else head,
                    listOf("Quest", "Special order", boardKeyword(order.board)), null,
                    drawnSubtitle = if (order.board == "town") {
                        DrawnText.Joined(listOf(DrawnText.Key(head), order.requesterName), " · ")
                    } else {
                        DrawnText.Key(head)
                    },
                )
            }

        /** iOS `QuestsText.boardSingular` (`QuestsText.swift:38-43`); the search index and subtitle are English. */
        fun boardSingular(board: String): String = boardKeyword(board)

        /** The board's English words for the search index (iOS `boardKeyword`, `QuestsSearchProvider.swift:37-42`). */
        fun boardKeyword(board: String): String = when (board) {
            "town" -> L("Town special order")
            "qi" -> L("Qi special order")
            else -> error("Unknown special order board '$board'")
        }

        /** The quest or order id a result's entity id names (the prefix dropped once), or null for another kind's. */
        fun questId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
