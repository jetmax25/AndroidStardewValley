package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.l10n.tr
import java.util.Locale

/**
 * The Skills screens' app-written words, English (iOS `SkillsText`, `SkillsText.swift:18-61` at `034ccf35`, and the
 * level-10 relation from `SkillsViewModels.swift:139`). Every number comes from a table: a profession's figure from
 * its own `percent` / `maxHealthBonus`, else its [ProfessionModifierRow], else Agriculturist's [GrowthModifierRow];
 * the respec cost and its page from [SkillRulesRow].
 */
object SkillsText {

    /** "10,000g". */
    fun gold(amount: Int): String = String.format(Locale.US, "%,d", amount) + "g"

    /** "+10%, +15 max health", "10% faster", or null when no table states a number. */
    fun figure(profession: ProfessionRow, modifier: ProfessionModifierRow?, growth: List<GrowthModifierRow>): String? {
        val parts = mutableListOf<String>()
        val speed = growth.firstOrNull { it.kind == GrowthModifierKind.PROFESSION && it.id == profession.id }?.speedPercent
        when {
            profession.percent != null -> parts += "+${profession.percent}%"
            modifier != null -> parts += "+${modifier.percent}%"
            speed != null -> parts += tr("%@%% faster", speed)
        }
        profession.maxHealthBonus?.let { parts += tr("+%@ max health", it) }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    /** A level-5 card's relation: "Leads to Artisan or Agriculturist"; null with no children. */
    fun leadsTo(names: List<String>): String? =
        if (names.isEmpty()) null else tr("Leads to %@", names.joinToString(" or "))

    /** A level-10 card's relation while its parent is not chosen: "Needs Tiller". */
    fun needs(parentName: String): String = tr("Needs %@", parentName)

    /** The Statue of Uncertainty line, cost and place from [rules]. */
    fun respec(rules: SkillRulesRow): String =
        tr(
            "The Statue of Uncertainty (%@) changes this skill's professions for %@. The change applies overnight.",
            rules.respecSourcePage,
            gold(rules.respecCostGold),
        )

    /** "Farming level 5". */
    fun level(skillName: String, level: Int): String = tr("%@ level %@", skillName, level)

    /** The root row's second line: "Level 10 · Tiller, Artisan" / "Level 3 · No profession yet". */
    fun summary(level: Int, chosen: List<String>): String =
        tr("Level %@ · %@", level, if (chosen.isEmpty()) tr("No profession yet") else chosen.joinToString(", "))

    /** Locked level-5 tier: "Reach level 5 to choose a profession." */
    fun reachLevel(level: Int): String = tr("Reach level %@ to choose a profession.", level)

    /** Locked level-10 tier: "At level 10, choose what Tiller leads to." (no parent chosen: a level-10 profession). */
    fun reachLevel10(parentName: String?): String =
        if (parentName != null) {
            tr("At level 10, choose what %@ leads to.", parentName)
        } else {
            tr("At level 10, choose a level-10 profession.")
        }
}
