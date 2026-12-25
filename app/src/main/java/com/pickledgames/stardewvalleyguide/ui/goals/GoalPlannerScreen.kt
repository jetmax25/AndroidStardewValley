package com.pickledgames.stardewvalleyguide.ui.goals

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.goals.GoalCheckOff
import com.pickledgames.stardewvalleyguide.goals.GoalData
import com.pickledgames.stardewvalleyguide.goals.GoalKind
import com.pickledgames.stardewvalleyguide.goals.GoalPlanRow
import com.pickledgames.stardewvalleyguide.goals.GoalPlanSection
import com.pickledgames.stardewvalleyguide.goals.GoalPlannerDependencies
import com.pickledgames.stardewvalleyguide.goals.GoalPlannerModel
import com.pickledgames.stardewvalleyguide.goals.GoalPlannerModelHolder
import com.pickledgames.stardewvalleyguide.goals.GoalPlannerState
import com.pickledgames.stardewvalleyguide.goals.GoalStore
import com.pickledgames.stardewvalleyguide.goals.GoalStrings
import com.pickledgames.stardewvalleyguide.goals.GoalText
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewProGate
import com.pickledgames.stardewvalleyguide.ui.design.StardewPromoButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.today.TodaySprite
import com.pickledgames.stardewvalleyguide.ui.today.rememberTodaySprite
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * What the Goal Planner screen keeps beside its model, in its back-stack entry: the shell's openers, set while the screen
 * is composed and cleared when it leaves (DECISIONS A22).
 */
internal class GoalPlannerScreenHolder : ViewModel() {
    var openItem: ((String) -> Unit)? = null
    var onShowPaywall: (() -> Unit)? = null
}

/**
 * The Goal Planner, `goalPlanner` on any tab (ASV-612; iOS `GoalPlannerView.swift` at `034ccf35`) over
 * [GoalPlannerModel]: the bar "Goal Planner" with the farm line, then, behind [StardewProGate], the "Goal" menu, the
 * shown goal's deadline and its "Plan it" or "Remove goal", and its plan's planks. A row's box is the goal planner's one
 * check-off; a row that is an item opens it. Every edit runs with [launchEdit] (A13). The model does not watch the
 * trackers, so it reloads each time the screen is shown and after each write to them while it is.
 */
@Composable
fun GoalPlannerScreen(deps: FarmDependencies, modifier: Modifier = Modifier) {
    val environment = LocalShellEnvironment.current
    val player = rememberChecklistPlayer()
    // The holders are remembered once per screen (A14): a screen fading out after its entry was popped never reads it.
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Goal Planner needs a ViewModelStoreOwner" }
    val holder = remember(owner) {
        val factory = viewModelFactory { initializer { GoalPlannerScreenHolder() } }
        ViewModelProvider.create(owner, factory)["goalPlanner/screen", GoalPlannerScreenHolder::class]
    }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(holder) {
        holder.openItem = { currentDeps.openItem(it) }
        holder.onShowPaywall = { currentDeps.onShowPaywall() }
        onDispose {
            holder.openItem = null
            holder.onShowPaywall = null
        }
    }
    val model = remember(owner) {
        val factory = viewModelFactory {
            initializer {
                val store = environment.farmStore
                val guideData = environment.guideData
                val checkOff = GoalCheckOff(store, guideData, player)
                GoalPlannerModelHolder { scope ->
                    GoalPlannerModel(
                        GoalPlannerDependencies(
                            farm = store.currentFarm(),
                            player = player.viewed(store),
                            isPro = deps.isPro,
                            onShowPaywall = { holder.onShowPaywall?.invoke() },
                            openItem = { holder.openItem?.invoke(it) },
                            data = { farm -> GoalData(store, guideData, farm, player) },
                            goals = { farmId -> GoalStore(store, farmId) },
                            checkOff = { farm, kind, id -> checkOff(farm, kind, id) },
                        ),
                        scope,
                    )
                }
            }
        }
        ViewModelProvider.create(owner, factory)["goalPlanner/model", GoalPlannerModelHolder::class].model
    }
    LifecycleResumeEffect(model) {
        model.reload()
        onPauseOrDispose { }
    }
    // ASV-671: a detail page beside the plan writes while this screen stays resumed.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(model, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            environment.farmStore.currentFarmChanges().collect { model.reload() }
        }
    }
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()
    val actions = GoalPlannerActions(
        showPaywall = model::showPaywall,
        selectKind = model::selectKind,
        setDraft = model::setDraft,
        start = { scope.launchEdit { model.startGoal() } },
        setDeadline = { season, year -> scope.launchEdit { model.setDeadline(season, year) } },
        remove = { scope.launchEdit { model.removeGoal() } },
        checkOff = { row -> scope.launchEdit { model.checkOff(row) } },
        open = model::open,
    )
    GoalPlannerContent(
        state = state,
        isFirstLoad = state.isLoading && !state.hasLoaded,
        farmName = rememberShellFarmName(),
        sprite = rememberTodaySprite(environment.guideData),
        actions = actions,
        modifier = modifier,
    )
}

/** What the screen's controls call. */
internal class GoalPlannerActions(
    val showPaywall: () -> Unit,
    val selectKind: (GoalKind) -> Unit,
    val setDraft: (Season, Int) -> Unit,
    val start: () -> Unit,
    val setDeadline: (Season, Int) -> Unit,
    val remove: () -> Unit,
    val checkOff: (GoalPlanRow) -> Unit,
    val open: (GoalPlanRow) -> Unit,
)

/** The bar and everything under it. [isFirstLoad] draws the "Loading plan…" row in place of the goal and its plan. */
@Composable
internal fun GoalPlannerContent(
    state: GoalPlannerState,
    isFirstLoad: Boolean,
    farmName: String?,
    sprite: TodaySprite,
    actions: GoalPlannerActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                trc("AppShell", FarmHubRoute.GoalPlanner.title),
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            val body = Modifier.weight(1f).fillMaxWidth()
            StardewProGate(
                isPro = state.isPro,
                featureName = GoalStrings.FEATURE_NAME,
                onShowPaywall = actions.showPaywall,
                modifier = body.verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
            ) {
                GoalPlan(state, isFirstLoad, sprite, actions, body)
            }
        }
    }
}

@Composable
private fun GoalPlan(
    state: GoalPlannerState,
    isFirstLoad: Boolean,
    sprite: TodaySprite,
    actions: GoalPlannerActions,
    modifier: Modifier,
) {
    val plan = state.plan
    val controls = Modifier.padding(horizontal = StardewSpace.m, vertical = StardewSpace.xs)
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = StardewSpace.m).clearOfAskBubble()) {
        item(key = "goal.picker") { GoalMenu(state.selectedKind, actions.selectKind, controls) }
        when {
            isFirstLoad -> item(key = "goal.loading") {
                StardewCenteredRow(GoalStrings.LOADING, Modifier.stardewRowInset().testTag(GoalPlannerTags.LOADING))
            }

            // A failed first load: only the Goal menu, as iOS.
            !state.hasLoaded -> Unit

            plan == null -> {
                item(key = "goal.notPlanned") {
                    StardewCenteredRow(GoalStrings.NOT_PLANNED_YET, Modifier.stardewRowInset())
                }
                if (state.takesDeadline) {
                    item(key = "goal.draft") {
                        DeadlineCard(state.draftSeason, state.draftYear, actions.setDraft, controls)
                    }
                }
                item(key = "goal.start") {
                    GoalButton(GoalStrings.PLAN_IT, actions.start, controls.testTag(GoalPlannerTags.START))
                }
            }

            else -> {
                val deadline = plan.goal.deadline
                if (state.takesDeadline && deadline != null) {
                    item(key = "goal.deadline") {
                        DeadlineCard(deadline.season, deadline.year, actions.setDeadline, controls)
                    }
                } else {
                    item(key = "goal.deadlineText") {
                        StardewCenteredRow(state.deadlineText.orEmpty(), Modifier.stardewRowInset())
                    }
                }
                item(key = "goal.remove") {
                    GoalButton(GoalStrings.REMOVE_GOAL, actions.remove, controls.testTag(GoalPlannerTags.REMOVE))
                }
                if (state.sections.isEmpty()) {
                    item(key = "goal.done") {
                        StardewCenteredRow(
                            GoalStrings.EVERYTHING_DONE,
                            Modifier.stardewRowInset().testTag(GoalPlannerTags.DONE),
                        )
                    }
                }
                state.sections.forEach { section -> section(section, state.selectedKind, sprite, actions) }
            }
        }
    }
}

/** A plank and its rows. */
private fun LazyListScope.section(
    section: GoalPlanSection,
    kind: GoalKind,
    sprite: TodaySprite,
    actions: GoalPlannerActions,
) {
    item(key = "plank|${section.key}") {
        StardewPlank(
            StardewPlankForm.Plain(section.title),
            Modifier.padding(top = StardewSpace.s).testTag(GoalPlannerTags.section(section.key)),
        )
    }
    // A bundle can hold two slots of one item (Construction: Wood, Wood), so a repeated id gets its occurrence too.
    val seen = HashMap<String, Int>()
    section.rows.forEach { row ->
        val occurrence = seen.merge(row.id, 1, Int::plus)
        item(key = "row|${section.key}|$occurrence|${row.id}") {
            GoalRow(row, sprite, actions, Modifier.stardewRowInset().testTag(GoalPlannerTags.row(kind, row.id)))
        }
    }
}

/** One plan row, one TalkBack stop: a box when it can be done now; a tap opens its item when it is one. */
@Composable
private fun GoalRow(row: GoalPlanRow, sprite: TodaySprite, actions: GoalPlannerActions, modifier: Modifier) {
    val itemId = row.itemId
    val open: (() -> Unit)? = if (itemId == null) null else ({ actions.open(row) })
    StardewRow(
        title = row.title,
        modifier = modifier,
        subtitle = row.subtitle,
        sprite = if (itemId == null) null else sprite(itemId, row.title),
        showsSprite = itemId != null,
        isChecked = if (row.isCheckable) false else null,
        accessory = if (open != null) StardewRowAccessory.Opens else StardewRowAccessory.None,
        onToggle = if (row.isCheckable) ({ actions.checkOff(row) }) else null,
        onOpen = open,
    )
}

@Composable
private fun GoalMenu(selected: GoalKind, onSelect: (GoalKind) -> Unit, modifier: Modifier) {
    StardewCard(modifier) {
        StardewMenuButton(
            title = GoalPlannerText.menuTitle(GoalStrings.GOAL, tr(selected.title)),
            options = GoalKind.entries.map { StardewMenuOption(it.raw, tr(it.title), isChosen = it == selected) },
            // The title says the value, so TalkBack gets no state as well.
            value = null,
            onChoose = { raw -> GoalKind.fromRaw(raw)?.let(onSelect) },
            modifier = Modifier.fillMaxWidth().testTag(GoalPlannerTags.PICKER),
        )
    }
}

/** The deadline, day 28 of [season] in [year]: the season menu and the year stepper. */
@Composable
private fun DeadlineCard(season: Season, year: Int, onChange: (Season, Int) -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
        StardewCard {
            StardewMenuButton(
                title = GoalPlannerText.menuTitle(GoalStrings.DEADLINE_SEASON, GoalText.season(season)),
                options = Season.entries.map {
                    StardewMenuOption(it.name, GoalText.season(it), isChosen = it == season)
                },
                value = null,
                onChoose = { name -> Season.entries.firstOrNull { it.name == name }?.let { onChange(it, year) } },
                modifier = Modifier.fillMaxWidth().testTag(GoalPlannerTags.SEASON),
            )
        }
        StardewStepperCard(
            text = GoalPlannerText.menuTitle(GoalStrings.DEADLINE_YEAR, "$year"),
            name = GoalStrings.DEADLINE_YEAR,
            value = "$year",
            canDecrement = year > GoalPlannerModel.YEAR_RANGE.first,
            canIncrement = year < GoalPlannerModel.YEAR_RANGE.last,
            onStep = { up -> onChange(season, if (up) year + 1 else year - 1) },
            modifier = Modifier.testTag(GoalPlannerTags.YEAR),
        )
    }
}

@Composable
private fun GoalButton(title: String, onClick: () -> Unit, modifier: Modifier) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        StardewPromoButton(title, onClick, modifier)
    }
}

/** The screen's app-written words that hold a value. */
internal object GoalPlannerText {
    fun menuTitle(title: String, value: String): String = trc("GoalPlannerFeature", "%@: %@", title, value)
}

/** The screen's tags, as iOS's accessibility identifiers. */
object GoalPlannerTags {
    const val PICKER: String = "goal.picker"
    const val LOADING: String = "goal.loading"
    const val START: String = "goal.start"
    const val REMOVE: String = "goal.remove"
    const val SEASON: String = "goal.deadline.season"
    const val YEAR: String = "goal.deadline.year"
    const val DONE: String = "goal.done"

    /** [key] is the section's English title. */
    fun section(key: String): String = "goal.section.$key"

    fun row(kind: GoalKind, id: String): String = "goal.row.${kind.raw}.$id"
}
