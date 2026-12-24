package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.caveguide.CaveAreaAction
import com.pickledgames.stardewvalleyguide.caveguide.CaveAreasText
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.ForgeModel
import com.pickledgames.stardewvalleyguide.caveguide.ForgeRow
import com.pickledgames.stardewvalleyguide.caveguide.ForgeState
import com.pickledgames.stardewvalleyguide.caveguide.ForgeTarget
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPillChoice
import com.pickledgames.stardewvalleyguide.ui.design.StardewPillSection
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * ASV-579: the Forge, iOS `ForgeView`, `ForgeRows` and `ForgeRowView` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
 * CaveAreasViews.swift:165-224`, `CaveGuideFeature.swift:174-181` at `034ccf35`) over ASV-577's [ForgeModel], drawing the
 * shared [CaveAreaRow] with no box. Android has no regular-width shell, so iOS's `StardewAdaptiveColumns` (a second column
 * on a wide screen) and `bubbleClearance` (space under the last row for the assistant bubble) are not ported: one column
 * always, and the last row's own bottom space.
 */

/** The Forge screen's test tags (iOS accessibility identifiers, `caveGuide.forge.*`). */
object ForgeTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.forge.list"

    /** An enchantment's row (iOS `caveGuide.forge.<id>`). */
    fun row(id: String): String = "caveGuide.forge.$id"
}

/** The opener the model's constructor takes, set from composition and dropped on dispose (A22). */
private class ForgeOpeners {
    var openItem: ((String) -> Unit)? = null
}

/**
 * The Forge: bar "Forge" with the farm line (a pushed page carries no co-op chrome), then `Patterns/List`: "Search
 * enchantments", "Sort & filter" ("By item" / A-Z), the "Applies to" pills inline in the header, then one row per
 * enchantment (or the shared empty-state row). The model reads nothing per farm, so its rows exist from its first frame;
 * while the tables load only the list's header draws, with the pills in place (LANES rule 6). Not a `ReportableScreen`
 * (LANES rule 7, iOS `AppShellCoordinator.swift:2823`: no Cave Guide screen conforms): no Report button.
 */
@Composable
fun ForgeScreen(deps: ExploreDependencies, modifier: Modifier = Modifier) {
    ForgeScreen(rememberCaveGuideTables(deps), deps, modifier)
}

/** The Forge over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun ForgeScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (ForgeModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ForgeModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            Forge(tables, deps, onModelBuilt, Modifier.weight(1f).fillMaxWidth().testTag(ForgeTags.LIST))
        }
    }
}

/**
 * The list. The search text and the open "Sort & filter" sheet are the screen's saved state (A13); the "Applies to" pill
 * is the model's, saved device-wide under the list's id by its menu (never a write to the tracker), so a rebuilt screen
 * shows it again. The model is this visit's, built on a scope keyed as it is ([rememberKeyedScope], A14, A18): a new
 * table set or display-options store builds a new model on a new scope. Each time the screen comes into view it re-reads
 * its saved choices ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload], iOS `viewWillAppear`).
 * The opener is set in a [DisposableEffect] and cleared, by identity, when the screen leaves (A22). `StardewListScreen`
 * holds the scroll across Back itself (its header, pills included, is one list item, so a restore keeps its place).
 *
 * The list is called once, whatever has loaded, so its saved scroll keeps one place from the header-only first frame to
 * the rows.
 */
@Composable
private fun Forge(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    onModelBuilt: (ForgeModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val model: ForgeModel? = if (tables != null) {
        val modelScope = rememberKeyedScope(tables, deps.listDisplayOptions)
        val openers = remember(tables, deps.listDisplayOptions) { ForgeOpeners() }
        val built = remember(tables, deps.listDisplayOptions) {
            ForgeModel(
                tables = tables,
                displayOptions = deps.listDisplayOptions,
                scope = modelScope,
                initialSearch = search,
                openItem = { itemId -> openers.openItem?.invoke(itemId) },
            ).also(onModelBuilt)
        }
        LaunchedEffect(built, search) { built.search.value = search }
        LifecycleResumeEffect(built) {
            built.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        DisposableEffect(built) {
            val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
            openers.openItem = openItem
            onDispose { if (openers.openItem === openItem) openers.openItem = null }
        }
        built
    } else {
        null
    }
    val state: ForgeState? = if (model != null) model.state.collectAsState().value else null
    val options = if (model != null) model.menu.options.collectAsState().value else null
    val layout = if (model != null && options != null) {
        remember(model, options) { model.menu.layout(PILLS) }
    } else {
        null
    }
    // LANES rule 6: while the tables load, the header alone, its pills already in place (the saved pick on; a press does nothing).
    val pills = layout?.pillSections()
        ?: remember(deps.listDisplayOptions, LocalConfiguration.current) {
            loadingPills(deps.listDisplayOptions.options(ForgeModel.LIST_ID).extras[ForgeModel.APPLIES_TO_EXTRA])
        }
    StardewListScreen(
        placeholder = ForgeModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout?.changedCount ?: 0,
        onOpenSheet = { sheetOpen = true },
        modifier = modifier,
        pills = pills,
        // A pill is a display choice saved under the list's id, never a check-off and never a write to the tracker
        // (LANES rule 17; iOS `CaveGuideWiringTests.swift:98`: "the Forge's pills ... are not" check-offs).
        onSelectPill = { section, choice -> layout?.select(section, choice) },
        emptyState = state?.emptyState,
        onEmptyState = { empty ->
            model?.resolve(empty)
            // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
            if (model != null) search = model.search.value
        },
    ) {
        if (model != null && state != null) forgeRows(state, model::perform)
    }
    if (sheetOpen && model != null) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false }, pills = PILLS)
}

/** The sections the header shows inline: the "Applies to" pills (iOS `pills: [ForgeViewModel.appliesToSectionTitle]`). */
private val PILLS: List<String> = listOf(ForgeModel.APPLIES_TO_SECTION_KEY)

/** The "Applies to" row before the model exists: "All" then every target, the saved one on. Each keeps its click and button role; a press does nothing. */
internal fun loadingPills(savedRaw: String?): List<StardewPillSection> {
    val saved = savedRaw?.let(ForgeTarget::fromRaw)
    val choices = listOf<ForgeTarget?>(null) + ForgeTarget.entries
    return listOf(
        StardewPillSection(
            ForgeModel.APPLIES_TO_SECTION_TITLE,
            choices.map { target ->
                StardewPillChoice(target?.let(CaveAreasText::targetName) ?: ForgeModel.ALL_TITLE, isOn = target == saved)
            },
        ),
    )
}

/** The rows under the header (iOS `ForgeRows`; the empty-state row is the list's own). */
private fun LazyListScope.forgeRows(state: ForgeState, perform: (CaveAreaAction) -> Unit) {
    stardewColumnItems(state.rows, "forge", key = { "caveGuide.forge.row.${it.id}" }) { row, inLastLine ->
        val bottom = if (inLastLine) StardewSpace.m else 0.dp
        Box(Modifier.stardewRowInset().padding(bottom = bottom)) { ForgeRowView(row, perform) }
    }
}

/**
 * One enchantment (iOS `ForgeRowView`): its name, effect and "For: …" line, then a chip per cost that opens the item. One
 * TalkBack stop (R2): its label, an "Open <item>" custom action per chip, and no box, no state and no click (a Forge row
 * is read, never checked).
 */
@Composable
internal fun ForgeRowView(row: ForgeRow, perform: (CaveAreaAction) -> Unit, modifier: Modifier = Modifier) {
    val tag = ForgeTags.row(row.id)
    CaveAreaRow(
        title = row.name,
        lines = listOf(row.effect, row.appliesToText),
        label = row.accessibilityLabel,
        actions = row.actions,
        perform = perform,
        modifier = modifier.testTag(tag),
    ) {
        CaveAreaItemChips(
            items = row.costs.map { CaveAreaItemChip(it.itemId, it.name, it.chipTitle) },
            perform = perform,
            tagFor = { index -> CaveAreaTags.itemChip(tag, index) },
        )
    }
}
