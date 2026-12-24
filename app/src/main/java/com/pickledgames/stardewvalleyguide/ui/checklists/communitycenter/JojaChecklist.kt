package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterJoja
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.JojaProjectRow
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.JojaSnapshot
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsLazyColumn
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.rememberLateRowsScrollState
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset

/**
 * The Community Center screen in its Joja state (ASV-213), iOS `CommunityCenterListViewController` while
 * `showsJoja` (`CommunityCenterListViewController.swift:30-40, 69-82, 131-150, 317-356` at `034ccf35`, SVG-207): the
 * same bar, "Community Center" with [farmName] under it (null draws no farm line), over `Patterns/List`'s header with
 * "Search projects" and its own "Sort & filter" ([CommunityCenterJoja.LIST_ID]: Sort and Completed, no pills), no
 * shopping row and no Remixed line; then the "Gold still needed" plank and one row per project: its box, its name,
 * and under it the cost and what it unlocks ([CommunityCenterJoja.details]). The row and its box both check the
 * project off in place ([onToggle]).
 *
 * [snapshot] is null while it loads: the header without the plank or rows. With no row to show, one row says why: "No
 * matches" under a search (it clears the search; [JojaSnapshot.emptyState] is null then, as iOS `repaint` draws
 * `.noMatches` itself), else the Hide completed way out (it shows completed again).
 *
 * The search text and the sheet's state are held in the screen's saved state; leaving this state (the farm back on
 * the Community Center route) drops them, as iOS clears the search when the screen switches lists.
 */
@Composable
internal fun JojaChecklist(
    snapshot: JojaSnapshot?,
    store: ListDisplayOptionsStore,
    farmName: String?,
    onToggle: (JojaProjectRow) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    val menu = remember(store) { CommunityCenterJoja.menu(store) }
    val options by menu.options.collectAsState()
    val layout = remember(menu, options) { menu.layout() }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val listSearch = StardewListSearch(search)
    val rows = remember(snapshot, options, search) { snapshot?.rows(options, listSearch).orEmpty() }
    val emptyState = remember(snapshot, options, search) {
        when {
            snapshot == null || rows.isNotEmpty() -> null
            listSearch.isActive -> ListEmptyState.NoMatches
            else -> snapshot.emptyState(options, listSearch)
        }
    }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                CommunityCenterStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = coop,
            )
            val scroll = rememberLateRowsScrollState(ready = snapshot != null)
            StardewColumnsLazyColumn(scroll, Modifier.weight(1f).fillMaxWidth()) {
                item(key = "stardew.list.header") {
                    StardewListHeader(
                        placeholder = CommunityCenterStrings.JOJA_SEARCH_PLACEHOLDER,
                        search = search,
                        onSearchChange = { search = it },
                        changedCount = layout.changedCount,
                        onOpenSheet = { sheetOpen = true },
                    )
                }
                if (snapshot != null) {
                    stickyHeader(key = "cc.joja.plank") {
                        StardewPlank(snapshot.plank, Modifier.testTag(JojaChecklistMetric.PLANK_TAG))
                    }
                }
                if (emptyState != null) {
                    item(key = "stardew.list.empty") {
                        StardewListEmptyState(emptyState, onClick = {
                            // iOS `selectJoja`: no matches clears the search; all done shows completed again.
                            when (emptyState) {
                                ListEmptyState.NoMatches -> search = ""
                                ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
                            }
                        })
                    }
                } else {
                    stardewColumnItems(rows, "cc.joja", key = { "cc.joja.row.${it.project.id}" }) { row, _ ->
                        StardewRow(
                            title = row.project.name,
                            subtitle = CommunityCenterJoja.details(row.project),
                            isChecked = row.isChecked,
                            accessory = StardewRowAccessory.InPlace,
                            // iOS R2: the row is one stop whose activation checks it, as the box does.
                            onToggle = { onToggle(row.project) },
                            onOpen = { onToggle(row.project) },
                            modifier = Modifier.testTag(JojaChecklistMetric.ROW_TAG).stardewRowInset(),
                        )
                    }
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/** The Joja state's fixed values. */
object JojaChecklistMetric {
    /** Every project row's test tag; its content description is the name, then the details. */
    const val ROW_TAG: String = "cc_joja_row"

    /** The "Gold still needed" plank's test tag. */
    const val PLANK_TAG: String = "cc_joja_plank"
}
