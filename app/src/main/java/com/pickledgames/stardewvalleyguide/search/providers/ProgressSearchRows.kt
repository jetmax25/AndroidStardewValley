package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.achievements.AchievementsTables
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.quests.questRows
import com.pickledgames.stardewvalleyguide.quests.specialOrderRows

/*
 * Minimal row types for the progress search providers (ASV-141): only the fields search reads. Each loader keeps the
 * rows and the order iOS `PipelineGuideDataLoader` gives (`PipelineGuideDataLoader.swift:731-750` at `034ccf35`), and
 * drops a row whose modelled enum iOS's `dto` would reject (`PipelineRows.swift:1408-1660`). Where a screen's loader
 * drops more than a plain filter (quests, special orders, achievements), search reads through that loader, so a search
 * result always has its screen's row (ASV-447, BACKLOG 11.5.1 and 9.3.9).
 *
 * These are tables, not progress: nothing here reads a player's rows. A provider that reads per-player progress reads
 * the host's, `ProgressScope.HOST` (`""`), which is Android's stored form of iOS's nil host player id (ASV-008), not a
 * missing id; the co-op work (ASV-405) keys other players by their own ids beside it.
 */

/** A row of `Quests.json` (iOS `GDQuest`): a story quest. */
internal data class QuestSearchRow(
    val id: String,
    val name: String,
    val kind: String,
    val inGameOrder: Int,
    val giverName: String?,
)

/** A row of `SpecialOrders.json` (iOS `GDSpecialOrder`): a town or Qi special order. */
internal data class SpecialOrderSearchRow(
    val id: String,
    val name: String,
    /** `town` or `qi` (iOS `GDSpecialOrder.Board`). */
    val board: String,
    val inGameOrder: Int,
    val requesterName: String,
)

/** A row of `SecretNotes.json` (iOS `GDSecretNote`). The solution is deliberately not read: search must not hold it. */
internal data class SecretNoteSearchRow(
    val id: String,
    val number: Int,
    val hint: String,
) {
    /** iOS `GDSecretNote.title` (`GDSecretNote.swift`): "Secret Note #3". */
    val title: String get() = "Secret Note #$number"
}

/** A row of `Skills.json` (iOS `GDSkill`). */
internal data class SkillSearchRow(
    val id: String,
    val name: String,
    val inGameOrder: Int,
)

/** A row of `Professions.json` (iOS `GDProfession`). */
internal data class ProfessionSearchRow(
    val id: String,
    val name: String,
    val skillId: String,
    val level: Int,
    val inGameOrder: Int,
)

/** A row of `Shops.json` (iOS `GDShop`). */
internal data class ShopSearchRow(
    val id: String,
    val name: String,
    val ownerName: String,
    val location: String,
)

/** A row of `Achievements.json` (iOS `GDAchievement`). */
internal data class AchievementSearchRow(
    val id: String,
    val name: String,
    val inGameOrder: Int,
    val platform: String,
    val requirement: String,
)

/** iOS `GDSpecialOrder.Board.allCases`, in order (the town board first). */
internal val SPECIAL_ORDER_BOARDS = listOf("town", "qi")

/**
 * Story quests by `inGameOrder` (iOS `cachedQuests`): the Quests screen's rows ([questRows]), which also drop an
 * unknown farm type or trigger season, not only a kind other than `story`.
 */
internal suspend fun GuideData.questSearchRows(): List<QuestSearchRow> =
    questRows().map { QuestSearchRow(it.id, it.name, it.kind, it.inGameOrder, it.giverName) }

/**
 * Special orders: the town board's, then Mr. Qi's, each by `inGameOrder` (iOS `cachedSpecialOrders`): the Quests
 * screen's rows ([specialOrderRows]), which also drop an unknown anchor, requirements mode or season, not only an
 * unknown board.
 */
internal suspend fun GuideData.specialOrderSearchRows(): List<SpecialOrderSearchRow> =
    specialOrderRows().map { SpecialOrderSearchRow(it.id, it.name, it.board.raw, it.inGameOrder, it.requesterName) }

/** Secret notes by number (iOS `cachedSecretNotes`). */
internal suspend fun GuideData.secretNoteSearchRows(): List<SecretNoteSearchRow> =
    typedTable("SecretNotes", SecretNoteSearchRow::class.java).rows.sortedBy { it.number }

/** Skills by `inGameOrder` (iOS `cachedSkills`). */
internal suspend fun GuideData.skillSearchRows(): List<SkillSearchRow> =
    typedTable("Skills", SkillSearchRow::class.java).rows.sortedBy { it.inGameOrder }

/** Level-5 and level-10 professions by `inGameOrder` (iOS `cachedProfessions`). */
internal suspend fun GuideData.professionSearchRows(): List<ProfessionSearchRow> =
    typedTable("Professions", ProfessionSearchRow::class.java).rows
        .filter { it.level == 5 || it.level == 10 }
        .sortedBy { it.inGameOrder }

/** Shops by id (iOS `cachedShops`). */
internal suspend fun GuideData.shopSearchRows(): List<ShopSearchRow> =
    typedTable("Shops", ShopSearchRow::class.java).rows.sortedBy { it.id }

/**
 * In-game achievements by `inGameOrder` (iOS `cachedAchievements`): the Achievements screens' rows
 * ([AchievementsTables.achievements]), which drop an unknown metric kind as well as an unknown platform.
 */
internal suspend fun GuideData.achievementSearchRows(): List<AchievementSearchRow> =
    AchievementsTables(this).achievements()
        .map { AchievementSearchRow(it.id, it.name, it.inGameOrder, it.platform.raw, it.requirement) }
