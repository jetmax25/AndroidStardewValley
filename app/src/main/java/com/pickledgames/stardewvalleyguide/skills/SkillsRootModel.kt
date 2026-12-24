package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One root row (iOS `SkillSummaryRow`): a skill, its level and chosen professions under its name. Opens its page. */
data class SkillSummaryRow(
    /** [SkillRow.id]. */
    val id: String,
    /** "Farming". */
    val title: String,
    /** "Level 10 · Tiller, Artisan". */
    val subtitle: String,
)

/** One snapshot of the Skills root: iOS `SkillsRootViewModel` after `reload()`. */
data class SkillsRootState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** Every skill, in-game order. */
    val rows: List<SkillSummaryRow> = emptyList(),
    val farmerLevel: Int = 0,
    /** "1 of 5 claimed". */
    val masterySubtitle: String = "",
) {
    /** "Farmer level 12". */
    val farmerLevelText: String get() = SkillsRootModel.farmerLevelText(farmerLevel)
}

/**
 * The Skills root (iOS `SkillsRootViewModel`, `SkillsViewModels.swift:13-55` at `034ccf35`): the farmer level, one row
 * per skill and the Mastery row. Not a list (no search, no list id). Writes nothing; a row opens `skill/{id}` through
 * [openSkill], the Mastery row `skills/mastery` through [openMastery]. Follows a farm switch and every edit made on a
 * pushed page (the source's reads are live, where iOS re-reads on appear).
 */
class SkillsRootModel(
    private val source: SkillsSource,
    /**
     * The screen's own scope, not the source's: the state is collected there. The root passes
     * `rememberKeyedScope(source, deps)` (the model's own `remember` keys, ASV-537), so a new source stops this model.
     */
    scope: CoroutineScope,
) {
    /** Where the host pushes a skill's page (`skill/{id}`). */
    var openSkill: ((String) -> Unit)? = null

    /** Where the host pushes the Mastery checklist (`skills/mastery`). */
    var openMastery: (() -> Unit)? = null

    val state: StateFlow<SkillsRootState> =
        source.snapshots().map { state(source.data, it) }.distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, SkillsRootState())

    fun open(skillId: String) {
        openSkill?.invoke(skillId)
    }

    fun openMasteryList() {
        openMastery?.invoke()
    }

    companion object {
        val SKILLS_TITLE: String get() = tr("Skills")
        val MASTERY_ROW_TITLE: String get() = tr("Mastery")

        fun farmerLevelText(level: Int): String = tr("Farmer level %@", level)

        /** "1 of 5 claimed". */
        fun masterySubtitle(claimed: Int, total: Int): String = tr("%@ of %@ claimed", claimed, total)

        /**
         * iOS `reload()`: each skill's chosen professions by (level, in-game order), whether or not their level is
         * reached (D3); the farmer level over every skill; the claims over every mastery.
         */
        fun state(data: SkillsData, snapshot: SkillsSnapshot): SkillsRootState {
            val skills = data.skills.sortedBy { it.inGameOrder }
            val rows = skills.map { skill ->
                val chosen = data.professions
                    .filter { it.skillId == skill.id && snapshot.isChosen(it.id) }
                    .sortedWith(compareBy<ProfessionRow> { it.level }.thenBy { it.inGameOrder })
                    .map { it.name }
                SkillSummaryRow(skill.id, skill.name, SkillsText.summary(snapshot.level(skill.id), chosen))
            }
            val claimed = data.masteries.count { snapshot.isMastered(it.id) }
            return SkillsRootState(
                isLoaded = true,
                rows = rows,
                farmerLevel = SkillsProgress.farmerLevel(skills.map { snapshot.level(it.id) }),
                masterySubtitle = masterySubtitle(claimed, data.masteries.size),
            )
        }
    }
}
