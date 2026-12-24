package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.PrepChecklistModel
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * ASV-571: the prep checklist, iOS `MinesPrepView`, `MinesPrepRowView`, `MinesPrepRemoveButton` and
 * `CaveGuideListHostingController` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesFinderViews.swift:137-225,
 * 258-281`, `CaveGuideFeature.swift:311-345` at `034ccf35`) over ASV-568's [PrepChecklistModel].
 */

/** The prep checklist's test tags (iOS accessibility identifiers, `caveGuide.prep.*`). */
object PrepChecklistTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.prep.list"
    const val RESET: String = "caveGuide.prep.reset"
    const val ADD: String = "caveGuide.prep.add"

    /** The "Add an item" alert, its field and its buttons (Android only). */
    const val PROMPT: String = "caveGuide.prep.prompt"
    const val PROMPT_FIELD: String = "caveGuide.prep.prompt.item"
    const val PROMPT_ADD: String = "caveGuide.prep.prompt.add"
    const val PROMPT_CANCEL: String = "caveGuide.prep.prompt.cancel"

    /** A row (iOS `caveGuide.prep.<row id>`: `item.<id>` or `custom.<line>`). */
    fun row(rowId: String): String = "caveGuide.prep.$rowId"

    /** A custom line's remove button (Android only: iOS's carries no identifier). */
    fun remove(rowId: String): String = "caveGuide.prep.remove.$rowId"
}

/** The words the prep checklist says beyond its model's (iOS string catalog keys). */
object PrepChecklistStrings {
    val RESET: String get() = tr("Reset")
    val ADD_AN_ITEM: String get() = tr("Add an item")
    val ITEM: String get() = tr("Item")
    val ADD: String get() = tr("Add")
    val CANCEL: String get() = tr("Cancel")
}

/**
 * The prep checklist (pushed on any tab; it pushes nothing itself): bar "Prep checklist" with the farm line (a pushed page carries no co-op chrome), then
 * `Patterns/List`: "Search prep items", "Sort & filter" (in-game / A–Z, and Completed), a **Reset** button, a plank per
 * category (its one-line purpose, a checkbox row per item) and "Your items" last (a row per own line with a remove
 * button, then "Add an item"), or the shared empty-state row. While the tables or the farm's rows load only the list's
 * header draws (LANES rule 6). Not a `ReportableScreen` (LANES rule 7): no Report button.
 */
@Composable
fun PrepChecklistScreen(deps: ExploreDependencies, modifier: Modifier = Modifier) {
    PrepChecklistScreen(rememberCaveGuideTables(deps), deps, modifier)
}

/** The prep checklist over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun PrepChecklistScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (PrepChecklistModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(PrepChecklistModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            PrepChecklist(tables, deps, onModelBuilt, Modifier.weight(1f).fillMaxWidth().testTag(PrepChecklistTags.LIST))
        }
    }
}

/**
 * The list. The search text is the screen's saved state (A13), pushed into the model. The model is this visit's, built
 * on a scope keyed as it is ([rememberKeyedScope], A14, A18); its rows follow the current farm through the store's
 * flow. A box, an add, a removal and **Reset** run on the screen's own scope through [launchEdit] and stay on the page
 * (iOS stays; the write never waits on, or is cancelled by, a model's scope). Each time the screen comes into view it
 * re-reads its saved choices ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload], iOS
 * `viewWillAppear`). The opener is set in a [DisposableEffect] and cleared, by identity, when the screen leaves (A22).
 * The "Add an item" alert's state is saved ([adding], [newLine]).
 */
@Composable
private fun PrepChecklist(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    onModelBuilt: (PrepChecklistModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var newLine by rememberSaveable { mutableStateOf("") }
    val player = rememberChecklistPlayer()
    if (tables == null) {
        PrepHeader(search, { search = it }, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    val modelScope = rememberKeyedScope(tables, player, deps.farmStore, deps.listDisplayOptions)
    val model = remember(tables, player, deps.farmStore, deps.listDisplayOptions) {
        PrepChecklistModel.of(tables, deps.farmStore, player, deps.listDisplayOptions, modelScope).also {
            it.search.value = search
            onModelBuilt(it)
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    LifecycleResumeEffect(model) {
        model.menu.reload()
        onPauseOrDispose { }
    }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(model) {
        val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
        model.openItem = openItem
        onDispose { if (model.openItem === openItem) model.openItem = null }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) {
        PrepHeader(search, { search = it }, modifier)
        return
    }
    val options by model.menu.options.collectAsState()
    val layout = remember(model, options) { model.menu.layout() }
    StardewListScreen(
        placeholder = PrepChecklistModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        emptyState = state.emptyState,
        onEmptyState = { empty ->
            model.resolve(empty)
            // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
            search = model.search.value
        },
        modifier = modifier,
    ) {
        item(key = "caveGuide.prep.reset") {
            // An edit (iOS `viewModel.reset()`, not a check-off, LANES rule 17).
            StardewButton(
                title = PrepChecklistStrings.RESET,
                onClick = { scope.launchEdit { model.reset() } },
                modifier = Modifier
                    .padding(start = StardewSpace.m, end = StardewSpace.m, bottom = StardewSpace.m)
                    .testTag(PrepChecklistTags.RESET),
            )
        }
        state.sections.forEach { section ->
            item(key = "caveGuide.prep.plank.${section.id}") { StardewPlank(StardewPlankForm.Plain(section.title)) }
            section.purpose?.let { purpose ->
                item(key = "caveGuide.prep.purpose.${section.id}") { StardewCenteredRow(purpose, Modifier.stardewRowInset()) }
            }
            // A category can list an item another does; the section id keeps each row's key its own.
            stardewColumnItems(section.rows, "prep.${section.id}", key = { "caveGuide.prep.${section.id}.${it.id}" }) { row, _ ->
                PrepRow(
                    row = row,
                    sprite = row.itemId?.let { ItemSprite.of(tables.items, it, row.title) },
                    // A check-off (iOS counts the box through its wrapper, LANES rule 17): the
                    // completion flag is written, nothing else.
                    onToggle = { scope.launchEdit { model.toggle(row) } },
                    onOpen = { itemId -> model.openItem(itemId) },
                    // An edit, not a check-off (iOS `viewModel.removeCustomItem`, past the wrapper).
                    onRemove = { line -> scope.launchEdit { model.removeCustomItem(line) } },
                    modifier = Modifier.stardewRowInset(),
                )
            }
            if (section.purpose == null) {
                item(key = "caveGuide.prep.add") {
                    StardewRow(
                        title = PrepChecklistStrings.ADD_AN_ITEM,
                        accessory = StardewRowAccessory.InPlace,
                        onOpen = { newLine = ""; adding = true },
                        modifier = Modifier.stardewRowInset().testTag(PrepChecklistTags.ADD),
                    )
                }
            }
            item(key = "caveGuide.prep.gap.${section.id}") { Box(Modifier.padding(bottom = StardewSpace.m)) }
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
    if (adding) {
        AddItemPrompt(
            text = newLine,
            onTextChange = { newLine = it },
            onAdd = {
                val line = newLine
                adding = false
                // An edit (iOS `viewModel.addCustomItem(newLine)`, not a check-off).
                scope.launchEdit { model.addCustomItem(line) }
            },
            onCancel = { adding = false },
        )
    }
}

/** The list's header alone, while the tables or the first read of the farm's rows load (LANES rule 6). */
@Composable
private fun PrepHeader(search: String, onSearchChange: (String) -> Unit, modifier: Modifier) {
    StardewListScreen(
        placeholder = PrepChecklistModel.PLACEHOLDER,
        search = search,
        onSearchChange = onSearchChange,
        changedCount = 0,
        onOpenSheet = {},
        modifier = modifier,
    ) {}
}

/**
 * One prep row, one TalkBack stop (iOS `MinesPrepRowView`, R2). A suggested item: the box checks it, the row opens the
 * item. A custom line: the row checks it, a 44 dp button removes it, hidden from TalkBack, and "Remove <line>" is a
 * custom action on the row (after the box's "Mark done"), so the row stays one stop.
 */
@Composable
internal fun PrepRow(
    row: PrepChecklistModel.Row,
    sprite: String?,
    onToggle: () -> Unit,
    onOpen: (itemId: String) -> Unit,
    onRemove: (line: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val kind = row.kind) {
        is PrepChecklistModel.Row.Kind.Suggested -> StardewRow(
            title = row.title,
            sprite = sprite,
            showsSprite = true,
            isChecked = row.isChecked,
            onToggle = onToggle,
            onOpen = { onOpen(kind.itemId) },
            modifier = modifier.testTag(PrepChecklistTags.row(row.id)),
        )
        is PrepChecklistModel.Row.Kind.Custom -> Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            StardewRow(
                title = row.title,
                isChecked = row.isChecked,
                accessory = StardewRowAccessory.InPlace,
                onToggle = onToggle,
                onOpen = onToggle,
                actions = listOf(
                    CustomAccessibilityAction(PrepChecklistModel.removeActionName(kind.line)) { onRemove(kind.line); true },
                ),
                modifier = Modifier.weight(1f).testTag(PrepChecklistTags.row(row.id)),
            )
            PrepRemoveButton(onClick = { onRemove(kind.line) }, modifier = Modifier.testTag(PrepChecklistTags.remove(row.id)))
        }
    }
}

/**
 * A custom line's "Remove": a 44 dp square on the row's glass (iOS `MinesPrepRemoveButton`). Hidden from TalkBack, which
 * has the row's "Remove <line>" action; a touch still reaches it (the semantics are cleared before the click, as the
 * Set kills prompt's scrim).
 */
@Composable
internal fun PrepRemoveButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        // The tag sits after the padding and before the size: its bounds are the 44 dp square itself.
        modifier = Modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .then(modifier)
            .size(StardewRowMetric.minimumSide)
            .background(colors.surfaceRow)
            .clearAndSetSemantics {}
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        // iOS `minus.circle`: a ring with a bar across it, in the text colour, `s` in from the square's edge.
        Canvas(Modifier.padding(StardewSpace.s).fillMaxSize()) {
            val stroke = 1.5.dp.toPx()
            drawCircle(colors.textPrimary, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
            val bar = size.width * 0.28f
            drawLine(
                colors.textPrimary,
                Offset(center.x - bar, center.y),
                Offset(center.x + bar, center.y),
                strokeWidth = stroke,
            )
        }
    }
}

/**
 * "Add an item" (iOS the screen's `.alert`): the "Item" field, **Add** and **Cancel**. Add hands the text to the model,
 * which trims it and keeps nothing empty or already listed; Cancel and Back close it; a tap on the scrim does nothing,
 * as iOS's alert keeps until a button is tapped. A window-level modal drawn as the Kill goals "Set kills" prompt is
 * (ASV-445): a full-window Compose [Dialog] with its own scrim and an opaque `surfaceOnArt` card, not Material's
 * `AlertDialog` (whose text field never let Robolectric's Compose test go idle, ASV-303).
 */
@Composable
private fun AddItemPrompt(text: String, onTextChange: (String) -> Unit, onAdd: () -> Unit, onCancel: () -> Unit) {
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
        val fieldStyle = body.copy(color = colors.textOnFill)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            // The scrim: TalkBack never stops on it, and a tap on it does nothing.
            Box(
                Modifier
                    .matchParentSize()
                    .background(PROMPT_SCRIM)
                    .clearAndSetSemantics {}
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                modifier = Modifier
                    .padding(StardewSpace.xl)
                    .widthIn(max = PROMPT_MAX_WIDTH)
                    .fillMaxWidth()
                    .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                    .pointerInput(Unit) { detectTapGestures {} }
                    .semantics { paneTitle = PrepChecklistStrings.ADD_AN_ITEM }
                    .testTag(PrepChecklistTags.PROMPT)
                    .padding(StardewSpace.l),
            ) {
                Text(
                    PrepChecklistStrings.ADD_AN_ITEM,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textPrimary),
                    modifier = Modifier.semantics { heading() },
                )
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    textStyle = fieldStyle,
                    cursorBrush = SolidColor(colors.textOnFill),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(PrepChecklistTags.PROMPT_FIELD)
                        .semantics { contentDescription = PrepChecklistStrings.ITEM },
                    decorationBox = { field ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
                                .background(colors.fillButton, RoundedCornerShape(StardewRadius.field))
                                .padding(horizontal = StardewSpace.s),
                        ) {
                            if (text.isEmpty()) Text(PrepChecklistStrings.ITEM, style = fieldStyle, maxLines = 1)
                            field()
                        }
                    },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.s, Alignment.End),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onCancel, colors = buttonColors, modifier = Modifier.testTag(PrepChecklistTags.PROMPT_CANCEL)) {
                        Text(PrepChecklistStrings.CANCEL, style = buttonStyle)
                    }
                    TextButton(onClick = onAdd, colors = buttonColors, modifier = Modifier.testTag(PrepChecklistTags.PROMPT_ADD)) {
                        Text(PrepChecklistStrings.ADD, style = buttonStyle)
                    }
                }
            }
        }
    }
}

/** Behind the alert (Material's scrim: black at 32%). */
private val PROMPT_SCRIM = Color.Black.copy(alpha = 0.32f)

/** The alert's widest (an alert's width on a phone, never the whole tablet). */
private val PROMPT_MAX_WIDTH = 320.dp
