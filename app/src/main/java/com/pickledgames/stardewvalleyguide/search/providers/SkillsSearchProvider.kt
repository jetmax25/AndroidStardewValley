package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.DrawnText
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Skills and professions in global search. Port of iOS `SkillsSearchProvider`
 * (`Packages/SkillsFeature/Sources/SkillsFeature/SkillsSearchProvider.swift` at `034ccf35`): one `skill` entity per
 * skill, id `skill:<skill id>`, subtitle "Skill"; and one per profession, id `skill:profession.<profession id>`,
 * subtitle "Farming profession · level 10". No item: a profession opens its skill's page. Mastery perks are not
 * indexed.
 *
 * The tables are read only when search reads the entities.
 */
class SkillsSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> =
        entities(guideData.skillSearchRows(), guideData.professionSearchRows())

    /**
     * The skill whose page a result opens: the skill itself, or the profession's skill; null for another kind's id
     * or an id the tables no longer hold (iOS `skillID(fromEntityID:)`).
     */
    suspend fun skillId(fromEntityId: String): String? {
        val target = target(fromEntityId) ?: return null
        target.skillId?.let { id -> return if (guideData.skillSearchRows().any { it.id == id }) id else null }
        return guideData.professionSearchRows().firstOrNull { it.id == target.professionId }?.skillId
    }

    /** What an entity id names: a skill id or a profession id (exactly one is set). */
    data class Target(val skillId: String?, val professionId: String?)

    companion object {
        const val ID_PREFIX = "skill:"
        const val PROFESSION_PREFIX = "profession."
        val SKILL_SUBTITLE = L("Skill")

        internal fun entities(skills: List<SkillSearchRow>, professions: List<ProfessionSearchRow>): List<SearchEntity> {
            // First name per id wins, as iOS's `uniquingKeysWith: { first, _ in first }`.
            val names = HashMap<String, String>().apply { skills.forEach { putIfAbsent(it.id, it.name) } }
            val skillRows = skills.sortedBy { it.inGameOrder }.map { skill ->
                SearchEntity(
                    ID_PREFIX + skill.id, SearchKind.SKILL, skill.name, SKILL_SUBTITLE, emptyList(), null,
                    drawnSubtitle = DrawnText.Key(SKILL_SUBTITLE),
                )
            }
            val professionRows = professions.sortedBy { it.inGameOrder }.map { profession ->
                val skillName = names[profession.skillId] ?: profession.skillId
                SearchEntity(
                    ID_PREFIX + PROFESSION_PREFIX + profession.id, SearchKind.SKILL, profession.name,
                    professionSubtitle(skillName, profession.level),
                    listOf("Profession"), null,
                    drawnSubtitle = DrawnText.Key(L("%@ profession · level %@"), listOf(skillName, profession.level)),
                )
            }
            return skillRows + professionRows
        }

        /** iOS `SkillsText.professionSubtitle` (`SkillsText.swift:64-66`), English: "Farming profession · level 10". */
        fun professionSubtitle(skillName: String, level: Int): String = "$skillName profession · level $level"

        /** The skill id or profession id an entity id names, or null for another kind's (iOS `target(fromEntityID:)`). */
        fun target(fromEntityId: String): Target? {
            if (!fromEntityId.startsWith(ID_PREFIX)) return null
            val rest = fromEntityId.removePrefix(ID_PREFIX)
            return if (rest.startsWith(PROFESSION_PREFIX)) {
                Target(null, rest.removePrefix(PROFESSION_PREFIX))
            } else {
                Target(rest, null)
            }
        }
    }
}
