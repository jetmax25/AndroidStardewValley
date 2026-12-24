package com.pickledgames.stardewvalleyguide.ui.saveimport

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.saveimport.ImportCategory
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportEvent
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportHelp
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportPhase
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportPreview
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportUiState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/*
 * The Import from Save screen (ASV-486): iOS `SaveImportView` (`SaveImportViews.swift` 21-200 at `034ccf35`) and
 * `SaveImportCategoryView` (202-250) over ASV-491/492's `SaveImportModel`. The bar "Import from Save" with the farm
 * line (iOS `SaveImportHostingController.updateBar`), then one opaque `surfaceOnArt` panel per phase:
 *
 * - intro: the intro card, then the pick buttons and "Where are my saves?";
 * - reading: "Reading your save…" alone (also while a picked folder's children are listed, off the main thread);
 * - failed: the title and what to do, then the pick buttons;
 * - preview: the save's facts, a co-op save's Players card (ASV-487: the host, then one switch per farmhand that
 *   writes), one switch per changed category (with its names behind a show button), the informational rows (text,
 *   never a switch), the warnings, the not-tracked card, then Apply, Create and Cancel;
 * - up to date: the facts, "Already up to date", the informational and not-tracked cards, Create, Done, the pick buttons;
 * - applied: one card (the title, then the lines), Done, the pick buttons.
 *
 * Android has two pick buttons where iOS has one picker (see `SaveImportPickers.kt`). While an apply or a new farm is
 * written ([SaveImportUiState.applying]) Apply, Create, Cancel, Done and both picks are disabled; the model ignores
 * them too.
 */

/** The screen's own words. */
object SaveImportText {
    /** The bar title, the hub row's (iOS `SaveImportFeatureFactory.title`, `SaveImportFeature.swift:76`). */
    val TITLE: String get() = tr("Import from Save")

    /** Android only: the second pick button, the files picker (iOS's one picker also takes files). */
    val CHOOSE_FILES_TITLE: String get() = tr("Choose Files")

    /** The warnings card's title (iOS `SaveImportViews.swift:162`). */
    val WARNINGS_TITLE: String get() = tr("Warnings")
}

/** The screen's test tags (iOS's accessibility identifiers). */
object SaveImportTags {
    const val CONTENT: String = "saveImport.content"
    const val INTRO: String = "saveImport.intro"
    const val READING: String = "saveImport.reading"
    const val MESSAGE: String = "saveImport.message"
    const val UP_TO_DATE: String = "saveImport.upToDate"
    const val APPLIED: String = "saveImport.applied"
    const val HEADER: String = "saveImport.header"
    const val WARNINGS: String = "saveImport.warnings"
    const val NOT_TRACKED: String = "saveImport.notTracked"
    const val APPLY: String = "saveImport.apply"
    const val CREATE: String = "saveImport.create"
    const val CANCEL: String = "saveImport.cancel"
    const val DONE: String = "saveImport.done"
    const val CHOOSE: String = "saveImport.choose"
    const val CHOOSE_FILES: String = "saveImport.chooseFiles"
    const val HELP_BUTTON: String = "saveImport.help"
    const val HELP: String = "saveImport.helpSheet"
    const val HELP_CONSOLES: String = "saveImport.help.consoles"
    const val HELP_DONE: String = "saveImport.help.done"

    const val PLAYERS: String = "saveImport.players"

    /** A player row: the host's (`host`) or a farmhand's, by `UniqueMultiplayerID` (iOS `saveImport.player.<id>`). */
    fun player(id: String): String = "saveImport.player.$id"

    fun category(id: ImportCategory): String = "saveImport.category.${id.name}"

    fun expand(id: ImportCategory): String = "saveImport.expand.${id.name}"

    fun info(id: String): String = "saveImport.info.$id"
}

/** The screen's measures (iOS `SaveImportMetric`). */
internal object SaveImportMetric {
    val inset: Dp = StardewSpace.s

    /** The smallest hit target (iOS `StardewCheckbox.minimumSide`). */
    val target: Dp = StardewRowMetric.minimumSide
}

/**
 * The screen over [model], with [farmName] as the bar's farm line (the shell's current farm, so it follows a new farm
 * made from the save). [pickers] answer the model's `OpenPicker`.
 */
@Composable
fun SaveImportScreen(
    model: SaveImportModel,
    farmName: String?,
    modifier: Modifier = Modifier,
    pickers: SaveImportPickers = rememberSaveImportPickers(model::handlePicked),
) {
    var helpOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(model, pickers) {
        model.events.collect { event ->
            when (event) {
                SaveImportEvent.OpenPicker -> pickers.open()
            }
        }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(SaveImportText.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            SaveImportContent(
                model = model,
                listing = pickers.listing,
                onChoose = { pick ->
                    pickers.request(pick)
                    model.choose()
                },
                onHelp = { helpOpen = true },
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).clearOfAskBubble(),
            )
        }
    }
    if (helpOpen) SaveImportHelpSheet(onDone = { helpOpen = false })
}

/**
 * Everything under the bar, as one value a test can host (iOS `SaveImportView.content`). [listing]: a picked folder is
 * being listed, so the screen reads as "Reading your save…" before the model's own reading phase. [onChoose] asks for
 * a picker (the screen remembers which, then calls the model's `choose`); [onHelp] opens the help sheet.
 */
@Composable
fun SaveImportContent(
    model: SaveImportModel,
    onChoose: (SaveImportPick) -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
    listing: Boolean = false,
) {
    val state by model.state.collectAsState()
    val writing = state.applying
    val choose: @Composable () -> Unit = { ChooseButtons(enabled = !writing, onChoose = onChoose, onHelp = onHelp) }
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .fillMaxWidth()
            .background(StardewTheme.colors.surfaceOnArt)
            .padding(horizontal = SaveImportMetric.inset, vertical = StardewSpace.s)
            .testTag(SaveImportTags.CONTENT),
    ) {
        val phase = if (listing) SaveImportPhase.Reading else state.phase
        when (phase) {
            SaveImportPhase.Intro -> {
                SaveImportCard(SaveImportModel.INTRO_TEXT, modifier = Modifier.testTag(SaveImportTags.INTRO))
                choose()
            }
            SaveImportPhase.Reading ->
                SaveImportCard(SaveImportModel.READING_TITLE, modifier = Modifier.testTag(SaveImportTags.READING))
            is SaveImportPhase.Failed -> {
                SaveImportCard(phase.title, phase.message, Modifier.testTag(SaveImportTags.MESSAGE))
                choose()
            }
            SaveImportPhase.UpToDate -> {
                state.preview?.let { Facts(it) }
                SaveImportCard(
                    SaveImportModel.UP_TO_DATE_TITLE,
                    model.upToDateMessage,
                    Modifier.testTag(SaveImportTags.UP_TO_DATE),
                )
                state.preview?.let { Information(it) }
                state.preview?.let { NotTracked(it) }
                ActionButton(SaveImportModel.CREATE_TITLE, SaveImportTags.CREATE, !writing) { model.createNewFarm() }
                ActionButton(SaveImportModel.DONE_TITLE, SaveImportTags.DONE, !writing) { model.done() }
                choose()
            }
            SaveImportPhase.Preview -> {
                state.preview?.let { preview ->
                    Facts(preview)
                    Players(preview, state, model)
                    Categories(preview, state, model)
                    Information(preview)
                    Warnings(preview)
                    NotTracked(preview)
                }
                ActionButton(model.applyTitle, SaveImportTags.APPLY, !writing && model.canApply) {
                    model.applyToCurrentFarm()
                }
                ActionButton(SaveImportModel.CREATE_TITLE, SaveImportTags.CREATE, !writing) { model.createNewFarm() }
                ActionButton(SaveImportModel.CANCEL_TITLE, SaveImportTags.CANCEL, !writing) { model.cancel() }
            }
            is SaveImportPhase.Applied -> {
                SaveImportCard(phase.title, phase.lines.joinToString("\n"), Modifier.testTag(SaveImportTags.APPLIED))
                ActionButton(SaveImportModel.DONE_TITLE, SaveImportTags.DONE, !writing) { model.done() }
                choose()
            }
        }
    }
}

/** The two pick buttons and the help (iOS `chooseButtons`, with the Android-only files picker). */
@Composable
private fun ChooseButtons(enabled: Boolean, onChoose: (SaveImportPick) -> Unit, onHelp: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.m)) {
        ActionButton(SaveImportModel.CHOOSE_TITLE, SaveImportTags.CHOOSE, enabled) { onChoose(SaveImportPick.Folder) }
        ActionButton(SaveImportText.CHOOSE_FILES_TITLE, SaveImportTags.CHOOSE_FILES, enabled) {
            onChoose(SaveImportPick.Files)
        }
        ActionButton(SaveImportHelp.TITLE, SaveImportTags.HELP_BUTTON, enabled = true, onClick = onHelp)
    }
}

@Composable
private fun ActionButton(title: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    StardewButton(title, onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().testTag(tag))
}

/** The save's facts, one TalkBack stop (iOS `previewFacts`). */
@Composable
private fun Facts(preview: SaveImportPreview) {
    StardewCard(Modifier.semantics(mergeDescendants = true) {}.testTag(SaveImportTags.HEADER)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs)) {
            preview.facts.forEach { BodyText(it) }
        }
    }
}

/**
 * A co-op save's players (ASV-487; iOS `players`, `SaveImportViews.swift:106-133`): "Players", then the host and each
 * farmhand in save order; a farmhand that writes is one switch (on by default), the host and a removed or up-to-date
 * player are text. Only for a save with an imported farmhand, so a single-player preview is as before. The rows' words
 * are iOS's and say nothing about the category switches, which do not cover farmhands (ASV-480).
 */
@Composable
private fun Players(preview: SaveImportPreview, state: SaveImportUiState, model: SaveImportModel) {
    if (preview.players.isEmpty()) return
    StardewCard(Modifier.testTag(SaveImportTags.PLAYERS)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
            Text(
                SaveImportPreview.PLAYERS_TITLE,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textPrimary),
                modifier = Modifier.semantics { heading() },
            )
            preview.players.forEach { player ->
                val tag = Modifier.testTag(SaveImportTags.player(player.id))
                if (player.isToggleable) {
                    StardewSwitch(
                        player.title,
                        player.id !in state.turnedOffPlayers,
                        { model.setPlayer(player.id, it) },
                        tag,
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = tag
                            .semantics(mergeDescendants = true) {}
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = SaveImportMetric.target),
                    ) {
                        BodyText(player.title)
                    }
                }
            }
        }
    }
}

/** One [CategoryRow] per changed category (iOS `categories`). */
@Composable
private fun Categories(preview: SaveImportPreview, state: SaveImportUiState, model: SaveImportModel) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
        preview.categories.forEach { category ->
            CategoryRow(
                category = category,
                isOn = category.id !in state.turnedOff,
                onChange = { model.setCategory(category.id, it) },
                isExpanded = category.id in state.expanded,
                toggleExpanded = { model.toggleExpanded(category.id) },
            )
        }
    }
}

/**
 * One category (iOS `SaveImportCategoryView`): its switch (one TalkBack stop named by its counts) and, when it changes
 * named items, a button that shows them: the added names, then "Removed: …" on the error fill (the words say it, so
 * colour is never the only cue).
 */
@Composable
private fun CategoryRow(
    category: SaveImportPreview.Category,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    isExpanded: Boolean,
    toggleExpanded: () -> Unit,
) {
    Column {
        StardewSwitch(category.title, isOn, onChange, Modifier.testTag(SaveImportTags.category(category.id)))
        if (category.itemCount > 0) {
            val title = if (isExpanded) SaveImportPreview.hideTitle(category) else SaveImportPreview.showTitle(category)
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = SaveImportMetric.target)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = toggleExpanded,
                    )
                    .testTag(SaveImportTags.expand(category.id)),
            ) {
                BodyText(title)
            }
            if (isExpanded) {
                category.added.forEach { NameLine(it) }
                category.removed.forEach {
                    NameLine(SaveImportPreview.removedLine(it), Modifier.background(StardewTheme.colors.messageError))
                }
            }
        }
    }
}

@Composable
private fun NameLine(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = StardewSpace.s, vertical = StardewSpace.xxs)) {
        BodyText(text)
    }
}

/** Walnuts and achievements: one text card each, never a switch (iOS `information`, gate G1). */
@Composable
private fun Information(preview: SaveImportPreview) {
    if (preview.information.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
        preview.information.forEach { row ->
            SaveImportCard(row.text, modifier = Modifier.testTag(SaveImportTags.info(row.id)))
        }
    }
}

@Composable
private fun Warnings(preview: SaveImportPreview) {
    if (preview.warnings.isEmpty()) return
    SaveImportCard(
        SaveImportText.WARNINGS_TITLE,
        preview.warnings.joinToString("\n"),
        Modifier.testTag(SaveImportTags.WARNINGS),
    )
}

@Composable
private fun NotTracked(preview: SaveImportPreview) {
    if (preview.notTracked.isEmpty()) return
    SaveImportCard(
        SaveImportPreview.NOT_TRACKED_TITLE,
        SaveImportPreview.NOT_TRACKED_NOTE + "\n" + preview.notTracked.joinToString(", "),
        Modifier.testTag(SaveImportTags.NOT_TRACKED),
    )
}

/**
 * A card of [title] and an optional [message], one TalkBack stop (iOS `card`): the title in `body` alone, or in
 * `rowTitle` over the message in `body`.
 */
@Composable
internal fun SaveImportCard(title: String, message: String? = null, modifier: Modifier = Modifier) {
    StardewCard(modifier.semantics(mergeDescendants = true) {}) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
            Text(
                title,
                style = StardewTheme.textStyle(if (message == null) StardewTextRole.Body else StardewTextRole.RowTitle)
                    .copy(color = StardewTheme.colors.textPrimary),
            )
            if (message != null) BodyText(message)
        }
    }
}

@Composable
private fun BodyText(text: String) {
    Text(text, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary))
}
