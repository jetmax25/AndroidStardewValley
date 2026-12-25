package com.pickledgames.stardewvalleyguide.ui.machines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.machines.ArtisanText
import com.pickledgames.stardewvalleyguide.machines.ChainCalculatorModel
import com.pickledgames.stardewvalleyguide.machines.ChainCalculatorState
import com.pickledgames.stardewvalleyguide.machines.ChainRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScrollState
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSearchField
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The chain calculator, `machines/calculator?input={itemId}` on any tab (ASV-464): iOS `ChainCalculatorHostingController`
 * / `ChainCalculatorView` / `ChainCalculatorContent` (`Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanFeature.swift`,
 * `ArtisanViews.swift` at `034ccf35`) over ASV-462's [ChainCalculatorModel]. The bar is "Chain calculator" with the
 * farm line from the first frame; under it, iOS's parts in order: the search field "Item to process…"; while the
 * search has text, the "No results" row then the matching items (a tap chooses the input and clears the search); else,
 * with an input, its plank, the Quality menu, the Artisan switch, "Sell raw: <g> each", the no-rows card and a row per
 * machine option (each opens its output's item page on this tab, [FarmDependencies.openItem]); else "Search for an
 * item to see what the machines make from it". [input] is the route's preset item (the harvest calculator's "See all").
 *
 * - The tables are this entry's own ([rememberMachinePageHolder], A18): the route sits outside the Machines group and
 *   is pushed on any tab. The model is this visit's ([rememberCoroutineScope]), so it may hold the tab's `openItem`; a
 *   `ViewModel`-lived model never would.
 * - The search text, the chosen input and the quality are `rememberSaveable` (A13) and handed back when the model is
 *   rebuilt (a rotation, Back from an item page). The saved input starts as the route's [input] and follows every
 *   pick, so a picked input wins over the route's from then on.
 * - Artisan follows the viewed player of the current farm ([ChecklistPlayer] over the shell's co-op service, A20). A
 *   tap flips the **stored** value ([ChainCalculatorModel.flipArtisan]), never the value the switch drew, in an edit a
 *   quick Back cannot cancel ([launchEdit]); the page stays open (A12).
 * - Nothing draws under the search field until the farm's professions are read ([ChainCalculatorState.isLoaded]), so a
 *   preset route never shows the empty prompt first (LANES rule 6).
 *
 * No Report button: iOS's calculator is not a `ReportableScreen` (LANES rule 7). No co-op item (ASV-481).
 */
@Composable
fun ChainCalculatorScreen(deps: FarmDependencies, input: String?, modifier: Modifier = Modifier) {
    val holder = rememberMachinePageHolder(deps)
    val tables by holder.tables.collectAsState()
    val coop = LocalShellEnvironment.current.coop
    var search by rememberSaveable { mutableStateOf("") }
    var savedInput by rememberSaveable { mutableStateOf(input) }
    var savedQuality by rememberSaveable { mutableStateOf(CropQuality.NORMAL) }
    val scope = rememberCoroutineScope()
    val loaded = tables
    // Built once per visit with what the screen saved. The search is set before the model's state is first collected
    // (`stateIn` starts with a dispatch), so the first loaded state already carries it.
    val model = remember(loaded, deps, coop) {
        loaded?.let {
            ChainCalculatorModel(
                tables = it,
                store = deps.farmStore,
                player = ChecklistPlayer(coop),
                scope = scope,
                inputItemId = savedInput,
                quality = savedQuality,
                openItem = deps.openItem,
            ).also { built -> built.search.value = search }
        }
    }
    val state = model?.state?.collectAsState()?.value
    ChainCalculator(
        state = state,
        search = search,
        farmName = rememberShellFarmName(),
        actions = ChainCalculatorActions(
            search = { text ->
                search = text
                model?.search?.value = text
            },
            select = { item ->
                model?.select(item.id)
                savedInput = item.id
                search = ""
            },
            chooseQuality = { quality ->
                model?.quality?.value = quality
                savedQuality = quality
            },
            flipArtisan = { if (model != null) scope.launchEdit { model.flipArtisan() } },
            open = { row -> model?.open(row) },
        ),
        modifier = modifier,
    )
}

/** What the calculator's controls do; each is a plain call the screen wires to its model. */
internal class ChainCalculatorActions(
    val search: (String) -> Unit,
    val select: (ItemRow) -> Unit,
    val chooseQuality: (CropQuality) -> Unit,
    /** A tap on Artisan: flips the stored value, whatever the switch drew. */
    val flipArtisan: () -> Unit,
    val open: (ChainRow) -> Unit,
)

/**
 * The calculator's drawing: the bar, then one scrolling column (iOS `ChainCalculatorContent`). [state] is null while
 * the tables load; until it is loaded only the search field draws. The field shows [search], the screen's own text.
 * The scroll position is saved and settled once the parts under the field arrive ([StardewListScrollState]).
 */
@Composable
internal fun ChainCalculator(
    state: ChainCalculatorState?,
    search: String,
    farmName: String?,
    actions: ChainCalculatorActions,
    modifier: Modifier = Modifier,
) {
    val shown = state?.takeIf { it.isLoaded }
    // The model is rebuilt per visit, so the first frame after Back or a rotation holds the field alone: a plain saved
    // `LazyListState` would clamp to it. The list's helper holds the saved position until the parts under the field
    // arrive (one header item, the field, as `StardewListScreen`).
    val scroll = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
    LaunchedEffect(scroll) { scroll.restoreWhenRowsArrive() }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ChainCalculatorModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            LazyColumn(
                state = scroll.list,
                contentPadding = PaddingValues(bottom = StardewSpace.l).clearOfAskBubble(),
                modifier = Modifier.weight(1f).fillMaxWidth().testTag(ChainCalculatorMetric.SCREEN_TAG)
                    .closesKeyboardOnDrag(scroll.list.interactionSource),
            ) {
                item(key = "artisan.calculator.search") {
                    // The list header's field alone, with its insets (iOS `ArtisanSearchField`: no "Sort & filter").
                    Box(Modifier.padding(start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.xxs, bottom = StardewSpace.s)) {
                        StardewSearchField(
                            value = search,
                            onValueChange = actions.search,
                            placeholder = ChainCalculatorModel.PLACEHOLDER,
                            modifier = Modifier.fillMaxWidth().testTag(ChainCalculatorMetric.SEARCH_TAG),
                        )
                    }
                }
                if (shown == null) return@LazyColumn
                val input = shown.input
                when {
                    shown.showsResults -> {
                        shown.noResultsMessage?.let { message ->
                            item(key = "artisan.calculator.noResults") {
                                StardewCenteredRow(message, Modifier.testTag(ChainCalculatorMetric.NO_RESULTS_TAG).stardewRowInset())
                            }
                        }
                        items(shown.results, key = { ChainCalculatorMetric.resultTag(it.id) }) { item ->
                            StardewRow(
                                title = item.name,
                                sprite = item.spriteKey,
                                showsSprite = true,
                                onOpen = { actions.select(item) },
                                modifier = Modifier.testTag(ChainCalculatorMetric.resultTag(item.id)).stardewRowInset(),
                            )
                        }
                    }
                    input != null -> item(key = "artisan.calculator.input") { Calculator(input, shown, actions) }
                    else -> item(key = "artisan.calculator.empty") {
                        StardewCenteredRow(
                            ChainCalculatorModel.NO_INPUT_TEXT,
                            Modifier.testTag(ChainCalculatorMetric.EMPTY_TAG).stardewRowInset(),
                        )
                    }
                }
            }
        }
    }
}

/** The chosen input's parts, `space.s` apart and the rows' inset in from the sides (iOS `calculator(_:)`). */
@Composable
private fun Calculator(input: ItemRow, state: ChainCalculatorState, actions: ChainCalculatorActions) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = Modifier.stardewRowInset()) {
        StardewPlank(StardewPlankForm.Plain(input.name))
        val quality = ArtisanText.title(state.quality)
        StardewMenuButton(
            title = ChainCalculatorMetric.menuTitle(ChainCalculatorModel.QUALITY_TITLE, quality),
            options = CropQuality.entries.map { StardewMenuOption(it.name, ArtisanText.title(it), isChosen = it == state.quality) },
            // The title says the value, so TalkBack gets no state as well.
            value = null,
            onChoose = { id -> CropQuality.entries.firstOrNull { it.name == id }?.let(actions.chooseQuality) },
            modifier = Modifier.fillMaxWidth().testTag(ChainCalculatorMetric.QUALITY_TAG),
        )
        StardewSwitch(
            ChainCalculatorModel.ARTISAN_TITLE,
            state.artisan,
            // The Boolean is what the switch drew turned over: ignored, the model flips what is stored.
            { _ -> actions.flipArtisan() },
            Modifier.testTag(ChainCalculatorMetric.ARTISAN_TAG),
        )
        state.rawText?.let { StardewFactCard(listOf(it), Modifier.testTag(ChainCalculatorMetric.RAW_TAG)) }
        state.noRowsText?.let { StardewFactCard(listOf(it), Modifier.testTag(ChainCalculatorMetric.NO_ROWS_TAG)) }
        Column {
            state.rows.forEach { row ->
                StardewRow(
                    title = row.title,
                    subtitle = row.detail,
                    onOpen = { actions.open(row) },
                    modifier = Modifier.testTag(ChainCalculatorMetric.rowTag(row)),
                )
            }
        }
    }
}

/** The calculator's tags and its menu's words. */
object ChainCalculatorMetric {
    const val SCREEN_TAG: String = "artisan.calculator"

    /** iOS's accessibility identifier for the field. */
    const val SEARCH_TAG: String = "artisan.calculator.search"
    const val NO_RESULTS_TAG: String = "artisan.calculator.noResults"
    const val EMPTY_TAG: String = "artisan.calculator.empty"
    const val QUALITY_TAG: String = "artisan.calculator.quality"
    const val ARTISAN_TAG: String = "artisan.calculator.artisan"
    const val RAW_TAG: String = "artisan.calculator.raw"
    const val NO_ROWS_TAG: String = "artisan.calculator.noRows"

    /** Every option row's tag prefix. */
    const val ROW_PREFIX: String = "artisan.calculator.row."

    /** Every search result's tag prefix. */
    const val RESULT_PREFIX: String = "artisan.calculator.result."

    /** An option row's tag (`artisan.calculator.row.keg:wine`). */
    fun rowTag(row: ChainRow): String = "$ROW_PREFIX${row.id}"

    /** The search result of item [id] (`artisan.calculator.result.(O)454`). */
    fun resultTag(id: String): String = "$RESULT_PREFIX$id"

    /** "Quality: Normal": a menu button's words, as the harvest calculator's menus. */
    fun menuTitle(title: String, value: String): String = "$title: $value"
}
