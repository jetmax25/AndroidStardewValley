package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.ui.design.TrackerSection
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import com.pickledgames.stardewvalleyguide.ui.design.trackerResolve
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** One Mastery checklist row (iOS `MasteryRow`, `SkillsRows.swift:46-62` at `034ccf35`). */
data class MasteryTrackerRow(
    /** [MasteryRow.id] (= its skill id). */
    override val id: String,
    /** "Farming Mastery". */
    override val title: String,
    /** The effect, then " Gives the Iridium Scythe." when it gives a tool. */
    override val subtitle: String?,
    /** Claimed on this farm. */
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    /** True once every skill is at the Mastery Cave's level, false before. */
    override val relevantNow: Boolean,
    /** A box only when the cave is open or the perk is already claimed (every box shown is doable in-game). */
    override val isToggleable: Boolean,
) : TrackerRow

/** One snapshot of the Mastery list: iOS `MasteryListViewModel` after `reload()`, plus `visibleRows`. */
data class MasteryListState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** Every perk, in-game order. */
    val rows: List<MasteryTrackerRow> = emptyList(),
    /** [rows] as the search and the saved choices leave them. */
    val visibleRows: List<MasteryTrackerRow> = emptyList(),
    val sections: List<TrackerSection<MasteryTrackerRow>> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Claimed, 1 of 5". */
    val progress: StardewPlankForm.Progress? = null,
    /** Every skill at the required level. */
    val caveOpen: Boolean = false,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(id: String): MasteryTrackerRow? = rows.firstOrNull { it.id == id }
}

/**
 * The Mastery checklist (iOS `MasteryListViewModel`, `SkillsViewModels.swift:178-236` at `034ccf35`) on the tracker
 * list: the five perks, each box the farm's claim. Saved choices under [LIST_ID]: sort, show-completed and "Relevant
 * now" only. The only write is the box ([toggle]), the Skills screens' one check-off, ignored while the box is not
 * drawn.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MasteryListModel(
    private val source: SkillsSource,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's own scope (its `rememberCoroutineScope()`, A14), not the source's: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Bumped after each write: the list then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    /** Sort, Completed, "Relevant now" (saved under [LIST_ID]). */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = LIST_ID,
        store = displayOptions,
        rows = { state.value.rows },
    )

    val state: StateFlow<MasteryListState> =
        combine(reads.flatMapLatest { source.snapshots() }, menu.options, search) { snapshot, options, text ->
            state(source.data, snapshot, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, MasteryListState())

    /** A perk's box: a check-off. Ignored, on a fresh read, while the box is not drawn. Then re-read. */
    suspend fun toggle(id: String) {
        source.write { progress, snapshot ->
            if (rows(source.data, snapshot).firstOrNull { it.id == id }?.isToggleable == true) progress.toggleMastery(id)
        }
        reads.value += 1
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R17). */
        const val LIST_ID: String = "skills.mastery"

        val PLACEHOLDER: String get() = tr("Search mastery perks")

        val SCREEN_TITLE: String get() = tr("Mastery")

        /** The progress plank: "Claimed, 1 of 5". */
        val PROGRESS_TITLE: String get() = tr("Claimed")

        /** " Gives the Iridium Scythe." after the effect. */
        fun givesTool(toolName: String): String = tr("Gives the %@.", toolName)

        /**
         * Whether the Mastery Cave is open: every skill at `SkillRules.masteryRequiredSkillLevel` (10 without the
         * table); never with no skills.
         */
        fun caveOpen(data: SkillsData, snapshot: SkillsSnapshot): Boolean {
            val required = data.rules?.masteryRequiredSkillLevel ?: SkillsProgress.MAX_LEVEL
            return data.skills.isNotEmpty() && data.skills.all { snapshot.level(it.id) >= required }
        }

        /** iOS `reload()`'s rows, in the cave's order. */
        fun rows(data: SkillsData, snapshot: SkillsSnapshot): List<MasteryTrackerRow> {
            val open = caveOpen(data, snapshot)
            return data.masteries.sortedBy { it.inGameOrder }.map { mastery ->
                val done = snapshot.isMastered(mastery.id)
                MasteryTrackerRow(
                    id = mastery.id,
                    title = mastery.name,
                    subtitle = mastery.effect + (mastery.toolName?.let { " " + givesTool(it) } ?: ""),
                    isCompleted = done,
                    inGameOrder = mastery.inGameOrder,
                    relevantNow = open,
                    isToggleable = open || done,
                )
            }
        }

        fun state(
            data: SkillsData,
            snapshot: SkillsSnapshot,
            options: ListDisplayOptions,
            searchText: String,
        ): MasteryListState {
            val rows = rows(data, snapshot)
            val rules = TrackerListRules(options)
            return MasteryListState(
                isLoaded = true,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                sections = rules.sections(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, PROGRESS_TITLE),
                caveOpen = caveOpen(data, snapshot),
                options = options,
                search = searchText,
            )
        }
    }
}
