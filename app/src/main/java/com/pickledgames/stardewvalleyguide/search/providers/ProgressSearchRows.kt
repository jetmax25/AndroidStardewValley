package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

/*
 * Minimal row types for the progress search providers (ASV-141): only the fields search reads, loaded with
 * `typedTable`. Each loader keeps the rows and the order iOS `PipelineGuideDataLoader` gives
 * (`PipelineGuideDataLoader.swift:731-750` at `034ccf35`), and drops a row whose modelled enum iOS's `dto` would
 * reject (`PipelineRows.swift:1408-1660`).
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

/** iOS `GDQuest.Kind` raw values. */
private val QUEST_KINDS = setOf("story")

/** iOS `GDSpecialOrder.Board.allCases`, in order (the town board first). */
internal val SPECIAL_ORDER_BOARDS = listOf("town", "qi")

/** iOS `GDAchievement.Platform` raw values. */
private val ACHIEVEMENT_PLATFORMS = setOf("inGame")

/** Story quests by `inGameOrder` (iOS `cachedQuests`). */
internal suspend fun GuideData.questSearchRows(): List<QuestSearchRow> =
    typedTable("Quests", QuestSearchRow::class.java).rows
        .filter { it.kind in QUEST_KINDS }
        .sortedBy { it.inGameOrder }

/** Special orders: the town board's, then Mr. Qi's, each by `inGameOrder` (iOS `cachedSpecialOrders`). */
internal suspend fun GuideData.specialOrderSearchRows(): List<SpecialOrderSearchRow> =
    typedTable("SpecialOrders", SpecialOrderSearchRow::class.java).rows
        .filter { it.board in SPECIAL_ORDER_BOARDS }
        .sortedWith(compareBy({ SPECIAL_ORDER_BOARDS.indexOf(it.board) }, { it.inGameOrder }))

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

/** In-game achievements by `inGameOrder` (iOS `cachedAchievements`). */
internal suspend fun GuideData.achievementSearchRows(): List<AchievementSearchRow> =
    typedTable("Achievements", AchievementSearchRow::class.java).rows
        .filter { it.platform in ACHIEVEMENT_PLATFORMS }
        .sortedBy { it.inGameOrder }
