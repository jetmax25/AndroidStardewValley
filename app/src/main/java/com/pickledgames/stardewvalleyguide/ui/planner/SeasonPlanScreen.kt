package com.pickledgames.stardewvalleyguide.ui.planner

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.planner.CropPlanner
import com.pickledgames.stardewvalleyguide.planner.PlanDraft
import com.pickledgames.stardewvalleyguide.planner.PlanText
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanModel
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanRow
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanState
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewProGate
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The season plan's model, kept in the screen's back-stack entry so the plan survives a tab switch and a rotation
 * (DECISIONS A22). Null until the crop tables are read. It holds no navigator: the model opens the paywall through
 * [onShowPaywall], which is set only while the screen is composed.
 */
internal class SeasonPlanModelHolder(
    build: suspend (SeasonPlanModelHolder, CoroutineScope) -> SeasonPlanModel,
) : ViewModel() {
    var onShowPaywall: (() -> Unit)? = null
    private val built = MutableStateFlow<SeasonPlanModel?>(null)
    val model: StateFlow<SeasonPlanModel?> = built.asStateFlow()

    init {
        viewModelScope.launch { built.value = build(this@SeasonPlanModelHolder, viewModelScope) }
    }
}

/**
 * The Season Plan, `cropPlanner/seasonPlan` on any tab (ASV-616; iOS `SeasonPlanView.swift` at `034ccf35`) over
 * [SeasonPlanModel]: behind [StardewProGate], the season and sell quality menus, "Add planting" (a sheet), one card per
 * line (a tap asks before removing it), the season total and "Commit to farm". The gate reads [FarmDependencies.isPro]
 * directly, so a free player is locked at once and a Pro player never sees the lock while the tables load.
 */
@Composable
fun SeasonPlanScreen(deps: FarmDependencies, modifier: Modifier = Modifier) {
    val environment = LocalShellEnvironment.current
    // Remembered once per screen (A14): a screen fading out after its entry was popped never reads it.
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Season Plan needs a ViewModelStoreOwner" }
    val holder = remember(owner) {
        val store = environment.farmStore
        val guideData = environment.guideData
        val isPro = deps.isPro
        val factory = viewModelFactory {
            initializer {
                SeasonPlanModelHolder { holder, scope ->
                    val planner = CropPlanner.load(guideData)
                    SeasonPlanModel(
                        farm = store.currentFarm(),
                        isPro = isPro,
                        onShowPaywall = { holder.onShowPaywall?.invoke() },
                        planner = planner,
                        commitDrafts = { farmId, drafts ->
                            CropPlanner.commitDrafts(PlantingsStore(store), farmId, drafts)
                        },
                        scope = scope,
                    )
                }
            }
        }
        ViewModelProvider.create(owner, factory)["seasonPlan/model", SeasonPlanModelHolder::class]
    }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(holder) {
        holder.onShowPaywall = { currentDeps.onShowPaywall() }
        onDispose { holder.onShowPaywall = null }
    }
    val isPro by deps.isPro.collectAsState()
    val model by holder.model.collectAsState()
    val farmName = rememberShellFarmName()
    PlannerPage(CropPlannerStrings.SEASON_PLAN, farmName, modifier) {
        StardewProGate(
            isPro = isPro,
            featureName = PlanText.FEATURE_NAME,
            onShowPaywall = { model?.showPaywall() ?: currentDeps.onShowPaywall() },
            modifier = Modifier.padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
        ) {
            model?.let { SeasonPlan(it) }
        }
    }
}

@Composable
private fun SeasonPlan(model: SeasonPlanModel) {
    val configuration = LocalConfiguration.current
    LaunchedEffect(model, configuration) { model.retranslate() }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    val scope = rememberCoroutineScope()
    val actions = SeasonPlanActions(
        setSeason = model::setSeason,
        setQuality = model::setQuality,
        update = model::updateDraft,
        add = model::addDraft,
        remove = model::remove,
        commit = { scope.launchEdit { model.commit() } },
    )
    // Another farm starts over: an open sheet or question belongs to the farm it was opened on.
    key(state.farmId) { SeasonPlanBody(state, model.fertilizers, actions) }
}

/** What the plan's controls call. */
internal class SeasonPlanActions(
    val setSeason: (Season) -> Unit,
    val setQuality: (CropQuality) -> Unit,
    val update: ((PlanDraft) -> PlanDraft) -> Unit,
    val add: () -> Unit,
    val remove: (Int) -> Unit,
    val commit: () -> Unit,
)

/** The plan with its sheet and its question. */
@Composable
internal fun SeasonPlanBody(state: SeasonPlanState, fertilizers: List<GrowthModifierRow>, actions: SeasonPlanActions) {
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<Int?>(null) }
    SeasonPlanContent(state, actions, onAddPlanting = { editorOpen = true }, onAskRemove = { removing = it })
    if (editorOpen) {
        PlantingEditorSheet(
            state = state,
            fertilizers = fertilizers,
            actions = PlantingEditorActions(
                update = actions.update,
                add = {
                    actions.add()
                    editorOpen = false
                },
                cancel = { editorOpen = false },
            ),
        )
    }
    val asked = state.rows.firstOrNull { it.index == removing }
    // A question restored over a plan that lost its line (process death) is dropped, so a later line is not asked about.
    if (asked == null && removing != null) SideEffect { removing = null }
    asked?.let { row ->
        RemovePlantingDialog(
            title = SeasonPlanStrings.removeQuestion(row.title),
            onRemove = {
                removing = null
                actions.remove(row.index)
            },
            onCancel = { removing = null },
        )
    }
}

/** The plan itself, for a player with Pro. */
@Composable
internal fun SeasonPlanContent(
    state: SeasonPlanState,
    actions: SeasonPlanActions,
    onAddPlanting: () -> Unit,
    onAskRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        PlanSettings(state, actions)
        if (state.cropChoices.isEmpty()) {
            StardewCenteredRow(PlanText.NO_CROPS_TEXT, Modifier.stardewRowInset().testTag(SeasonPlanTags.NO_CROPS))
        } else {
            PlanButton(PlanText.ADD_PLANTING_TITLE, onAddPlanting, Modifier.testTag(SeasonPlanTags.ADD_PLANTING))
        }
        if (state.rows.isEmpty()) {
            StardewCenteredRow(PlanText.EMPTY_TEXT, Modifier.stardewRowInset().testTag(SeasonPlanTags.EMPTY))
        } else {
            state.rows.forEach { row -> PlanLine(row, onAskRemove, actions.remove) }
        }
        TotalCard(state)
        state.laterSeasonNote?.let {
            StardewCenteredRow(it, Modifier.stardewRowInset().testTag(SeasonPlanTags.LATER_SEASONS))
        }
        PlanButton(
            PlanText.COMMIT_TITLE,
            actions.commit,
            Modifier.testTag(SeasonPlanTags.COMMIT),
            enabled = state.canCommit,
        )
        state.committedText?.let {
            StardewCenteredRow(it, Modifier.stardewRowInset().testTag(SeasonPlanTags.COMMITTED))
        }
    }
}

@Composable
private fun PlanSettings(state: SeasonPlanState, actions: SeasonPlanActions) {
    val season = SeasonPlanStrings.seasonValue(state.season, state.year)
    PlanMenu(
        title = PlanText.SEASON_TITLE,
        value = season,
        options = Season.entries.map { StardewMenuOption(it.name, PlanText.season(it), it == state.season) },
        onChoose = { name -> Season.entries.firstOrNull { it.name == name }?.let(actions.setSeason) },
        modifier = Modifier.testTag(SeasonPlanTags.SEASON),
    )
    PlanMenu(
        title = PlanText.QUALITY_TITLE,
        value = PlanText.quality(state.quality),
        options = CropQuality.entries.map { StardewMenuOption(it.name, PlanText.quality(it), it == state.quality) },
        onChoose = { name -> CropQuality.entries.firstOrNull { it.name == name }?.let(actions.setQuality) },
        modifier = Modifier.testTag(SeasonPlanTags.QUALITY),
    )
}

/** One line: one TalkBack stop, "title · subtitle"; a tap asks before removing it, the "Remove" action does not. */
@Composable
private fun PlanLine(row: SeasonPlanRow, onAskRemove: (Int) -> Unit, onRemove: (Int) -> Unit) {
    val text = "${row.title} · ${row.subtitle}"
    StardewCard(
        Modifier
            .testTag(SeasonPlanTags.line(row.index))
            .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
            .clickable(interactionSource = null, indication = null, role = Role.Button) { onAskRemove(row.index) }
            .clearAndSetSemantics {
                contentDescription = text
                role = Role.Button
                onClick(label = SeasonPlanStrings.ASKS_TO_REMOVE) { onAskRemove(row.index); true }
                customActions = listOf(CustomAccessibilityAction(PlanText.REMOVE_TITLE) { onRemove(row.index); true })
            },
    ) {
        Text(text, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
    }
}

/** The season total, one stop. */
@Composable
private fun TotalCard(state: SeasonPlanState) {
    val spoken = "${state.totalText}, ${state.totalDetail}"
    StardewCard(Modifier.testTag(SeasonPlanTags.TOTAL).clearAndSetSemantics { contentDescription = spoken }) {
        Text(state.totalText, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
        Text(state.totalDetail, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
    }
}

/** iOS's "Remove {title}?" confirmation, with "Remove" and "Cancel". The scrim and Back cancel. */
@Composable
private fun RemovePlantingDialog(title: String, onRemove: () -> Unit, onCancel: () -> Unit) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.tint, shadow = null)
    val buttons = ButtonDefaults.textButtonColors(contentColor = colors.tint)
    Dialog(onDismissRequest = onCancel) {
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
            modifier = Modifier
                .testTag(SeasonPlanTags.REMOVE_PROMPT)
                .semantics { paneTitle = title }
                .fillMaxWidth()
                .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                .padding(StardewSpace.l),
        ) {
            Text(
                title,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textPrimary),
                modifier = Modifier.semantics { heading() },
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.s, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = onCancel, colors = buttons) { Text(PlanText.CANCEL_TITLE, style = style) }
                TextButton(onClick = onRemove, colors = buttons) { Text(PlanText.REMOVE_TITLE, style = style) }
            }
        }
    }
}

/** The screen's app-written words that [PlanText] does not hold. */
internal object SeasonPlanStrings {
    val ASKS_TO_REMOVE: String get() = tr("ask to remove this planting")

    fun seasonValue(season: Season, year: Int): String =
        trc("FarmPlannerFeature", "%@, Year %@", PlanText.season(season), year)

    fun removeQuestion(title: String): String = tr("Remove %@?", title)
}

/** The screen's tags, as iOS's accessibility identifiers. */
object SeasonPlanTags {
    const val SEASON = "plan.season"
    const val QUALITY = "plan.quality"
    const val NO_CROPS = "plan.noCrops"
    const val ADD_PLANTING = "plan.addPlanting"
    const val EMPTY = "plan.empty"
    const val TOTAL = "plan.total"
    const val LATER_SEASONS = "plan.laterSeasons"
    const val COMMIT = "plan.commit"
    const val COMMITTED = "plan.committed"
    const val CROP = "plan.crop"
    const val COUNT = "plan.count"
    const val DAY = "plan.day"
    const val FERTILIZER = "plan.fertilizer"
    const val REPLANT = "plan.replant"
    const val REPLANT_NOTE = "plan.replantNote"
    const val ADD = "plan.add"
    const val CANCEL = "plan.cancel"
    const val REMOVE_PROMPT = "plan.removePrompt"

    fun line(index: Int): String = "plan.line.$index"
}
