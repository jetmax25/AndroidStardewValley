package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleCondition
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleRow
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleVariant

/**
 * iOS `GDMarriage.Kind` (`Packages/GuideData/Sources/GuideData/GDRelationships.swift` at `034ccf35`).
 * [raw] is `Marriage.json`'s `kind`.
 */
enum class MarriageKind(val raw: String) {
    SPOUSE("spouse"),
    ROOMMATE("roommate");

    companion object {
        /** Null for a kind the app does not know (iOS drops that row). */
        fun fromRaw(raw: String): MarriageKind? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * One marriage candidate, or Krobus as the roommate: a `Marriage.json` row, iOS `GDMarriage` / `MarriageRow`
 * (`PipelineRows.swift:1746-1771`). Field names are the JSON's (`villagerId`, not iOS's `villagerID`), as in `Rows.kt`.
 */
data class MarriageRow(
    /** The villager id. */
    val id: String,
    val villagerId: String,
    val kind: MarriageKind,
    /** Hearts before the Bouquet is accepted; null for the roommate. */
    val datingHearts: Int?,
    /** The Bouquet; null for the roommate. */
    val datingItemId: String?,
    /** Hearts before the proposal item is accepted. */
    val proposalHearts: Int,
    /** Mermaid's Pendant, or the Void Ghost Pendant for Krobus. */
    val proposalItemId: String,
    /** The farmhouse upgrade (a `Buildings.json` id) needed first; null where no source says. */
    val requiresBuildingId: String?,
    /** Days from the proposal to the wedding or move-in. */
    val moveInDays: Int,
    /** Adds a room beside the bedroom. */
    val spouseRoom: Boolean,
    /** The area behind the farmhouse, app-written; null when there is none. */
    val patio: String?,
    /** Day-to-day behaviour and gifts, app-written. */
    val dailyBehaviour: String,
    /** Children are possible with this partner. */
    val children: Boolean,
    val inGameOrder: Int,
)

/**
 * One step of having a child: the wait after saying yes, then stages 1–4. A `Children.json` row, iOS `GDChildStage` /
 * `ChildStageRow` (`PipelineRows.swift:1773-1797`).
 */
data class ChildStageRow(
    /** `waiting`, `stage1` … `stage4`. */
    val id: String,
    val name: String,
    val order: Int,
    /** How long the step lasts; null for the last stage, which never ends. */
    val days: Int?,
    /** Only on the `waiting` row. */
    val requires: Requirements?,
    /** App-written. */
    val summary: String,
) {
    /** What the `waiting` row requires before the spouse can ask (iOS `GDChildStage.Requirements`). */
    data class Requirements(
        val spouseHearts: Int,
        val marriedDays: Int,
        /** The nursery house upgrade (a `Buildings.json` id). */
        val buildingId: String,
        /** A night's chance, in percent, that the spouse asks. */
        val chancePercent: Int,
        val maxChildren: Int,
    )
}

/**
 * A world or farm fact a schedule variant can require (`flags`) or exclude (`notFlags`): iOS `GDScheduleFlag`
 * (`GDSchedule.swift:21`). [raw] is the spelling `Schedules.json` uses: never change it.
 */
enum class ScheduleFlag(val raw: String) {
    COMMUNITY_CENTER_RESTORED("communityCenterRestored"),
    BUS_RESTORED("busRestored"),
    BEACH_BRIDGE_REPAIRED("beachBridgeRepaired"),
    RAILROAD_OPEN("railroadOpen"),
    GREEN_RAIN("greenRain"),

    /** Married to this villager. */
    MARRIED("married");

    companion object {
        fun fromRaw(raw: String): ScheduleFlag? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * The villager tables Sprint 3 reads beyond `GuideData`'s own accessors, typed through `GuideData.typedTable`,
 * each with the load rule of iOS `PipelineGuideDataLoader` at `034ccf35`.
 */
class VillagerTables(private val guideData: GuideData) {

    /** iOS `marriages()`: the 12 candidates A–Z, then Krobus as the roommate, by `inGameOrder`; an unknown kind is dropped. */
    suspend fun marriages(): List<MarriageRow> =
        guideData.typedTable(MARRIAGE, MarriageJsonRow::class.java).rows
            .mapNotNull(MarriageJsonRow::toRow)
            .sortedBy { it.inGameOrder }

    /** iOS `childStages()`: the wait after saying yes, then stages 1–4, by `order`. */
    suspend fun childStages(): List<ChildStageRow> =
        guideData.typedTable(CHILDREN, ChildStageRow::class.java).rows.sortedBy { it.order }

    /**
     * iOS `cachedSchedules` (`PipelineGuideDataLoader.swift`, `ScheduleRow.dto` in `PipelineRows.swift:1665-1714`):
     * every villager's schedule by id, each keeping only the variants whose condition [isKnown], highest priority
     * first and ties by variant id.
     */
    suspend fun schedules(): List<ScheduleRow> =
        guideData.schedules().rows
            .map { row ->
                row.copy(
                    variants = row.variants
                        .filter { isKnown(it.condition) }
                        .sortedWith(compareByDescending<ScheduleVariant> { it.priority }.thenBy { it.id }),
                )
            }
            .sortedBy { it.id }

    /** The gift category of [itemId], read from the item graph (see the companion's [giftCategory]). */
    suspend fun giftCategory(itemId: String): String = giftCategory(guideData.itemGraph(), itemId)

    /** `Marriage.json` as parsed: `kind` stays a string so an unknown one drops the row instead of failing the table. */
    internal data class MarriageJsonRow(
        val id: String,
        val villagerId: String,
        val kind: String,
        val datingHearts: Int?,
        val datingItemId: String?,
        val proposalHearts: Int,
        val proposalItemId: String,
        val requiresBuildingId: String?,
        val moveInDays: Int,
        val spouseRoom: Boolean,
        val patio: String?,
        val dailyBehaviour: String,
        val children: Boolean,
        val inGameOrder: Int,
    ) {
        /** iOS `MarriageRow.dto`: null for an unknown `kind`. */
        fun toRow(): MarriageRow? {
            val kind = MarriageKind.fromRaw(kind) ?: return null
            return MarriageRow(
                id = id, villagerId = villagerId, kind = kind, datingHearts = datingHearts, datingItemId = datingItemId,
                proposalHearts = proposalHearts, proposalItemId = proposalItemId,
                requiresBuildingId = requiresBuildingId, moveInDays = moveInDays, spouseRoom = spouseRoom,
                patio = patio, dailyBehaviour = dailyBehaviour, children = children, inGameOrder = inGameOrder,
            )
        }
    }

    companion object {
        const val MARRIAGE = "Marriage"
        const val CHILDREN = "Children"

        /**
         * iOS `ScheduleRow.ConditionRow.dto` (`PipelineRows.swift:1687-1691`): a condition naming a season, flag or
         * weekday the app does not know is unreadable, and its variant is dropped.
         */
        fun isKnown(condition: ScheduleCondition): Boolean =
            condition.seasons.all { raw -> Season.entries.any { it.raw == raw } } &&
                condition.flags.all { ScheduleFlag.fromRaw(it) != null } &&
                condition.notFlags.all { ScheduleFlag.fromRaw(it) != null } &&
                condition.weekdays.all { FarmWeekday.fromRaw(it) != null }

        /**
         * The category a gift row shows for [itemId]: the item's `category` in the item graph, or `""` when the item
         * has none or is not in the graph. Ports iOS `PipelineGuideDataLoader.giftReactions`
         * (`PipelineGuideDataLoader.swift:765`: `category: graph.byID[GDItemID(row.itemId)]?.category ?? ""`).
         */
        fun giftCategory(graph: ItemGraph, itemId: String): String = graph.item(itemId)?.category ?: ""
    }
}
