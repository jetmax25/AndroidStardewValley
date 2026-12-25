package com.pickledgames.stardewvalleyguide.ui.farm

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsChange
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsModel
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsRow
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsState
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.askBubblePadding

/**
 * Farm Settings (ASV-403), iOS `FarmSettingsView` (`Packages/FarmCreationFeature/Sources/FarmCreationFeature/
 * FarmSettingsView.swift` at `034ccf35`), the Farm hub's "Farm Settings" row, on any tab: the bar "Farm Settings" over
 * the current farm's name (iOS `makeFarmSettingsScreen`), then three planks:
 *
 * - "Date": the "Day N" stepper (1…28), the "Season" menu, the "Year N" stepper (1…99,999);
 * - "Farm": the "Farm Type" and "Route" menus ("Community Center" / "Joja"), the "Remixed Bundles" and "Ginger Island
 *   Unlocked" switches, and the "Players N" stepper (1…8) while the farm has at most one player;
 * - "Content Packs": one switch per installed pack, on this farm only; absent when no pack is installed (fixture packs
 *   are hidden outside tests, ASV-408);
 * - "Co-op" (ASV-406, iOS SVG-542): the farm's players, host first, each captioned "Host" (none for an unnamed host)
 *   or "Farmhand"; the duplicate-name warning row; "Add Player", off at the game's 8. On every farm, as the app always
 *   passes a roster (`AppShellCoordinator.swift:2031`).
 *
 * Each control saves at once through [FarmSettingsModel] (a step is applied to the context read fresh in the write).
 * The route takes effect on the Community Center screen, which reads it. While the farm loads only the bar draws.
 * The page holds its own model in its back-stack entry (A18: an every-tab page, no screen group). On appear (and on
 * a farm switch) the model applies iOS `reload()`'s player-count rule.
 */
@Composable
fun FarmSettingsScreen(deps: FarmDependencies, modifier: Modifier = Modifier) {
    val model = rememberFarmSettingsModel(deps)
    val state by model.state.collectAsState()
    val rosterError by model.rosterError.collectAsState()
    val farmId = state?.farmId
    LaunchedEffect(model, farmId) { if (farmId != null) model.reload() }
    FarmSettingsContent(
        state = state,
        onChange = { change -> model.set(change) },
        onPack = { id, on -> model.setPack(id, on) },
        modifier = modifier,
        coop = CoopActions(
            onAdd = { name -> model.addPlayer(name) },
            onRename = { id, name -> model.renamePlayer(id, name) },
            onRemove = { id -> model.removePlayer(id) },
            error = rosterError,
            onDismissError = model::dismissRosterError,
        ),
    )
}

/** What the Co-op plank's dialogs do: the model's roster writes and its error alert (no-ops for the goldens). */
internal class CoopActions(
    val onAdd: (name: String) -> Unit = {},
    val onRename: (id: String, name: String) -> Unit = { _, _ -> },
    val onRemove: (id: String) -> Unit = {},
    val error: String? = null,
    val onDismissError: () -> Unit = {},
)

/**
 * Farm Settings' drawing over [state] (null while it loads: the bar alone). Split from [FarmSettingsScreen] so the
 * goldens draw it without a database. The planks are one lazy list; the Co-op plank ([coopSection], ASV-406) goes after
 * [packsSection], as iOS adds it after the packs ("so the pack section keeps its place").
 *
 * The Co-op dialogs (iOS's alerts and confirmation dialog, as [CoopPrompt]s) are drawn here, their state saveable:
 * "Add Player" (a "Name" field, "Add" / "Cancel", the save-import message); a row's dialog titled with the player's
 * name ("Rename", "Remove <name>" except for the host, "Cancel", iOS's message); "Rename" (the "Name" field,
 * "Save" / "Cancel"); and "Couldn't change the players" with the model's message and "OK". Remove asks nothing beyond
 * the row's dialog, as iOS.
 */
@Composable
internal fun FarmSettingsContent(
    state: FarmSettingsState?,
    onChange: (FarmSettingsChange) -> Unit,
    onPack: (id: String, on: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopActions = CoopActions(),
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var draftName by rememberSaveable { mutableStateOf("") }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxSize().stardewBackground().windowInsetsPadding(WindowInsets.statusBars)) {
        StardewBarTitle(FarmSettingsStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = state?.farmName)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().testTag(FarmSettingsMetric.LIST_TAG),
            contentPadding = askBubblePadding(),
        ) {
            if (state != null) {
                dateSection(state.context, onChange)
                farmSection(state, onChange)
                packsSection(state, onPack)
                coopSection(
                    state,
                    onChoose = { player -> chosenId = player.id },
                    onAdd = {
                        draftName = ""
                        adding = true
                    },
                )
            }
        }
    }
    val players = state?.players.orEmpty()
    if (adding) {
        CoopPrompt(
            title = FarmSettingsStrings.ADD_PLAYER,
            message = FarmSettingsStrings.ADD_PLAYER_MESSAGE,
            field = draftName to { text: String -> draftName = text },
            buttons = listOf(
                PromptButton(FarmSettingsStrings.CANCEL) { adding = false },
                PromptButton(FarmSettingsStrings.ADD) {
                    adding = false
                    coop.onAdd(draftName)
                },
            ),
            onCancel = { adding = false },
        )
    }
    players.firstOrNull { it.id == chosenId }?.let { player ->
        CoopPrompt(
            title = player.displayName,
            message = if (player.isHost) FarmSettingsStrings.HOST_MESSAGE else FarmSettingsStrings.REMOVE_MESSAGE,
            buttons = listOfNotNull(
                PromptButton(FarmSettingsStrings.RENAME) {
                    chosenId = null
                    draftName = player.name
                    renamingId = player.id
                },
                if (player.isHost) null else PromptButton(FarmSettingsStrings.remove(player.displayName)) {
                    chosenId = null
                    coop.onRemove(player.id)
                },
                PromptButton(FarmSettingsStrings.CANCEL) { chosenId = null },
            ),
            stacked = true,
            dismissOnScrim = true,
            onCancel = { chosenId = null },
        )
    }
    players.firstOrNull { it.id == renamingId }?.let { player ->
        CoopPrompt(
            title = FarmSettingsStrings.RENAME,
            field = draftName to { text: String -> draftName = text },
            buttons = listOf(
                PromptButton(FarmSettingsStrings.CANCEL) { renamingId = null },
                PromptButton(FarmSettingsStrings.SAVE) {
                    renamingId = null
                    coop.onRename(player.id, draftName)
                },
            ),
            onCancel = { renamingId = null },
        )
    }
    coop.error?.let { error ->
        CoopPrompt(
            title = FarmSettingsStrings.ROSTER_ERROR_TITLE,
            message = error,
            buttons = listOf(PromptButton(FarmSettingsStrings.OK, coop.onDismissError)),
            onCancel = coop.onDismissError,
        )
    }
}

private fun LazyListScope.dateSection(context: FarmContext, onChange: (FarmSettingsChange) -> Unit) {
    item(key = "date.plank") { StardewPlank(StardewPlankForm.Plain(FarmSettingsStrings.DATE)) }
    item(key = "date.day") {
        SettingsStepper(
            text = FarmSettingsStrings.day(context.day),
            name = FarmSettingsStrings.DAY,
            value = context.day,
            range = FarmSettingsModel.DAY_RANGE,
            tag = FarmSettingsMetric.DAY_TAG,
        ) { up -> onChange(FarmSettingsChange.DayStep(up)) }
    }
    item(key = "date.season") {
        SettingsMenuRow(
            title = FarmSettingsStrings.SEASON,
            chosen = context.season,
            choices = Season.entries.map { it to it.displayName }, // English, as iOS (`FarmSettingsView.swift:56`)
            tag = FarmSettingsMetric.SEASON_TAG,
        ) { season -> onChange(FarmSettingsChange.SeasonChange(season)) }
    }
    item(key = "date.year") {
        SettingsStepper(
            text = FarmSettingsStrings.year(context.year),
            name = FarmSettingsStrings.YEAR,
            value = context.year,
            range = FarmSettingsModel.YEAR_RANGE,
            tag = FarmSettingsMetric.YEAR_TAG,
        ) { up -> onChange(FarmSettingsChange.YearStep(up)) }
    }
}

private fun LazyListScope.farmSection(state: FarmSettingsState, onChange: (FarmSettingsChange) -> Unit) {
    val context = state.context
    item(key = "farm.plank") { StardewPlank(StardewPlankForm.Plain(FarmSettingsStrings.FARM)) }
    items(state.farmRows, key = { "farm.${it.name}" }) { row ->
        when (row) {
            FarmSettingsRow.FARM_TYPE -> SettingsMenuRow(
                title = FarmSettingsStrings.FARM_TYPE,
                chosen = context.farmType,
                choices = FarmType.entries.map { it to it.displayName }, // Game names, English as iOS (`Farm.swift:28-38`)
                tag = FarmSettingsMetric.FARM_TYPE_TAG,
            ) { type -> onChange(FarmSettingsChange.FarmTypeChange(type)) }
            FarmSettingsRow.ROUTE -> SettingsMenuRow(
                title = FarmSettingsStrings.ROUTE,
                chosen = context.route,
                choices = FarmRoute.entries.map { it to FarmSettingsStrings.route(it) },
                tag = FarmSettingsMetric.ROUTE_TAG,
            ) { route -> onChange(FarmSettingsChange.RouteChange(route)) }
            FarmSettingsRow.REMIXED_BUNDLES -> SettingsSwitch(
                FarmSettingsStrings.REMIXED_BUNDLES,
                context.remixedBundles,
                FarmSettingsMetric.REMIXED_TAG,
            ) { on -> onChange(FarmSettingsChange.RemixedBundles(on)) }
            FarmSettingsRow.GINGER_ISLAND_UNLOCKED -> SettingsSwitch(
                FarmSettingsStrings.GINGER_ISLAND_UNLOCKED,
                context.gingerIslandUnlocked,
                FarmSettingsMetric.ISLAND_TAG,
            ) { on -> onChange(FarmSettingsChange.GingerIslandUnlocked(on)) }
            FarmSettingsRow.PLAYER_COUNT -> SettingsStepper(
                text = FarmSettingsStrings.players(context.playerCount),
                name = FarmSettingsStrings.PLAYERS,
                value = context.playerCount,
                range = FarmSettingsModel.PLAYER_COUNT_RANGE,
                tag = FarmSettingsMetric.PLAYERS_TAG,
            ) { up -> onChange(FarmSettingsChange.PlayerCountStep(up)) }
        }
    }
}

/** iOS SVG-543: one switch per installed pack, on this farm only. No packs, no plank. */
private fun LazyListScope.packsSection(state: FarmSettingsState, onPack: (id: String, on: Boolean) -> Unit) {
    if (state.packs.isEmpty()) return
    item(key = "packs.plank") { StardewPlank(StardewPlankForm.Plain(FarmSettingsStrings.CONTENT_PACKS)) }
    items(state.packs, key = { "pack.${it.id}" }) { pack ->
        SettingsSwitch(pack.name, state.isPackOn(pack.id), FarmSettingsMetric.packTag(pack.id)) { on -> onPack(pack.id, on) }
    }
}

/** A stepper row: [StardewStepperCard], − dimmed at the range's bottom and + at its top. */
@Composable
private fun SettingsStepper(
    text: String,
    name: String,
    value: Int,
    range: IntRange,
    tag: String,
    onStep: (up: Boolean) -> Unit,
) {
    StardewStepperCard(
        text = text,
        name = name,
        value = value.toString(),
        canDecrement = value > range.first,
        canIncrement = value < range.last,
        onStep = onStep,
        modifier = Modifier.stardewRowInset().padding(vertical = StardewRowMetric.gap / 2).testTag(tag),
    )
}

/** A switch row: [StardewSwitch] (iOS `Toggle` with `stardewToggleTint`). */
@Composable
private fun SettingsSwitch(title: String, checked: Boolean, tag: String, onCheckedChange: (Boolean) -> Unit) {
    StardewSwitch(title, checked, onCheckedChange, Modifier.stardewRowInset().testTag(tag))
}

/**
 * A row that opens a menu (iOS `FarmSettingsMenuRow`): the design system's [StardewMenuButton], full width, titled
 * "<title>: <chosen>" (as the farm editor's farm-type choice, `FarmEditorScreen`), whose drop-down lists [choices]
 * with the [chosen] one checked (iOS's menu `Picker` marks the selection); picking one calls [onChoose]. One TalkBack
 * stop, a button named by its title, which says the chosen choice.
 */
@Composable
private fun <T> SettingsMenuRow(
    title: String,
    chosen: T,
    choices: List<Pair<T, String>>,
    tag: String,
    onChoose: (T) -> Unit,
) {
    val value = choices.firstOrNull { it.first == chosen }?.second.orEmpty()
    StardewMenuButton(
        title = FarmSettingsStrings.menuTitle(title, value),
        options = choices.mapIndexed { index, (choice, choiceTitle) ->
            StardewMenuOption(index.toString(), choiceTitle, isChosen = choice == chosen)
        },
        // The title says the value, so TalkBack gets no state as well.
        value = null,
        onChoose = { id -> id.toIntOrNull()?.let { choices.getOrNull(it) }?.let { onChoose(it.first) } },
        modifier = Modifier
            .stardewRowInset()
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .testTag(tag),
    )
}

/**
 * iOS SVG-542's Co-op section: a row per player (host first), the duplicate-name warning when there is one, and "Add
 * Player" (off at the game's limit). Absent when the state has no roster (no co-op service).
 */
private fun LazyListScope.coopSection(state: FarmSettingsState, onChoose: (PlayerRecord) -> Unit, onAdd: () -> Unit) {
    if (!state.showsCoop) return
    item(key = "coop.plank") { StardewPlank(StardewPlankForm.Plain(FarmSettingsStrings.CO_OP)) }
    itemsIndexed(state.players, key = { _, player -> "coop.player.${player.id}" }) { index, player ->
        CoopPlayerRow(player, FarmSettingsMetric.coopPlayerTag(index)) { onChoose(player) }
    }
    state.duplicateWarning?.let { warning ->
        item(key = "coop.warning") {
            StardewCard(
                Modifier
                    .stardewRowInset()
                    .padding(vertical = StardewRowMetric.gap / 2)
                    .testTag(FarmSettingsMetric.COOP_WARNING_TAG),
            ) {
                Text(warning, style = StardewTheme.textStyle(StardewTextRole.Body))
            }
        }
    }
    item(key = "coop.add") { AddPlayerRow(state.canAddPlayer, onAdd) }
}

/**
 * A player's row: the display name at the leading edge, the role caption ("Host" / "Farmhand", none for an unnamed
 * host) at the trailing edge. One TalkBack stop, a button read as iOS's `spoken` ("Ben, farmhand"), its action
 * "Rename or remove this player".
 */
@Composable
private fun CoopPlayerRow(player: PlayerRecord, tag: String, onTap: () -> Unit) {
    val role = FarmSettingsStrings.role(player)
    StardewCard(
        Modifier
            .stardewRowInset()
            .padding(vertical = StardewRowMetric.gap / 2)
            .testTag(tag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onTap,
            )
            .clearAndSetSemantics {
                contentDescription = FarmSettingsStrings.spoken(player)
                this.role = Role.Button
                onClick(label = FarmSettingsStrings.PLAYER_HINT) { onTap(); true }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = StardewRowMetric.minimumSide),
        ) {
            Text(player.displayName, style = StardewTheme.textStyle(StardewTextRole.RowTitle), modifier = Modifier.weight(1f))
            if (role != null) Text(role, style = StardewTheme.textStyle(StardewTextRole.Body))
        }
    }
}

/** "Add Player": the row's words in the form's text colour on the glass; dimmed and inert when [enabled] is false. */
@Composable
private fun AddPlayerRow(enabled: Boolean, onTap: () -> Unit) {
    StardewCard(
        Modifier
            .stardewRowInset()
            .padding(vertical = StardewRowMetric.gap / 2)
            .testTag(FarmSettingsMetric.COOP_ADD_TAG)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onTap,
            )
            .clearAndSetSemantics {
                contentDescription = FarmSettingsStrings.ADD_PLAYER
                role = Role.Button
                if (enabled) onClick { onTap(); true } else disabled()
            },
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = StardewRowMetric.minimumSide),
        ) {
            Text(
                FarmSettingsStrings.ADD_PLAYER,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                modifier = Modifier.alpha(if (enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA),
            )
        }
    }
}

/** One button of a [CoopPrompt]. */
private class PromptButton(val title: String, val onClick: () -> Unit)

/**
 * One of the Co-op plank's dialogs (iOS `.alert` / `.confirmationDialog`), drawn as the Kill goals "Set kills" prompt
 * draws its alert (ASV-445): a full-window Compose [Dialog] holding the scrim and an opaque `surfaceOnArt` card at
 * `radius.card`, with [title], [message], an optional "Name" [field] (its text and its change) and [buttons] in the
 * tint (side by side at the trailing edge, or one per line when [stacked], as an action sheet). Back calls [onCancel];
 * a tap on the scrim does too only when [dismissOnScrim] (iOS's confirmation dialog), never for an alert (Add Player,
 * Rename, the error), which iOS keeps until a button is tapped. Not Material's `AlertDialog` (whose text field never let Robolectric's Compose test go idle,
 * ASV-303).
 */
@Composable
private fun CoopPrompt(
    title: String,
    buttons: List<PromptButton>,
    onCancel: () -> Unit,
    message: String? = null,
    field: Pair<String, (String) -> Unit>? = null,
    stacked: Boolean = false,
    dismissOnScrim: Boolean = false,
) {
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
        val colors = StardewTheme.colors
        val body = StardewTheme.textStyle(StardewTextRole.Body)
        val buttonColors = ButtonDefaults.textButtonColors(contentColor = colors.tint)
        val buttonStyle = body.copy(color = colors.tint, shadow = null)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(FarmSettingsMetric.scrim)
                    .clearAndSetSemantics {}
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (dismissOnScrim) onCancel() },
                    ),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                modifier = Modifier
                    .padding(StardewSpace.xl)
                    .widthIn(max = FarmSettingsMetric.promptMaxWidth)
                    .fillMaxWidth()
                    .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                    .pointerInput(Unit) { detectTapGestures {} }
                    .semantics { paneTitle = title }
                    .testTag(FarmSettingsMetric.PROMPT_TAG)
                    .padding(StardewSpace.l),
            ) {
                Text(
                    title,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textPrimary),
                    modifier = Modifier.semantics { heading() },
                )
                if (message != null) Text(message, style = body.copy(color = colors.textPrimary))
                if (field != null) NameField(field.first, field.second)
                if (stacked) {
                    Column(Modifier.fillMaxWidth()) {
                        buttons.forEach { button ->
                            TextButton(onClick = button.onClick, colors = buttonColors, modifier = Modifier.fillMaxWidth()) {
                                Text(button.title, style = buttonStyle)
                            }
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s, Alignment.End),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        buttons.forEach { button ->
                            TextButton(onClick = button.onClick, colors = buttonColors) { Text(button.title, style = buttonStyle) }
                        }
                    }
                }
            }
        }
    }
}

/** The prompts' "Name" field: the Kill goals field's look, "Name" its placeholder and TalkBack name. */
@Composable
private fun NameField(text: String, onTextChange: (String) -> Unit) {
    val colors = StardewTheme.colors
    val fieldStyle = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textOnFill)
    BasicTextField(
        value = text,
        onValueChange = onTextChange,
        singleLine = true,
        textStyle = fieldStyle,
        cursorBrush = SolidColor(colors.textOnFill),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(FarmSettingsMetric.COOP_NAME_TAG)
            .semantics { contentDescription = FarmSettingsStrings.NAME },
        decorationBox = { inner ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
                    .background(colors.fillButton, RoundedCornerShape(StardewRadius.field))
                    .padding(horizontal = StardewSpace.s),
            ) {
                if (text.isEmpty()) Text(FarmSettingsStrings.NAME, style = fieldStyle, maxLines = 1)
                inner()
            }
        },
    )
}

/** The words Farm Settings says. */
object FarmSettingsStrings {
    /** The bar title (iOS `makeFarmSettingsScreen`). */
    val TITLE: String get() = tr("Farm Settings")

    /** The three planks (iOS `FarmSettingsView`). */
    val DATE: String get() = tr("Date")
    val FARM: String get() = tr("Farm")
    val CONTENT_PACKS: String get() = tr("Content Packs")
    val CO_OP: String get() = tr("Co-op")

    /** The rows' labels; the steppers' TalkBack names. */
    val DAY: String get() = tr("Day")
    val SEASON: String get() = tr("Season")
    val YEAR: String get() = tr("Year")
    val FARM_TYPE: String get() = tr("Farm Type")
    val ROUTE: String get() = tr("Route")
    val REMIXED_BUNDLES: String get() = tr("Remixed Bundles")
    val GINGER_ISLAND_UNLOCKED: String get() = tr("Ginger Island Unlocked")
    val PLAYERS: String get() = tr("Players")

    /** The route menu's two choices (iOS's literal titles). */
    const val COMMUNITY_CENTER: String = "Community Center"
    const val JOJA: String = "Joja"

    /** The steppers' rows: "Day 5", "Year 12000" (iOS `String(value)`, no grouping), "Players 1". */
    fun day(day: Int): String = tr("Day %@", day)
    fun year(year: Int): String = tr("Year %@", year)
    fun players(count: Int): String = tr("Players %@", count)

    fun route(route: FarmRoute): String = when (route) {
        FarmRoute.COMMUNITY_CENTER -> COMMUNITY_CENTER
        FarmRoute.JOJA -> JOJA
    }

    /** A menu row's title: "Season: Summer" (as the farm editor's "Farm type: Standard"). */
    fun menuTitle(title: String, value: String): String = "$title: $value"

    // The Co-op plank (iOS SVG-542).

    val HOST: String get() = tr("Host")
    val FARMHAND: String get() = tr("Farmhand")
    val ADD_PLAYER: String get() = tr("Add Player")
    val ADD_PLAYER_MESSAGE: String get() = tr("A player added here is not matched to a save import.")
    val NAME: String get() = tr("Name")
    val ADD: String get() = tr("Add")
    val CANCEL: String get() = tr("Cancel")
    val RENAME: String get() = tr("Rename")
    val SAVE: String get() = tr("Save")
    val OK: String get() = tr("OK")
    val HOST_MESSAGE: String get() = tr("The host can be renamed, not removed.")
    val REMOVE_MESSAGE: String get() = tr("Removing deletes this player's progress on this farm. It can't be undone.")
    val ROSTER_ERROR_TITLE: String get() = tr("Couldn't change the players")
    val PLAYER_HINT: String get() = tr("Rename or remove this player")

    /** The row dialog's destructive button: "Remove Ben". */
    fun remove(name: String): String = trc("FarmCreationFeature", "Remove %@", name)

    /**
     * iOS `FarmSettingsView.role(of:)`: "Host" or "Farmhand", none for an unnamed host (whose name already reads
     * "Host"). "Unnamed" is the name being blank, not the shown name matching the word (SVG-565).
     */
    fun role(player: PlayerRecord): String? = when {
        !player.isHost -> FARMHAND
        player.name.isBlank() -> null
        else -> HOST
    }

    /** iOS `spoken`: "Ben, farmhand", "Mira, host", or "Host". */
    fun spoken(player: PlayerRecord): String =
        role(player)?.let { "${player.displayName}, ${it.lowercase()}" } ?: player.displayName
}

/** Farm Settings' test tags. */
internal object FarmSettingsMetric {
    const val LIST_TAG: String = "farm_settings_list"
    const val DAY_TAG: String = "farm_settings_day"
    const val SEASON_TAG: String = "farm_settings_season"
    const val YEAR_TAG: String = "farm_settings_year"
    const val FARM_TYPE_TAG: String = "farm_settings_farm_type"
    const val ROUTE_TAG: String = "farm_settings_route"
    const val REMIXED_TAG: String = "farm_settings_remixed"
    const val ISLAND_TAG: String = "farm_settings_island"
    const val PLAYERS_TAG: String = "farm_settings_players"

    /** A pack's switch (iOS `farmSettings.pack.<id>`). */
    fun packTag(id: String): String = "farm_settings_pack_$id"

    /** A player's row, by its place on the roster (iOS `farmSettings.coop.player.<index>`). */
    fun coopPlayerTag(index: Int): String = "farm_settings_coop_player_$index"

    const val COOP_ADD_TAG: String = "farm_settings_coop_add"
    const val COOP_WARNING_TAG: String = "farm_settings_coop_duplicate_warning"
    const val COOP_NAME_TAG: String = "farm_settings_coop_name"
    const val PROMPT_TAG: String = "farm_settings_coop_prompt"

    /** Behind a Co-op dialog (as the Kill goals prompt's: black at 32%). */
    val scrim = Color.Black.copy(alpha = 0.32f)

    /** A Co-op dialog's widest (an alert's width on a phone). */
    val promptMaxWidth = 320.dp
}

/**
 * Where Farm Settings keeps its [FarmSettingsModel]: a [ViewModel] whose [viewModelScope] is the model's scope, in the
 * page's own back-stack entry (A18). The model follows the current farm, so a day change, a rename or a switch never
 * rebuilds it.
 */
internal class FarmSettingsModelHolder(
    store: FarmStore,
    guideData: GuideData,
    coop: CoopPlayers?,
    preferences: () -> SharedPreferences,
) : ViewModel() {
    /**
     * Through the shell's co-op service; a host with none (a test's shell) gets one of its own over the app's
     * preferences (roster writes share [CoopPlayers]' process-wide lock either way), so the Co-op plank shows on every
     * farm.
     */
    val model: FarmSettingsModel = FarmSettingsModel(
        store,
        guideData::installedPacks,
        viewModelScope,
        coop = coop ?: CoopPlayers(store, ActivePlayerPreference(preferences()), viewModelScope),
    )

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "farmSettings/model"
    }
}

/** The page's one [FarmSettingsModel], its holder remembered once per screen (A14). */
@Composable
internal fun rememberFarmSettingsModel(deps: FarmDependencies): FarmSettingsModel {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "Farm Settings needs a ViewModelStoreOwner" }
    val coop = LocalShellEnvironment.current.coop
    val app = LocalContext.current.applicationContext
    val holder = remember(deps, owner) {
        val factory = viewModelFactory {
            initializer {
                FarmSettingsModelHolder(deps.farmStore, deps.guideData, coop) {
                    app.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
                }
            }
        }
        ViewModelProvider.create(owner, factory)[FarmSettingsModelHolder.KEY, FarmSettingsModelHolder::class]
    }
    return holder.model
}
