package com.pickledgames.stardewvalleyguide.ui.equipment

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.equipment.CompareWeaponsModel
import com.pickledgames.stardewvalleyguide.equipment.CompareWeaponsSession
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCatalog
import com.pickledgames.stardewvalleyguide.equipment.WeaponKind
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/** Compare weapons' test tags (iOS accessibility identifiers), its inline pills and its saved state. */
object CompareWeaponsTags {
    /** The list under the bar. */
    const val SCREEN: String = "equipment.compare"

    /** The prompt card shown until two weapons are picked (iOS `equipment.compare.prompt`). */
    const val PROMPT: String = "equipment.compare.prompt"

    /** A weapon to pick: `equipment.compare.pick.<id>` (iOS). */
    fun pick(id: String): String = "equipment.compare.pick.$id"

    /** The header's inline pill rows: the Type section (iOS `WeaponComparisonView.pills`). */
    val PILLS: List<String> = listOf(CompareWeaponsModel.TYPE_SECTION_KEY)

    /**
     * The session as saved state (DECISIONS A13): the picks in pick order, the Type as [WeaponKind.raw] (null for
     * every type) and the search text. A raw value no kind has restores as every type.
     */
    internal val sessionSaver: Saver<CompareWeaponsSession, Any> = listSaver(
        save = { listOf(ArrayList(it.picks), it.type?.raw, it.search) },
        restore = { saved ->
            @Suppress("UNCHECKED_CAST")
            CompareWeaponsSession(
                picks = (saved[0] as List<String>).toList(),
                type = (saved[1] as String?)?.let(WeaponKind::fromRaw),
                search = saved[2] as String,
            )
        },
    )
}

/**
 * Compare weapons, `equipment/compare` (ASV-316): iOS `WeaponComparisonView` and `WeaponComparisonContent`
 * (`Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViews.swift:74-140`, the host
 * `EquipmentFeature.swift:212-237` at `034ccf35`) over ASV-314's [CompareWeaponsModel].
 *
 * The bar "Compare weapons" with the farm line; the list header (search "Search weapons", "Sort & filter", the inline
 * Type pills); then the prompt card until two weapons are picked, else the [WeaponComparisonTable]; then the plank
 * "Weapons" over every weapon the Type and the search leave (name, summary, "Comparing" when picked). A tap picks or
 * unpicks in place; a fourth pick drops the oldest. "Sort & filter" opens the sheet with every section, Type included,
 * as iOS `menu.presentSheet` does from this SwiftUI screen (no pill rows registered with the menu).
 *
 * The picks, the Type and the search are this screen's session ([CompareWeaponsSession]): held in `rememberSaveable`
 * ([CompareWeaponsTags.sessionSaver]), so a rotation keeps them and leaving the screen ends them (iOS keeps them as
 * long as the screen). Nothing is written. The catalog comes from the group's source ([rememberEquipmentSource]).
 */
@Composable
fun CompareWeaponsScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val source = rememberEquipmentSource(deps)
    val farmName = rememberShellFarmName()
    var session by rememberSaveable(stateSaver = CompareWeaponsTags.sessionSaver) {
        mutableStateOf(CompareWeaponsSession())
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(CompareWeaponsModel.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (source != null) {
                CompareWeapons(
                    catalog = source.catalog,
                    session = session,
                    onSessionChange = { session = it },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CompareWeapons(
    catalog: EquipmentCatalog,
    session: CompareWeaponsSession,
    onSessionChange: (CompareWeaponsSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(catalog) { CompareWeaponsModel(catalog).also { it.restore(session) } }
    LaunchedEffect(model) { model.state.collect { onSessionChange(it.session) } }
    val state by model.state.collectAsState()
    // Read so a Type change (the model's `menu.refresh()`) redraws the pills from the menu's current sections.
    model.menu.revision.collectAsState().value
    val layout = model.menu.layout(CompareWeaponsTags.PILLS)
    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    StardewListScreen(
        placeholder = CompareWeaponsModel.PLACEHOLDER,
        // The field reads the saved session, which takes each keystroke at once.
        search = session.search,
        onSearchChange = { text ->
            onSessionChange(session.copy(search = text))
            model.setSearch(text)
        },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        pills = layout.pillSections(),
        onSelectPill = { section, choice -> layout.select(section, choice) },
        emptyState = state.emptyState,
        onEmptyState = model::resolve,
        modifier = modifier.testTag(CompareWeaponsTags.SCREEN),
    ) {
        item(key = "compare.top") {
            val top = Modifier.stardewRowInset().padding(bottom = StardewSpace.m)
            if (state.table.isEmpty()) {
                StardewFactCard(listOf(CompareWeaponsModel.PROMPT), top.testTag(CompareWeaponsTags.PROMPT))
            } else {
                WeaponComparisonTable(state.columns, state.table, top)
            }
        }
        if (state.candidates.isNotEmpty()) {
            item(key = "compare.plank") {
                StardewPlank(
                    StardewPlankForm.Plain(CompareWeaponsModel.WEAPONS_PLANK_TITLE),
                    Modifier.stardewRowInset().padding(bottom = StardewSpace.m),
                )
            }
            stardewColumnItems(state.candidates, "compare", key = { "compare.pick.${it.id}" }) { candidate, _ ->
                StardewRow(
                    title = candidate.name,
                    subtitle = candidate.summary,
                    accessory = StardewRowAccessory.InPlace,
                    detail = candidate.detail,
                    onOpen = { model.togglePick(candidate.id) },
                    modifier = Modifier.testTag(CompareWeaponsTags.pick(candidate.id)).stardewRowInset(),
                )
            }
            item(key = "compare.end") { Spacer(Modifier.height(StardewSpace.m)) }
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}
