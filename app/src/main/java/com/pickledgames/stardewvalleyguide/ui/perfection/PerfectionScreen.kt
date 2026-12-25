package com.pickledgames.stardewvalleyguide.ui.perfection

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.perfection.NextBestStepSuggestion
import com.pickledgames.stardewvalleyguide.perfection.NextBestStepTarget
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSummary
import com.pickledgames.stardewvalleyguide.perfection.PerfectionText
import com.pickledgames.stardewvalleyguide.perfection.ProgressCount
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtTokens
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsGrid
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.scaledSize
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.island.IslandRoutes
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRoutes
import kotlin.coroutines.cancellation.CancellationException
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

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
     * A category row's route on the Checklists tab, or null where the app has no screen (a row with no arrow and no
     * tap; none today). Obelisks and the Golden Clock push the Buildings list on the Checklists stack (ASV-473; iOS
     * `makeBuildingsScreen(on:)`, `AppShellCoordinator.swift:1183-1184`), Golden Walnuts Ginger Island (ASV-589; iOS
     * `makeGingerIslandScreen`, `AppShellCoordinator.swift:1191`): Perfection draws on the Checklists tab only, so
     * that is the tab the every-tab route is built with.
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
        PerfectionCategoryKind.OBELISKS, PerfectionCategoryKind.GOLDEN_CLOCK -> BuildingsRoutes.buildings(ShellTab.Checklists)
        PerfectionCategoryKind.GOLDEN_WALNUTS -> IslandRoutes.island(ShellTab.Checklists)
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

/** The screen's own words (iOS `PerfectionViewController.swift:216-239, 418-440`), read through the catalog. */
object PerfectionStrings {
    val TITLE: String get() = tr("Perfection")
    val OVERALL_HEADER: String get() = tr("Overall (tracked categories)")
    val NEXT_STEP_HEADER: String get() = tr("Next best step")
    val CATEGORIES_HEADER: String get() = tr("Perfection Categories")
    val OTHER_HEADER: String get() = tr("Other Checklists (not part of Perfection)")
    val OVERALL_TITLE: String get() = tr("Perfection")

    /** The row drawn under the bar when the Perfection tables failed to load (Android only; ASV-448, BACKLOG 11.6.1). */
    val LOAD_FAILED: String get() = tr("Perfection could not be loaded.")
    val CATEGORIES_FOOTER: String get() =
        tr("Categories and weights from stardewvalleywiki.com/Perfection. As in the game, Stardrops, Monster Slayer Hero and the Gold Clock count toward the total only when complete. Fish excludes the five Qi's Extended Family legendaries, which don't count.")

    fun overallFooter(tracked: Int, weight: Int): String =
        tr(
            "Averages the %@ categories with a count, weighted as in the in-game Perfection Tracker. These categories are %@%% of the full Perfection score; categories marked Unavailable are left out.",
            tracked,
            weight,
        )

    /** The overall card's figure: "N%" or "Unavailable". */
    fun overall(summary: PerfectionSummary): String =
        summary.overallTrackedWholePercent?.let { "$it%" } ?: PerfectionText.UNAVAILABLE
}

/** The screen's test tags. */
object PerfectionTags {
    const val OVERALL = "perfection.overall"
    const val NEXT_STEP = "perfection.nextStep"
    const val LOAD_FAILED = "perfection.loadFailed"

    fun category(kind: PerfectionCategoryKind): String = "perfection.category.${kind.raw}"

    fun goal(title: String): String = "perfection.goal.$title"
}

/**
 * The Perfection screen, `perfection` (ASV-320): iOS `PerfectionViewController`
 * (`Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionViewController.swift` at `034ccf35`). The bar
 * "Perfection" with the farm line, then four sections over the group's one source, read from the group's holder
 * ([rememberPerfectionHolder]): the overall card ("N%" or "Unavailable", "X of 11 categories tracked in this app"); the next best step (hidden when
 * there is none), which opens what it names; the 11 categories in the table's order, each "c / t · p%" or
 * "Unavailable" over "W% of Perfection", a row with a route opening it on the Checklists tab and a row with none
 * drawing no arrow and taking no tap; and the other checklists, which open nothing. The overall card and every row
 * with a count draw iOS's progress bar (ASV-321, review of #191).
 *
 * iOS recomputes on every appearance; here the source's flows re-emit on any write and follow the current farm, so a
 * check-off made elsewhere shows on Back and on a farm switch. The screen reads only: it writes nothing.
 */
@Composable
fun PerfectionScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val farmName = rememberShellFarmName()
    // One holder read (A14: the group entry is read once); the source and the failed flag both come from it.
    val holder = rememberPerfectionHolder(deps)
    val source = holder.source.collectAsState().value
    val loadFailed = holder.loadFailed.collectAsState().value
    val summary = source?.summary?.collectAsState(null)?.value
    val nextStep = source?.nextBestStep?.collectAsState(null)?.value
    var itemsFailed by remember { mutableStateOf(false) }
    val items by produceState<ItemGraph?>(null, deps.guideData) {
        try {
            value = deps.guideData.itemGraph()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PerfectionScreen", "item graph", e)
            itemsFailed = true
        }
    }
    val open: (PerfectionDestination) -> Unit = { destination ->
        when (destination) {
            is PerfectionDestination.Route -> deps.push(destination.route)
            is PerfectionDestination.Item -> deps.openItem(destination.id)
        }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                PerfectionStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = rememberCoopChrome(CoopScreen.PERFECTION),
            )
            if (loadFailed || itemsFailed) {
                StardewCenteredRow(
                    PerfectionStrings.LOAD_FAILED,
                    Modifier
                        .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m)
                        .testTag(PerfectionTags.LOAD_FAILED),
                )
            }
            if (summary != null) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()).clearOfAskBubble()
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
    OverallCard(summary)
    Footer(PerfectionStrings.overallFooter(summary.trackedCategories.size, summary.trackedWeight))

    if (nextStep != null) {
        Header(PerfectionStrings.NEXT_STEP_HEADER)
        // iOS `configureNextStep`: the text alone, no figure and no bar.
        StardewRow(
            title = nextStep.text,
            accessory = if (nextStepDestination != null) StardewRowAccessory.Opens else StardewRowAccessory.None,
            onOpen = nextStepDestination?.let { { open(it) } },
            modifier = Modifier.testTag(PerfectionTags.NEXT_STEP),
        )
    }

    Header(PerfectionStrings.CATEGORIES_HEADER)
    StardewColumnsGrid(inset = 0.dp) {
        summary.categories.forEach { progress ->
            ProgressRow(
                title = progress.category.name,
                caption = progress.weightCaption,
                count = progress.count,
                value = progress.valueText,
                tag = PerfectionTags.category(progress.category.kind),
                destination = PerfectionDestinations.category(progress.category.kind),
                open = open,
            )
        }
    }
    Footer(PerfectionStrings.CATEGORIES_FOOTER)

    Header(PerfectionStrings.OTHER_HEADER)
    StardewColumnsGrid(inset = 0.dp) {
        summary.otherGoals.forEach { goal ->
            ProgressRow(
                title = tr(goal.title),
                count = goal.count,
                value = goal.valueText,
                tag = PerfectionTags.goal(goal.title),
                destination = null,
                open = open,
            )
        }
    }
}

/**
 * The overall card (iOS `configureOverall`, `PerfectionViewController.swift:418-438`): "Perfection" and the percent on
 * one line, the bar under them, then "X of 11 categories tracked in this app". With no tracked category the figure is
 * "Unavailable" in the secondary tint and there is no bar. One TalkBack stop, its lines joined ", ".
 */
@Composable
private fun OverallCard(summary: PerfectionSummary) {
    val fraction = summary.overallTrackedFraction
    val figure = PerfectionStrings.overall(summary)
    // iOS's sizes (`configureOverall`, BACKLOG 11.6.3): the name in title1 (28), the figure in body (17), the caption in
    // caption1 (12).
    val title = StardewTheme.textStyle(StardewTextStyle.Title1)
    val body = StardewTheme.textStyle(StardewTextStyle.Body)
    StardewCard(
        Modifier.testTag(PerfectionTags.OVERALL).clearAndSetSemantics {
            contentDescription = listOf(PerfectionStrings.OVERALL_TITLE, figure, summary.trackedCaption).joinToString(", ")
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs), modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = Modifier.fillMaxWidth()) {
                Text(PerfectionStrings.OVERALL_TITLE, style = title, modifier = Modifier.weight(1f).alignByBaseline())
                Text(
                    figure,
                    style = body.copy(color = PerfectionTint.value(isComplete = false, isAvailable = fraction != null)),
                    textAlign = TextAlign.End,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            if (fraction != null) PerfectionProgressBar(fraction.toFloat())
            Text(
                summary.trackedCaption,
                style = StardewTheme.textStyle(StardewTextStyle.Caption1).copy(color = StardewTheme.colors.textSecondary),
            )
        }
    }
}

/**
 * A category or other-checklist row (iOS `PerfectionProgressCell.configure`, `PerfectionViewController.swift:370-394`):
 * the name with its figure on the same line ("c / t · p%" in the success tint once complete, "Unavailable" in the
 * secondary tint), the bar under them when there is a [count], then the [caption]. With a [destination] it draws the
 * arrow and opens it; without one it is static (iOS `setOpens`). One TalkBack stop reading title, caption, figure.
 */
@Composable
private fun ProgressRow(
    title: String,
    count: ProgressCount?,
    value: String,
    tag: String,
    destination: PerfectionDestination?,
    open: (PerfectionDestination) -> Unit,
    caption: String? = null,
) {
    val colors = StardewTheme.colors
    val onOpen = destination?.let { { open(it) } }
    val tap = if (onOpen != null) {
        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOpen)
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewRowMetric.spacing),
        modifier = Modifier
            .testTag(tag)
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
            .background(colors.surfaceRow)
            .then(tap)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(title, caption, value).joinToString(", ")
                if (onOpen != null) {
                    role = Role.Button
                    onClick { onOpen(); true }
                }
            }
            .padding(horizontal = StardewRowMetric.paddingHorizontal, vertical = StardewRowMetric.paddingVertical),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs), modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = Modifier.fillMaxWidth()) {
                Text(title, style = StardewTheme.textStyle(StardewTextRole.RowTitle), modifier = Modifier.weight(1f).alignByBaseline())
                Text(
                    value,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitleCompact).copy(
                        color = PerfectionTint.value(isComplete = count?.isComplete == true, isAvailable = count != null),
                    ),
                    textAlign = TextAlign.End,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            if (count != null) PerfectionProgressBar(count.fraction.toFloat())
            if (caption != null) {
                Text(caption, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary))
            }
        }
        if (destination != null) {
            StardewArtImage(
                StardewArtTokens.ARROW,
                Modifier.size(scaledSize(StardewNamedSize.Row.arrowSide, maximum = StardewNamedSize.Row.arrowSideMaximum)),
            )
        }
    }
}

/**
 * A row's bar (iOS `UIProgressView` tinted `progressTint` over `progressTrack`), drawn as ASV-303's Kill goals bar
 * (`KillGoalsScreen.kt`, `KillGoalBar`): a 4 dp rounded track, filled to [fraction].
 */
@Composable
private fun PerfectionProgressBar(fraction: Float) {
    val colors = StardewTheme.colors
    Canvas(Modifier.fillMaxWidth().height(PerfectionMetric.barHeight)) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(colors.progressTrack, cornerRadius = radius)
        val filled = size.width * fraction.coerceIn(0f, 1f)
        if (filled > 0f) drawRoundRect(colors.progressFill, size = Size(filled, size.height), cornerRadius = radius)
    }
}

/** A figure's tint (iOS `PerfectionProgressCell`): success once complete, secondary when unavailable, else primary. */
private object PerfectionTint {
    @Composable
    fun value(isComplete: Boolean, isAvailable: Boolean): Color {
        val colors = StardewTheme.colors
        return when {
            !isAvailable -> colors.textSecondary
            isComplete -> colors.textSuccess
            else -> colors.textPrimary
        }
    }
}

/** The screen's metrics. */
private object PerfectionMetric {
    /** iOS's default `UIProgressView` bar height, as Kill goals' (`KillGoalsMetric.barHeight`). */
    val barHeight = 4.dp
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

