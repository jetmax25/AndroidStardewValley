package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

/*
 * The monster list (ASV-302): iOS `MonsterListRow` and `MonsterListViewModel`
 * (`Packages/MonstersFeature/Sources/MonstersFeature/MonstersViewModels.swift:206-298` at `034ccf35`) over
 * [MonstersSource]. The screen is ASV-304's.
 */

/** One monster under one of its areas. */
data class MonsterListRow(
    val monsterId: String,
    val area: MonsterArea,
    val name: String,
    /** What the monster's locations in this area add ("Floors 31–39"), then "Not reached yet"; null when neither. */
    val subtitle: String?,
    val isNotReached: Boolean,
) {
    /** Unique in the list: a monster shows once per area. */
    val id: String get() = "${area.raw}.$monsterId"
}

/** One area's plank and its monsters. */
data class MonsterListSection(val area: MonsterArea, val title: String, val rows: List<MonsterListRow>) {
    val id: String get() = area.raw
}

/** One snapshot of the monster list: iOS `MonsterListViewModel` after `reload()`. */
data class MonsterListState(
    /** False until the farm's reach has been read once. */
    val isLoaded: Boolean = false,
    val sections: List<MonsterListSection> = emptyList(),
    /** Only ever [ListEmptyState.NoMatches]: a monster has nothing to complete. */
    val emptyState: ListEmptyState? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    /** Every row, top to bottom. */
    val shownRows: List<MonsterListRow> get() = sections.flatMap { it.rows }
}

/**
 * Every monster, one plank per area in [MonsterArea] order, a monster under each area it lives in; searched by name;
 * in-game or A–Z within an area (saved under [LIST_ID]). No Completed section: a monster has nothing to complete
 * (iOS SVG-217). A row opens the monster's page through [openMonster]. Writes nothing.
 */
class MonsterListModel(
    private val source: MonstersSource,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's scope: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]); never saved. */
    val search = MutableStateFlow("")

    /** Sort only; saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu =
        ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions, showsCompletedSection = false)

    /** Where the host pushes the monster's page (`monster/{id}`). */
    var openMonster: ((String) -> Unit)? = null

    val state: StateFlow<MonsterListState> =
        combine(source.snapshots(), menu.options, search) { snapshot, options, text ->
            state(source.monsters, snapshot.reach, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, MonsterListState())

    /** The row's tap. Writes nothing. */
    fun open(monsterId: String) {
        openMonster?.invoke(monsterId)
    }

    /** The no-matches row's way out: clear the search. */
    fun resolve(@Suppress("UNUSED_PARAMETER") empty: ListEmptyState) {
        search.value = ""
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID: String = "monsters.all"

        val PLACEHOLDER: String get() = tr("Search monsters")

        /** The bar title (iOS `screenName`). */
        val SCREEN_NAME: String get() = tr("Monster list")

        /** The list as [reach], [options] and [searchText] leave it: iOS `reload()`. */
        fun state(
            monsters: List<MonsterRow>,
            reach: MonsterReach,
            options: ListDisplayOptions,
            searchText: String,
        ): MonsterListState {
            val query = StardewListSearch(searchText)
            val order = if (options.sort == ListSort.ALPHABETICAL) {
                compareBy<MonsterRow> { it.name }.thenBy { it.inGameOrder }
            } else {
                compareBy<MonsterRow> { it.inGameOrder }.thenBy { it.name }
            }
            val shown = monsters.filter { !query.isActive || query.matches(it.name) }.sortedWith(order)
            val sections = MonsterArea.entries.mapNotNull { area ->
                val rows = shown.mapNotNull { monster ->
                    val here = monster.locations.filter { it.area == area }
                    if (here.isEmpty()) return@mapNotNull null
                    val notReached = reach.isNotReachedYet(monster)
                    val parts = here.mapNotNull(MonsterText::detail).distinct().toMutableList()
                    if (notReached) parts += MonsterText.NOT_REACHED
                    MonsterListRow(
                        monsterId = monster.id,
                        area = area,
                        name = monster.name,
                        subtitle = parts.takeIf { it.isNotEmpty() }?.joinToString(", "),
                        isNotReached = notReached,
                    )
                }
                rows.takeIf { it.isNotEmpty() }?.let { MonsterListSection(area, MonsterText.areaName(area), it) }
            }
            return MonsterListState(
                isLoaded = true,
                sections = sections,
                emptyState = if (sections.isEmpty() && query.isActive) ListEmptyState.NoMatches else null,
                options = options,
                search = searchText,
            )
        }
    }
}
