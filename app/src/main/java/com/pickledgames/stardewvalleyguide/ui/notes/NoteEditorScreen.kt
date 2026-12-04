package com.pickledgames.stardewvalleyguide.ui.notes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.notes.NoteEditorModel
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.NotesText
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.rememberToggleThenGoBack

/**
 * Add or edit a note (ASV-428), iOS `NoteEditorView` / `NoteEditorContent` (`NotesViews.swift` at `034ccf35`) over
 * ASV-427's [NoteEditorModel]: the bar "Add note" / "Edit note" with the farm line, a card with the text field (at
 * least four lines), "Save", and "Delete note" when editing. Save (a non-blank text) and Delete write once per visit
 * through [rememberToggleThenGoBack], so Back never cancels them, then pop. The typed text is `rememberSaveable` and
 * handed back to the reloaded model. [source] is the editor's own (A18); [noteId] null adds a note.
 */
@Composable
fun NoteEditorScreen(
    source: NotesSource,
    noteId: String?,
    farmName: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var saved by rememberSaveable { mutableStateOf<String?>(null) }
    val model by produceState<NoteEditorModel?>(null, source, noteId) {
        value = source.noteEditor(noteId)?.also { model -> saved?.let(model::setText) }
    }
    LaunchedEffect(model) { model?.text?.collect { saved = it } }
    val scope = rememberCoroutineScope()
    val writeThenGoBack = rememberToggleThenGoBack(scope, onBack)
    val title = model?.screenTitle ?: if (noteId == null) NotesText.ADD_NOTE else NotesText.EDIT_NOTE
    NotesEditorFrame(title, farmName, modifier) {
        val editor = model ?: return@NotesEditorFrame
        val text by editor.text.collectAsState()
        StardewCard {
            NotesTextField(
                value = text,
                onValueChange = editor::setText,
                placeholder = NotesText.NOTE_FIELD,
                singleLine = false,
                minLines = NoteEditorMetric.MIN_LINES,
                modifier = Modifier.testTag(NotesTags.TEXT_FIELD),
            )
        }
        StardewButton(
            NotesText.SAVE,
            onClick = { if (editor.canSave) writeThenGoBack { editor.save() } },
            modifier = Modifier.fillMaxWidth().testTag(NotesTags.SAVE),
        )
        if (editor.isEditing) {
            StardewButton(
                NotesText.DELETE_NOTE,
                onClick = { writeThenGoBack { editor.delete() } },
                modifier = Modifier.fillMaxWidth().testTag(NotesTags.DELETE),
            )
        }
    }
}

private object NoteEditorMetric {
    /** iOS `.lineLimit(4...)`. */
    const val MIN_LINES: Int = 4
}
