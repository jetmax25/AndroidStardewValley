package com.pickledgames.stardewvalleyguide.secretnotes

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** A reward on a note's page: the item graph's name, or the raw id when the graph lacks it. */
data class SecretNoteRewardRow(val itemId: String, val name: String) {
    val id: String get() = itemId
}

/** One snapshot of a note's page: iOS `SecretNoteDetailViewModel`'s published values after `reload()`. */
data class SecretNoteDetailState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    val isFound: Boolean = false,
    val isSolved: Boolean = false,
    /** The "Solved" box is offered: only once the note is found. */
    val canMarkSolved: Boolean = false,
    /** The solution, or null while the spoiler guard hides it. */
    val visibleSolution: String? = null,
    /** The reward items while the solution shows; empty while hidden (they give the answer away). */
    val rewards: List<SecretNoteRewardRow> = emptyList(),
    /** "Abigail", "Haley and Emily" while the solution shows; null while hidden or when no villager is known. */
    val villagersText: String? = null,
)

/**
 * One note's page (iOS `SecretNoteDetailViewModel`, `SecretNotesViewModels.swift:133-232`): its hint, then its solution
 * behind "Reveal solution", its "Found" box, its "Solved" box once found, its rewards and the villagers it concerns.
 *
 * The spoiler guard: the solution, the rewards and the villager names show only while "Show solutions" is on (the
 * list's `spoilers.showAll` = `on`), the note is solved on this farm, or [reveal] was called on **this** model. The
 * reveal is never stored, so the next visit (a new model) hides an unsolved note's solution again. Built with [of]:
 * null for an id the table lacks.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SecretNoteDetailModel private constructor(
    val noteId: String,
    /** "Secret Note #3": the bar title. */
    val title: String,
    val hint: String,
    private val solution: String,
    private val allRewards: List<SecretNoteRewardRow>,
    private val allVillagersText: String?,
    private val source: SecretNotesSource,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    private val reads = MutableStateFlow(0)
    private val revealed = MutableStateFlow(false)

    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<SecretNoteDetailState> =
        combine(
            reads.flatMapLatest { source.catalogs() },
            displayOptions.observe(SecretNotesListModel.LIST_ID),
            revealed,
        ) { catalog, options, revealed ->
            val found = catalog.isFound(noteId)
            val solved = catalog.isSolved(noteId)
            val shows = SecretNotesListModel.showsAllSolutions(options) || solved || revealed
            SecretNoteDetailState(
                isLoaded = true,
                isFound = found,
                isSolved = solved,
                canMarkSolved = found,
                visibleSolution = if (shows) solution else null,
                rewards = if (shows) allRewards else emptyList(),
                villagersText = if (shows) allVillagersText else null,
            )
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, SecretNoteDetailState())

    /** "Reveal solution": shows it on this page until the page goes. Writes nothing. */
    fun reveal() {
        revealed.value = true
    }

    /** Re-reads the farm's flags (iOS `reload()`); "Show solutions" is followed live. */
    fun reload() {
        reads.value += 1
    }

    /** The "Found" box: the same check-off as the list's box. Then re-read. */
    suspend fun toggleFound() {
        source.write { it.toggleFound(noteId) }
        reload()
    }

    /** The "Solved" box: a check-off, only while a fresh read has the note found. Then re-read. */
    suspend fun toggleSolved() {
        source.write { it.toggleSolved(noteId) }
        reload()
    }

    fun open(reward: SecretNoteRewardRow) {
        openItem?.invoke(reward.itemId)
    }

    companion object {
        val HINT_TITLE: String get() = tr("Hint")
        val SOLUTION_TITLE: String get() = tr("Solution")
        val REVEAL_TITLE: String get() = tr("Reveal solution")
        val FOUND_TITLE: String get() = trc("SecretNotesFeature", "Found")
        val SOLVED_TITLE: String get() = tr("Solved")
        val REWARDS_TITLE: String get() = tr("Rewards")
        val VILLAGERS_TITLE: String get() = tr("Villagers")

        /** "Abigail", "Haley and Emily", "Sam, Sebastian and Penny" (iOS `SecretNotesText.list`). */
        fun villagerList(names: List<String>): String = when (names.size) {
            0 -> ""
            1 -> names[0]
            else -> trc("SecretNotesFeature", "%@ and %@", names.dropLast(1).joinToString(", "), names.last())
        }

        /** The page for note [noteId] over [source]; null when the table lacks it. Each call is a new model. */
        fun of(
            noteId: String,
            source: SecretNotesSource,
            displayOptions: ListDisplayOptionsStore,
            scope: CoroutineScope,
        ): SecretNoteDetailModel? {
            val note = source.notes.firstOrNull { it.id == noteId } ?: return null
            val names = note.villagerIds.mapNotNull { source.villagerNames[it] }
            return SecretNoteDetailModel(
                noteId = note.id,
                title = note.drawnTitle,
                hint = note.hint,
                solution = note.solution,
                allRewards = note.rewardItemIds.map { SecretNoteRewardRow(it, source.itemName(it)) },
                allVillagersText = if (names.isEmpty()) null else villagerList(names),
                source = source,
                displayOptions = displayOptions,
                scope = scope,
            )
        }
    }
}
