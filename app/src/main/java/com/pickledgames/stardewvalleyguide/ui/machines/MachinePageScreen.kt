package com.pickledgames.stardewvalleyguide.ui.machines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.machines.ArtisanText
import com.pickledgames.stardewvalleyguide.machines.MachineDetailModel
import com.pickledgames.stardewvalleyguide.machines.MachineDetailState
import com.pickledgames.stardewvalleyguide.machines.MachineRecipeListRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * A machine's page, `machine/{id}` on any tab (ASV-463): iOS `MachineDetailHostingController` / `MachineDetailView` /
 * `MachineDetailContent` (`Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanFeature.swift`, `ArtisanViews.swift`
 * at `034ccf35`) over ASV-461's [MachineDetailModel]. The bar is the machine's name alone (iOS sets only `title`); then
 * the page title, the source's card, the "Owned" row (its box and the row both toggle the Machine list's flag), the
 * "Open <machine>" row (the machine's own item page), and the "Recipes" plank over a row per recipe, each opening its
 * output's item page on [tab] ([FarmDependencies.openItem]).
 *
 * - Owned stays on the page, as iOS reloads in place (DECISIONS A12): the write is an edit a quick Back press cannot
 *   cancel ([launchEdit]); the row follows the stored flag (the model reads it per farm id).
 * - The tables are the page's own ([rememberMachinePageHolder], A18), as search pushes the page on any tab with no list
 *   under it; while they load, the backdrop alone, then the bar alone until the farm's Owned flag is read. The model
 *   is this visit's.
 * - An id the table does not hold draws the Machines root in place, on this route (iOS `openSearchResult`:
 *   "an id the table no longer holds falls back to Machines").
 *
 * No Report button: iOS's machine detail is not a `ReportableScreen` (LANES rule 7).
 */
@Composable
fun MachinePageScreen(deps: FarmDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val holder = rememberMachinePageHolder(deps)
    val tables by holder.tables.collectAsState()
    val loaded = tables
    if (loaded == null) {
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val scope = rememberCoroutineScope()
    val model = remember(loaded, id, deps) {
        MachineDetailModel.of(id, loaded, deps.farmStore, scope, openItem = deps.openItem)
    }
    if (model == null) {
        MachinesRootScreen(deps, tab, modifier)
        return
    }
    val state by model.state.collectAsState()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(model.machine.name, Modifier.padding(vertical = StardewSpace.s))
            // The page waits for the farm's flag (as `AchievementDetailScreen`), so nothing below the bar jumps when the
            // Owned row arrives and its box never shows empty first.
            if (state.isLoaded) {
                MachinePage(
                    model = model,
                    state = state,
                    onToggleOwned = { scope.launchEdit { model.toggleOwned() } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** The page's column (iOS `MachineDetailContent`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
internal fun MachinePage(
    model: MachineDetailModel,
    state: MachineDetailState,
    onToggleOwned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textColor = StardewTheme.colors.textPrimary
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(MachinePageMetric.SCREEN_TAG)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            model.machine.name,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle).copy(color = textColor),
            modifier = Modifier.semantics { heading() },
        )
        StardewCard(Modifier.testTag(MachinePageMetric.SOURCE_TAG)) {
            Text(model.machine.source.text, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = textColor))
        }
        Column {
            StardewRow(
                title = ArtisanText.OWNED_TITLE,
                isChecked = state.isOwned,
                accessory = StardewRowAccessory.InPlace,
                onToggle = onToggleOwned,
                onOpen = onToggleOwned,
                modifier = Modifier.testTag(MachinePageMetric.OWNED_TAG),
            )
            StardewRow(
                title = model.openTitle,
                onOpen = model::openMachineItem,
                modifier = Modifier.testTag(MachinePageMetric.OPEN_TAG),
            )
        }
        if (model.recipeRows.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(ArtisanText.RECIPES_TITLE))
            Column {
                model.recipeRows.forEach { row ->
                    StardewRow(
                        title = row.title,
                        subtitle = row.detail,
                        onOpen = { model.open(row) },
                        modifier = Modifier.testTag(MachinePageMetric.recipeTag(row)),
                    )
                }
            }
        }
    }
}

/** The page's tags. */
object MachinePageMetric {
    const val SCREEN_TAG: String = "artisan.machine"
    const val SOURCE_TAG: String = "artisan.machine.source"
    const val OWNED_TAG: String = "artisan.machine.owned"
    const val OPEN_TAG: String = "artisan.machine.open"

    /** A recipe row's tag (`artisan.machine.recipe.keg:wine`). */
    fun recipeTag(row: MachineRecipeListRow): String = "artisan.machine.recipe.${row.id}"
}
