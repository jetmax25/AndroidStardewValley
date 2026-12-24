package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.DrawnText
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind
import java.util.Locale

/**
 * Buildings, tool upgrades and renovations in global search: one [SearchKind.UPGRADE] entity per row, id
 * `upgrade:<row id>` (e.g. `upgrade:building:deluxeBarn`), what it is and its gold as the subtitle, no item. Port of
 * iOS `BuildingsSearchProvider` (`Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsSearchProvider.swift` at
 * `034ccf35`). The tables are read only when search reads the entities.
 */
class BuildingsSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> =
        entities(guideData.buildingRows(), guideData.toolUpgradeRows(), guideData.renovationRows())

    companion object {
        const val ID_PREFIX = "upgrade:"

        // iOS `UpgradeRef.Kind` raw values (`BuildingsProgress.swift:41-51`): a row id is `<kind>:<id>`.
        const val BUILDING = "building"
        const val TOOL_UPGRADE = "toolUpgrade"
        const val RENOVATION = "renovation"

        internal fun entities(
            buildings: List<BuildingRow>,
            toolUpgrades: List<ToolUpgradeRow>,
            renovations: List<RenovationRow>,
        ): List<SearchEntity> {
            fun entity(kind: String, id: String, title: String, what: String, goldCost: Int): SearchEntity {
                val price = gold(goldCost)
                return SearchEntity(
                    "$ID_PREFIX$kind:$id", SearchKind.UPGRADE, title, "$what · $price", listOf(what, "Upgrade"), null,
                    drawnSubtitle = DrawnText.Joined(
                        listOf(DrawnText.Key(what), if (goldCost == 0) DrawnText.Key(price) else price), " · ",
                    ),
                )
            }
            return buildings.map {
                entity(BUILDING, it.id, it.name, if (it.category == "house") L("House upgrade") else L("Building"), it.goldCost)
            } + toolUpgrades.map { entity(TOOL_UPGRADE, it.id, it.name, L("Tool upgrade"), it.goldCost) } +
                renovations.map { entity(RENOVATION, it.id, it.name, L("Renovation"), it.goldCost) }
        }

        /** iOS `BuildingsText.gold` (`BuildingsText.swift:7-9`): "4,000g"; "Free" for none. */
        fun gold(amount: Int): String = if (amount == 0) L("Free") else String.format(Locale.US, "%,dg", amount)

        /** The row id a result's entity id names (the prefix dropped once), or null for another kind's. */
        fun rowId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
