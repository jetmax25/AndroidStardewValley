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
}
