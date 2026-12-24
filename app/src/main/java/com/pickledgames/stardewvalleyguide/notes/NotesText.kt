package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn

/**
 * The words the Notes & To-dos screens show, in one place, with no raw enum value on screen (iOS `NotesText` and the
 * `String(localized:)` constants of `TodosViewModel`, `NotesViewModel`, `NotesEditorModels` and `NotesFeatureFactory`
 * at `034ccf35`). English until the languages ticket (S9, D9).
 */
object NotesText {

    /** The root's bar title, equal to the Farm hub row's (iOS `NotesFeatureFactory.title`). */
    val TITLE: String get() = tr("Notes & To-dos")

    /** A row's delete action. */
    val DELETE: String get() = tr("Delete")

    // To-dos list (iOS `TodosViewModel`)

    val TODOS_PLACEHOLDER: String get() = tr("Search to-dos")

    /** The root's row that opens the notes list. */
    val NOTES_ROW_TITLE: String get() = tr("Notes")

    val ADD_TODO: String get() = tr("Add to-do")

    val TODOS_NONE_YET: String get() = tr("No to-dos yet. Add one with Add to-do, or from an item's page.")

    // Notes list (iOS `NotesViewModel`)

    val NOTES_PLACEHOLDER: String get() = tr("Search my notes")

    /** The notes list's bar title. */
    val NOTES_TITLE: String get() = tr("Notes")

    val ADD_NOTE: String get() = tr("Add note")

    val NOTES_NONE_YET: String get() = tr("No notes yet. Add one with Add note.")

    // To-do editor (iOS `TodoEditorModel`)

    val EDIT_TODO: String get() = tr("Edit to-do")
    val TITLE_FIELD: String get() = tr("Title")
    val DUE_DATE: String get() = tr("Due date")
    val SEASON: String get() = tr("Season")
    val REPEAT: String get() = tr("Repeat")
    val SAVE: String get() = tr("Save")
    val DELETE_TODO: String get() = tr("Delete to-do")

    // Note editor (iOS `NoteEditorModel`)

    val EDIT_NOTE: String get() = tr("Edit note")
    val NOTE_FIELD: String get() = tr("Note")
    val DELETE_NOTE: String get() = tr("Delete note")

    /** The notes row's subtitle: "2 notes", "1 note" (iOS's catalog plural); null at 0. */
    fun notesCount(count: Int): String? = when (count) {
        0 -> null
        else -> trn(count, "%lld note", "%lld notes")
    }

    /** "Day 10" (iOS interpolates `String(day)`: no grouping). */
    fun day(day: Int): String = tr("Day %@", day)

    /** "Year 1". */
    fun year(year: Int): String = tr("Year %@", year)

    /** "Due Summer 3, year 1". */
    fun due(date: String): String = tr("Due %@", date)

    /** A note row's subtitle: "Edited Nov 14, 2026" ([date] is the formatted real date). */
    fun edited(date: String): String = tr("Edited %@", date)

    /**
     * "Summer 3, year 1" for a `FarmDate.absoluteDay`; null for a day before Spring 1, Year 1 (never stored by the
     * editor, so never invented here).
     */
    fun date(absoluteDay: Int): String? {
        if (absoluteDay < 0) return null
        val date = FarmDate(absoluteDay)
        return tr("%@ %@, year %@", season(date.season), date.day, date.year)
    }

    fun season(season: Season): String = when (season) {
        Season.SPRING -> tr("Spring")
        Season.SUMMER -> tr("Summer")
        Season.FALL -> tr("Fall")
        Season.WINTER -> tr("Winter")
    }

    fun repeatTitle(rule: TodoRepeat): String = when (rule) {
        TodoRepeat.NONE -> tr("Doesn't repeat")
        TodoRepeat.DAILY -> tr("Every day")
        TodoRepeat.WEEKLY -> tr("Every week")
        TodoRepeat.SEASONAL -> tr("Every season")
    }
}
