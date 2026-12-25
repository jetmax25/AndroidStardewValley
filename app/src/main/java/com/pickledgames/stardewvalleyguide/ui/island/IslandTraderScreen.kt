package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.IslandTraderModel
import com.pickledgames.stardewvalleyguide.island.IslandTraderModel.Chip
import com.pickledgames.stardewvalleyguide.island.IslandTraderModel.Picks
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.askBubblePadding
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/** The Island Trader's test tags (iOS `accessibilityIdentifier("island.trader.…")`). */
object IslandTraderTags {
    const val TRADE: String = "island.trader.trade"
    const val WANT: String = "island.trader.want"
    const val FORWARD: String = "island.trader.forward"
    const val ITEM: String = "island.trader.item"
    const val HAVE: String = "island.trader.have"

    /** A reverse answer's row. */
    fun reverse(id: String): String = "island.trader.reverse.$id"

    /** A trade's row in "All trades". */
    fun row(id: String): String = "island.trader.row.$id"
}

/**
 * The Island Trader (ASV-588): iOS `IslandFeatureFactory.makeTrader`, `IslandTraderView` and `IslandTraderRows`
 * (`Packages/IslandFeature/Sources/IslandFeature/IslandFeature.swift:98-103`, `IslandTraderViews.swift:1-285` at
 * `034ccf35`) over ASV-584's [IslandTraderModel] and the group's one [IslandSource] ([rememberIslandHolder]), whose
 * snapshot gives the farm's day.
 *
 * The bar "Island Trader" with the farm line, no co-op chrome, no Report button, no "Sort & filter" and no search
 * ([IslandPage]; the trader is not a list and iOS gives it no menu). Then the three planks: "What do I need?" (the Trade
 * menu, the Want stepper and the result card), "What can I get?" (the Item menu, the "I have" field and its answers)
 * and "All trades". The four picks are saved state (A13) and nothing is written to the store (iOS keeps them in memory:
 * the trader's controls are not check-offs). While the source loads only the bar draws (LANES rule 6).
 */
@Composable
fun IslandTraderScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberIslandHolder(deps, tab)
    IslandTraderScreen(holder.source.collectAsState().value, deps, modifier, loadFailed = holder.loadFailed.collectAsState().value)
}

/** The page over [source] (null while it loads): the route's, or a test's over fixture tables. */
@Composable
internal fun IslandTraderScreen(
    source: IslandSource?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    loadFailed: Boolean = false,
    /** Runs each time a model is built: a test counts them (one per visit) and reads the model. */
    onModelBuilt: (IslandTraderModel) -> Unit = {},
) {
    IslandPage(IslandTraderModel.SCREEN_NAME, loadFailed, modifier) { list ->
        if (source != null) IslandTrader(source, deps, onModelBuilt, list)
    }
}

/** The picks as saved state (A13): the two ids ("" for none), the wanted count and the count held. */
private val PicksSaver = listSaver<Picks, Any>(
    save = { listOf(it.tradeId.orEmpty(), it.want, it.itemId.orEmpty(), it.have) },
    restore = {
        Picks(
            tradeId = (it[0] as String).ifEmpty { null },
            want = it[1] as Int,
            itemId = (it[2] as String).ifEmpty { null },
            have = it[3] as Int,
        )
    },
)

/**
 * The planks over [source]. The model is this visit's (it holds nothing but the tables, so it needs no scope); the chip
 * opener is set in a [DisposableEffect] and dropped, by identity, when the page leaves (A22). The page waits for the
 * source's first snapshot, which holds the farm's day.
 */
@Composable
private fun IslandTrader(source: IslandSource, deps: ExploreDependencies, onModelBuilt: (IslandTraderModel) -> Unit, modifier: Modifier) {
    val model = remember(source) { IslandTraderModel.of(source).also(onModelBuilt) }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(model) {
        val openItem: (String) -> Unit = { id -> currentDeps.openItem(id) }
        model.openItem = openItem
        onDispose { if (model.openItem === openItem) model.openItem = null }
    }
    val context = source.snapshots.collectAsState().value?.context ?: return
    var picks by rememberSaveable(stateSaver = PicksSaver) { mutableStateOf(model.initialPicks) }
    val state = remember(model, picks, context, LocalConfiguration.current) { model.state(picks, context) }
    TraderRows(model, state, onPicks = { picks = it }, modifier)
}

/** What the trader draws, as its own composable so a test can host it over a model (iOS `IslandTraderRows`). */
@Composable
internal fun TraderRows(model: IslandTraderModel, state: IslandTraderModel.State, onPicks: (Picks) -> Unit, modifier: Modifier = Modifier) {
    val picks = state.picks
    val list = rememberLazyListState()
    LazyColumn(modifier.closesKeyboardOnDrag(list.interactionSource), state = list, contentPadding = askBubblePadding()) {
        item(key = "island.trader.forwardPlank") { StardewPlank(StardewPlankForm.Plain(IslandTraderModel.FORWARD_TITLE)) }
        item(key = "island.trader.forwardBody") {
            Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
                IslandMenuRow(
                    title = IslandTraderModel.TRADE_TITLE,
                    value = state.selectedTradeTitle,
                    tag = IslandTraderTags.TRADE,
                    choices = state.tradeRows.map { row -> row.title to { onPicks(picks.copy(tradeId = row.id)) } },
                )
                IslandStepperRow(
                    title = IslandTraderModel.WANT_TITLE,
                    value = picks.want,
                    onStep = { up -> onPicks(picks.copy(want = model.setWant(picks.want + if (up) 1 else -1))) },
                )
                IslandResultCard(state.forwardText, state.forwardChips, IslandTraderTags.FORWARD, model::open)
            }
        }
        item(key = "island.trader.reversePlank") { StardewPlank(StardewPlankForm.Plain(IslandTraderModel.REVERSE_TITLE)) }
        item(key = "island.trader.reverseBody") {
            Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
                IslandMenuRow(
                    title = IslandTraderModel.ITEM_TITLE,
                    value = state.haveItemName,
                    tag = IslandTraderTags.ITEM,
                    choices = state.giveItems.map { item -> item.name to { onPicks(picks.copy(itemId = item.itemId)) } },
                )
                IslandNumberRow(IslandTraderModel.HAVE_TITLE, picks.have) { onPicks(picks.copy(have = model.setHave(it))) }
                state.reverseRows.forEach { row ->
                    IslandChipLineView(
                        text = row.text,
                        chips = listOf(row.chip),
                        tag = IslandTraderTags.reverse(row.id),
                        open = model::open,
                    )
                }
            }
        }
        item(key = "island.trader.tradesPlank") { StardewPlank(StardewPlankForm.Plain(IslandTraderModel.TRADES_TITLE)) }
        item(key = "island.trader.tradesBody") {
            Column(Modifier.stardewRowInset()) {
                state.tradeRows.forEach { row ->
                    IslandChipLineView(
                        text = row.title,
                        detail = row.detail,
                        badge = row.availability,
                        chips = row.chips,
                        tag = IslandTraderTags.row(row.id),
                        open = model::open,
                    )
                }
            }
        }
        item(key = "island.trader.end") { Spacer(Modifier.height(StardewSpace.m)) }
    }
}

/**
 * A picker row (iOS `IslandMenuRow`): the [title], the picked [value] trailing, on the row's glass, at least 44 dp tall.
 * One TalkBack stop, a button named [title] with [value] as its state; a tap opens a drop-down of [choices] (words and
 * what picking one does), which iOS's `Menu` draws without a check mark.
 */
@Composable
internal fun IslandMenuRow(
    title: String,
    value: String,
    tag: String,
    choices: List<Pair<String, () -> Unit>>,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier.padding(vertical = StardewRowMetric.gap / 2)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier
                .testTag(tag)
                .fillMaxWidth()
                .defaultMinSize(minHeight = IslandMetric.target)
                .background(StardewTheme.colors.surfaceRow)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                    expanded = true
                }
                .clearAndSetSemantics {
                    contentDescription = title
                    stateDescription = value
                    role = Role.Button
                    onClick { expanded = true; true }
                }
                .padding(horizontal = StardewSpace.xs),
        ) {
            Text(title, style = StardewTheme.textStyle(StardewTextRole.Body))
            Spacer(Modifier.weight(1f))
            Text(
                value,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary),
                textAlign = TextAlign.End,
            )
        }
        if (expanded) {
            Popup(alignment = Alignment.TopEnd, onDismissRequest = { expanded = false }, properties = PopupProperties(focusable = true)) {
                Column(
                    Modifier
                        .width(IntrinsicSize.Max)
                        .background(StardewTheme.colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                        // A long list (every item the trader takes) scrolls, as iOS's menu does.
                        .verticalScroll(rememberScrollState()).clearOfAskBubble()
                        .padding(vertical = StardewSpace.xs),
                ) {
                    choices.forEach { (choice, pick) ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                ) {
                                    expanded = false
                                    pick()
                                }
                                .padding(horizontal = StardewSpace.l, vertical = StardewSpace.s),
                        ) {
                            Text(choice, style = StardewTheme.textStyle(StardewTextRole.Body))
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Want count (iOS `IslandStepperRow`) as the design system's [StardewStepperCard]: "Want: N" with − and +; one
 * TalkBack stop named [title] whose value is the count, adjusted by Increase and Decrease. The count stays within
 * 1…[IslandTraderModel.MAX_WANT] (iOS clamps in `setWant`), so the buttons dim at either end.
 */
@Composable
internal fun IslandStepperRow(title: String, value: Int, onStep: (up: Boolean) -> Unit, modifier: Modifier = Modifier) {
    StardewStepperCard(
        text = "$title: $value",
        name = title,
        value = value.toString(),
        canDecrement = value > 1,
        canIncrement = value < IslandTraderModel.MAX_WANT,
        onStep = onStep,
        modifier = modifier.testTag(IslandTraderTags.WANT).padding(vertical = StardewRowMetric.gap / 2),
    )
}

/** The text of the "I have" field for [value]: empty at 0, so typing never lands beside a drawn 0 (iOS `IslandNumberRow.text`). */
internal fun islandHaveText(value: Int): String = if (value == 0) "" else value.toString()

/** What typing [text] sets "I have" to: its digits only, the first four, and an empty field is 0 (iOS `IslandNumberRow.text` setter). */
internal fun islandHaveValue(text: String): Int = text.filter { it.isDigit() }.take(HAVE_DIGITS).toIntOrNull() ?: 0

/** The most digits "I have" takes (iOS `prefix(4)`). */
private const val HAVE_DIGITS = 4

/** The "I have" field's prompt (iOS `TextField("0", …)`). */
internal const val HAVE_PROMPT: String = "0"

/**
 * "I have" (iOS `IslandNumberRow`): the [title] and a number field, its prompt "0", digits only and at most four; each
 * edit goes to [onSet] as the count ([islandHaveValue]). The field is at least 88 by 44 dp.
 */
@Composable
internal fun IslandNumberRow(title: String, value: Int, modifier: Modifier = Modifier, onSet: (Int) -> Unit) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textPrimary, textAlign = TextAlign.End)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = IslandMetric.target)
            .background(colors.surfaceRow)
            .padding(horizontal = StardewSpace.xs),
    ) {
        Text(title, style = StardewTheme.textStyle(StardewTextRole.Body))
        Spacer(Modifier.weight(1f))
        BasicTextField(
            value = islandHaveText(value),
            onValueChange = { onSet(islandHaveValue(it)) },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(colors.textPrimary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.testTag(IslandTraderTags.HAVE).semantics { contentDescription = title },
            decorationBox = { field ->
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier.defaultMinSize(minWidth = IslandMetric.target * 2, minHeight = IslandMetric.target),
                ) {
                    if (value == 0) Text(HAVE_PROMPT, style = style.copy(color = colors.textSecondary))
                    field()
                }
            },
        )
    }
}

/** The forward result (iOS `IslandResultCard`): one card with the answer and the trade's two item chips. */
@Composable
internal fun IslandResultCard(text: String, chips: List<Chip>, tag: String, open: (String) -> Unit, modifier: Modifier = Modifier) {
    StardewCard(modifier.padding(top = StardewSpace.xs).testTag(tag)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs), modifier = Modifier.fillMaxWidth()) {
            Text(text, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            IslandFlow(spacing = StardewSpace.xs) {
                chips.forEach { chip -> IslandChip(chip.name) { open(chip.itemId) } }
            }
        }
    }
}

/**
 * A line of text (with an optional second line and badge) and its item chips: a trade, or a reverse answer (iOS
 * `IslandChipLineView`). One TalkBack stop (R2) labelled "text, detail, badge" whose custom actions are "Open <item>"
 * per chip, in drawn order; the drawn chips stay for touch, cleared from TalkBack.
 */
@Composable
internal fun IslandChipLineView(
    text: String,
    chips: List<Chip>,
    tag: String,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    badge: String? = null,
) {
    val label = listOfNotNull(text, detail, badge).joinToString(", ")
    IslandChipLineContent(
        text, detail, badge, chips, open,
        modifier
            .testTag(tag)
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = IslandMetric.target)
            .background(StardewTheme.colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = label
                customActions = chips.map { chip -> CustomAccessibilityAction(chip.actionName) { open(chip.itemId); true } }
            }
            .padding(StardewSpace.xs),
    )
}

/** What a chip line draws: the text, the second line, the badge and the chips (iOS `IslandChipLineContent`). */
@Composable
internal fun IslandChipLineContent(
    text: String,
    detail: String?,
    badge: String?,
    chips: List<Chip>,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs), modifier = modifier) {
        Text(text, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
        if (detail != null) {
            Text(detail, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary))
        }
        if (badge != null) Text(badge, style = StardewTheme.textStyle(StardewTextRole.Body))
        IslandFlow(spacing = StardewSpace.xs) {
            chips.forEach { chip -> IslandChip(chip.name) { open(chip.itemId) } }
        }
    }
}
