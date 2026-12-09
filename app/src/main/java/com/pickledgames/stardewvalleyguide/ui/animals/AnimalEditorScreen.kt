package com.pickledgames.stardewvalleyguide.ui.animals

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pickledgames.stardewvalleyguide.animals.AnimalEditorModel
import com.pickledgames.stardewvalleyguide.animals.AnimalsText
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.notes.NotesEditorFrame
import com.pickledgames.stardewvalleyguide.ui.notes.NotesTextField
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * Add or edit a roster entry, `animals/edit/{uuid}` on any tab (ASV-468; `new` adds): iOS
 * `AnimalsFeatureFactory.makeEditor`, `AnimalEditorHostingController` / `AnimalEditorView` / `AnimalEditorContent`
 * (`Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalsFeature.swift`, `AnimalsViews.swift` at `034ccf35`) over
 * ASV-466's [AnimalEditorModel]. The bar "Add animal" / "Edit animal" with the farm line; then the form
 * ([AnimalEditorForm]).
 *
 * - **One model per visit** ([AnimalEditorModel.load], once the group's book is there): its save claim is this
 *   form's, so a form opened again is a new form. The book is the Animals group's when the form is pushed over My
 *   animals on [tab] ([rememberAnimalsSource]), else the form's own entry's (A18); until it is loaded only the bar
 *   draws (LANES rule 6).
 * - The name, the type and the count are `rememberSaveable` and handed back to a model loaded again (a rotation). Each
 *   is saved only once it was changed in the form, so a stored count past the stepper's range opens as stored
 *   (the model clamps only in `setCount`).
 * - **Save** is an edit Back cannot cancel ([launchEdit], A13), started only while the form is in front. The model
 *   lets one save through (a second tap, or a tap after a finished save, writes nothing; a failed or cancelled save
 *   frees the form). **One way out:** the model's `onDone` asks [AnimalsLeave], and the form goes back once, when it
 *   is in front; nothing else pops it.
 *
 * No Report button (LANES rule 7). The roster is shared: nothing here reads a player (A20).
 */
@Composable
fun AnimalEditorScreen(deps: FarmDependencies, tab: ShellTab, entryId: String?, modifier: Modifier = Modifier) {
    val holder = rememberAnimalsSource(deps, tab)
    val source by holder.source.collectAsState()
    val book = source?.book
    var savedName by rememberSaveable { mutableStateOf<String?>(null) }
    var savedType by rememberSaveable { mutableStateOf<String?>(null) }
    var savedCount by rememberSaveable { mutableStateOf<Int?>(null) }
    val visit by produceState<AnimalEditorVisit?>(null, book, entryId, deps.farmStore) {
        value = book?.let {
            val model = AnimalEditorModel.load(deps.farmStore, it, entryId)
            savedName?.let { name -> model.name.value = name }
            if (!model.isEditing) {
                model.choices.firstOrNull { choice -> typeKey(choice) == savedType }
                    ?.let { choice -> model.selection.value = choice }
            }
            savedCount?.let(model::setCount)
            val leave = AnimalsLeave()
            model.onDone = leave::ask
            AnimalEditorVisit(model, leave)
        }
    }
    val shown = visit
    val model = shown?.model
    if (shown != null) AnimalsLeaveEffect(shown.leave)
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    AnimalEditorForm(
        title = model?.title ?: if (entryId == null) AnimalsText.ADD_ANIMAL else AnimalsText.EDIT_ANIMAL,
        farmName = rememberShellFarmName(),
        model = model,
        onName = { name ->
            model?.name?.value = name
            savedName = name
        },
        onType = { choice ->
            model?.selection?.value = choice
            savedType = typeKey(choice)
        },
        onCount = { count ->
            model?.setCount(count)
            savedCount = model?.count?.value
        },
        onSave = {
            // Only while the form is in front: never during its exit fade, when its late `onDone` could not leave.
            if (model != null && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                scope.launchEdit { model.save() }
            }
        },
        modifier = modifier,
    )
}

/** One visit of the form: its model and its one way out. */
private class AnimalEditorVisit(val model: AnimalEditorModel, val leave: AnimalsLeave)

/** A choice as saved state: its kind and id. */
private fun typeKey(choice: AnimalEditorModel.TypeChoice): String = "${choice.kind.name}:${choice.id}"

/**
 * The bar and the form (iOS `AnimalEditorContent`); [model] null draws the bar alone. A card with the type (a menu of
 * the model's choices when adding, "Type: White Chicken" as text when editing: the type is fixed) and the
 * "Name (optional)" field; the stepper "How many: N" while the name is blank; then "Add" / "Save". Every control is at
 * least 44 dp tall.
 */
@Composable
internal fun AnimalEditorForm(
    title: String,
    farmName: String?,
    model: AnimalEditorModel?,
    onName: (String) -> Unit,
    onType: (AnimalEditorModel.TypeChoice) -> Unit,
    onCount: (Int) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NotesEditorFrame(title, farmName, modifier) {
        val form = model ?: return@NotesEditorFrame
        val name by form.name.collectAsState()
        val selection by form.selection.collectAsState()
        val count by form.count.collectAsState()
        StardewCard {
            if (form.isEditing) {
                Text(
                    "${AnimalsText.TYPE}: ${selection.name}",
                    style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
                    modifier = Modifier
                        .testTag(AnimalEditorMetric.TYPE_TAG)
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                        .wrapContentHeight(Alignment.CenterVertically),
                )
            } else {
                AnimalsMenuPicker(
                    title = AnimalsText.TYPE,
                    value = selection.name,
                    choices = form.choices.map { it to it.name },
                    onChoose = onType,
                    modifier = Modifier.testTag(AnimalEditorMetric.TYPE_TAG),
                )
            }
            Spacer(Modifier.padding(top = StardewSpace.s))
            NotesTextField(
                value = name,
                onValueChange = onName,
                placeholder = AnimalsText.NAME_OPTIONAL,
                singleLine = true,
                modifier = Modifier.testTag(AnimalEditorMetric.NAME_TAG),
            )
        }
        // "How many" is asked only for an unnamed group (the model's `asksCount`, read from the drawn name).
        if (name.isBlank()) {
            StardewStepperCard(
                text = AnimalsText.howMany(count),
                name = AnimalsText.howMany(count),
                value = "$count",
                canDecrement = count > AnimalEditorModel.COUNT_RANGE.first,
                canIncrement = count < AnimalEditorModel.COUNT_RANGE.last,
                onStep = { up -> onCount(count + if (up) 1 else -1) },
                modifier = Modifier.testTag(AnimalEditorMetric.COUNT_TAG),
            )
        }
        StardewButton(
            form.saveTitle,
            onClick = onSave,
            modifier = Modifier.fillMaxWidth().testTag(AnimalEditorMetric.SAVE_TAG),
        )
    }
}

/**
 * A menu of [choices] labelled with its [title] and the current choice [value] (iOS `AnimalsMenuPicker`,
 * `AnimalsViews.swift`: a `Menu` of a `Picker`, itself a copy of the crop calculator's): a row at least 44 dp tall,
 * the title leading and the value trailing in the secondary colour, whose tap opens a drop-down. One TalkBack stop, a
 * button named [title] whose state is [value].
 *
 * The row is `NotesMenuPicker`'s; the drop-down is drawn here because it must scroll: the form offers every animal
 * and pet (17 types), more than a short screen holds, and the Notes drop-down does not scroll. It is at most
 * [AnimalEditorMetric.MENU_HEIGHT_FRACTION] of the screen tall, on the same opaque `surfaceOnArt` plate, each choice
 * 44 dp in `body`. A tap outside or Back closes it.
 */
@Composable
internal fun <T> AnimalsMenuPicker(
    title: String,
    value: String,
    choices: List<Pair<T, String>>,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = StardewTheme.colors
    val body = StardewTheme.textStyle(StardewTextRole.Body)
    Box(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                ) { open = true }
                .clearAndSetSemantics {
                    contentDescription = title
                    stateDescription = value
                    role = Role.Button
                    onClick { open = true; true }
                },
        ) {
            Text(title, style = body.copy(color = colors.textPrimary), modifier = Modifier.weight(1f))
            Text(value, style = body.copy(color = colors.textSecondary))
        }
        if (open) {
            val maxHeight = (LocalConfiguration.current.screenHeightDp * AnimalEditorMetric.MENU_HEIGHT_FRACTION).dp
            Popup(
                alignment = Alignment.TopEnd,
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true),
            ) {
                Column(
                    Modifier
                        .width(IntrinsicSize.Max)
                        .heightIn(max = maxHeight)
                        .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                        .padding(vertical = StardewSpace.xs)
                        .verticalScroll(rememberScrollState())
                        .testTag(AnimalEditorMetric.MENU_TAG),
                ) {
                    choices.forEach { (choice, words) ->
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
                                    open = false
                                    onChoose(choice)
                                }
                                .padding(horizontal = StardewSpace.l, vertical = StardewSpace.s),
                        ) {
                            Text(words, style = body)
                        }
                    }
                }
            }
        }
    }
}

/** The form's tags (the name field's is iOS's accessibility identifier). */
object AnimalEditorMetric {
    const val TYPE_TAG: String = "animals.editor.type"
    const val NAME_TAG: String = "animals.editor.name"
    const val COUNT_TAG: String = "animals.editor.count"
    const val SAVE_TAG: String = "animals.editor.save"

    /** The Type menu's drop-down. */
    const val MENU_TAG: String = "animals.editor.type.menu"

    /** How much of the screen's height the Type drop-down may take before it scrolls. */
    const val MENU_HEIGHT_FRACTION: Float = 0.6f
}
