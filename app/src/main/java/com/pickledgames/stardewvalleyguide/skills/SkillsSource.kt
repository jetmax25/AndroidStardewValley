package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/*
 * The Skills screen group's source (ASV-306): what iOS `SkillsFeatureDependencies` hands the three view models
 * (`Packages/SkillsFeature/Sources/SkillsFeature/SkillsFeature.swift:12-54` at `034ccf35`) and the one
 * [SkillsProgress] they read and write through. Screens are ASV-307's and ASV-308's.
 */

/**
 * The skills tables the screens read (iOS `SkillsFeatureDependencies` minus the stores): read once, never restated.
 * [rules] null draws no Statue line and puts the Mastery Cave at level 10, as on iOS.
 */
data class SkillsData(
    /** The five skills; each reader sorts by `inGameOrder` where order shows. */
    val skills: List<SkillRow>,
    /** Every profession; ids are [ProfessionToggle] raw ids. */
    val professions: List<ProfessionRow>,
    val masteries: List<MasteryRow>,
    val rules: SkillRulesRow?,
    val professionModifiers: List<ProfessionModifierRow>,
    val growthModifiers: List<GrowthModifierRow>,
) {
    fun skill(id: String): SkillRow? = skills.firstOrNull { it.id == id }

    /** The `ProfessionModifiers` row a profession joins (iOS `professionModifier(forProfession:)`). */
    fun professionModifier(professionId: String): ProfessionModifierRow? =
        professionModifiers.firstOrNull { it.id == professionId }

    companion object {
        /** The bundled tables (iOS AppShell's `skills()` … `growthModifiers()`). Throws when one fails to load. */
        suspend fun load(guideData: GuideData): SkillsData {
            val tables = SkillsTables(guideData)
            return SkillsData(
                skills = tables.skills(),
                professions = tables.professions(),
                masteries = tables.masteries(),
                rules = tables.skillRules(),
                professionModifiers = tables.professionModifiers(),
                growthModifiers = tables.growthModifiers(),
            )
        }
    }
}

/** One read of the current farm's skills progress: what iOS's view models re-read in `reload()`. */
data class SkillsSnapshot(
    /** Stored levels by skill id, clamped; a skill with none is absent. */
    val levels: Map<String, Int> = emptyMap(),
    val chosenIds: Set<String> = emptySet(),
    val masteredIds: Set<String> = emptySet(),
) {
    /** 0…10. */
    fun level(skillId: String): Int = levels[skillId] ?: 0

    fun isChosen(professionId: String): Boolean = professionId in chosenIds

    fun isMastered(masteryId: String): Boolean = masteryId in masteredIds
}

/**
 * The one source of the Skills screen group (DECISIONS A14): the root, the skill pages and the Mastery list read
 * [snapshots] and write through [write], over one [SkillsProgress] per current farm.
 *
 * [progress] is shared once per farm id ([forCurrentFarm] maps the current farm to its id and drops repeats, so a day
 * change on the same farm keeps the instance), and the profession lock is per farm and player anyway
 * ([SkillsProgress.lockFor]). A farm switch moves every reader and writer to the new farm. The source adds no lock of
 * its own: the multi-row writes (choices) and the stepper's read-then-write ([SkillsProgress.step]) run under
 * [SkillsProgress.lockFor], the farm's and player's process-wide lock, so two sources (two tabs) share it; a mastery
 * claim is one row, flipped in one transaction.
 *
 * Lifecycle: [scope] belongs to the screen group (its holder's `viewModelScope`), not to one screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SkillsSource(
    val data: SkillsData,
    progress: Flow<SkillsProgress?>,
    scope: CoroutineScope,
) {
    /** The current farm's progress (null with no farm): one instance per farm, shared by reads and writes. */
    val progress: SharedFlow<SkillsProgress?> = progress.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** Levels, chosen professions and claims as the farm and its rows change; with no farm, an empty read. */
    fun snapshots(): Flow<SkillsSnapshot> = progress.flatMapLatest { it?.let(::snapshots) ?: flowOf(SkillsSnapshot()) }

    /**
     * One write on the current farm, handed a fresh read to guard it (a card not offered, a box not drawn); nothing
     * with no farm.
     */
    suspend fun write(action: suspend (SkillsProgress, SkillsSnapshot) -> Unit) {
        val current = progress.first() ?: return
        action(current, snapshots(current).first())
    }

    companion object {
        private fun snapshots(progress: SkillsProgress): Flow<SkillsSnapshot> =
            combine(progress.levels(), progress.chosenIds(), progress.masteredIds(), ::SkillsSnapshot)

        /** Over [store]'s current farm as [playerId] sees it: a farm switch reads the new farm's progress. */
        fun forCurrentFarm(
            data: SkillsData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
        ): SkillsSource = SkillsSource(
            data = data,
            progress = store.currentFarm().map { it?.id }.distinctUntilChanged()
                .map { id -> id?.let { SkillsProgress(store, it, data.professions, playerId) } },
            scope = scope,
        )

        /** [forCurrentFarm] with the bundled tables. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
        ): SkillsSource = forCurrentFarm(SkillsData.load(guideData), store, scope, playerId)
    }
}
