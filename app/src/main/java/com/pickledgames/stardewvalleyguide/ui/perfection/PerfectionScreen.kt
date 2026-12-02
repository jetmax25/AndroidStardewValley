package com.pickledgames.stardewvalleyguide.ui.perfection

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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.perfection.NextBestStepSuggestion
import com.pickledgames.stardewvalleyguide.perfection.NextBestStepTarget
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSummary
import com.pickledgames.stardewvalleyguide.perfection.PerfectionText
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRoutes

/** Where a tap on the Perfection screen goes (iOS `PerfectionDestination`). */
sealed interface PerfectionDestination {
    /** A route pushed on the Checklists tab. */
    data class Route(val route: String) : PerfectionDestination

    /** The item detail, through the screen's `openItem` (bound to the Checklists tab). */
    data class Item(val id: String) : PerfectionDestination
}

/** The Perfection screen's taps (iOS `PerfectionViewController.destination(for:)`, `AppShellCoordinator.swift:1174-1193`). */
object PerfectionDestinations {
    /**
     * A category row's route on the Checklists tab, or null where the app has no screen yet (Obelisks, Golden Clock:
     * Buildings, S6; Golden Walnuts: Ginger Island, S7): such a row has no arrow and no tap.
     */
    fun route(kind: PerfectionCategoryKind): String? = when (kind) {
        PerfectionCategoryKind.STARDROPS -> PerfectionRoutes.stardrops
        PerfectionCategoryKind.PRODUCE_SHIPPED -> PerfectionRoutes.shipping
        PerfectionCategoryKind.MONSTER_SLAYER -> MonstersRoutes.hub
        PerfectionCategoryKind.GREAT_FRIENDS -> PerfectionRoutes.villagers
        PerfectionCategoryKind.FARMER_LEVEL -> SkillsRoutes.hub
        PerfectionCategoryKind.COOKING_RECIPES -> ChecklistsHubRoute.Cooking.route
        PerfectionCategoryKind.CRAFTING_RECIPES -> ChecklistsHubRoute.Crafting.route
        PerfectionCategoryKind.FISH_CAUGHT -> ChecklistsHubRoute.Fishing.route
        PerfectionCategoryKind.OBELISKS, PerfectionCategoryKind.GOLDEN_CLOCK, PerfectionCategoryKind.GOLDEN_WALNUTS -> null
    }

    fun category(kind: PerfectionCategoryKind): PerfectionDestination? = route(kind)?.let(PerfectionDestination::Route)

    /**
     * The next best step's destination (iOS `destination(for suggestion:)`): a shipped item or a fish the item graph
     * [holds] opens its item detail; a stardrop opens the Stardrops list; anything else opens its category.
     */
    fun nextStep(suggestion: NextBestStepSuggestion, holds: (String) -> Boolean): PerfectionDestination? =
        when (val target = suggestion.target) {
            is NextBestStepTarget.Stardrop -> category(PerfectionCategoryKind.STARDROPS)
            is NextBestStepTarget.Shipped ->
                if (holds(target.itemId)) PerfectionDestination.Item(target.itemId) else category(PerfectionCategoryKind.PRODUCE_SHIPPED)
            is NextBestStepTarget.Fish ->
                target.itemId?.takeIf(holds)?.let(PerfectionDestination::Item) ?: category(PerfectionCategoryKind.FISH_CAUGHT)
            NextBestStepTarget.Category -> category(suggestion.kind)
        }
}

/** The screen's own words (iOS `PerfectionViewController.swift:216-239, 418-440`). English until S9 (D9). */
object PerfectionStrings {
    val TITLE: String get() = ChecklistsHubRoute.Perfection.title
    const val OVERALL_HEADER = "Overall (tracked categories)"
    const val NEXT_STEP_HEADER = "Next best step"
    const val CATEGORIES_HEADER = "Perfection Categories"
    const val OTHER_HEADER = "Other Checklists (not part of Perfection)"
    const val OVERALL_TITLE = "Perfection"
    const val CATEGORIES_FOOTER =
        "Categories and weights from stardewvalleywiki.com/Perfection. As in the game, Stardrops, Monster Slayer Hero " +
            "and the Gold Clock count toward the total only when complete. Fish excludes the five Qi's Extended Family " +
            "legendaries, which don't count."

    fun overallFooter(tracked: Int, weight: Int): String =
        "Averages the $tracked categories with a count, weighted as in the in-game Perfection Tracker. These categories " +
            "are $weight% of the full Perfection score; categories marked Unavailable are left out."

    /** The overall card's figure: "N%" or "Unavailable". */
    fun overall(summary: PerfectionSummary): String =
        summary.overallTrackedWholePercent?.let { "$it%" } ?: PerfectionText.UNAVAILABLE
}

/** The screen's test tags. */
object PerfectionTags {
    const val OVERALL = "perfection.overall"
    const val NEXT_STEP = "perfection.nextStep"

    fun category(kind: PerfectionCategoryKind): String = "perfection.category.${kind.raw}"

    fun goal(title: String): String = "perfection.goal.$title"
}

/**
 * The Perfection screen, `perfection` (ASV-320): iOS `PerfectionViewController`
 * (`Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionViewController.swift` at `034ccf35`). The bar
 * "Perfection" with the farm line, then four sections over the group's one source ([rememberPerfectionSource]):
 * the overall card ("N%" or "Unavailable", "X of 11 categories tracked in this app"); the next best step (hidden when
 * there is none), which opens what it names; the 11 categories in the table's order, each "c / t · p%" or
 * "Unavailable" over "W% of Perfection", a row with a route opening it on the Checklists tab and a row with none
 * drawing no arrow and taking no tap; and the other checklists, which open nothing.
 *
 * iOS recomputes on every appearance; here the source's flows re-emit on any write and follow the current farm, so a
 * check-off made elsewhere shows on Back and on a farm switch. The screen reads only: it writes nothing.
 */
@Composable
fun PerfectionScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val farmName by rememberPerfectionFarmName(deps)
    val source = rememberPerfectionSource(deps)
    val summary = source?.summary?.collectAsState(null)?.value
    val nextStep = source?.nextBestStep?.collectAsState(null)?.value
    val items by produceState<ItemGraph?>(null, deps.guideData) { value = deps.guideData.itemGraph() }
    val open: (PerfectionDestination) -> Unit = { destination ->
        when (destination) {
            is PerfectionDestination.Route -> deps.push(destination.route)
            is PerfectionDestination.Item -> deps.openItem(destination.id)
        }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(PerfectionStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (summary != null) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m),
                ) {
                    PerfectionSections(
                        summary = summary,
                        nextStep = nextStep,
                        nextStepDestination = nextStep?.let { step ->
                            PerfectionDestinations.nextStep(step) { id -> items?.item(id) != null }
                        },
                        open = open,
                    )
                }
            }
        }
    }
}

@Composable
private fun PerfectionSections(
    summary: PerfectionSummary,
    nextStep: NextBestStepSuggestion?,
    nextStepDestination: PerfectionDestination?,
    open: (PerfectionDestination) -> Unit,
) {
    Header(PerfectionStrings.OVERALL_HEADER)
    StardewFactCard(
        lines = listOf(PerfectionStrings.OVERALL_TITLE, PerfectionStrings.overall(summary), summary.trackedCaption),
        modifier = Modifier.testTag(PerfectionTags.OVERALL),
    )
    Footer(PerfectionStrings.overallFooter(summary.trackedCategories.size, summary.trackedWeight))

    if (nextStep != null) {
        Header(PerfectionStrings.NEXT_STEP_HEADER)
        ProgressRow(
            title = nextStep.text,
            tag = PerfectionTags.NEXT_STEP,
            destination = nextStepDestination,
            open = open,
        )
    }

    Header(PerfectionStrings.CATEGORIES_HEADER)
    summary.categories.forEach { progress ->
        ProgressRow(
            title = progress.category.name,
            subtitle = progress.weightCaption,
            value = progress.valueText,
            tag = PerfectionTags.category(progress.category.kind),
            destination = PerfectionDestinations.category(progress.category.kind),
            open = open,
        )
    }
    Footer(PerfectionStrings.CATEGORIES_FOOTER)

    Header(PerfectionStrings.OTHER_HEADER)
    summary.otherGoals.forEach { goal ->
        ProgressRow(title = goal.title, value = goal.valueText, tag = PerfectionTags.goal(goal.title), destination = null, open = open)
    }
}

/** A row; with a [destination] it draws the arrow and opens it, without one it is static (iOS `setOpens`). */
@Composable
private fun ProgressRow(
    title: String,
    tag: String,
    destination: PerfectionDestination?,
    open: (PerfectionDestination) -> Unit,
    subtitle: String? = null,
    value: String? = null,
) {
    StardewRow(
        title = title,
        subtitle = subtitle,
        detail = value,
        accessory = if (destination != null) StardewRowAccessory.Opens else StardewRowAccessory.None,
        onOpen = destination?.let { { open(it) } },
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun Header(text: String) {
    StardewPlank(StardewPlankForm.Plain(text), Modifier.padding(top = StardewSpace.m, bottom = StardewSpace.xs))
}

@Composable
private fun Footer(text: String) {
    Text(
        text,
        style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary),
        modifier = Modifier.padding(horizontal = StardewSpace.xs, vertical = StardewSpace.xs),
    )
}

