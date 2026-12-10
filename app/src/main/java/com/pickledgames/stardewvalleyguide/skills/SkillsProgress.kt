package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * The skills tracker domains (ASV-305): iOS `TrackerDomain.skillLevel`, `.professionToggles`, `.mastery`
 * (`Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:28-44` at `034ccf35`). Raw values are persisted in
 * `tracker_progress.domain`: never change one. [ProgressScope] already classifies all three per-player
 * (`ProgressScope.swift:55-62`).
 */
object SkillsDomains {
    /** An int 1…10 per skill id (`farming`…`combat`); no value is level 0. An edit, never a check-off. */
    const val SKILL_LEVEL = "skillLevel"

    /** Text [ProfessionToggle.ON_VALUE] per [ProfessionToggle] raw id when the farm has it; no text when not. An edit. */
    const val PROFESSION_TOGGLES = "professionToggles"

    /** A completion flag per mastery id (= its skill id): the perk is claimed. The Skills screens' one check-off. */
    const val MASTERY = "mastery"
}

/**
 * Levels, chosen professions and claimed masteries on farm [farmId], as [playerId] sees it (iOS `SkillsProgress`,
 * `Packages/SkillsFeature/Sources/SkillsFeature/SkillsProgress.swift:9-92` at `034ccf35`), over [FarmStore].
 *
 * - A level is an int, clamped to 0…[MAX_LEVEL], 0 stored as no value: an edit.
 * - A chosen profession is its [ProfessionToggle] text `on`: written with `setText`, never as a completion, so
 *   choosing is an edit, not a check-off.
 * - A claimed mastery is a completion flag: the only check-off here.
 *
 * Parent rules ([professions] is the tree), as the game's skill tree has them:
 * - Choosing a level-5 profession clears the other level-5 one and that one's two level-10 children.
 * - Choosing a level-10 profession also chooses its parent (and so clears the other level-5 branch) and clears its
 *   sibling under the same parent.
 * - Un-choosing a level-5 profession clears its children; un-choosing a level-10 one leaves its parent.
 * Lowering a level never clears a profession (iOS decision D3).
 *
 * A choice writes several rows. [choose], [unchoose] and [toggle] each read the stored toggles and write what changes
 * under one [Mutex], so two quick opposite choices run one after the other and never leave two branches chosen. The
 * stepper's read-then-write ([step]) runs under the same lock (ASV-446). The lock belongs to the farm and player, not
 * to the instance ([lockFor], ASV-306): a screen group that builds a new instance on a farm-flow emission (a day
 * change), or two pages on two tabs with a source each, still have one lock for their farm and player.
 */
class SkillsProgress(
    private val store: FarmStore,
    private val farmId: Long,
    private val professions: List<ProfessionRow>,
    private val playerId: String = ProgressScope.HOST,
) {
    /** Shared by every instance on this farm and player ([lockFor]). */
    private val writes: Mutex = lockFor(farmId, playerId)

    // Levels

    /**
     * Every stored level by skill id, clamped to 0…10. A skill with no stored value is absent; a stored 0 or negative
     * value (another writer's: [setLevel] never stores one) appears as 0.
     */
    fun levels(): Flow<Map<String, Int>> =
        store.progress(farmId, SkillsDomains.SKILL_LEVEL, playerId)
            .map { slots -> slots.mapNotNull { (id, s) -> s.intValue?.let { id to clamp(it) } }.toMap() }
            .distinctUntilChanged()

    /** [skillId]'s level, 0…10. */
    fun level(skillId: String): Flow<Int> = levels().map { it[skillId] ?: 0 }.distinctUntilChanged()

    /** An edit: clamped to 0…10; 0 clears the value. */
    suspend fun setLevel(skillId: String, level: Int) {
        val clamped = clamp(level)
        store.setValue(farmId, SkillsDomains.SKILL_LEVEL, skillId, clamped.takeIf { it > 0 }, playerId)
    }

    /**
     * The stepper's tap (iOS's stepper writes `setLevel(level ± 1)` on the main actor, where taps never overlap): one
     * level up or down from the level a fresh read holds, clamped to 0…10, 0 stored as no value; nothing is written
     * past either end. The read and the write run under the farm's and player's lock ([lockFor], ASV-446), so two
     * pages of one skill (two tabs, each its own source, DECISIONS A18) stepping at once each build on the other's
     * write: two quick taps from level 4 end at 6, never at 5. An edit.
     *
     * Returns the clamped level it computed (the read clamped by [levels], then ± 1, clamped to 0…10). That is what is
     * stored after the call except where [setLevel] stores it differently (0 is stored as no value) and where nothing is
     * written: when the computed level equals the clamped read, an out-of-range stored value stays as it was. A stored
     * 12 reads as 10, so a step up returns 10 and leaves 12 stored (a step down stores 9); a stored -3 reads as 0, so a
     * step down returns 0 and leaves -3 stored (ASV-537, BACKLOG 13.4.7).
     */
    suspend fun step(skillId: String, up: Boolean): Int = writes.withLock {
        val current = levels().first()[skillId] ?: 0
        val next = clamp(current + if (up) 1 else -1)
        if (next != current) setLevel(skillId, next)
        next
    }

    // Professions

    /** Every chosen profession id: a [ProfessionToggle] id whose text is `on`. */
    fun chosenIds(): Flow<Set<String>> =
        store.progress(farmId, SkillsDomains.PROFESSION_TOGGLES, playerId)
            .map { slots -> chosen(slots.mapValues { it.value.textValue }) }
            .distinctUntilChanged()

    fun isChosen(professionId: String): Flow<Boolean> = chosenIds().map { professionId in it }.distinctUntilChanged()

    /** Chooses [professionId] with the parent rules; nothing for an id outside [professions]. An edit. */
    suspend fun choose(professionId: String) = writePlan { choosePlan(professions, professionId) }

    /** Un-chooses [professionId] (a level-5 one with its children); nothing for an unknown id. An edit. */
    suspend fun unchoose(professionId: String) = writePlan { unchoosePlan(professions, professionId) }

    /**
     * A card's tap (iOS `SkillDetailViewModel.toggle`, `SkillsViewModels.swift:162-167`): un-chooses [professionId]
     * when the farm has it, else chooses it. The check is made under the lock on a fresh read, so a quick double tap
     * chooses then un-chooses; a screen calls this and never checks [isChosen] itself. An edit.
     */
    suspend fun toggle(professionId: String) = writePlan { chosen ->
        if (professionId in chosen) unchoosePlan(professions, professionId) else choosePlan(professions, professionId)
    }

    /**
     * One toggle on or off, alone (iOS `ProfessionToggle.set`, `TrackerProgress.swift:82-85` at `034ccf35`): the text
     * [ProfessionToggle.ON_VALUE] or no text, with **no** parent or branch rule, so Artisan on with no Tiller stays alone
     * (sprint 6a README decision 6). The absolute write: since ASV-497 it has no caller in main (kept for tests); a
     * switch's tap flips through [flipToggle], never `setToggle(!drawn)`. Under the farm's and player's lock
     * ([lockFor]), the stored text is read fresh and written only when it differs, so a choice running on another page
     * (its read and its several writes) is never split by this write. An edit, never a check-off.
     */
    suspend fun setToggle(toggle: ProfessionToggle, on: Boolean) {
        writes.withLock {
            val text = if (on) ProfessionToggle.ON_VALUE else null
            val stored = store.progress(farmId, SkillsDomains.PROFESSION_TOGGLES, playerId).first()[toggle.raw]?.textValue
            if (stored != text) store.setText(farmId, SkillsDomains.PROFESSION_TOGGLES, toggle.raw, text, playerId)
        }
    }

    /**
     * A switch's tap on one toggle, alone (ASV-497; iOS `ProfessionToggle.set`, with no parent or branch rule, sprint 6a
     * README decision 6): under the farm's and player's lock ([lockFor]) it reads the stored text fresh and writes its
     * opposite, [ProfessionToggle.ON_VALUE] or no text, as one raw text write. The decision is the stored value's, never
     * the value a screen drew, so two quick taps end where they began (on → off → on), and a choice running on another
     * page is never split by it. The Crops calculator's Artisan and Tiller and sprint 6b's Machines and Animals pages
     * flip through here; the Skills page's cards keep [toggle]. Returns whether the toggle is now on. An edit, never a
     * check-off.
     */
    suspend fun flipToggle(toggle: ProfessionToggle): Boolean = writes.withLock {
        val stored = store.progress(farmId, SkillsDomains.PROFESSION_TOGGLES, playerId).first()[toggle.raw]?.textValue
        val on = stored != ProfessionToggle.ON_VALUE
        store.setText(farmId, SkillsDomains.PROFESSION_TOGGLES, toggle.raw, if (on) ProfessionToggle.ON_VALUE else null, playerId)
        on
    }

    /**
     * Under the lock: a fresh read, [plan] made from the chosen ids it holds, then only the toggles whose stored text
     * differs from the plan.
     */
    private suspend fun writePlan(plan: (chosen: Set<String>) -> List<Pair<ProfessionToggle, Boolean>>) {
        writes.withLock {
            val stored = store.progress(farmId, SkillsDomains.PROFESSION_TOGGLES, playerId).first()
                .mapValues { it.value.textValue }
            for ((toggle, target) in finalState(plan(chosen(stored)))) {
                val text = if (target) ProfessionToggle.ON_VALUE else null
                if (stored[toggle.raw] != text) {
                    store.setText(farmId, SkillsDomains.PROFESSION_TOGGLES, toggle.raw, text, playerId)
                }
            }
        }
    }

    // Mastery

    /** Every claimed mastery id. */
    fun masteredIds(): Flow<Set<String>> =
        store.completedIds(farmId, SkillsDomains.MASTERY, playerId).distinctUntilChanged()

    fun isMastered(masteryId: String): Flow<Boolean> = masteredIds().map { masteryId in it }.distinctUntilChanged()

    /** The perk's box: a check-off. */
    suspend fun toggleMastery(masteryId: String) =
        store.toggleCompleted(farmId, SkillsDomains.MASTERY, masteryId, playerId)

    companion object {
        /** The highest level a skill reaches. */
        const val MAX_LEVEL = 10

        fun clamp(level: Int): Int = level.coerceIn(0, MAX_LEVEL)

        /**
         * One lock per farm and player, kept for as long as the process runs (one small entry per farm and player).
         * Like `FriendshipProgress.giftLock`, it lives on the companion, so every instance shares it. Unlike
         * `giftLock`, one global `Mutex`, it is keyed, so writes on different farms or players never wait on each
         * other.
         */
        private val locks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /** The lock every [SkillsProgress] on farm [farmId] for [playerId] writes its professions and steps under. */
        internal fun lockFor(farmId: Long, playerId: String): Mutex = locks.computeIfAbsent(farmId to playerId) { Mutex() }

        /** iOS `farmerLevel(levels:)`: (the sum of the clamped levels + Luck, always 0) / 2, rounded down. */
        fun farmerLevel(levels: List<Int>): Int {
            val luck = 0
            return (levels.sumOf(::clamp) + luck) / 2
        }

        /** The chosen ids in stored texts by entity id: known toggles whose text is `on`. */
        fun chosen(texts: Map<String, String?>): Set<String> =
            texts.filter { (id, text) -> text == ProfessionToggle.ON_VALUE && ProfessionToggle.fromRaw(id) != null }.keys

        /**
         * iOS `choose(_:)`'s writes, in its order (`SkillsProgress.swift:65-82`): a toggle and whether it ends on.
         * Ids that are not toggles are skipped, as iOS's `set` does.
         */
        fun choosePlan(professions: List<ProfessionRow>, professionId: String): List<Pair<ProfessionToggle, Boolean>> {
            val chosen = professions.firstOrNull { it.id == professionId } ?: return emptyList()
            val plan = mutableListOf<Pair<String, Boolean>>()
            val parentId = chosen.parentId
            if (parentId != null) {
                choosePlan(professions, parentId).forEach { (toggle, on) -> plan += toggle.raw to on }
                children(professions, parentId).filter { it.id != chosen.id }.forEach { plan += it.id to false }
            } else {
                professions.filter { it.skillId == chosen.skillId && it.level == chosen.level && it.id != chosen.id }
                    .forEach { other ->
                        plan += other.id to false
                        children(professions, other.id).forEach { plan += it.id to false }
                    }
            }
            plan += chosen.id to true
            return plan.mapNotNull { (id, on) -> ProfessionToggle.fromRaw(id)?.let { it to on } }
        }

        /** iOS `unchoose(_:)`'s writes (`SkillsProgress.swift:84-90`). */
        fun unchoosePlan(professions: List<ProfessionRow>, professionId: String): List<Pair<ProfessionToggle, Boolean>> {
            val profession = professions.firstOrNull { it.id == professionId } ?: return emptyList()
            val plan = mutableListOf(profession.id to false)
            if (profession.parentId == null) children(professions, profession.id).forEach { plan += it.id to false }
            return plan.mapNotNull { (id, on) -> ProfessionToggle.fromRaw(id)?.let { it to on } }
        }

        /** The last write per toggle wins, as iOS's writes in order leave the store. */
        private fun finalState(plan: List<Pair<ProfessionToggle, Boolean>>): Map<ProfessionToggle, Boolean> =
            LinkedHashMap<ProfessionToggle, Boolean>().apply { plan.forEach { (toggle, on) -> this[toggle] = on } }

        private fun children(professions: List<ProfessionRow>, parentId: String): List<ProfessionRow> =
            professions.filter { it.parentId == parentId }.sortedBy { it.inGameOrder }
    }
}
