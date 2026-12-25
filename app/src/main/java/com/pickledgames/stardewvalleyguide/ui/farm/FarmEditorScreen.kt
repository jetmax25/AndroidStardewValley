package com.pickledgames.stardewvalleyguide.ui.farm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.pickledgames.stardewvalleyguide.ui.design.rememberPageBack
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmsListRow
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButtonLook
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.isAccessibilityTextSize
import com.pickledgames.stardewvalleyguide.ui.design.rememberGoBackOnce
import com.pickledgames.stardewvalleyguide.ui.design.rememberToggleThenGoBack
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The farm editor (ASV-402), iOS `FarmCreatorViewController` (`Packages/FarmCreationFeature/Sources/
 * FarmCreationFeature/FarmCreatorViewController.swift` at `034ccf35`), on [tab]: the bar "New Farm" ([farmId] null)
 * or "Edit Farm"; a card with "Farm Name" over the name field (placeholder "Farm name"), "Farm Type" over the
 * leading-aligned row button "Farm type: <X>" listing every [FarmType] (Beach, Meadowlands and Four Corners included), then "Cancel" and
 * "Submit" side by side (stacked at the accessibility sizes).
 *
 * Submit saves through the Farms group's [com.pickledgames.stardewvalleyguide.farm.FarmsListModel] (create, or the
 * farm's name and type) and goes back ([rememberToggleThenGoBack]); Cancel goes back and saves nothing
 * ([rememberGoBackOnce], ASV-543). The two share one visit: Cancel goes back through Submit's helper with no write, so
 * that helper's one flag drops a Submit after a Cancel, a Cancel after a Submit, and a second tap on either.
 * The name is not checked: a blank one is stored blank and shows "Unnamed Farm". Neither changes the current farm.
 *
 * The fields start from the farm being edited once the farms are read (Standard and an empty name for a new farm) and
 * are held in saved state from then on. An id that names no farm edits nothing: its fields stay empty and its Submit
 * writes nothing ([com.pickledgames.stardewvalleyguide.farm.FarmStore.updateFarm] of a missing row).
 */
@Composable
fun FarmEditorScreen(deps: FarmDependencies, tab: ShellTab, farmId: Long?, modifier: Modifier = Modifier) {
    val model = rememberFarmsModel(deps, tab)
    val rows by model.rows.collectAsState()
    val scope = rememberCoroutineScope()
    val back = rememberPageBack()
    val submitThenGoBack = rememberToggleThenGoBack(scope, back)
    // Submit's flag is the screen's one flag: Cancel goes back through it with nothing to write.
    val cancel = rememberGoBackOnce { submitThenGoBack {} }
    FarmEditorContent(
        farmId = farmId,
        editing = farmId?.let { id -> rows?.firstOrNull { it.id == id } },
        loaded = rows != null,
        onCancel = cancel,
        onSubmit = { name, type -> submitThenGoBack { model.save(farmId, name, type).join() } },
        modifier = modifier,
    )
}

/**
 * The editor's drawing: [editing] is the farm being edited (null for a new farm, or until [loaded]). The fields are
 * set from it once, when [loaded] first holds, and kept in saved state. Split from [FarmEditorScreen] so the golden
 * draws it without a shell.
 */
@Composable
internal fun FarmEditorContent(
    farmId: Long?,
    editing: FarmsListRow?,
    loaded: Boolean,
    onCancel: () -> Unit,
    onSubmit: (name: String, type: FarmType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    var started by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var typeName by rememberSaveable { mutableStateOf(FarmType.Standard.name) }
    if (!started && loaded) {
        started = true
        if (editing != null) {
            name = editing.name
            typeName = editing.type.name
        }
    }
    val type = FarmType.valueOf(typeName)
    val sectionStyle = StardewTheme.textStyle(StardewTextRole.SectionHeader).copy(color = colors.textPrimary)
    val fieldStyle = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textPrimary)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                if (farmId == null) FarmsStrings.NEW_FARM else FarmsStrings.EDIT_FARM,
                Modifier.padding(vertical = StardewSpace.s),
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .padding(StardewSpace.m),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceCard, RoundedCornerShape(StardewRadius.card))
                        .testTag(FarmEditorMetric.CARD_TAG)
                        .padding(StardewSpace.m),
                ) {
                    Text(FarmsStrings.FARM_NAME, style = sectionStyle, modifier = Modifier.semantics { heading() })
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = fieldStyle,
                        cursorBrush = SolidColor(colors.textPrimary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(FarmEditorMetric.NAME_TAG)
                            .semantics { contentDescription = FarmsStrings.FARM_NAME },
                        decorationBox = { field ->
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                                    .background(colors.surfaceRow, RoundedCornerShape(StardewRadius.field))
                                    .padding(horizontal = StardewSpace.s),
                            ) {
                                if (name.isEmpty()) {
                                    Text(
                                        FarmsStrings.FARM_NAME_PLACEHOLDER,
                                        style = fieldStyle.copy(color = colors.textSecondary),
                                        maxLines = 1,
                                    )
                                }
                                field()
                            }
                        },
                    )
                    Text(FarmsStrings.FARM_TYPE, style = sectionStyle, modifier = Modifier.semantics { heading() })
                    StardewMenuButton(
                        title = FarmsStrings.farmType(type.displayName),
                        options = FarmType.entries.map { option ->
                            StardewMenuOption(option.name, option.displayName, isChosen = option == type)
                        },
                        // The title says the value, so TalkBack gets no state as well.
                        value = null,
                        look = StardewMenuButtonLook.Row,
                        onChoose = { chosen -> typeName = chosen },
                        modifier = Modifier.fillMaxWidth().testTag(FarmEditorMetric.TYPE_TAG),
                    )
                    Spacer(Modifier.height(StardewSpace.l - StardewSpace.s))
                    val cancel: @Composable (Modifier) -> Unit = { m ->
                        StardewButton(FarmsStrings.CANCEL, onClick = onCancel, modifier = m.testTag(FarmEditorMetric.CANCEL_TAG))
                    }
                    val submit: @Composable (Modifier) -> Unit = { m ->
                        StardewButton(
                            FarmsStrings.SUBMIT,
                            onClick = { onSubmit(name, type) },
                            modifier = m.testTag(FarmEditorMetric.SUBMIT_TAG),
                        )
                    }
                    if (isAccessibilityTextSize()) {
                        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.m)) {
                            cancel(Modifier)
                            submit(Modifier)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.m)) {
                            cancel(Modifier.weight(1f))
                            submit(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** The editor's test tags. */
internal object FarmEditorMetric {
    const val CARD_TAG: String = "farm_editor_card"
    const val NAME_TAG: String = "farm_editor_name"
    const val TYPE_TAG: String = "farm_editor_type"
    const val CANCEL_TAG: String = "farm_editor_cancel"
    const val SUBMIT_TAG: String = "farm_editor_submit"
}
