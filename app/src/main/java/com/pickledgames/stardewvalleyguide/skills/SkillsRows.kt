package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-305: the Skills, Professions, Mastery, SkillRules, ProfessionModifiers and GrowthModifiers tables, typed through
// `GuideData.typedTable`. Field names are the JSON's (`skillId`, not iOS's `skillID`), as in `Rows.kt`; the types, the
// drop rules and the orders are iOS `GDSkill`, `GDProfession`, `GDMastery`, `GDSkillRules`
// (`Packages/GuideData/Sources/GuideData/GDSkills.swift:5-106` at `034ccf35`), `GDProfessionModifier`
// (`GDMachines.swift:186`), `GDGrowthModifier` (`GDCrop.swift:126`) and their `dto` (`PipelineRows.swift:245-257,
// 374-389, 1516-1593`), read as `PipelineGuideDataLoader` reads them (`:125, :142, :336-359, :663-670, :737-743`).

/** A player skill (iOS `GDSkill`). [id] (`farming`, `mining`, `foraging`, `fishing`, `combat`) is the [SkillsDomains.SKILL_LEVEL] id. */
data class SkillRow(
    val id: String,
    val name: String,
    val inGameOrder: Int,
    /** Level 1 first. */
    val levels: List<SkillLevelRow>,
)

/** One level, 1…10 (iOS `GDSkill.Level`). */
data class SkillLevelRow(
    val level: Int,
    /** Recipes the level teaches: `CraftingRecipes` ids and `Recipes` ids. */
    val recipeIds: List<String>,
    /** Items Willy's shop starts selling at this level. */
    val itemIds: List<String>,
    /** App-written lines for the level's other perks. */
    val notes: List<String>,
)

/**
 * A profession (iOS `GDProfession`). [id] is the in-game name lowercased: a [ProfessionToggle] raw id and the
 * [ProfessionModifierRow] / [GrowthModifierRow] id. Never change one.
 */
data class ProfessionRow(
    val id: String,
    val name: String,
    val skillId: String,
    /** 5 or 10. */
    val level: Int,
    /** The level-5 profession a level-10 one branches from; null at level 5. */
    val parentId: String?,
    val inGameOrder: Int,
    /** App-written, no numbers: shown with [percent], [maxHealthBonus] or the joined modifier's number. */
    val effect: String,
    /** The page's percentage; null when another table owns the number or none is stated. */
    val percent: Int?,
    val maxHealthBonus: Int?,
)

/** A Mastery Cave mastery (iOS `GDMastery`). [id] equals [skillId] and is the [SkillsDomains.MASTERY] id. */
data class MasteryRow(
    val id: String,
    val skillId: String,
    val name: String,
    val inGameOrder: Int,
    /** `CraftingRecipes` ids the mastery teaches. */
    val recipeIds: List<String>,
    /** The tool it gives, by name; null when it gives none. */
    val toolName: String?,
    /** App-written perk line. */
    val effect: String,
)

/** The skill facts that are one number each (iOS `GDSkillRules`). */
data class SkillRulesRow(
    /** Gold the Statue of Uncertainty asks to change a skill's professions. */
    val respecCostGold: Int,
    val respecSourcePage: String,
    /** Every skill must reach this level before the Mastery Cave opens. */
    val masteryRequiredSkillLevel: Int,
    val masteryRequiredSkillCount: Int,
    /** Mastery points each successive claim costs, first claim first. */
    val masteryPointsByLevel: List<Int>,
    /** Share of Farming XP that counts as mastery points. */
    val farmingMasteryRatePercent: Int,
)

/** iOS `GDProfessionModifier.Profession`. */
enum class ModifierProfession(val raw: String) {
    ARTISAN("artisan"), RANCHER("rancher"), TILLER("tiller"), FISHER("fisher"), ANGLER("angler");

    companion object {
        fun fromRaw(raw: String): ModifierProfession? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDProfessionModifier.Group`. */
enum class ModifierGroup(val raw: String) {
    ARTISAN_GOODS("artisanGoods"), ANIMAL_PRODUCTS("animalProducts"), CROPS("crops"), FISH("fish");

    companion object {
        fun fromRaw(raw: String): ModifierGroup? = entries.firstOrNull { it.raw == raw }
    }
}

/** A profession's sell-price increase on a group of goods (iOS `GDProfessionModifier`). */
data class ProfessionModifierRow(
    /** The profession's raw value. */
    val id: String,
    val profession: ModifierProfession,
    val percent: Int,
    val appliesTo: ModifierGroup,
    /** Items of the group it does not raise (Artisan: Oil, Coffee). */
    val excludedItemIds: List<String>,
    /** Items outside the group it also raises (Fisher, Angler: Smoked Fish). */
    val alsoItemIds: List<String>,
    /** The app's words. */
    val note: String,
)

/** iOS `GDGrowthModifier.Kind`. */
enum class GrowthModifierKind(val raw: String) {
    FERTILIZER("fertilizer"), PROFESSION("profession"), PADDY("paddy");

    companion object {
        fun fromRaw(raw: String): GrowthModifierKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** Something that shortens a crop's growth by [speedPercent] (iOS `GDGrowthModifier`). */
data class GrowthModifierRow(
    /** The fertilizer's item id, or `agriculturist` / `paddy-near-water`. */
    val id: String,
    val kind: GrowthModifierKind,
    val name: String,
    /** The fertilizer's item; null for the profession and the paddy bonus. */
    val itemId: String?,
    val speedPercent: Int,
)

/** The skills tables in iOS `PipelineGuideDataLoader` order at `034ccf35`. */
class SkillsTables(private val guideData: GuideData) {

    /** iOS `skills()`: by `inGameOrder`, each skill's levels by level. */
    suspend fun skills(): List<SkillRow> =
        guideData.typedTable(SKILLS, SkillRow::class.java).rows
            .map { it.copy(levels = it.levels.sortedBy(SkillLevelRow::level)) }
            .sortedBy { it.inGameOrder }

    /** iOS `professions()`: a row whose level is not 5 or 10 is dropped; by `inGameOrder`. */
    suspend fun professions(): List<ProfessionRow> =
        guideData.typedTable(PROFESSIONS, ProfessionRow::class.java).rows
            .filter { it.level == 5 || it.level == 10 }
            .sortedBy { it.inGameOrder }

    /** iOS `masteries()`: in the cave's order. */
    suspend fun masteries(): List<MasteryRow> =
        guideData.typedTable(MASTERY, MasteryRow::class.java).rows.sortedBy { it.inGameOrder }

    /**
     * iOS `skillRules()`: the table's one row; null when the table has no row. A file that cannot be read or decoded
     * throws here (the Android [GuideData] convention), where iOS returns nil.
     */
    suspend fun skillRules(): SkillRulesRow? =
        guideData.typedTable(SKILL_RULES, SkillRulesRow::class.java).rows.firstOrNull()

    /** iOS `professionModifiers()`: a row with an unknown profession or group is dropped; by id. */
    suspend fun professionModifiers(): List<ProfessionModifierRow> =
        guideData.typedTable(PROFESSION_MODIFIERS, ProfessionModifierJson::class.java).rows
            .mapNotNull(ProfessionModifierJson::toRow)
            .sortedBy { it.id }

    /** iOS `professionModifier(forProfession:)`: Artisan's 40 %; null for a profession with no row. */
    suspend fun professionModifier(forProfession: String): ProfessionModifierRow? =
        professionModifiers().firstOrNull { it.id == forProfession }

    /** iOS `growthModifiers()`: a row with an unknown kind is dropped; the file's order. */
    suspend fun growthModifiers(): List<GrowthModifierRow> =
        guideData.typedTable(GROWTH_MODIFIERS, GrowthModifierJson::class.java).rows.mapNotNull(GrowthModifierJson::toRow)

    /** `ProfessionModifiers.json` as parsed: enums stay strings so an unknown one drops the row. */
    internal data class ProfessionModifierJson(
        val id: String,
        val profession: String,
        val percent: Int,
        val appliesTo: String,
        val excludedItemIds: List<String>,
        val alsoItemIds: List<String>,
        val note: String,
    ) {
        fun toRow(): ProfessionModifierRow? {
            val profession = ModifierProfession.fromRaw(profession) ?: return null
            val group = ModifierGroup.fromRaw(appliesTo) ?: return null
            return ProfessionModifierRow(id, profession, percent, group, excludedItemIds, alsoItemIds, note)
        }
    }

    /** `GrowthModifiers.json` as parsed (see [ProfessionModifierJson]). */
    internal data class GrowthModifierJson(
        val id: String,
        val kind: String,
        val name: String,
        val itemId: String?,
        val speedPercent: Int,
    ) {
        fun toRow(): GrowthModifierRow? =
            GrowthModifierKind.fromRaw(kind)?.let { GrowthModifierRow(id, it, name, itemId, speedPercent) }
    }

    companion object {
        const val SKILLS = "Skills"
        const val PROFESSIONS = "Professions"
        const val MASTERY = "Mastery"
        const val SKILL_RULES = "SkillRules"
        const val PROFESSION_MODIFIERS = "ProfessionModifiers"
        const val GROWTH_MODIFIERS = "GrowthModifiers"
    }
}
