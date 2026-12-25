package com.pickledgames.stardewvalleyguide.ui.notes

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.NotesText
import com.pickledgames.stardewvalleyguide.notes.TodoEditorModel
import com.pickledgames.stardewvalleyguide.notes.TodoForm
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPopupMenu
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.rememberToggleThenGoBack
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * Add or edit a to-do (ASV-428), iOS `TodoEditorView` / `TodoEditorContent` (`NotesViews.swift` at `034ccf35`) over
 * ASV-427's [TodoEditorModel]: the bar "Add to-do" / "Edit to-do" with the farm line; a card with the title field and
 * the Repeat menu; the "Due date" switch and, when on, the Season menu and the Day and Year steppers; "Save", and
 * "Delete to-do" when editing.
 *
 * Save (a non-blank title) and Delete write through [rememberToggleThenGoBack] ([com.pickledgames.stardewvalleyguide.ui.design.launchEdit]
 * underneath): once per visit, and Back never cancels the write; then the form pops, as iOS's `onDone`. The form is
 * `rememberSaveable` ([TodoFormSaver], A13): a configuration change or process death hands it back to the reloaded
 * model ([TodoEditorModel.restore]). [source] is the editor's own (A18); [taskId] null adds a to-do.
 */
@Composable
fun TodoEditorScreen(
    source: NotesSource,
    taskId: String?,
    farmName: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var saved by rememberSaveable(stateSaver = TodoFormSaver) { mutableStateOf<TodoForm?>(null) }
    val model by produceState<TodoEditorModel?>(null, source, taskId) {
        value = source.todoEditor(taskId)?.also { model -> saved?.let(model::restore) }
    }
    LaunchedEffect(model) { model?.form?.collect { saved = it } }
    val scope = rememberCoroutineScope()
    val writeThenGoBack = rememberToggleThenGoBack(scope, onBack)
    val title = model?.screenTitle ?: if (taskId == null) NotesText.ADD_TODO else NotesText.EDIT_TODO
    NotesEditorFrame(title, farmName, modifier) {
        val editor = model ?: return@NotesEditorFrame
        val form by editor.form.collectAsState()
        TodoEditorContent(
            form = form,
            isEditing = editor.isEditing,
            onTitle = editor::setTitle,
            onRepeat = editor::setRepeat,
            onHasDueDate = { on -> scope.launch { editor.setHasDueDate(on) } },
            onSeason = editor::setSeason,
            onDay = editor::setDay,
            onYear = editor::setYear,
            onSave = { if (form.canSave) writeThenGoBack { editor.save() } },
            onDelete = { writeThenGoBack { editor.delete() } },
        )
    }
}

@Composable
private fun TodoEditorContent(
    form: TodoForm,
    isEditing: Boolean,
    onTitle: (String) -> Unit,
    onRepeat: (TodoRepeat) -> Unit,
    onHasDueDate: (Boolean) -> Unit,
    onSeason: (Season) -> Unit,
    onDay: (Int) -> Unit,
    onYear: (Int) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    StardewCard {
        NotesTextField(
            value = form.title,
            onValueChange = onTitle,
            placeholder = NotesText.TITLE_FIELD,
            singleLine = true,
            modifier = Modifier.testTag(NotesTags.TITLE_FIELD),
        )
        Spacer(Modifier.padding(top = StardewSpace.s))
        NotesMenuPicker(
            title = NotesText.REPEAT,
            value = NotesText.repeatTitle(form.repeatRule),
            choices = TodoRepeat.entries.map { it to NotesText.repeatTitle(it) },
            onChoose = onRepeat,
        )
    }
    StardewSwitch(
        title = NotesText.DUE_DATE,
        checked = form.hasDueDate,
        onCheckedChange = onHasDueDate,
        modifier = Modifier.testTag(NotesTags.DUE_DATE),
    )
    if (form.hasDueDate) {
        StardewCard {
            NotesMenuPicker(
                title = NotesText.SEASON,
                value = NotesText.season(form.season),
                choices = Season.entries.map { it to NotesText.season(it) },
                onChoose = onSeason,
            )
        }
        StardewStepperCard(
            text = form.dayTitle,
            name = NotesText.day(form.day),
            value = "${form.day}",
            canDecrement = form.day > 1,
            canIncrement = form.day < FarmDate.DAYS_PER_SEASON,
            onStep = { up -> onDay(form.day + if (up) 1 else -1) },
        )
        StardewStepperCard(
            text = form.yearTitle,
            name = NotesText.year(form.year),
            value = "${form.year}",
            canDecrement = form.year > TodoEditorModel.YEAR_FIRST,
            canIncrement = form.year < TodoEditorModel.YEAR_LAST,
            onStep = { up -> onYear(form.year + if (up) 1 else -1) },
        )
    }
    StardewButton(NotesText.SAVE, onClick = onSave, modifier = Modifier.fillMaxWidth().testTag(NotesTags.SAVE))
    if (isEditing) {
        StardewButton(NotesText.DELETE_TODO, onClick = onDelete, modifier = Modifier.fillMaxWidth().testTag(NotesTags.DELETE))
    }
}

/**
 * An editor's frame (iOS `NotesEditorHostingController` over a `ScrollView`): the bar [title] with [farmName], then
 * [content] scrolling, `space.l` in from the sides and `space.m` apart.
 *
 * The scroll offset survives a recreation as iOS's `ScrollView`'s does (ASV-541, BACKLOG 14.2.2). The app is
 * portrait-locked, so the recreations are a font or display size change, dark mode, a locale or window size change,
 * and process death. A recreated editor's model loads after its first frame, whose empty column clamps a restored
 * [ScrollState] to 0, so the offset is also kept in [rememberEditorScroll]'s own saved target and scrolled back to
 * once the content has loaded (the column is taller than its empty padding).
 *
 * The rule a caller keeps: [content] draws nothing until its model has loaded (each caller returns early while its
 * model is null), because "taller than the empty padding" is how the frame knows the content loaded. A caller that
 * drew a placeholder first would have the saved offset applied to the placeholder, clamped, and then dropped.
 */
@Composable
internal fun NotesEditorFrame(
    title: String,
    farmName: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    // The scrolling column's height with no content: its top and bottom padding, rounded as the padding rounds them.
    val emptyHeight = with(density) { StardewSpace.m.roundToPx() + StardewSpace.l.roundToPx() }
    var contentHeight by remember { mutableIntStateOf(0) }
    val scroll = rememberEditorScroll { state -> state.viewportSize > 0 && contentHeight > emptyHeight }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .closesKeyboardOnDrag(scroll.interactionSource)
                    .verticalScroll(scroll).clearOfAskBubble()
                    // Measured without the viewport's minimum height, so an empty column is its padding alone.
                    .wrapContentHeight(Alignment.Top, unbounded = false)
                    .onSizeChanged { contentHeight = it.height }
                    .padding(horizontal = StardewSpace.l)
                    .padding(top = StardewSpace.m, bottom = StardewSpace.l),
            ) {
                content()
            }
        }
    }
}

/**
 * The editor frame's [ScrollState], whose offset outlives a recreation that redraws an empty column first. The saved
 * value is the offset at save time, or the target still waiting to be applied (a second recreation before the content
 * loaded keeps it). After a restore the target is applied once, as soon as [isLoaded] holds: scrolled to, or to the
 * content's end when the content is now shorter ([ScrollState.maxValue]); later growth never moves the page. A drag
 * before then drops it, so the restore never moves a page the player has already moved. The target is cleared
 * whatever happens, so it is applied at most once.
 */
@Composable
private fun rememberEditorScroll(isLoaded: (ScrollState) -> Boolean): ScrollState {
    val scroll = rememberScrollState()
    val restore = rememberSaveable(
        saver = Saver<EditorScrollRestore, Int>(
            save = { if (it.target > 0) it.target else scroll.value },
            restore = { EditorScrollRestore(it) },
        ),
    ) { EditorScrollRestore(0) }
    val loaded by rememberUpdatedState(isLoaded)
    LaunchedEffect(scroll, restore) {
        val target = restore.target
        if (target <= 0) return@LaunchedEffect
        try {
            // True: the content loaded first; false: the player dragged first.
            val apply = merge(
                scroll.interactionSource.interactions.filter { it is DragInteraction.Start }.map { false },
                snapshotFlow { loaded(scroll) }.filter { it },
            ).first()
            if (apply) scroll.scrollTo(minOf(target, scroll.maxValue))
        } finally {
            restore.target = 0
        }
    }
    return scroll
}

/** The offset a recreated editor frame still has to scroll back to (0: none). */
private class EditorScrollRestore(var target: Int)

/**
 * The editors' text field (iOS a plain `TextField` in a card): `body` in `textPrimary`, its [placeholder] in
 * `textSecondary` while empty, at least 44 dp tall. TalkBack names it by [placeholder].
 */
@Composable
internal fun NotesTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textPrimary)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = style,
        cursorBrush = SolidColor(colors.textPrimary),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (singleLine) ImeAction.Done else ImeAction.Default,
        ),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        decorationBox = { field ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight),
            ) {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = colors.textSecondary))
                field()
            }
        },
    )
}

/**
 * A menu labelled with its [title] and the current choice [value] (iOS `NotesMenuPicker`: a `Menu` of a `Picker`):
 * the row opens a drop-down of [choices]. One TalkBack stop, a button named [title] whose state is [value].
 */
@Composable
internal fun <T> NotesMenuPicker(title: String, value: String, choices: List<Pair<T, String>>, onChoose: (T) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = StardewTheme.colors
    val body = StardewTheme.textStyle(StardewTextRole.Body)
    Box {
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
            StardewPopupMenu(
                options = choices.map { (choice, words) -> words to { open = false; onChoose(choice) } },
                onDismiss = { open = false },
            )
        }
    }
}

/** A [TodoForm] as plain values for `rememberSaveable` (null: nothing kept yet). */
internal val TodoFormSaver: Saver<TodoForm?, Any> = listSaver(
    save = { form ->
        if (form == null) {
            emptyList()
        } else {
            listOf(form.title, form.hasDueDate, form.season.name, form.day, form.year, form.repeatRule.name)
        }
    },
    restore = { values ->
        if (values.size < 6) {
            null
        } else {
            TodoForm(
                title = values[0] as String,
                hasDueDate = values[1] as Boolean,
                season = Season.valueOf(values[2] as String),
                day = values[3] as Int,
                year = values[4] as Int,
                repeatRule = TodoRepeat.valueOf(values[5] as String),
            )
        }
    },
)
