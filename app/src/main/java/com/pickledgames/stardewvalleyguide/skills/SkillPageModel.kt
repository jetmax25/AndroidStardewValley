package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.search.providers.SkillsSearchProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One profession on a skill's page (iOS `ProfessionCard`, `SkillsRows.swift:17-43` at `034ccf35`): its name, effect,
 * the figure the tables give, what it leads to (level 5) or the level-5 one it needs (level 10), and whether the farm
 * has it.
 */
data class ProfessionCard(
    /** [ProfessionRow.id] (= [ProfessionToggle] raw id). */
    val id: String,
    val name: String,
    val level: Int,
    /** App-written, no numbers. */
    val effect: String,
    /** "+10%", "13% faster", "+10%, +15 max health"; null when no table states one. */
    val figure: String?,
    /** Level 5: "Leads to Artisan or Agriculturist". Level 10: "Needs Tiller" while no level-5 one is chosen. */
    val relation: String?,
    val isChosen: Boolean,
) {
    /** The card's visible state word: "Chosen" / "Choose". */
    val stateText: String get() = if (isChosen) CHOSEN_TEXT else CHOOSE_TEXT

    /** What a screen reader reads, in the order the card draws it (visible words only). */
    val spokenLabel: String get() = (listOf(name, effect) + listOfNotNull(figure, relation)).joinToString(", ")

    /** The named action: "Choose Tiller" / "Remove Tiller". */
    val actionTitle: String get() = if (isChosen) "Remove $name" else "Choose $name"

    companion object {
        const val CHOSEN_TEXT: String = "Chosen"
        const val CHOOSE_TEXT: String = "Choose"
    }
}

/** One snapshot of a skill's page: iOS `SkillDetailViewModel` after `reload()`. */
data class SkillPageState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** 0…10. */
    val level: Int = 0,
    /** "Farming level 5": the stepper's words. */
    val levelText: String = "",
    /** Both level-5 professions from level 5; empty below. */
    val tier5: List<ProfessionCard> = emptyList(),
    /** At level 10: the chosen level-5 one's two children, or all four with none chosen; empty below. */
    val tier10: List<ProfessionCard> = emptyList(),
    /** The line drawn in place of a tier not yet reached; null when every tier is offered. */
    val lockedText: String? = null,
) {
    /** The cards a tap may choose: only those shown. */
    val shownIds: Set<String> get() = (tier5 + tier10).mapTo(HashSet()) { it.id }
}

/**
 * One skill's page (iOS `SkillDetailViewModel`, `SkillsViewModels.swift:66-171` at `034ccf35`): the level stepper,
 * the profession tiers and the Statue of Uncertainty line. Built with [of]: null for an id that names no skill.
 *
 * Every write is an edit (never a check-off) and stays on the page: [step] (the stepper, clamped 0…10), [setLevel]
 * and [toggle] (a card's tap). A profession set elsewhere whose level is no longer reached stays chosen; its tier is
 * just not offered (D3).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SkillPageModel private constructor(
    val skill: SkillRow,
    private val source: SkillsSource,
    /** The page's own scope (A14): the state is collected there. */
    scope: CoroutineScope,
) {
    /** Bumped after each write: the page then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    /** The bar title: the skill's name. */
    val title: String get() = skill.name

    /** "Farming level": the stepper's accessibility name (its value is the level). */
    val levelName: String get() = "${skill.name} level"

    /** The Statue line, cost and place from `SkillRules`; null when the table has no row. */
    val respecText: String? = source.data.rules?.let(SkillsText::respec)

    val state: StateFlow<SkillPageState> =
        reads.flatMapLatest { source.snapshots() }
            .map { state(skill, source.data, it) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, SkillPageState())

    /** Serializes [step]: each step reads the level the previous one wrote. */
    private val steps = Mutex()

    /** Sets the level: clamped to 0…10, an edit. Then re-read. */
    suspend fun setLevel(level: Int) {
        source.write { progress, _ -> progress.setLevel(skill.id, level) }
        reads.value += 1
    }

    /**
     * The stepper's tap (iOS's stepper writes `setLevel(level ± 1)` on the main actor, where taps never overlap): one
     * level up or down from the level a fresh read holds, clamped to 0…10; nothing past either end. Read and write run
     * under [steps], so two quick taps from level 4 end at 6, never at 5 (a level computed from the drawn state would
     * write 5 twice; review of #180). An edit. Then re-read.
     */
    suspend fun step(up: Boolean) {
        steps.withLock {
            source.write { progress, snapshot ->
                val current = snapshot.level(skill.id)
                val next = SkillsProgress.clamp(current + if (up) 1 else -1)
                if (next != current) progress.setLevel(skill.id, next)
            }
        }
        reads.value += 1
    }

    /**
     * A card's tap (iOS `toggle(_:)`): un-chooses it when chosen, else chooses it with the parent rules, decided by
     * [SkillsProgress.toggle] under its lock. Ignored for a card the page does not show on a fresh read (below its
     * level, or a level-10 card under the other branch). An edit. Then re-read.
     */
    suspend fun toggle(professionId: String) {
        source.write { progress, snapshot ->
            if (professionId in state(skill, source.data, snapshot).shownIds) progress.toggle(professionId)
        }
        reads.value += 1
    }

    companion object {
        const val LEVEL5_TITLE: String = "Level 5 profession"
        const val LEVEL10_TITLE: String = "Level 10 profession"
        const val STATUE_TITLE: String = "Statue of Uncertainty"

        /** The level a tier needs. */
        const val TIER5_LEVEL: Int = 5

        /**
         * The page for route id [id] over [source]: a skill id (`farming`), or a search result's profession tail
         * (`profession.tiller`, ASV-300's `skill/{id}`) resolved to its skill. Null for an id that names neither.
         */
        fun of(id: String, source: SkillsSource, scope: CoroutineScope): SkillPageModel? {
            val skill = skillId(id, source.data)?.let(source.data::skill) ?: return null
            return SkillPageModel(skill, source, scope)
        }

        /** The skill route id [id] opens: itself, or a `profession.<id>`'s skill; null when the tables lack it. */
        fun skillId(id: String, data: SkillsData): String? {
            if (!id.startsWith(SkillsSearchProvider.PROFESSION_PREFIX)) return data.skill(id)?.id
            val professionId = id.removePrefix(SkillsSearchProvider.PROFESSION_PREFIX)
            return data.professions.firstOrNull { it.id == professionId }?.skillId?.takeIf { data.skill(it) != null }
        }

        /** iOS `reload()` plus `levelText` and `lockedText`. */
        fun state(skill: SkillRow, data: SkillsData, snapshot: SkillsSnapshot): SkillPageState {
            val level = snapshot.level(skill.id)
            val mine = data.professions.filter { it.skillId == skill.id }.sortedBy { it.inGameOrder }
            val fives = mine.filter { it.level == TIER5_LEVEL }
            fun card(profession: ProfessionRow, relation: String?) = ProfessionCard(
                id = profession.id,
                name = profession.name,
                level = profession.level,
                effect = profession.effect,
                figure = SkillsText.figure(profession, data.professionModifier(profession.id), data.growthModifiers),
                relation = relation,
                isChosen = snapshot.isChosen(profession.id),
            )
            val tier5 = if (level >= TIER5_LEVEL) {
                fives.map { five -> card(five, SkillsText.leadsTo(mine.filter { it.parentId == five.id }.map { it.name })) }
            } else {
                emptyList()
            }
            val tier10 = if (level >= SkillsProgress.MAX_LEVEL) {
                val tens = mine.filter { it.level == SkillsProgress.MAX_LEVEL }
                val chosenParent = fives.firstOrNull { snapshot.isChosen(it.id) }
                val shown = chosenParent?.let { parent -> tens.filter { it.parentId == parent.id } } ?: tens
                shown.map { ten ->
                    val parentName = fives.firstOrNull { it.id == ten.parentId }?.name
                    card(ten, if (chosenParent == null) parentName?.let(SkillsText::needs) else null)
                }
            } else {
                emptyList()
            }
            val lockedText = when {
                level < TIER5_LEVEL -> SkillsText.reachLevel(TIER5_LEVEL)
                level < SkillsProgress.MAX_LEVEL -> SkillsText.reachLevel10(tier5.firstOrNull { it.isChosen }?.name)
                else -> null
            }
            return SkillPageState(
                isLoaded = true,
                level = level,
                levelText = SkillsText.level(skill.name, level),
                tier5 = tier5,
                tier10 = tier10,
                lockedText = lockedText,
            )
        }
    }
}
