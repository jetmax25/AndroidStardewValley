package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.LuckTier
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel.Count
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernState
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsGrid
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * ASV-574: the Skull Cavern planner, iOS `SkullCavernView`, `SkullCavernRows`, `SkullCavernBannerView`,
 * `SkullCavernLuckPicker`, `SkullCavernCountRowView` and `SkullCavernEstimateCardView`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernViews.swift:11-262`, `CaveGuideFeature.swift:148-154`
 * at `034ccf35`) over ASV-573's [SkullCavernModel].
 */

/** The Skull Cavern screen's test tags (iOS accessibility identifiers, `caveGuide.skull.*` and `caveGuide.qi.*`). */
object SkullCavernTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.skull.list"
    const val BANNER: String = "caveGuide.skull.lockedBanner"

    /** The banner's visible "Skull Key" chip (a touch target; TalkBack reaches it as the banner's action). */
    const val BANNER_CHIP: String = "caveGuide.skull.lockedBanner.chip"
    const val LUCK: String = "caveGuide.skull.luck"
    const val ESTIMATE: String = "caveGuide.skull.estimate"
    const val FOOD_WARNING: String = "caveGuide.skull.foodWarning"

    /** The "How this is estimated" row (Android only: iOS's carries no identifier). */
    const val DISCLOSURE: String = "caveGuide.skull.disclosure"
    const val DISCLOSURE_TEXT: String = "caveGuide.skull.disclosure.text"

    /** iOS `Count.rawValue`: the count row's identifier suffix. */
    fun raw(count: Count): String = when (count) {
        Count.STAIRCASES -> "staircases"
        Count.CHERRY_BOMBS -> "cherryBombs"
        Count.BOMBS -> "bombs"
        Count.MEGA_BOMBS -> "megaBombs"
        Count.FOOD_SERVINGS -> "foodServings"
    }

    /** A count row (iOS `caveGuide.skull.<count raw>`). */
    fun count(count: Count): String = "caveGuide.skull.${raw(count)}"

    /** A count row's visible item chip (the label that opens the item). */
    fun chip(count: Count): String = "caveGuide.skull.${raw(count)}.chip"

    /** A count row's "+" button, a 44 dp touch target (TalkBack adjusts the row instead). */
    fun plus(count: Count): String = "caveGuide.skull.${raw(count)}.plus"

    /** A count row's "−" button, a 44 dp touch target. */
    fun minus(count: Count): String = "caveGuide.skull.${raw(count)}.minus"

    /** One of Mr. Qi's target rows (iOS `caveGuide.qi.<id>`). */
    fun qi(id: String): String = "caveGuide.qi.$id"
}

/** The words the Skull Cavern screen says beyond its model's (iOS string catalog keys). */
object SkullCavernStrings {
    val YOUR_KIT: String get() = tr("Your kit")

    /** The disclosure row's spoken value while it is open (iOS "Expanded"). */
    val EXPANDED: String get() = tr("Expanded")

    /** The disclosure row's spoken value while it is closed (iOS "Collapsed"). */
    val COLLAPSED: String get() = tr("Collapsed")

    /** The banner chip's and the banner action's name (iOS `"Open \(key.name)"`). */
    fun open(name: String): String = tr("Open %@", name)
}

/** The opener the model's constructor takes, set from composition and dropped on dispose (A22). */
private class SkullCavernOpeners {
    var openItem: ((String) -> Unit)? = null
}

/**
 * The Skull Cavern planner: bar "Skull Cavern" with the farm line (a pushed page carries no co-op chrome), then
 * `Patterns/List` over Qi's targets with the planner in the rows above them: the locked banner while the Mines' bottom
 * is not reached, "Your kit" (the luck picker and five steppers), the "Estimate" card, "Qi targets" and "Facts". While
 * the tables or the farm's rows load only the list's header draws (LANES rule 6). Not a `ReportableScreen` (LANES rule
 * 7, iOS `AppShellCoordinator.swift:2823`: no Cave Guide screen conforms): no Report button.
 */
@Composable
fun SkullCavernScreen(deps: ExploreDependencies, modifier: Modifier = Modifier) {
    SkullCavernScreen(rememberCaveGuideTables(deps), deps, modifier)
}

/** The planner over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun SkullCavernScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (SkullCavernModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(SkullCavernModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            SkullCavern(tables, deps, onModelBuilt, Modifier.weight(1f).fillMaxWidth().testTag(SkullCavernTags.LIST))
        }
    }
}

/**
 * The list. The search text, the open "Sort & filter" sheet and the open "How this is estimated" row are the screen's
 * saved state (A13); the luck picker keeps its own open flag (`StardewMenuButton`). The model is this visit's, built on
 * a scope keyed as it is ([rememberKeyedScope], A14, A18): a farm or co-op player switch builds a new model on a new
 * scope. Each time the screen comes into view it re-reads its saved choices ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload],
 * iOS `viewWillAppear`); the kit, today's luck and the Mines row are a flow, so a write made anywhere shows with nothing
 * to re-read. The opener is set in a [DisposableEffect] and cleared, by identity, when the screen leaves (A22). Writes
 * run on the screen's own scope through [launchEdit] (A13), looking the player up at write time (A20, the model's).
 * `StardewListScreen` holds the scroll across Back itself.
 *
 * The list is called once, whatever has loaded, so its saved scroll keeps one place from the header-only first frame to
 * the rows.
 */
@Composable
private fun SkullCavern(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    onModelBuilt: (SkullCavernModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var showsHowEstimated by rememberSaveable { mutableStateOf(false) }
    val farmId by remember(deps.farmStore) { deps.farmStore.currentFarmId() }.collectAsState(initial = null)
    val id = farmId
    val player = rememberChecklistPlayer()
    val scope = rememberCoroutineScope()
    val model: SkullCavernModel? = if (tables != null && id != null) {
        val modelScope = rememberKeyedScope(tables, id, player, deps.farmStore, deps.listDisplayOptions)
        val openers = remember(id) { SkullCavernOpeners() }
        val built = remember(tables, id, player, deps.farmStore, deps.listDisplayOptions) {
            SkullCavernModel(
                tables = tables,
                store = deps.farmStore,
                farmId = id,
                player = player,
                displayOptions = deps.listDisplayOptions,
                scope = modelScope,
                openItem = { itemId -> openers.openItem?.invoke(itemId) },
            ).also { model ->
                model.search.value = search
                onModelBuilt(model)
            }
        }
        LaunchedEffect(built, search) { built.search.value = search }
        LifecycleResumeEffect(built) {
            built.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        DisposableEffect(built) {
            val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
            openers.openItem = openItem
            onDispose { if (openers.openItem === openItem) openers.openItem = null }
        }
        built
    } else {
        null
    }
    val state: SkullCavernState? = if (model != null) model.state.collectAsState().value else null
    val changedCount = if (model != null) {
        val options by model.menu.options.collectAsState()
        remember(model, options) { model.menu.layout().changedCount }
    } else {
        0
    }
    StardewListScreen(
        placeholder = SkullCavernModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = changedCount,
        onOpenSheet = { sheetOpen = true },
        modifier = modifier,
    ) {
        // LANES rule 6: the header alone until the farm's rows are read.
        if (model != null && state != null && state.isLoaded) {
            skullRows(
                model = model,
                state = state,
                showsHowEstimated = showsHowEstimated,
                onToggleHowEstimated = { showsHowEstimated = !showsHowEstimated },
                // Edits, not check-offs (LANES rule 17; iOS writes the kit and luck past its check-off wrapper).
                onStep = { count, up -> scope.launchEdit { if (up) model.increment(count) else model.decrement(count) } },
                onLuck = { tier -> scope.launchEdit { model.setLuck(tier) } },
                onEmptyState = { empty ->
                    model.resolve(empty)
                    // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
                    search = model.search.value
                },
            )
        }
    }
    if (sheetOpen && model != null) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/** The rows under the header (iOS `SkullCavernRows`). */
private fun LazyListScope.skullRows(
    model: SkullCavernModel,
    state: SkullCavernState,
    showsHowEstimated: Boolean,
    onToggleHowEstimated: () -> Unit,
    onStep: (Count, up: Boolean) -> Unit,
    onLuck: (LuckTier) -> Unit,
    onEmptyState: (ListEmptyState) -> Unit,
) {
    val banner = state.lockedBanner
    if (banner != null) {
        item(key = "caveGuide.skull.banner") {
            Box(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
                SkullBanner(banner, model.skullKey, model::openItem)
            }
        }
    }
    item(key = "caveGuide.skull.plank.kit") { StardewPlank(StardewPlankForm.Plain(SkullCavernStrings.YOUR_KIT)) }
    item(key = "caveGuide.skull.kit") {
        Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            SkullLuckPicker(model.luckChoices, state.kit.luck, state.luckText, onLuck)
            StardewColumnsGrid(inset = 0.dp) {
                state.countRows.forEach { row ->
                    SkullCountRow(
                        row = row,
                        onStep = { up -> onStep(row.count, up) },
                        onOpen = { model.open(row) },
                        modifier = Modifier.testTag(SkullCavernTags.count(row.count)),
                    )
                }
            }
        }
    }
    item(key = "caveGuide.skull.estimate") {
        Box(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            SkullEstimateCard(state.estimate, showsHowEstimated, onToggleHowEstimated)
        }
    }
    item(key = "caveGuide.skull.plank.qi") { StardewPlank(StardewPlankForm.Plain(SkullCavernModel.QI_TARGETS_TITLE)) }
    item(key = "caveGuide.skull.qi") {
        Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            state.qiEmptyState?.let { empty -> StardewListEmptyState(empty, onClick = { onEmptyState(empty) }) }
            StardewColumnsGrid(inset = 0.dp) {
                state.qiRows.forEach { row ->
                    // iOS passes `detail:` (the badge), which is drawn and spoken; the row opens nothing.
                    StardewRow(
                        title = row.title,
                        subtitle = row.subtitle,
                        accessory = StardewRowAccessory.None,
                        detail = row.badge,
                        modifier = Modifier.testTag(SkullCavernTags.qi(row.id)),
                    )
                }
            }
        }
    }
    if (model.facts.isNotEmpty()) {
        item(key = "caveGuide.skull.plank.facts") { StardewPlank(StardewPlankForm.Plain(SkullCavernModel.FACTS_TITLE)) }
        item(key = "caveGuide.skull.facts") {
            Box(Modifier.stardewRowInset()) {
                StardewCard {
                    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
                        model.facts.forEach { fact -> Text(fact, style = StardewTheme.textStyle(StardewTextRole.Body)) }
                    }
                }
            }
        }
    }
}

/**
 * "Reach the bottom of the Mines for the Skull Key" with the Skull Key's chip (iOS `SkullCavernBannerView`). One
 * TalkBack stop named [text]: the chip is the banner's "Open Skull Key" custom action, and stays a visible 44 dp button.
 */
@Composable
private fun SkullBanner(text: String, key: SkullCavernModel.SkullKey?, open: (String) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = Modifier
            .testTag(SkullCavernTags.BANNER)
            .fillMaxWidth()
            .background(StardewTheme.colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = text
                if (key != null) {
                    customActions = listOf(CustomAccessibilityAction(SkullCavernStrings.open(key.name)) { open(key.id); true })
                }
            }
            .padding(StardewSpace.xs),
    ) {
        Text(text, style = StardewTheme.textStyle(StardewTextRole.Body))
        if (key != null) FinderChip(key.name, { open(key.id) }, Modifier.testTag(SkullCavernTags.BANNER_CHIP))
    }
}

/**
 * Today's luck (iOS `SkullCavernLuckPicker`): a menu of the five tiers in the rules table's own words, the picked tier
 * ticked (R3: a menu, not an inline control). The menu's button is `StardewMenuButton` named "Luck today", its state
 * the tier's label; the label is also drawn beside it, as iOS draws it at the row's trailing end. The drop-down keeps
 * itself inside the window (below the button, above it when there is no room).
 */
@Composable
private fun SkullLuckPicker(
    choices: List<SkullCavernModel.LuckChoice>,
    picked: LuckTier,
    luckText: String,
    onLuck: (LuckTier) -> Unit,
) {
    val colors = StardewTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .background(colors.surfaceRow)
            .padding(horizontal = StardewSpace.xs),
    ) {
        StardewMenuButton(
            title = SkullCavernModel.LUCK_TITLE,
            options = choices.map { StardewMenuOption(it.tier.raw, it.label, isChosen = it.tier == picked) },
            value = luckText,
            onChoose = { raw -> choices.firstOrNull { it.tier.raw == raw }?.let { onLuck(it.tier) } },
            modifier = Modifier.testTag(SkullCavernTags.LUCK),
        )
        Spacer(Modifier.weight(1f))
        // Drawn only: the button above already speaks the value.
        Text(
            luckText,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary),
            modifier = Modifier.semantics { hideFromAccessibility() },
        )
    }
}

/**
 * One count (iOS `SkullCavernCountRowView`): the item's chip (it opens the item) or "Food servings", the count, and a
 * stepper, at least 44 dp tall. One TalkBack stop, as iOS's adjustable element: named by the item, its state the count,
 * adjusted by the stepper card's slider gestures (`setProgress`, [StardewStepperCard.place]); "Open <item>" is its one
 * custom action. The chip and the − / + buttons stay for touch only. It is [StardewStepperCard]'s own look, tags and
 * slider, drawn here because that card has one text and no chip or extra action.
 */
@Composable
internal fun SkullCountRow(
    row: SkullCavernModel.CountRow,
    onStep: (up: Boolean) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // As iOS's `Stepper(onIncrement:onDecrement:)` (no range): neither end is ever disabled (D1, as `PrizeShopStepperRow`).
    // A step past 0 or 999 changes nothing: the model clamps. The slider always sits mid-range, so both directions step.
    val place = StardewStepperCard.place(canDecrement = true, canIncrement = true)
    fun step(up: Boolean): Boolean {
        onStep(up)
        return true
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
            .background(StardewTheme.colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = row.title
                stateDescription = row.value.toString()
                progressBarRangeInfo = ProgressBarRangeInfo(current = place, range = 0f..2f, steps = 1)
                setProgress { target ->
                    when {
                        target > place -> step(up = true)
                        target < place -> step(up = false)
                        else -> false
                    }
                }
                if (row.itemId != null) {
                    customActions = row.actionNames.map { name -> CustomAccessibilityAction(name) { onOpen(); true } }
                }
            }
            .padding(horizontal = StardewSpace.xs),
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (row.itemId != null) {
                FinderChip(row.title, onOpen, Modifier.testTag(SkullCavernTags.chip(row.count)))
            } else {
                Text(row.title, style = StardewTheme.textStyle(StardewTextRole.Body))
            }
        }
        Text(row.value.toString(), style = StardewTheme.textStyle(StardewTextRole.RowTitle))
        StepButton("−", SkullCavernTags.minus(row.count)) { onStep(false) }
        StepButton("+", SkullCavernTags.plus(row.count)) { onStep(true) }
    }
}

/** The − / + button: [StardewStepperCard]'s look, 44 dp square, no ripple (D3); never disabled (D1). */
@Composable
private fun StepButton(sign: String, tag: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(StardewNamedSize.Button.minimumHeight)
            .testTag(tag)
            .background(StardewTheme.colors.fillButton, RoundedCornerShape(StardewRadius.field))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Text(sign, style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textOnFill))
    }
}

/**
 * The output card (iOS `SkullCavernEstimateCardView`): "Estimate", the floor and the caption, one TalkBack stop named
 * "Estimate: Floor N" whose state is the caption; the breakdown lines, the food warning, and "How this is estimated"
 * opening under itself. iOS's row passes `value:` ("Expanded" / "Collapsed"), which is spoken only: the arrow points
 * down while open and the state is the row's state description, never drawn as text.
 */
@Composable
private fun SkullEstimateCard(card: SkullCavernModel.EstimateCard, showsHowEstimated: Boolean, onToggle: () -> Unit) {
    val colors = StardewTheme.colors
    StardewCard {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                modifier = Modifier.testTag(SkullCavernTags.ESTIMATE).clearAndSetSemantics {
                    contentDescription = card.accessibilityLabel
                    stateDescription = card.caption
                },
            ) {
                Text(card.title, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
                Text(card.floorText, style = StardewTheme.textStyle(StardewTextRole.SectionHeader))
                Text(card.caption, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary))
            }
            card.breakdown.forEach { line -> Text(line, style = StardewTheme.textStyle(StardewTextRole.Body)) }
            card.foodWarning?.let { warning ->
                Text(
                    warning,
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    modifier = Modifier.testTag(SkullCavernTags.FOOD_WARNING),
                )
            }
            val spoken = if (showsHowEstimated) SkullCavernStrings.EXPANDED else SkullCavernStrings.COLLAPSED
            StardewRow(
                title = card.disclosureTitle,
                arrowPointsDown = showsHowEstimated,
                onOpen = onToggle,
                modifier = Modifier.testTag(SkullCavernTags.DISCLOSURE).semantics { stateDescription = spoken },
            )
            if (showsHowEstimated) {
                Text(
                    card.disclosureText,
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    modifier = Modifier.testTag(SkullCavernTags.DISCLOSURE_TEXT),
                )
            }
        }
    }
}
