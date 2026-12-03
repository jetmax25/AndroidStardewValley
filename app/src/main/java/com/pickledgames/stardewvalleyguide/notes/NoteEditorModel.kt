package com.pickledgames.stardewvalleyguide.notes

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Add or edit a note (iOS `NoteEditorModel`, SVG-405): free text. Saving and deleting are texts, edits. Built by
 * [load] over the farm's [NotesStore].
 */
class NoteEditorModel private constructor(
        private val notes: NotesStore,
        /** The note being edited; null for a new one (or an id that no longer reads). */
        val noteId: String?,
        initial: String,
) {
    private val state = MutableStateFlow(initial)

    /** The note's text as typed. */
    val text: StateFlow<String> = state.asStateFlow()

    /** Where the host pops the form, after a save or a delete. */
    var onDone: (() -> Unit)? = null

    val isEditing: Boolean get() = noteId != null

    /** "Add note" or "Edit note". */
    val screenTitle: String get() = if (isEditing) NotesText.EDIT_NOTE else NotesText.ADD_NOTE

    val canSave: Boolean get() = state.value.isNotBlank()

    fun setText(text: String) {
        state.value = text
    }

    /** Adds or updates the note, then [onDone]; a blank text saves nothing (false). */
    suspend fun save(): Boolean {
        val text = state.value
        if (text.isBlank()) return false
        val id = noteId
        if (id != null) notes.update(id, text) else notes.add(text)
        onDone?.invoke()
        return true
    }

    /** "Delete note", only when editing. */
    suspend fun delete() {
        val id = noteId ?: return
        notes.remove(id)
        onDone?.invoke()
    }

    companion object {
        /** The form for [noteId] (null: a new note). */
        suspend fun load(notes: NotesStore, noteId: String?): NoteEditorModel {
            val note = noteId?.let { notes.note(it) }
            return NoteEditorModel(notes, note?.id, note?.text ?: "")
        }
    }
}
