package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * The words the Notes & To-dos screens show, in one place, with no raw enum value on screen (iOS `NotesText` and the
 * `String(localized:)` constants of `TodosViewModel`, `NotesViewModel`, `NotesEditorModels` and `NotesFeatureFactory`
 * at `034ccf35`). English until the languages ticket (S9, D9).
 */
object NotesText {

    /** The root's bar title, equal to the Farm hub row's (iOS `NotesFeatureFactory.title`). */
    const val TITLE: String = "Notes & To-dos"

    /** A row's delete action. */
    const val DELETE: String = "Delete"

    // To-dos list (iOS `TodosViewModel`)

    const val TODOS_PLACEHOLDER: String = "Search to-dos"

    /** The root's row that opens the notes list. */
    const val NOTES_ROW_TITLE: String = "Notes"

    const val ADD_TODO: String = "Add to-do"

    const val TODOS_NONE_YET: String = "No to-dos yet. Add one with Add to-do, or from an item's page."

    // Notes list (iOS `NotesViewModel`)

    const val NOTES_PLACEHOLDER: String = "Search my notes"

    /** The notes list's bar title. */
    const val NOTES_TITLE: String = "Notes"

    const val ADD_NOTE: String = "Add note"

    const val NOTES_NONE_YET: String = "No notes yet. Add one with Add note."

    // To-do editor (iOS `TodoEditorModel`)

    const val EDIT_TODO: String = "Edit to-do"
    const val TITLE_FIELD: String = "Title"
    const val DUE_DATE: String = "Due date"
    const val SEASON: String = "Season"
    const val REPEAT: String = "Repeat"
    const val SAVE: String = "Save"
    const val DELETE_TODO: String = "Delete to-do"

    // Note editor (iOS `NoteEditorModel`)

    const val EDIT_NOTE: String = "Edit note"
    const val NOTE_FIELD: String = "Note"
    const val DELETE_NOTE: String = "Delete note"

    /** The notes row's subtitle: "2 notes", "1 note" (iOS's catalog plural); null at 0. */
    fun notesCount(count: Int): String? = when (count) {
        0 -> null
        1 -> "1 note"
        else -> "$count notes"
    }

    /** "Day 10" (iOS interpolates `String(day)`: no grouping). */
    fun day(day: Int): String = "Day $day"

    /** "Year 1". */
    fun year(year: Int): String = "Year $year"

    /** "Due Summer 3, year 1". */
    fun due(date: String): String = "Due $date"

    /** A note row's subtitle: "Edited Nov 14, 2026" ([date] is the formatted real date). */
    fun edited(date: String): String = "Edited $date"

    /**
     * "Summer 3, year 1" for a `FarmDate.absoluteDay`; null for a day before Spring 1, Year 1 (never stored by the
     * editor, so never invented here).
     */
    fun date(absoluteDay: Int): String? {
        if (absoluteDay < 0) return null
        val date = FarmDate(absoluteDay)
        return "${season(date.season)} ${date.day}, year ${date.year}"
    }

    fun season(season: Season): String = when (season) {
        Season.SPRING -> "Spring"
        Season.SUMMER -> "Summer"
        Season.FALL -> "Fall"
        Season.WINTER -> "Winter"
    }

    fun repeatTitle(rule: TodoRepeat): String = when (rule) {
        TodoRepeat.NONE -> "Doesn't repeat"
        TodoRepeat.DAILY -> "Every day"
        TodoRepeat.WEEKLY -> "Every week"
        TodoRepeat.SEASONAL -> "Every season"
    }
}
