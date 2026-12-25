package com.pickledgames.stardewvalleyguide.ui.monsters

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.monsters.MonsterListModel
import com.pickledgames.stardewvalleyguide.monsters.MonsterListRow
import com.pickledgames.stardewvalleyguide.monsters.MonsterListSection
import com.pickledgames.stardewvalleyguide.monsters.MonstersSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/** The monster list's test tags (iOS accessibility identifiers). */
object MonsterListTags {
    /** A row: `monsters.all.<area>.<monster id>` (iOS `monsters.all.mines.green-slime`). */
    fun row(row: MonsterListRow): String = "monsters.all.${row.id}"

    /** An area's plank: `monsters.all.plank.<area>`. */
    fun plank(section: MonsterListSection): String = "monsters.all.plank.${section.id}"
}

/**
 * The monster list, `monsters/list` (ASV-304): iOS `MonsterListView` and `MonsterListRows` and
 * `MonstersFeatureFactory.makeList` (`Packages/MonstersFeature/Sources/MonstersFeature/MonstersViews.swift:251-297`,
 * `MonstersFeature.swift:103-106` at `034ccf35`) over ASV-302's [MonsterListModel]. The bar "Monster list" with the
 * farm line, `Patterns/List`'s header ("Search monsters", "Sort & filter": Sort only), then one plank per area (The
 * Mines … Elsewhere) over its monsters. A row's subtitle says where in the area it lives and, when every place it lives
 * is out of the farm's reach, "Not reached yet" (iOS puts both in the subtitle; no separate badge). A row pushes the
 * monster's page (`monster/{id}`) on the Checklists tab, the only tab this list is on.
 *
 * Writes nothing. The source is the group's ([rememberMonstersSource], A14); the model is this visit's, so each
 * appearance reads the saved sort again (iOS `viewWillAppear`). The search text lives in the screen's saved state, so
 * Back from a monster's page keeps it.
 */
@Composable
fun MonsterListScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val source = rememberMonstersSource(deps)
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(MonsterListModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (source != null) MonsterList(source, deps, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun MonsterList(source: MonstersSource, deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var savedSearch by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps) {
        MonsterListModel(source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = savedSearch
            model.openMonster = { id -> deps.push(MonstersRoutes.monster(ShellTab.Checklists, id)) }
        }
    }
    // The empty state's "clear the search" writes the model's field: the saved text follows it.
    LaunchedEffect(model) { model.search.collect { savedSearch = it } }
    val state by model.state.collectAsState()
    val search by model.search.collectAsState()
    val options by model.menu.options.collectAsState()
    val layout = remember(model, options) { model.menu.layout() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    if (state.isLoaded) {
        StardewListScreen(
            placeholder = MonsterListModel.PLACEHOLDER,
            search = search,
            onSearchChange = { model.search.value = it },
            changedCount = layout.changedCount,
            onOpenSheet = { sheetOpen = true },
            emptyState = state.emptyState,
            onEmptyState = { model.resolve(it) },
            modifier = modifier,
        ) {
            state.sections.forEachIndexed { index, section ->
                item(key = MonsterListTags.plank(section)) {
                    // A gap between sections, none above the first (iOS `StardewSpace.m`, BACKLOG 11.2.4).
                    StardewPlank(
                        StardewPlankForm.Plain(section.title),
                        Modifier.padding(top = if (index > 0) StardewSpace.m else 0.dp).testTag(MonsterListTags.plank(section)),
                    )
                }
                stardewColumnItems(section.rows, "monsters.${MonsterListTags.plank(section)}", key = { MonsterListTags.row(it) }) { row, _ ->
                    StardewRow(
                        title = row.name,
                        subtitle = row.subtitle,
                        onOpen = { model.open(row.monsterId) },
                        modifier = Modifier.stardewRowInset().testTag(MonsterListTags.row(row)),
                    )
                }
            }
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}
