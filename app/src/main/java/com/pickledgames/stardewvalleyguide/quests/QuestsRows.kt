package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.providers.SPECIAL_ORDER_BOARDS
import com.pickledgames.stardewvalleyguide.search.providers.questSearchRows
import com.pickledgames.stardewvalleyguide.search.providers.specialOrderSearchRows

/*
 * The full quest and special-order rows (ASV-248): iOS `GDQuest`, `GDSpecialOrder` (`GDQuests.swift`) and their
 * `QuestRow` / `SpecialOrderRow` `dto` (`PipelineRows.swift:1408-1499`) at `034ccf35`. The search rows
 * (`search/providers/ProgressSearchRows.kt`: [questSearchRows], [specialOrderSearchRows]) are built from [questRows] and
 * [specialOrderRows] (ASV-447), so search and the Quests screen share one filter and one order (`QuestsRowsTest`).
 */

/** iOS `GDSpecialOrder.Board`. [raw] is `SpecialOrders.json`'s `board`; order = [SPECIAL_ORDER_BOARDS]. */
enum class SpecialOrderBoard(val raw: String) {
    /** The board outside the Mayor's Manor. */
    TOWN("town"),

    /** Mr. Qi's board in the Walnut Room on Ginger Island. */
    QI("qi");

    companion object {
        fun fromRaw(raw: String): SpecialOrderBoard? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDSpecialOrder.Anchor`: where the countdown starts; due = anchor + `durationDays`. */
enum class SpecialOrderAnchor(val raw: String) {
    /** The Monday that starts the acceptance week (days 1, 8, 15, 22); 7- and 14-day orders. */
    WEEK("week"),

    /** Day 1 of the acceptance season; 28-day orders. */
    SEASON("season"),

    /** The acceptance day itself; the 3-day order. */
    ACCEPTED("accepted");

    companion object {
        fun fromRaw(raw: String): SpecialOrderAnchor? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDSpecialOrder.RequirementsMode`. */
enum class RequirementsMode(val raw: String) {
    /** Every requirement. */
    ALL("all"),

    /** Any one requirement is enough. */
    ANY("any");

    companion object {
        fun fromRaw(raw: String): RequirementsMode? = entries.firstOrNull { it.raw == raw }
    }
}

/** One thing a quest or order asks for (iOS `GDQuestRequirement`). [itemId] only when exactly one item is meant. */
data class QuestRequirement(val itemId: String?, val quantity: Int?, val text: String)

/** What a quest or order pays (iOS `GDQuestRewards`). Things that are not Items rows are [notes]. */
data class QuestRewards(
    val gold: Int?,
    val qiGems: Int?,
    val friendship: Friendship?,
    val itemIds: List<String>,
    /** Items whose crafting recipe is the reward. */
    val recipeItemIds: List<String>,
    /** App-written. */
    val notes: List<String>,
) {
    /** [villagerId] null when the points go to everyone met (Introductions). */
    data class Friendship(val villagerId: String?, val points: Int)
}

/** A story quest: a `Quests.json` row (iOS `GDQuest`). Ids are persisted by the Quests tracker. */
data class QuestRow(
    val id: String,
    val name: String,
    /** `story`, the only kind iOS knows. */
    val kind: String,
    /** The wiki table's order, from 1. */
    val inGameOrder: Int,
    /** A `Villagers` id, or null (nobody, or someone not in Villagers such as Mr. Qi). */
    val giverId: String?,
    /** The giver's name whenever there is one. */
    val giverName: String?,
    /** iOS `GDFarmType` raw value, set when only that farm type gets the quest (Feeding Animals: `meadowlands`). */
    val farmType: String?,
    val trigger: Trigger,
    val requirements: List<QuestRequirement>,
    val rewards: QuestRewards,
    /** App-written, at most 140 characters. */
    val summary: String,
) {
    /** When the quest starts: a dated letter, another quest finished first, or an event described in [text]. */
    data class Trigger(
        val season: Season?,
        val day: Int?,
        /** The earliest year; 1 when the page states none. */
        val year: Int,
        val prerequisiteQuestId: String?,
        /** App-written. */
        val text: String,
    )
}

/** A town or Qi special order: a `SpecialOrders.json` row (iOS `GDSpecialOrder`). Ids are persisted. */
data class SpecialOrderRow(
    val id: String,
    val name: String,
    val board: SpecialOrderBoard,
    /** The wiki table's order within its board, from 1. */
    val inGameOrder: Int,
    /** A `Villagers` id, or null (Gunther, Mr. Qi). */
    val requesterId: String?,
    val requesterName: String,
    val unlock: Unlock,
    val durationDays: Int,
    val anchor: SpecialOrderAnchor,
    val requirementsMode: RequirementsMode,
    val requirements: List<QuestRequirement>,
    val rewards: QuestRewards,
    /** Null for Qi's board (the source has no such column). */
    val repeatable: Boolean?,
    /** App-written, at most 140 characters. */
    val summary: String,
) {
    /** When the order can be offered (iOS `GDSpecialOrder.Unlock`). */
    data class Unlock(
        /** App-written. */
        val text: String,
        /** The town board's first day (Fall 2, year 1); null for Qi's board. */
        val season: Season?,
        val day: Int?,
        val year: Int?,
        /** The seasons the order is offered in; empty means every season. */
        val seasons: List<Season>,
        val gingerIsland: Boolean,
        /** Qi's board: the Golden Walnuts that open the Walnut Room. */
        val goldenWalnuts: Int?,
    )
}

/** iOS `GDQuest.Kind` raw values. */
private val QUEST_KINDS = setOf("story")

/** iOS `GDFarmType` raw values (`Enums.swift:15-19`). */
private val FARM_TYPES =
    setOf("standard", "riverland", "forrest", "hilltop", "wilderness", "four corners", "beach", "meadowlands")

/** Story quests by `inGameOrder` (iOS `quests()`); a row iOS `dto` rejects is dropped. */
suspend fun GuideData.questRows(): List<QuestRow> =
    typedTable("Quests", QuestJson::class.java).rows
        .filter { it.kind in QUEST_KINDS }
        .mapNotNull { it.row() }
        .sortedBy { it.inGameOrder }

/** The town board's orders, then Mr. Qi's, each by `inGameOrder` (iOS `specialOrders()`); rejected rows dropped. */
suspend fun GuideData.specialOrderRows(): List<SpecialOrderRow> =
    typedTable("SpecialOrders", SpecialOrderJson::class.java).rows
        .filter { it.board in SPECIAL_ORDER_BOARDS }
        .mapNotNull { it.row() }
        .sortedWith(compareBy({ SPECIAL_ORDER_BOARDS.indexOf(it.board.raw) }, { it.inGameOrder }))

private fun season(raw: String): Season? = Season.entries.firstOrNull { it.raw == raw }

// The JSON as written; `row()` is iOS `dto`: null for an unknown kind, farm type, board, anchor, mode or season.

internal data class QuestRequirementJson(val itemId: String?, val quantity: Int?, val text: String) {
    fun requirement() = QuestRequirement(itemId, quantity, text)
}

internal data class QuestRewardsJson(
    val gold: Int?,
    val qiGems: Int?,
    val friendship: QuestRewards.Friendship?,
    val itemIds: List<String>,
    val recipeItemIds: List<String>,
    val notes: List<String>,
) {
    fun rewards() = QuestRewards(gold, qiGems, friendship, itemIds, recipeItemIds, notes)
}

internal data class QuestJson(
    val id: String,
    val name: String,
    val kind: String,
    val inGameOrder: Int,
    val giverId: String?,
    val giverName: String?,
    val farmType: String?,
    val trigger: TriggerJson,
    val requirements: List<QuestRequirementJson>,
    val rewards: QuestRewardsJson,
    val summary: String,
) {
    data class TriggerJson(
        val season: String?,
        val day: Int?,
        val year: Int,
        val prerequisiteQuestId: String?,
        val text: String,
    )

    fun row(): QuestRow? {
        if (kind !in QUEST_KINDS) return null
        if (farmType != null && farmType !in FARM_TYPES) return null
        val triggerSeason = trigger.season?.let { season(it) ?: return null }
        return QuestRow(
            id, name, kind, inGameOrder, giverId, giverName, farmType,
            QuestRow.Trigger(triggerSeason, trigger.day, trigger.year, trigger.prerequisiteQuestId, trigger.text),
            requirements.map { it.requirement() }, rewards.rewards(), summary,
        )
    }
}

internal data class SpecialOrderJson(
    val id: String,
    val name: String,
    val board: String,
    val inGameOrder: Int,
    val requesterId: String?,
    val requesterName: String,
    val unlock: UnlockJson,
    val durationDays: Int,
    val anchor: String,
    val requirementsMode: String,
    val requirements: List<QuestRequirementJson>,
    val rewards: QuestRewardsJson,
    val repeatable: Boolean?,
    val summary: String,
) {
    data class UnlockJson(
        val text: String,
        val season: String?,
        val day: Int?,
        val year: Int?,
        val seasons: List<String>,
        val gingerIsland: Boolean,
        val goldenWalnuts: Int?,
    )

    fun row(): SpecialOrderRow? {
        val board = SpecialOrderBoard.fromRaw(board) ?: return null
        val anchor = SpecialOrderAnchor.fromRaw(anchor) ?: return null
        val mode = RequirementsMode.fromRaw(requirementsMode) ?: return null
        val seasons = unlock.seasons.map { season(it) ?: return null }
        val unlockSeason = unlock.season?.let { season(it) ?: return null }
        return SpecialOrderRow(
            id, name, board, inGameOrder, requesterId, requesterName,
            SpecialOrderRow.Unlock(
                unlock.text, unlockSeason, unlock.day, unlock.year, seasons, unlock.gingerIsland, unlock.goldenWalnuts,
            ),
            durationDays, anchor, mode, requirements.map { it.requirement() }, rewards.rewards(), repeatable, summary,
        )
    }
}
