package com.pickledgames.stardewvalleyguide.ui.monsters

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.pickledgames.stardewvalleyguide.monsters.KillGoalAction
import com.pickledgames.stardewvalleyguide.monsters.KillGoalReward
import com.pickledgames.stardewvalleyguide.monsters.KillGoalRow
import com.pickledgames.stardewvalleyguide.monsters.KillGoalsModel
import com.pickledgames.stardewvalleyguide.monsters.KillGoalsState
import com.pickledgames.stardewvalleyguide.monsters.MonstersSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.closedByDeepLink
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCheckbox
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.CoroutineScope
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextField
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewFocusOnOpen
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.MutableState

/** The Kill goals screen's test tags (iOS accessibility identifiers) and fixed values. */
object KillGoalsTags {
    /** A goal card: `monsters.goal.<id>` (iOS `monsters.goal.slimes`). One TalkBack stop. */
    fun goal(id: String): String = "monsters.goal.$id"

    /** A card's "Reward claimed" box, drawn for touch (hidden from TalkBack: the card is the stop). */
    fun claimed(id: String): String = "${goal(id)}.claimed"

    /** A card's step chip: `monsters.goal.<id>.step.-10` … `.step.10`. */
    fun step(id: String, delta: Int): String = "${goal(id)}.step.$delta"

    /** A card's "Set kills" chip. */
    fun setKills(id: String): String = "${goal(id)}.setKills"

    /** A card's reward chip (an item reward only). */
    fun reward(id: String): String = "${goal(id)}.reward"

    /** The Set kills prompt's card. */
    const val PROMPT: String = "monsters.setKills"

    /** The scrim behind the Set kills prompt (a tap does nothing; never a TalkBack stop). */
    const val SCRIM: String = "monsters.setKills.scrim"

    /** How many taps the scrim has taken: no TalkBack service reads it, the tests do. */
    val SCRIM_TAPS = SemanticsPropertyKey<Int>("monsters.setKills.scrim.taps")

    /** The Set kills prompt's number field. */
    const val KILLS_FIELD: String = "monsters.setKills.field"

    /** The drawn step chips: visible text and kills added (iOS `EradicationControls.steps`). */
    val steps: List<Pair<String, Int>> = listOf("−10" to -10, "−1" to -1, "+1" to 1, "+10" to 10)
}

/**
 * The Kill goals list, `monsters/goals` (ASV-303): iOS `EradicationView`, `EradicationRows`, `EradicationRowView` and
 * `EradicationControls` (`Packages/MonstersFeature/Sources/MonstersFeature/MonstersViews.swift:40-202` at
 * `034ccf35`) over ASV-302's [KillGoalsModel]. The bar "Kill goals" with the farm line, `Patterns/List`'s header
 * ("Search monsters", "Sort & filter": Sort and Completed in the sheet, no pills), then one card per goal: the
 * "Reward claimed" box, the name, "Monsters: …", the bar, "120 / 1000 · 880 to go", the chips −10, −1, +1, +10 and
 * "Set kills", and the reward chip (it opens the item) or the reward's words.
 *
 * - Every action stays on the screen (iOS reloads in place); writes run through [launchEdit] (DECISIONS A13), so Back
 *   cannot cancel one. The source is the group's ([rememberMonstersSource], A14): its per-farm lock serializes the
 *   steps, so two quick +1 taps store 2.
 * - The search text and the open Set kills dialog live in the screen's saved state; the sort and show-completed are
 *   saved under `monsters.goals`. The source follows the current farm (keyed on its id, A13).
 * - One TalkBack stop per card (iOS R2): activating it ticks the box; "Mark done" / "Mark not done" and every chip's
 *   action ("Subtract 10" … "Set kills", "Open Slime Charmer Ring") are named custom actions. The drawn box and chips
 *   stay for touch, hidden from TalkBack.
 */
@Composable
fun KillGoalsScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val source = rememberMonstersSource(deps)
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        if (source == null) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) { KillGoalsBar(farmName) }
        } else {
            KillGoalsList(source, deps, farmName)
        }
    }
}

@Composable
private fun KillGoalsBar(farmName: String?) {
    StardewBarTitle(KillGoalsModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
}

/** The bar and the list over the backdrop, and the Set kills prompt over both while it is open. */
@Composable
private fun KillGoalsList(source: MonstersSource, deps: ChecklistsDependencies, farmName: String?) {
    val scope = rememberCoroutineScope()
    var savedSearch by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps) {
        KillGoalsModel(source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = savedSearch
            model.openItem = deps.openItem
        }
    }
    // The empty state's "clear the search" writes the model's field: the saved text follows it.
    LaunchedEffect(model) { model.search.collect { savedSearch = it } }
    val state by model.state.collectAsState()
    val search by model.search.collectAsState()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    // The goal whose Set kills dialog is open, and the field's text.
    var askingGoal by rememberSaveable { mutableStateOf<String?>(null) }
    var killsText by rememberSaveable { mutableStateOf("") }
    val asking = askingGoal?.let { id -> source.goal(id) }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            // While the prompt is open it is the only thing TalkBack reaches (a modal alert on iOS).
            .then(if (asking != null) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        KillGoalsBar(farmName)
        if (state.isLoaded) {
            KillGoalsRows(
                model = model,
                state = state,
                search = search,
                scope = scope,
                deps = deps,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                onSetKills = { row ->
                    killsText = row.kills.toString()
                    askingGoal = row.id
                },
                onOpenSheet = { sheetOpen = true },
            )
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
    if (asking != null) {
        SetKillsPrompt(
            goalName = asking.name,
            text = killsText,
            onTextChange = { killsText = it },
            onSet = {
                val text = killsText
                askingGoal = null
                scope.launchEdit { model.setKills(asking.id, text) }
            },
            onCancel = { askingGoal = null },
        )
    }
}

/** `Patterns/List`'s header, then one card per goal (iOS `EradicationRows`). */
@Composable
private fun KillGoalsRows(
    model: KillGoalsModel,
    state: KillGoalsState,
    search: String,
    scope: CoroutineScope,
    deps: ChecklistsDependencies,
    modifier: Modifier,
    onSetKills: (KillGoalRow) -> Unit,
    onOpenSheet: () -> Unit,
) {
    val options by model.menu.options.collectAsState()
    val layout = remember(model, options) { model.menu.layout() }
    StardewListScreen(
        placeholder = KillGoalsModel.PLACEHOLDER,
        search = search,
        onSearchChange = { model.search.value = it },
        changedCount = layout.changedCount,
        onOpenSheet = onOpenSheet,
        emptyState = state.emptyState,
        onEmptyState = { model.resolve(it) },
        modifier = modifier,
    ) {
        stardewColumnItems(state.rows, "killGoals", key = { KillGoalsTags.goal(it.id) }) { row, _ ->
            KillGoalCard(
                row = row,
                onToggle = { scope.launchEdit { model.toggleClaimed(row.id) } },
                onAction = { action ->
                    when (action) {
                        is KillGoalAction.Add -> scope.launchEdit { model.add(row.id, action.delta) }
                        is KillGoalAction.OpenReward -> deps.openItem(action.itemId)
                        KillGoalAction.SetKills -> onSetKills(row)
                    }
                },
                modifier = Modifier.stardewRowInset(),
            )
        }
    }
}

/**
 * One goal (iOS `EradicationRowView`): the box, then the name in `rowTitle`, the members in `body` secondary, the bar,
 * "kills / target · state", and the chips, on the row glass. One TalkBack stop named by
 * [KillGoalRow.accessibilityLabel], its value [KillGoalRow.stateText], selected when the reward is claimed.
 */
@Composable
private fun KillGoalCard(
    row: KillGoalRow,
    onToggle: () -> Unit,
    onAction: (KillGoalAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    val body = StardewTheme.textStyle(StardewTextRole.Body)
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier
            .padding(vertical = KillGoalsMetric.gap / 2)
            .fillMaxWidth()
            .background(colors.surfaceRow)
            .testTag(KillGoalsTags.goal(row.id))
            .semantics(mergeDescendants = true) {
                contentDescription = row.accessibilityLabel
                stateDescription = row.stateText
                role = Role.Button
                if (row.isClaimed) selected = true
                onClick { onToggle(); true }
                // iOS `accessibilityAdjustableAction`: TalkBack's slider gestures add or subtract one kill, as
                // `StardewStepperCard` (ASV-304, amendment (c)). Kills never go below 0, so at 0 only up steps.
                val place = StardewStepperCard.place(canDecrement = row.kills > 0, canIncrement = true)
                progressBarRangeInfo = ProgressBarRangeInfo(current = place, range = 0f..2f, steps = 1)
                setProgress { target ->
                    when {
                        target > place -> {
                            onAction(KillGoalAction.Add(1))
                            true
                        }
                        target < place && row.kills > 0 -> {
                            onAction(KillGoalAction.Add(-1))
                            true
                        }
                        else -> false
                    }
                }
                val mark = if (row.isClaimed) StardewComponentStrings.MARK_NOT_DONE else StardewComponentStrings.MARK_DONE
                customActions = listOf(CustomAccessibilityAction(mark) { onToggle(); true }) +
                    row.actions.map { (name, action) -> CustomAccessibilityAction(name) { onAction(action); true } }
            }
            .padding(StardewSpace.xs),
    ) {
        StardewCheckbox(
            label = row.name,
            isChecked = row.isClaimed,
            onToggle = onToggle,
            modifier = Modifier.testTag(KillGoalsTags.claimed(row.id)).semantics { hideFromAccessibility() },
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            modifier = Modifier.weight(1f),
        ) {
            Text(row.name, style = StardewTheme.textStyle(StardewTextRole.RowTitle), modifier = Modifier.clearAndSetSemantics {})
            Text(
                row.membersText,
                style = body.copy(color = colors.textSecondary),
                modifier = Modifier.clearAndSetSemantics {},
            )
            KillGoalBar(row.fraction.toFloat())
            Text("${row.progressText} · ${row.stateText}", style = body, modifier = Modifier.clearAndSetSemantics {})
            KillGoalControls(row, onAction)
        }
    }
}

/** A goal's taps, drawn for touch (iOS `EradicationControls`): the steps, "Set kills", then the reward. */
@Composable
private fun KillGoalControls(row: KillGoalRow, onAction: (KillGoalAction) -> Unit) {
    val body = StardewTheme.textStyle(StardewTextRole.Body)
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
            verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        ) {
            KillGoalsTags.steps.forEach { (title, delta) ->
                MonstersChip(title, Modifier.testTag(KillGoalsTags.step(row.id, delta))) {
                    onAction(KillGoalAction.Add(delta))
                }
            }
            MonstersChip(KillGoalsModel.SET_KILLS_TITLE, Modifier.testTag(KillGoalsTags.setKills(row.id))) {
                onAction(KillGoalAction.SetKills)
            }
        }
        when (val reward = row.reward) {
            is KillGoalReward.Item -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(MonstersStrings.REWARD, style = body, modifier = Modifier.clearAndSetSemantics {})
                MonstersChip(row.rewardTitle, Modifier.testTag(KillGoalsTags.reward(row.id))) {
                    onAction(KillGoalAction.OpenReward(reward.itemId))
                }
            }
            is KillGoalReward.Text -> Text(row.rewardText, style = body, modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

/**
 * A chip (iOS `MonstersChip`): the `.stardew` button's look, as wide as its words (wrapping at its line's width), never
 * under 44 dp either way. Hidden from TalkBack: its card names its action. Feature-local (README decisions); ASV-304's
 * monster page reuses it for the drops, whose conditional ones carry a [note] under the title in `body` (iOS
 * `MonstersChip.note`, SVG-494).
 */
@Composable
internal fun MonstersChip(title: String, modifier: Modifier = Modifier, note: String? = null, onClick: () -> Unit) {
    val colors = StardewTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .semantics { hideFromAccessibility() }
            .defaultMinSize(minWidth = KillGoalsMetric.target, minHeight = KillGoalsMetric.target)
            .background(colors.fillButton, RoundedCornerShape(StardewRadius.card))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = KillGoalsMetric.chipPaddingHorizontal, vertical = KillGoalsMetric.chipPaddingVertical),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.hairline)) {
            Text(title, style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textOnFill))
            if (note != null) {
                Text(note, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textOnFill))
            }
        }
    }
}

/** The goal's bar (iOS `ProgressView(value:)` tinted `progressTint`): a 4 dp rounded track, filled to [fraction]. */
@Composable
private fun KillGoalBar(fraction: Float) {
    val colors = StardewTheme.colors
    Canvas(Modifier.fillMaxWidth().height(KillGoalsMetric.barHeight)) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(colors.progressTrack, cornerRadius = radius)
        val filled = size.width * fraction.coerceIn(0f, 1f)
        if (filled > 0f) drawRoundRect(colors.progressFill, size = Size(filled, size.height), cornerRadius = radius)
    }
}

/**
 * "Set kills" (iOS the row's `.alert`): the goal's name, the "Kills" number field prefilled with the kills, **Set**
 * and **Cancel**. Set writes what the field parses ([KillGoalsModel.setKills]); text that is no whole number writes
 * nothing, as iOS's `Int(text)`. Back cancels; a tap on the scrim does nothing, as iOS's alert.
 *
 * A window-level modal (ASV-445, backlog 11.2.1's first half), as iOS's `.alert` is modal over the whole window, tab
 * bar included (`MonstersViews.swift:156-159`): a full-window Compose [Dialog] holding the scrim (an opaque
 * `surfaceOnArt` card at `radius.card` over it, the tint's buttons, as the feedback alert's), so the shell's tab strip
 * under it takes no tap while it is open. Until ASV-445 the scrim was drawn inside the screen, and a tab switch could
 * happen with the prompt open. A plain `Dialog` with the screen's own card, not Material's `AlertDialog` (whose text
 * field never let Robolectric's Compose test go idle, ASV-303). The list under it is cleared from TalkBack while it is
 * open, as iOS's alert is modal.
 */
@Composable
private fun SetKillsPrompt(
    goalName: String,
    text: String,
    onTextChange: (String) -> Unit,
    onSet: () -> Unit,
    onCancel: () -> Unit,
) {
    // Outside the dialog, with the prompt's other state, and before the early return: a re-created activity's saved
    // "already focused" is taken up here, or the next prompt would find it and not focus.
    val focus = rememberStardewFocusOnOpen()
    // A deep link cancels it, as it closes a `StardewAlert` (ASV-687).
    if (closedByDeepLink(onCancel)) return
    // Back handed to the activity (not the dialog's window) cancels too, never the screen under the prompt.
    BackHandler(onBack = onCancel)
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // The prompt draws its own scrim: the window's dim would darken twice.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        SetKillsPromptContent(goalName, text, onTextChange, onSet, onCancel, focus, Modifier.fillMaxSize())
    }
}

/** The prompt's scrim and card, filling the dialog's window. */
@Composable
private fun SetKillsPromptContent(
    goalName: String,
    text: String,
    onTextChange: (String) -> Unit,
    onSet: () -> Unit,
    onCancel: () -> Unit,
    focus: MutableState<Boolean>,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    val body = StardewTheme.textStyle(StardewTextRole.Body)
    val buttonColors = ButtonDefaults.textButtonColors(contentColor = colors.tint)
    val buttonStyle = body.copy(color = colors.tint, shadow = null)
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        // The scrim: it takes a tap and does nothing with it, as iOS's alert keeps until a button is tapped; TalkBack
        // never stops on it, and nothing on it takes the keyboard's focus.
        var taps by remember { mutableIntStateOf(0) }
        Box(
            Modifier
                .matchParentSize()
                .testTag(KillGoalsTags.SCRIM)
                .background(KillGoalsMetric.scrim)
                // ASV-304, amendment (c): no semantics of its own for TalkBack.
                .clearAndSetSemantics { this[KillGoalsTags.SCRIM_TAPS] = taps }
                .pointerInput(Unit) { detectTapGestures { taps++ } },
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
            modifier = Modifier
                // Clear of the keyboard, which is up from the start, and scrolling when little height is left.
                .safeDrawingPadding()
                .padding(StardewSpace.xl)
                .widthIn(max = KillGoalsMetric.promptMaxWidth)
                .fillMaxWidth()
                // Opaque (the card fill is glass): the list under the scrim never shows through the alert.
                .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                // Taps inside the card never reach the scrim.
                .pointerInput(Unit) { detectTapGestures {} }
                .semantics { paneTitle = KillGoalsModel.SET_KILLS_TITLE }
                .testTag(KillGoalsTags.PROMPT)
                .verticalScroll(rememberScrollState())
                .padding(StardewSpace.l),
        ) {
            Text(
                KillGoalsModel.SET_KILLS_TITLE,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textPrimary),
                modifier = Modifier.semantics { heading() },
            )
            Text(goalName, style = body.copy(color = colors.textPrimary))
            // A number keyboard, up as the prompt opens (BACKLOG 11.2.1); "Kills" its placeholder.
            StardewTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = MonstersStrings.KILLS,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                focusOnOpen = focus,
                modifier = Modifier.fillMaxWidth().testTag(KillGoalsTags.KILLS_FIELD),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.s, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = onCancel, colors = buttonColors) { Text(MonstersStrings.CANCEL, style = buttonStyle) }
                TextButton(onClick = onSet, colors = buttonColors) { Text(MonstersStrings.SET, style = buttonStyle) }
            }
        }
    }
}

/** The Kill goals list's metrics. */
internal object KillGoalsMetric {
    /** Between two cards, half above and half below the glass (iOS `StardewRowCell.gap`). */
    val gap = 2.dp

    /** A control's hit target, at least 44 dp (iOS `MonstersMetric.target`). */
    val target = StardewNamedSize.Button.minimumHeight

    /** The `.stardew` button's padding (iOS `StardewButtonStyle`). */
    val chipPaddingHorizontal = 20.dp
    val chipPaddingVertical = 12.dp

    /** iOS's default linear `ProgressView` height. */
    val barHeight = 4.dp

    /** Behind the Set kills prompt (Material's scrim: black at 32%). */
    val scrim = Color.Black.copy(alpha = 0.32f)

    /** The Set kills prompt's widest (an alert's width on a phone, never the whole tablet). */
    val promptMaxWidth = 320.dp
}
