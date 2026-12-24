package com.pickledgames.stardewvalleyguide.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pickledgames.stardewvalleyguide.today.TodaySectionKind
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsGrid
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * A row's sprite: an iOS asset name or `spriteKey` for an item [id] (null for a villager's face) named
 * [name]; null is a blank frame (iOS `TodayFeatureDependencies.sprite`). The default looks the name up,
 * which finds villagers' faces and most items; ASV-136 binds the items' `spriteKey`s.
 */
typealias TodaySprite = (id: String?, name: String) -> String?

/** The default [TodaySprite]: the name itself, as the sprite index normalises it. */
val TodaySpriteByName: TodaySprite = { _, name -> name }

/**
 * The Today screen over [viewModel] (ASV-134), reloading on every resume as iOS reloads on
 * `viewWillAppear` (a rename posts nothing). Opening anything goes through the view model's
 * dependencies; the host pushes on the Today tab. After "In season now" come the day's other
 * sections and the time slider ([TodaySections], ASV-135).
 *
 * [farmName] is the shell's farm name (ASV-346, `rememberShellFarmName`): the bar's farm line until the view model
 * has its own, so the line draws in the first frame. [coop] is the bar's co-op item (ASV-411: the route passes
 * `rememberCoopChrome(CoopScreen.TODAY)`, the player switcher on a farm with more than one player, else null).
 *
 * iOS source (`034ccf35`): `TodayFeature.swift:99-131` (`TodayHostingController`).
 */
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    modifier: Modifier = Modifier,
    sprite: TodaySprite = TodaySpriteByName,
    farmName: String? = null,
    coop: CoopChrome? = null,
) {
    val state by viewModel.state.collectAsState()
    val actions = remember(viewModel) { TodaySectionActions.of(viewModel) }
    LifecycleResumeEffect(viewModel) {
        viewModel.reload()
        onPauseOrDispose {}
    }
    // ASV-671: a detail page beside Today writes while it stays shown.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.followChanges() } }
    TodayContent(
        state = state,
        onNextDay = viewModel::nextDay,
        onOpenVillager = viewModel::openVillager,
        onOpenItem = viewModel::openItem,
        onOpenCrops = viewModel::openCrops,
        onOpenFishing = viewModel::openFishing,
        onToggleForageExpanded = viewModel::toggleForageExpanded,
        onToggleForage = viewModel::toggleForage,
        modifier = modifier,
        sprite = sprite,
        shellFarmName = farmName,
        coop = coop,
        sections = { TodaySections(state, actions, sprite) },
    )
}

/**
 * Today's drawing (iOS `TodayView`): the bar title "Today" with the farm's name under it (the state's, else
 * [shellFarmName], the shell's, so the line is there before the view model's first emission, ASV-346), then, on
 * the Stardew backdrop and scrolling, the header (the date on a centred row over "Next day"),
 * "Birthdays today", "In season now" and [sections].
 *
 * - The backdrop fills the whole screen under the system bars; the content is inset from the status
 *   bar, and the scroll sits inside it, so the backdrop stays put (ASV-128 placement rule).
 * - "Next day" is disabled while one runs ([TodayUiState.isAdvancing]) and before the farm's first
 *   emission (blank date), when the view model would ignore it.
 * - Before the farm's first emission the date is blank: the date row is left out and Birthdays shows
 *   the loading row, never "No birthdays today." ([TodayBirthdays]).
 *
 * iOS source (`034ccf35`): `TodayView.swift:32-118`; the bar title `TodayFeature.swift:110-118`.
 */
@Composable
fun TodayContent(
    state: TodayUiState,
    onNextDay: () -> Unit,
    onOpenVillager: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onOpenCrops: () -> Unit,
    onOpenFishing: () -> Unit,
    onToggleForageExpanded: () -> Unit,
    onToggleForage: (String) -> Unit,
    modifier: Modifier = Modifier,
    sprite: TodaySprite = TodaySpriteByName,
    shellFarmName: String? = null,
    coop: CoopChrome? = null,
    sections: @Composable ColumnScope.() -> Unit = {},
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            StardewBarTitle(
                TodayStrings.TODAY,
                Modifier.padding(vertical = StardewSpace.s),
                farm = state.farmName.takeIf { it.isNotEmpty() } ?: shellFarmName,
                coop = coop,
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .testTag(TodayTags.SCREEN),
            ) {
                TodayHeader(state, onNextDay)
                // On a wide window the cards stand in two columns, a line at a time in their order (iOS SVG-461).
                // Each is padded inside its column, so no inset is taken off the width.
                StardewColumnsGrid(inset = 0.dp, maximum = TodayMetric.COLUMNS) {
                    TodayBirthdays(state, onOpenVillager, onOpenItem, sprite)
                    TodayInSeason(state, onOpenCrops, onOpenFishing, onToggleForageExpanded, onToggleForage, onOpenItem, sprite)
                    sections()
                }
            }
        }
    }
}

/** The date on a centred row over "Next day", the primary button. iOS: `TodayView.header`. */
@Composable
private fun TodayHeader(state: TodayUiState, onNextDay: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = Modifier.padding(horizontal = TodayMetric.rowInset, vertical = StardewSpace.m),
    ) {
        if (state.dateText.isNotEmpty()) {
            StardewCenteredRow(state.dateText, Modifier.testTag(TodayTags.DATE))
        }
        StardewButton(
            TodayStrings.NEXT_DAY,
            onClick = onNextDay,
            enabled = !state.isAdvancing && state.dateText.isNotEmpty(),
        )
    }
}

/** Today's metrics. iOS: `TodayMetric`. */
internal object TodayMetric {
    /** As a row's glass sits in its list. iOS: `TodayMetric.rowInset`. */
    val rowInset = StardewSpace.s

    /** Today's cards stand in at most two columns. iOS: `TodayMetric.columns`. */
    const val COLUMNS = 2
}

/** Test tags, as iOS's accessibility identifiers. */
object TodayTags {
    const val SCREEN = "today"
    const val DATE = "today.date"
    const val LOADING = "today.loading"
    const val NO_BIRTHDAYS = "today.noBirthdays"
    /** Birthdays' "Today could not be loaded." (the day failed). */
    const val BIRTHDAYS_LOAD_FAILED = "today.birthdays.loadFailed"
    /** In season now's "Today could not be loaded." (the tables failed). */
    const val IN_SEASON_LOAD_FAILED = "today.inSeason.loadFailed"
    const val FORAGE = "today.forage"
    const val CART = "today.cart"
    const val BOOKSELLER = "today.bookseller"
    const val TIME_SLIDER = "today.timeSlider"
    const val GOAL_MORE = "today.goal.more"
    fun birthday(villagerId: String) = "today.birthday.$villagerId"
    fun gift(itemId: String) = "today.gift.$itemId"
    fun forageItem(itemId: String) = "today.forage.$itemId"
    fun section(kind: TodaySectionKind) = "today.section.${kind.name}"
    fun festival(id: String) = "today.festival.$id"
    fun closure(shop: String) = "today.closure.$shop"
    fun queenOfSauce(index: Int) = "today.queenOfSauce.$index"
    fun where(villagerId: String) = "today.where.$villagerId"
    fun bundleItem(itemId: String) = "today.bundle.$itemId"
    fun harvest(plantingId: String) = "today.harvest.$plantingId"
    fun specialOrder(id: String) = "today.specialOrder.$id"
    fun todo(id: String) = "today.todo.$id"
    fun goal(goalKind: String, id: String) = "today.goal.$goalKind.$id"
}
