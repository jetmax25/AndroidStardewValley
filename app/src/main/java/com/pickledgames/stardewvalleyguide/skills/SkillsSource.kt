package com.pickledgames.stardewvalleyguide.skills

import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.checklists.currentWhileActive
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update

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
 * change on the same farm keeps the instance). A farm switch moves every reader and writer to the new farm. The source
 * adds no lock of its own: the multi-row writes (choices) and the stepper's read-then-write ([SkillsProgress.step]) run
 * under [SkillsProgress.lockFor], the farm's and player's process-wide lock, so two sources (two tabs) share it; a
 * mastery claim is one row, flipped in one transaction.
 *
 * Co-op (ASV-413): the reads show [playerId], the player viewed when the group's holder built the source (the holder
 * builds a new one when the viewed player changes). A write never takes that player: [write] asks [playerAt] at write
 * time which player is viewed now (`CoopPlayers.viewedPlayerId`; iOS resolves `farmhandID()` in each
 * `SDTrackerProgressService.update`, `SDTrackerProgressService.swift:174-193, 233-250`) and writes that player's rows,
 * its guard reading that player's rows fresh.
 *
 * Lifecycle: [scope] belongs to the screen group (its holder's `viewModelScope`), not to one screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SkillsSource(
    val data: SkillsData,
    /** The current farm's id (null with no farm). */
    farmId: Flow<Long?>,
    /** Farm [Long]'s progress as player [String] sees it: once per farm id for the reads, and once per write. */
    private val progressFor: (farmId: Long, playerId: String) -> SkillsProgress,
    private val scope: CoroutineScope,
    /** Whose rows the reads show: the viewed player when the source was built. */
    private val playerId: String = ProgressScope.HOST,
    /** The viewed player of a farm, asked at write time (`CoopPlayers.viewedPlayerId`); the host with no co-op. */
    private val playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
) {
    private val farm: SharedFlow<Pair<Long, SkillsProgress>?> =
        farmId.distinctUntilChanged()
            .map { id -> id?.let { it to progressFor(it, playerId) } }
            .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The current farm's progress (null with no farm) as [playerId] sees it: one instance per farm id. */
    val progress: Flow<SkillsProgress?> = farm.map { it?.second }

    private val readers = MutableStateFlow(0)

    /**
     * For tests only: how many collectors read [snapshots] now (ASV-537, BACKLOG 13.4.1). A root builds one model per source
     * on a keyed scope, so after a co-op player switch the old source has none and the new one has the root's one
     * (`CoopRootModelsTest`). Nothing in the app reads it.
     */
    @VisibleForTesting
    internal val collectors: StateFlow<Int> = readers.asStateFlow()

    /** Levels, chosen professions and claims as the farm and its rows change; with no farm, an empty read. */
    fun snapshots(): Flow<SkillsSnapshot> =
        progress.flatMapLatest { it?.let(::snapshots) ?: flowOf(SkillsSnapshot()) }
            .onStart { readers.update { it + 1 } }.onCompletion { readers.update { it - 1 } }

    /**
     * One write on the current farm, as the player viewed **now** ([playerAt], asked at write time, never [playerId]),
     * handed a fresh read of that player's rows to guard it (a card not offered, a box not drawn); nothing with no farm.
     *
     * The farm comes from [farm] through [currentWhileActive] (ASV-537, BACKLOG 13.4.2): its replay, or its first
     * emission waited for only while the source's [scope] is active. A source whose scope was cancelled before its
     * first emission (a player switch or a pop just after the tap) never replays, and waiting for it hung the write
     * for ever; now the write does nothing there, as with no farm.
     * The guard's read is a fresh Room read of the writer's rows, not a shared flow.
     */
    suspend fun write(action: suspend (SkillsProgress, SkillsSnapshot) -> Unit) {
        val id = farm.currentWhileActive(scope)?.first ?: return
        val writer = progressFor(id, playerAt(id))
        action(writer, snapshots(writer).first())
    }

    companion object {
        private fun snapshots(progress: SkillsProgress): Flow<SkillsSnapshot> =
            combine(progress.levels(), progress.chosenIds(), progress.masteredIds(), ::SkillsSnapshot)

        /**
         * Over [store]'s current farm as [playerId] sees it: a farm switch reads the new farm's progress. Writes go to
         * the player [playerAt] names at write time.
         */
        fun forCurrentFarm(
            data: SkillsData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): SkillsSource = SkillsSource(
            data = data,
            farmId = store.currentFarm().map { it?.id },
            progressFor = { id, player -> SkillsProgress(store, id, data.professions, player) },
            scope = scope,
            playerId = playerId,
            playerAt = playerAt,
        )

        /** [forCurrentFarm] with the bundled tables. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): SkillsSource = forCurrentFarm(SkillsData.load(guideData), store, scope, playerId, playerAt)
    }
}
