package com.pickledgames.stardewvalleyguide.ui.farm

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsChange
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsModel
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsRow
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsState
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileMenu
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileMenuAction
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset

/**
 * Farm Settings (ASV-403), iOS `FarmSettingsView` (`Packages/FarmCreationFeature/Sources/FarmCreationFeature/
 * FarmSettingsView.swift` at `034ccf35`), the Farm hub's "Farm Settings" row, on any tab: the bar "Farm Settings" over
 * the current farm's name (iOS `makeFarmSettingsScreen`), then three planks:
 *
 * - "Date": the "Day N" stepper (1…28), the "Season" menu, the "Year N" stepper (1…99,999);
 * - "Farm": the "Farm Type" and "Route" menus ("Community Center" / "Joja"), the "Remixed Bundles" and "Ginger Island
 *   Unlocked" switches, and the "Players N" stepper (1…8) while the farm has at most one player;
 * - "Content Packs": one switch per installed pack, on this farm only; absent when no pack is installed (fixture packs
 *   are hidden outside tests, ASV-408).
 *
 * Each control saves at once through [FarmSettingsModel] (a step is applied to the context read fresh in the write).
 * The route takes effect on the Community Center screen, which reads it. While the farm loads only the bar draws.
 * The page holds its own model in its back-stack entry (A18: an every-tab page, no screen group).
 */
@Composable
fun FarmSettingsScreen(deps: FarmDependencies, modifier: Modifier = Modifier) {
    val model = rememberFarmSettingsModel(deps)
    val state by model.state.collectAsState()
    FarmSettingsContent(
        state = state,
        onChange = { change -> model.set(change) },
        onPack = { id, on -> model.setPack(id, on) },
        modifier = modifier,
    )
}

/**
 * Farm Settings' drawing over [state] (null while it loads: the bar alone). Split from [FarmSettingsScreen] so the
 * goldens draw it without a database. The planks are one lazy list; the ASV-406 Co-op plank goes after
 * [packsSection], as iOS adds it after the packs ("so the pack section keeps its place").
 */
@Composable
internal fun FarmSettingsContent(
    state: FarmSettingsState?,
    onChange: (FarmSettingsChange) -> Unit,
    onPack: (id: String, on: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().stardewBackground().windowInsetsPadding(WindowInsets.statusBars)) {
        StardewBarTitle(FarmSettingsStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = state?.farmName)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag(FarmSettingsMetric.LIST_TAG)) {
            if (state != null) {
                dateSection(state.context, onChange)
                farmSection(state, onChange)
                packsSection(state, onPack)
            }
        }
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
            value = FarmSettingsStrings.season(context.season),
            choices = Season.entries.map { it to FarmSettingsStrings.season(it) },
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
                value = context.farmType.displayName,
                choices = FarmType.entries.map { it to it.displayName },
                tag = FarmSettingsMetric.FARM_TYPE_TAG,
            ) { type -> onChange(FarmSettingsChange.FarmTypeChange(type)) }
            FarmSettingsRow.ROUTE -> SettingsMenuRow(
                title = FarmSettingsStrings.ROUTE,
                value = FarmSettingsStrings.route(context.route),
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
 * A labelled row that opens a menu (iOS `FarmSettingsMenuRow`): [title] at the leading edge, the chosen [value] at the
 * trailing edge in the secondary text, on a [StardewCard]. A tap opens [choices] in the design system's drop-down
 * ([StardewTileMenu]) under the value; picking one calls [onChoose]. One TalkBack stop, a button named [title] with
 * [value] as its state (iOS `accessibilityLabel(title)`, `accessibilityValue(selectedTitle)`).
 */
@Composable
private fun <T> SettingsMenuRow(
    title: String,
    value: String,
    choices: List<Pair<T, String>>,
    tag: String,
    onChoose: (T) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    StardewCard(
        Modifier
            .stardewRowInset()
            .padding(vertical = StardewRowMetric.gap / 2)
            .testTag(tag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = { open = true },
            )
            .clearAndSetSemantics {
                contentDescription = title
                stateDescription = value
                role = Role.Button
                onClick { open = true; true }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = StardewRowMetric.minimumSide),
        ) {
            Text(title, style = StardewTheme.textStyle(StardewTextRole.RowTitle), modifier = Modifier.weight(1f))
            Box {
                Text(
                    value,
                    style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary),
                )
                if (open) {
                    StardewTileMenu(
                        actions = choices.map { (choice, choiceTitle) ->
                            StardewTileMenuAction(choiceTitle) { onChoose(choice) }
                        },
                        onDismiss = { open = false },
                    )
                }
            }
        }
    }
}

/** The words Farm Settings says. English only until the languages ticket (S9, D9). */
object FarmSettingsStrings {
    /** The bar title (iOS `makeFarmSettingsScreen`). */
    const val TITLE: String = "Farm Settings"

    /** The three planks (iOS `FarmSettingsView`). */
    const val DATE: String = "Date"
    const val FARM: String = "Farm"
    const val CONTENT_PACKS: String = "Content Packs"

    /** The rows' labels; the steppers' TalkBack names. */
    const val DAY: String = "Day"
    const val SEASON: String = "Season"
    const val YEAR: String = "Year"
    const val FARM_TYPE: String = "Farm Type"
    const val ROUTE: String = "Route"
    const val REMIXED_BUNDLES: String = "Remixed Bundles"
    const val GINGER_ISLAND_UNLOCKED: String = "Ginger Island Unlocked"
    const val PLAYERS: String = "Players"

    /** The route menu's two choices (iOS's literal titles). */
    const val COMMUNITY_CENTER: String = "Community Center"
    const val JOJA: String = "Joja"

    /** The steppers' rows: "Day 5", "Year 12000" (iOS `String(value)`, no grouping), "Players 1". */
    fun day(day: Int): String = "$DAY $day"
    fun year(year: Int): String = "$YEAR $year"
    fun players(count: Int): String = "$PLAYERS $count"

    /** iOS `rawValue.capitalized`: "Spring". */
    fun season(season: Season): String = season.raw.replaceFirstChar { it.uppercaseChar() }

    fun route(route: FarmRoute): String = when (route) {
        FarmRoute.COMMUNITY_CENTER -> COMMUNITY_CENTER
        FarmRoute.JOJA -> JOJA
    }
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
}

/**
 * Where Farm Settings keeps its [FarmSettingsModel]: a [ViewModel] whose [viewModelScope] is the model's scope, in the
 * page's own back-stack entry (A18). The model follows the current farm, so a day change, a rename or a switch never
 * rebuilds it.
 */
internal class FarmSettingsModelHolder(store: FarmStore, guideData: GuideData) : ViewModel() {
    val model: FarmSettingsModel = FarmSettingsModel(store, guideData::installedPacks, viewModelScope)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "farmSettings/model"
    }
}

/** The page's one [FarmSettingsModel], its holder remembered once per screen (A14). */
@Composable
internal fun rememberFarmSettingsModel(deps: FarmDependencies): FarmSettingsModel {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "Farm Settings needs a ViewModelStoreOwner" }
    val holder = remember(deps, owner) {
        val factory = viewModelFactory { initializer { FarmSettingsModelHolder(deps.farmStore, deps.guideData) } }
        ViewModelProvider.create(owner, factory)[FarmSettingsModelHolder.KEY, FarmSettingsModelHolder::class]
    }
    return holder.model
}
