package com.pickledgames.stardewvalleyguide.ui.crops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.HarvestCalculatorInputs
import com.pickledgames.stardewvalleyguide.crops.HarvestCalculatorModel
import com.pickledgames.stardewvalleyguide.crops.HarvestCalculatorState
import com.pickledgames.stardewvalleyguide.crops.HarvestChip
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The harvest calculator (ASV-423), iOS `HarvestCalculatorHostingController` / `HarvestCalculatorScreen` /
 * `HarvestCalculatorView` (`Packages/CropsFeature/Sources/CropsFeature/CropDetailViewController.swift` and
 * `HarvestCalculatorView.swift` at `034ccf35`) over ASV-422's [HarvestCalculatorModel], for the crop whose item is
 * [itemId].
 *
 * - The bar is "Harvest calculator" with the farm line ([rememberShellFarmName]) from the **first frame** (iOS sets the
 *   title before the screen appears); the crop's name, the page's heading, draws once the tables are read. No Report:
 *   only the crop page is a `ReportableScreen` (LANES rule 7).
 * - Then iOS's parts in order: the item chips ("Open Cauliflower", each opening its item page on [tab]); the inputs
 *   ("Harvest calculator" plank; "Planted: Spring 1", the Season menu, "Year N", the Fertilizer menu, the Where menu,
 *   "How many: N"; the Agriculturist switch, and "Paddy near water" for a paddy crop); the harvests card; the "Profit
 *   per day" table with the Artisan and Tiller switches; Best use (its Quality menu, the top three, "See all" pushing
 *   `machines/calculator?input={itemId}` on [tab]); **Add planting**, its confirmation, and the "My plantings" row
 *   (`crops/plantings` on [tab]).
 * - The inputs are the page's: `rememberSaveable` (A13), kept across a player switch; nothing about them is stored.
 * - The page's model is its own (A14 "a page's own model": [rememberCoroutineScope], [HarvestCalculatorSource]), keyed
 *   on the current farm's id and that farm's viewed player (`CoopPlayers.viewedPlayer(farmId)`, LANES rule 3; sprint 6a
 *   README decision 9), and its state is worked out on [Dispatchers.Default], never on the main thread.
 * - Writes go through [launchEdit] and the page stays open (iOS reloads in place, A12). A tap on Artisan or Tiller
 *   flips the stored value ([SkillsProgress.flipToggle], never the value the switch drew) for the player viewed **when
 *   the write runs** (`CoopPlayers.viewedPlayerId`), never the one the page drew.
 */
@Composable
fun HarvestCalculatorScreen(deps: FarmDependencies, tab: ShellTab, itemId: String, modifier: Modifier = Modifier) {
    val coop = LocalShellEnvironment.current.coop
    val farmName = rememberShellFarmName()
    var saved by rememberSaveable(stateSaver = HarvestCalculatorMetric.inputsSaver) {
        mutableStateOf<HarvestCalculatorInputs?>(null)
    }
    val scope = rememberCoroutineScope()
    val source = remember(deps, itemId, coop, tab) {
        HarvestCalculatorSource(
            guideData = deps.guideData,
            store = deps.farmStore,
            coop = coop,
            itemId = itemId,
            parent = scope,
            savedInputs = saved,
            showMachineChains = { input -> deps.push(MachinesRoutes.calculator(tab, input)) },
            openItem = deps.openItem,
        )
    }
    DisposableEffect(source) { onDispose { source.close() } }
    val page by source.page.collectAsState()
    val ready = page as? HarvestCalculatorPage.Ready
    if (ready != null) SideEffect { saved = ready.state.inputs }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(CropsText.HARVEST_CALCULATOR_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (ready != null) {
                val model = ready.model
                HarvestCalculatorPageContent(
                    cropName = model.crop.name,
                    state = ready.state,
                    actions = HarvestCalculatorActions(
                        update = model::update,
                        openChip = model::open,
                        flipProfession = { toggle -> scope.launchEdit { source.flipProfession(model, toggle) } },
                        addPlanting = { scope.launchEdit { model.addPlanting() } },
                        seeAll = if (model.offersSeeAll) model::seeAllMachineChains else null,
                        openPlantings = { deps.push(CropsRoutes.plantings(tab)) },
                    ),
                    canAdd = model.canAdd,
                    fertilizers = model.fertilizers.map { it.id to it.name },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** What the page's controls do; each is a plain call the screen wires to its model. */
internal class HarvestCalculatorActions(
    val update: ((HarvestCalculatorInputs) -> HarvestCalculatorInputs) -> Unit,
    val openChip: (HarvestChip) -> Unit,
    /** A tap on Artisan or Tiller: flips the stored value, whatever the switch drew. */
    val flipProfession: (ProfessionToggle) -> Unit,
    val addPlanting: () -> Unit,
    /** Null hides "See all". */
    val seeAll: (() -> Unit)?,
    val openPlantings: () -> Unit,
)

/** What the page draws: nothing yet, an id `Crops.json` does not hold or no farm (the bar alone), or the calculator. */
internal sealed interface HarvestCalculatorPage {
    data object Loading : HarvestCalculatorPage
    data object Empty : HarvestCalculatorPage
    data class Ready(val model: HarvestCalculatorModel, val state: HarvestCalculatorState) : HarvestCalculatorPage
}

/**
 * The page's own source (A14): reads the crop and FarmCalc's catalog once, builds a [HarvestCalculatorModel] per
 * current farm id and that farm's viewed player (each distinct, LANES rule 3: a day change or a rename rebuilds
 * nothing), carrying the inputs over, and collects [HarvestCalculatorModel.state] on [Dispatchers.Default] (the
 * figures are FarmCalc's work, never the main thread's). It lives in its own child of [parent] (the page's
 * [rememberCoroutineScope]) until [close].
 *
 * The viewed player is read per farm from [CoopPlayers.viewedPlayer] through the one viewed-player helper
 * ([ChecklistPlayer.viewedOn], never the activity's flow), and a write looks it up at write time
 * ([ChecklistPlayer.forWrite]); with no co-op service it is the host.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class HarvestCalculatorSource(
    private val guideData: GuideData,
    private val store: FarmStore,
    private val coop: CoopPlayers?,
    private val itemId: String,
    parent: CoroutineScope,
    savedInputs: HarvestCalculatorInputs?,
    private val showMachineChains: (String) -> Unit,
    private val openItem: (String) -> Unit,
) {
    private val scope = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext[Job]))

    /** The viewed-player helper (ASV-496): reads per farm, writes looked up at write time. Set before [page] starts. */
    private val viewer = ChecklistPlayer(coop)

    /** The inputs the next model starts from: the saved ones, then the last the page showed. */
    @Volatile
    private var latestInputs: HarvestCalculatorInputs? = savedInputs

    val page: StateFlow<HarvestCalculatorPage> = flow {
        val crop = guideData.crops().rows.firstOrNull { it.itemId == itemId }
        if (crop == null) {
            emit(HarvestCalculatorPage.Empty)
            return@flow
        }
        val catalog = FarmCalcCatalog.load(guideData)
        emitAll(
            models(crop, catalog).flatMapLatest { model ->
                model?.state()?.map<HarvestCalculatorState, HarvestCalculatorPage> { HarvestCalculatorPage.Ready(model, it) }
                    ?: flowOf(HarvestCalculatorPage.Empty)
            },
        )
    }
        .onEach { if (it is HarvestCalculatorPage.Ready) latestInputs = it.state.inputs }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, HarvestCalculatorPage.Loading)

    /** One model per (farm id, viewed player); null with no farm. */
    private fun models(crop: CropRow, catalog: FarmCalcCatalog): Flow<HarvestCalculatorModel?> =
        store.currentFarm().distinctUntilChangedBy { it?.id }.flatMapLatest { farm ->
            if (farm == null) {
                flowOf(null)
            } else {
                viewedPlayer(farm.id).map { player ->
                    HarvestCalculatorModel(
                        crop = crop,
                        catalog = catalog,
                        store = store,
                        farmId = farm.id,
                        today = today(farm),
                        playerId = player,
                        showMachineChains = showMachineChains,
                        openItem = openItem,
                        saved = latestInputs,
                    )
                }
            }
        }

    private fun viewedPlayer(farmId: Long): Flow<String> = viewer.viewedOn(farmId)

    /**
     * Artisan or Tiller flipped for the player viewed on [model]'s farm **now** (`CoopPlayers.viewedPlayerId` through
     * [ChecklistPlayer.forWrite], iOS `farmhandID()` at write time), whichever player [model] draws: one path, a
     * [SkillsProgress] built for that player ([HarvestCalculatorModel.flipProfession]), which reads the stored value
     * under that farm's and player's lock and writes its opposite ([SkillsProgress.flipToggle]). An edit.
     */
    suspend fun flipProfession(model: HarvestCalculatorModel, toggle: ProfessionToggle): Boolean =
        model.flipProfession(toggle, player = viewer.forWrite(model.farmId))

    fun close() = scope.cancel()

    private fun today(farm: StoredFarm): FarmDate = FarmDate(
        day = farm.context.day.coerceIn(1, FarmDate.DAYS_PER_SEASON),
        season = farm.context.season,
        year = maxOf(1, farm.context.year),
    )
}

/**
 * The page under the bar, one scrolling column `StardewSpace.m` apart (iOS `HarvestCalculatorScreen`): the crop's name
 * as the page's heading, then iOS `HarvestCalculatorView`'s parts. [fertilizers] are the Fertilizer menu's rows after
 * "No fertilizer" (id, name).
 */
@Composable
internal fun HarvestCalculatorPageContent(
    cropName: String,
    state: HarvestCalculatorState,
    actions: HarvestCalculatorActions,
    canAdd: Boolean,
    fertilizers: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    val inputs = state.inputs
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(HarvestCalculatorMetric.SCREEN_TAG)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.s, bottom = StardewSpace.l),
    ) {
        Text(
            cropName,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle).copy(color = StardewTheme.colors.textPrimary),
            modifier = Modifier.semantics { heading() },
        )
        Chips(state, actions)
        Inputs(inputs, state, actions, fertilizers)
        Harvests(state)
        Profit(state, actions)
        BestUse(state, actions)
        Add(state, actions, canAdd)
    }
}

@Composable
private fun Chips(state: HarvestCalculatorState, actions: HarvestCalculatorActions) {
    if (state.chips.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
        state.chips.forEach { chip ->
            StardewButton(
                chip.actionName,
                onClick = { actions.openChip(chip) },
                modifier = Modifier.testTag(HarvestCalculatorMetric.CHIP_TAG),
            )
        }
    }
}

@Composable
private fun Inputs(
    inputs: HarvestCalculatorInputs,
    state: HarvestCalculatorState,
    actions: HarvestCalculatorActions,
    fertilizers: List<Pair<String, String>>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        StardewPlank(StardewPlankForm.Plain(CropsText.HARVEST_CALCULATOR_TITLE))
        Stepper(
            text = CropsText.planted(inputs.plantSeason, inputs.plantDay),
            name = CropsText.PLANTED_TITLE,
            value = "${CropsText.seasonTitle(inputs.plantSeason)} ${inputs.plantDay}",
            current = inputs.plantDay,
            range = HarvestCalculatorMetric.DAY_RANGE,
            tag = HarvestCalculatorMetric.DAY_TAG,
        ) { up -> actions.update { it.copy(plantDay = stepped(it.plantDay, up, HarvestCalculatorMetric.DAY_RANGE)) } }
        CalculatorMenu(
            title = CropsText.SEASON_TITLE,
            chosen = inputs.plantSeason,
            choices = Season.entries.map { it to CropsText.seasonTitle(it) },
            tag = HarvestCalculatorMetric.SEASON_TAG,
        ) { season -> actions.update { it.copy(plantSeason = season) } }
        Stepper(
            text = CropsText.year(inputs.plantYear),
            name = CropsText.YEAR_TITLE,
            value = inputs.plantYear.toString(),
            current = inputs.plantYear,
            range = HarvestCalculatorMetric.YEAR_RANGE,
            tag = HarvestCalculatorMetric.YEAR_TAG,
        ) { up -> actions.update { it.copy(plantYear = stepped(it.plantYear, up, HarvestCalculatorMetric.YEAR_RANGE)) } }
        CalculatorMenu(
            title = CropsText.FERTILIZER_TITLE,
            chosen = state.fertilizer?.id,
            choices = listOf<Pair<String?, String>>(null to CropsText.NO_FERTILIZER_TITLE) + fertilizers,
            tag = HarvestCalculatorMetric.FERTILIZER_TAG,
        ) { id -> actions.update { it.copy(fertilizerId = id) } }
        CalculatorMenu(
            title = CropsText.WHERE_TITLE,
            chosen = inputs.location,
            choices = FarmLocation.entries.map { it to CropsText.locationTitle(it) },
            tag = HarvestCalculatorMetric.WHERE_TAG,
        ) { location -> actions.update { it.copy(location = location) } }
        Stepper(
            text = CropsText.howMany(inputs.quantity),
            name = CropsText.HOW_MANY_TITLE,
            value = inputs.quantity.toString(),
            current = inputs.quantity,
            range = HarvestCalculatorMetric.QUANTITY_RANGE,
            tag = HarvestCalculatorMetric.QUANTITY_TAG,
        ) { up -> actions.update { it.copy(quantity = stepped(it.quantity, up, HarvestCalculatorMetric.QUANTITY_RANGE)) } }
        StardewSwitch(
            CropsText.AGRICULTURIST_TITLE,
            inputs.agriculturist,
            // Flip what the model holds, not what the switch drew: two taps in one frame end where they began (iOS
            // `Toggle(isOn: $model.agriculturist)` reads the binding at each tap).
            { _ -> actions.update { it.copy(agriculturist = !it.agriculturist) } },
            Modifier.testTag(HarvestCalculatorMetric.AGRICULTURIST_TAG),
        )
        if (state.offersPaddy) {
            StardewSwitch(
                CropsText.PADDY_NEAR_WATER_TITLE,
                inputs.paddyNearWater,
                { _ -> actions.update { it.copy(paddyNearWater = !it.paddyNearWater) } },
                Modifier.testTag(HarvestCalculatorMetric.PADDY_TAG),
            )
        }
    }
}

/** The harvests card, one TalkBack stop (iOS `.accessibilityElement(children: .combine)`). */
@Composable
private fun Harvests(state: HarvestCalculatorState) {
    val lines = listOf(state.harvestSummary, state.lastSafeText) +
        state.harvestTexts.mapIndexed { index, text -> CropsText.harvestLine(index, text) }
    StardewCard(
        Modifier
            .testTag(HarvestCalculatorMetric.HARVESTS_TAG)
            .clearAndSetSemantics { contentDescription = lines.joinToString(", ") },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
            lines.forEachIndexed { index, line ->
                Text(
                    line,
                    style = StardewTheme.textStyle(if (index == 0) StardewTextRole.RowTitle else StardewTextRole.Body)
                        .copy(color = StardewTheme.colors.textPrimary),
                )
            }
        }
    }
}

/** "Profit per day": the table (each quality one stop, its header hidden), then Artisan and Tiller. */
@Composable
private fun Profit(state: HarvestCalculatorState, actions: HarvestCalculatorActions) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        StardewPlank(StardewPlankForm.Plain(CropsText.PROFIT_PER_DAY_TITLE))
        StardewCard {
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
                ProfitLine(
                    listOf(CropsText.QUALITY_TITLE) + CropsText.PROCESSING_TITLES,
                    StardewTextRole.RowTitle,
                    Modifier.semantics { hideFromAccessibility() },
                )
                state.profitRows.forEach { row ->
                    ProfitLine(
                        listOf(row.title) + row.texts,
                        StardewTextRole.Body,
                        Modifier
                            .testTag(HarvestCalculatorMetric.PROFIT_ROW_TAG)
                            .clearAndSetSemantics { contentDescription = CropsText.profitSpoken(row) },
                    )
                }
            }
        }
        StardewSwitch(
            CropsText.ARTISAN_TITLE,
            state.artisan,
            { _ -> actions.flipProfession(ProfessionToggle.ARTISAN) },
            Modifier.testTag(HarvestCalculatorMetric.ARTISAN_TAG),
        )
        StardewSwitch(
            CropsText.TILLER_TITLE,
            state.tiller,
            { _ -> actions.flipProfession(ProfessionToggle.TILLER) },
            Modifier.testTag(HarvestCalculatorMetric.TILLER_TAG),
        )
    }
}

/** One line of the profit table: the quality's column wider, the three figures in equal columns. */
@Composable
private fun ProfitLine(cells: List<String>, role: StardewTextRole, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.m), modifier = modifier.fillMaxWidth()) {
        cells.forEachIndexed { index, cell ->
            Text(
                cell,
                style = StardewTheme.textStyle(role).copy(color = StardewTheme.colors.textPrimary),
                modifier = Modifier.weight(if (index == 0) HarvestCalculatorMetric.QUALITY_WEIGHT else 1f),
            )
        }
    }
}

/** Best use (iOS SVG-228): its Quality menu, the top three, "See all"; not drawn when nothing ranks. */
@Composable
private fun BestUse(state: HarvestCalculatorState, actions: HarvestCalculatorActions) {
    if (state.bestUse.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        StardewPlank(StardewPlankForm.Plain(CropsText.BEST_USE_TITLE))
        CalculatorMenu(
            title = CropsText.QUALITY_TITLE,
            chosen = state.inputs.bestUseQuality,
            choices = CropQuality.entries.map { it to CropsText.qualityTitle(it) },
            tag = HarvestCalculatorMetric.QUALITY_TAG,
        ) { quality -> actions.update { it.copy(bestUseQuality = quality) } }
        StardewCard {
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                state.bestUse.forEachIndexed { index, row ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(HarvestCalculatorMetric.BEST_USE_ROW_TAG)
                            .clearAndSetSemantics { contentDescription = row.spoken },
                    ) {
                        Text(
                            CropsText.bestUseHeading(index, row.title),
                            style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textPrimary),
                        )
                        row.lines.forEach { line ->
                            Text(line, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary))
                        }
                    }
                }
            }
        }
        actions.seeAll?.let { seeAll ->
            StardewRow(CropsText.SEE_ALL_TITLE, onOpen = seeAll, modifier = Modifier.testTag(HarvestCalculatorMetric.SEE_ALL_TAG))
        }
    }
}

/** **Add planting**, the last one's confirmation, and the "My plantings" row. */
@Composable
private fun Add(state: HarvestCalculatorState, actions: HarvestCalculatorActions, canAdd: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        if (canAdd) {
            StardewButton(
                CropsText.ADD_PLANTING_TITLE,
                onClick = actions.addPlanting,
                modifier = Modifier.fillMaxWidth().testTag(HarvestCalculatorMetric.ADD_TAG),
            )
        }
        state.confirmation?.let { confirmation ->
            Text(
                confirmation,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
                modifier = Modifier.testTag(HarvestCalculatorMetric.CONFIRMATION_TAG),
            )
        }
        StardewRow(
            CropsText.MY_PLANTINGS_TITLE,
            onOpen = actions.openPlantings,
            modifier = Modifier.testTag(HarvestCalculatorMetric.PLANTINGS_TAG),
        )
    }
}

/**
 * A stepper of whole numbers in [range] ([StardewStepperCard]): − and + hand [onStep] the direction, and the caller
 * steps the value the model holds inside its atomic update ([stepped]), so two taps inside one frame step twice (iOS
 * `Stepper(value: $model.plantDay)` reads the binding at each tap). [current] (the drawn value) only enables the buttons.
 */
@Composable
private fun Stepper(
    text: String,
    name: String,
    value: String,
    current: Int,
    range: IntRange,
    tag: String,
    onStep: (up: Boolean) -> Unit,
) {
    StardewStepperCard(
        text = text,
        name = name,
        value = value,
        canDecrement = current > range.first,
        canIncrement = current < range.last,
        onStep = onStep,
        modifier = Modifier.testTag(tag),
    )
}

/** [value] one step up or down, kept in [range]: the stepper's step applied to the value the model holds. */
private fun stepped(value: Int, up: Boolean, range: IntRange): Int = (value + if (up) 1 else -1).coerceIn(range)

/**
 * iOS `CropMenuPicker` as Farm Settings draws its menus: a [StardewMenuButton] "Season: Spring" whose drop-down lists
 * [choices] with the [chosen] one checked; picking one calls [onChoose]. One TalkBack stop, a button named by its
 * title.
 */
@Composable
private fun <T> CalculatorMenu(
    title: String,
    chosen: T,
    choices: List<Pair<T, String>>,
    tag: String,
    onChoose: (T) -> Unit,
) {
    val value = choices.firstOrNull { it.first == chosen }?.second.orEmpty()
    StardewMenuButton(
        title = CropsText.menuTitle(title, value),
        options = choices.mapIndexed { index, (choice, choiceTitle) ->
            StardewMenuOption(index.toString(), choiceTitle, isChosen = choice == chosen)
        },
        // The title says the value, so TalkBack gets no state as well.
        value = null,
        onChoose = { id -> id.toIntOrNull()?.let { choices.getOrNull(it) }?.let { onChoose(it.first) } },
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/** The calculator's test tags, bounds and saver. */
object HarvestCalculatorMetric {
    const val SCREEN_TAG: String = "harvest_calculator"
    const val CHIP_TAG: String = "harvest_calculator_chip"
    const val DAY_TAG: String = "harvest_calculator_day"
    const val SEASON_TAG: String = "harvest_calculator_season"
    const val YEAR_TAG: String = "harvest_calculator_year"
    const val FERTILIZER_TAG: String = "harvest_calculator_fertilizer"
    const val WHERE_TAG: String = "harvest_calculator_where"
    const val QUANTITY_TAG: String = "harvest_calculator_quantity"
    const val AGRICULTURIST_TAG: String = "harvest_calculator_agriculturist"
    const val PADDY_TAG: String = "harvest_calculator_paddy"
    const val HARVESTS_TAG: String = "harvest_calculator_harvests"
    const val PROFIT_ROW_TAG: String = "harvest_calculator_profit_row"
    const val ARTISAN_TAG: String = "harvest_calculator_artisan"
    const val TILLER_TAG: String = "harvest_calculator_tiller"
    const val QUALITY_TAG: String = "harvest_calculator_quality"
    const val BEST_USE_ROW_TAG: String = "harvest_calculator_best_use_row"
    const val SEE_ALL_TAG: String = "harvest_calculator_see_all"
    const val ADD_TAG: String = "harvest_calculator_add"
    const val CONFIRMATION_TAG: String = "harvest_calculator_confirmation"
    const val PLANTINGS_TAG: String = "harvest_calculator_plantings"

    /** iOS's steppers: "Year N" 1…99, "How many: N" 1…999 (the day is 1…28). */
    const val MAX_YEAR: Int = 99
    const val MAX_QUANTITY: Int = 999

    /**
     * Each stepper's one range, read by both its buttons' enabling (the drawn value) and its step (the model's value,
     * [stepped]), so the two never disagree.
     */
    val DAY_RANGE: IntRange = 1..FarmDate.DAYS_PER_SEASON
    val YEAR_RANGE: IntRange = 1..MAX_YEAR
    val QUANTITY_RANGE: IntRange = 1..MAX_QUANTITY

    /** The profit table's quality column against one figure column. */
    const val QUALITY_WEIGHT: Float = 1.4f

    /** The inputs in saved state as [HarvestCalculatorInputs.saved]'s plain values (A13). */
    val inputsSaver: Saver<HarvestCalculatorInputs?, Any> = Saver(
        save = { inputs -> inputs?.saved()?.let(::ArrayList) },
        restore = { values -> (values as? List<*>)?.let { HarvestCalculatorInputs.restore(it.toList()) } },
    )
}
