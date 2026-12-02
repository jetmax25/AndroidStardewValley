package com.pickledgames.stardewvalleyguide.skills

/**
 * iOS `SkillsFixtures` (`SkillsFeatureTests/SkillsTestBed.swift` at `034ccf35`): the real Farming tree and one level-5
 * pair in Combat, with numbers that differ from the bundled tables (Tiller's modifier 77 %, respec 12,345g) so a shown
 * number proves where it came from.
 */
object SkillsFixtures {

    fun profession(
        id: String, skill: String, level: Int, parent: String? = null, order: Int, percent: Int? = null,
        health: Int? = null,
    ) = ProfessionRow(
        id, id.replaceFirstChar { it.uppercase() }, skill, level, parent, order, "Effect of $id.", percent, health,
    )

    val professions: List<ProfessionRow> = listOf(
        profession("tiller", "farming", 5, order = 4),
        profession("rancher", "farming", 5, order = 1),
        profession("artisan", "farming", 10, parent = "tiller", order = 5),
        profession("agriculturist", "farming", 10, parent = "tiller", order = 6),
        profession("coopmaster", "farming", 10, parent = "rancher", order = 2),
        profession("shepherd", "farming", 10, parent = "rancher", order = 3),
        profession("fighter", "combat", 5, order = 25, percent = 10, health = 15),
        profession("scout", "combat", 5, order = 28, percent = 50),
    )

    val rules = SkillRulesRow(
        respecCostGold = 12345, respecSourcePage = "The Sewers", masteryRequiredSkillLevel = 9,
        masteryRequiredSkillCount = 5, masteryPointsByLevel = listOf(1), farmingMasteryRatePercent = 50,
    )

    val tillerModifier = ProfessionModifierRow(
        "tiller", ModifierProfession.TILLER, 77, ModifierGroup.CROPS, emptyList(), emptyList(), "",
    )

    val growth = listOf(GrowthModifierRow("agriculturist", GrowthModifierKind.PROFESSION, "Agriculturist", null, 13))

    /** The five skills, listed out of order (Mining first) so a shown order proves the sort. */
    val skills: List<SkillRow> = listOf(
        SkillRow("mining", "Mining", 2, emptyList()), SkillRow("farming", "Farming", 1, emptyList()),
        SkillRow("foraging", "Foraging", 3, emptyList()), SkillRow("fishing", "Fishing", 4, emptyList()),
        SkillRow("combat", "Combat", 5, emptyList()),
    )

    /** Two perks, out of order; the cave opens at the fixture rules' level 9. */
    val masteries: List<MasteryRow> = listOf(
        MasteryRow("mining", "mining", "Mining Mastery", 2, emptyList(), null, "More gems."),
        MasteryRow("farming", "farming", "Farming Mastery", 1, emptyList(), "Iridium Scythe", "Golden crackers."),
    )

    /** iOS `SkillsTestBed.dependencies()`: the fixture tables, Tiller's modifier the only one. */
    val data = SkillsData(
        skills = skills, professions = professions, masteries = masteries, rules = rules,
        professionModifiers = listOf(tillerModifier), growthModifiers = growth,
    )
}
