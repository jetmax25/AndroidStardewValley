package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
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

// ASV-577: iOS `SecretAreaRow` and `SecretAreasViewModel` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
// CaveAreasViewModels.swift:446-563` at `034ccf35`), English word for word.

/**
 * One cave area: its "opened" box (the row's one screen-reader stop), how it opens, and the items it needs as chips
 * (iOS `SecretAreaRow`).
 */
data class SecretAreaRow(
    val id: String,
    val name: String,
    val unlockText: String,
    val isOpened: Boolean,
    val unlockItems: List<Item>,
) {
    data class Item(val itemId: String, val name: String)

    /** "Done" or "Not done", as every checklist row says. */
    val stateText: String get() = if (isOpened) trc("CaveGuideFeature", "Done") else tr("Not done")

    /** What a screen reader reads for the whole row: the name, how it opens, the items it needs. */
    val accessibilityLabel: String
        get() = (
            listOf(name, unlockText) +
                if (unlockItems.isEmpty()) emptyList() else listOf(tr("Needs: %@", unlockItems.joinToString(", ") { it.name }))
            ).joinToString(", ")

    /** One "Open <item>" per unlock-item chip. */
    val actions: List<CaveAreaAction>
        get() = unlockItems.map { CaveAreaAction(tr("Open %@", it.name), CaveAreaAction.Target.Item(it.itemId)) }
}

/** One snapshot of the secret-areas screen: iOS `SecretAreasViewModel`'s published values after `reload()`. */
data class SecretAreasState(
    /** False until the farm's flags have been read once (the screen draws its header alone). */
    val isLoaded: Boolean = false,
    val rows: List<SecretAreaRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    val search: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
) {
    /** The names shown, top to bottom. */
    val shownNames: List<String> get() = rows.map { it.name }
}

/**
 * The caves beyond the Mines and how each opens, checkable per farm (iOS `SecretAreasViewModel`).
 *
 * [state] is one flow over the farm's opened areas ([CaveSecretAreasChecklist.completedIds]), the saved display
 * options and the search: a box or a menu choice re-emits it. The model is keyed on the farm id (DECISIONS A13): a
 * farm switch is a new model. `caveAreas` is shared, so the flags are the host's; each write asks [player] at write
 * time ([ChecklistPlayer.forWrite], A20). Writes are `suspend` (the screen runs them through `launchEdit`) and land
 * through the store's flow.
 *
 * Saved under [LIST_ID], the standard menu: the sort maps to A-Z when `sort == alphabetical`, hide-completed hides
 * opened areas, no extras. The search matches the area's name and its unlock text.
 */
class SecretAreasModel(
    tables: CaveGuideTables,
    store: FarmStore,
    /** The farm whose areas this screen shows. */
    val farmId: Long,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
) {
    private val itemOpener = openItem
    private val items = tables.items

    private val checklist = CaveSecretAreasChecklist(
        areas = tables.caveAreas.caveSecretAreas,
        store = store,
        farmId = farmId,
        player = player,
    )

    /** The search field's text (iOS `search`); a change re-emits [state]. */
    val search = MutableStateFlow("")

    /** The "Sort & filter" menu: in-game order and A-Z, "Show completed" / "Hide completed". */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions)

    val state: StateFlow<SecretAreasState> = combine(checklist.completedIds(), menu.options, search) { opened, options, text ->
        state(opened, options, text)
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, SecretAreasState())

    /** iOS `reload()`: every published value from one read. */
    private fun state(opened: Set<String>, options: ListDisplayOptions, text: String): SecretAreasState {
        val query = StardewListSearch(text)
        val alphabetical = options.sort == ListSort.ALPHABETICAL

        fun shown(showCompleted: Boolean): List<SecretAreaRow> =
            checklist.rows(opened, showCompleted, alphabetical)
                .filter { query.matches(it.area.name) || query.matches(it.area.unlockText) }
                .map { row ->
                    SecretAreaRow(
                        id = row.id,
                        name = row.area.name,
                        unlockText = row.area.unlockText,
                        isOpened = row.isCompleted,
                        unlockItems = row.area.unlockItemIds.map { SecretAreaRow.Item(it, name(it)) },
                    )
                }

        val rows = shown(options.showCompleted)
        return SecretAreasState(
            isLoaded = true,
            rows = rows,
            emptyState = if (rows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            },
            search = text,
            options = options,
        )
    }

    /** The item's graph name, else its raw id: no invented name (iOS `dependencies.name(of:)`). */
    private fun name(of: String): String = items.item(of)?.name ?: of

    /**
     * The row's box. A check-off (iOS counts it through its host's check-off wrapper): flips area
     * [id]'s flag, read and written in one transaction ([CaveSecretAreasChecklist.toggle]). An id the table lacks does
     * nothing.
     */
    suspend fun toggle(id: String) {
        val area = checklist.areas.firstOrNull { it.id == id } ?: return
        checklist.toggle(area)
    }

    /** An unlock-item chip, or its custom action: only an item target opens anything. */
    fun perform(action: CaveAreaAction) {
        val target = action.target
        if (target is CaveAreaAction.Target.Item) itemOpener(target.itemId)
    }

    /** The empty-state row's way out: show completed, or clear the search. A display-choice change, never a write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID = "caveGuide.secretAreas"
        val PLACEHOLDER: String get() = tr("Search areas")
        val SCREEN_NAME: String get() = tr("Secret areas")
    }
}
