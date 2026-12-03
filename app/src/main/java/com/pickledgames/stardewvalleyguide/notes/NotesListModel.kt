package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** One note, as drawn (iOS `NoteRow`). */
data class NoteRow(
        val id: String,
        /** The note's first line. */
        val title: String,
        /** "Edited Nov 14, 2026" (a real date). */
        val subtitle: String,
)

/** One snapshot of the notes list: iOS `NotesViewModel` after `reload()`. */
data class NotesListState(
        /** False until the farm's notes have been read once (the list draws only its header meanwhile). */
        val isLoaded: Boolean = false,
        val rows: List<NoteRow> = emptyList(),
        val emptyState: ListEmptyState? = null,
        /** The farm has no note at all: the list shows [NotesText.NOTES_NONE_YET]. */
        val hasNone: Boolean = false,
        val options: ListDisplayOptions = ListDisplayOptions(),
        val search: String = "",
) {
    val shownTitles: List<String> get() = rows.map { it.title }
}

/**
 * The notes (iOS `NotesViewModel`, SVG-405): saved list [LIST_ID], search [PLACEHOLDER]. Nothing here is completed, so
 * the menu has no "Show completed". In-game sort is the order added, newest first; A–Z by first line. Every write is a
 * text ([NotesStore]): adding, editing and deleting are edits.
 *
 * [zone] and [locale] format the "Edited" date (iOS `.formatted(date: .abbreviated, time: .omitted)`).
 */
class NotesListModel(
        private val source: NotesSource,
        displayOptions: ListDisplayOptionsStore,
        scope: CoroutineScope,
        private val zone: ZoneId = ZoneId.systemDefault(),
        private val locale: Locale = Locale.getDefault(),
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort only, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu =
            ListDisplayOptionsMenu.saved(LIST_ID, displayOptions, showsCompletedSection = false)

    /** Where the host pushes a note's editor (null: a new one). */
    var openEditor: ((String?) -> Unit)? = null

    val state: StateFlow<NotesListState> =
            combine(source.notes(), menu.options, search) { notes, options, text ->
                state(notes, options, text) { edited(it, zone, locale) }
            }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, NotesListState())

    /** An edit. */
    suspend fun delete(id: String) {
        source.current()?.notes?.remove(id)
    }

    fun open(id: String) {
        openEditor?.invoke(id)
    }

    fun openAdd() {
        openEditor?.invoke(null)
    }

    /** The empty state's way out: clear the search. */
    fun resolve(empty: ListEmptyState) {
        if (empty == ListEmptyState.NoMatches) search.value = ""
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R34). */
        const val LIST_ID: String = "notes.notes"

        const val PLACEHOLDER: String = NotesText.NOTES_PLACEHOLDER

        /** The list as [notes] (index order, oldest first), [options] and [searchText] leave it. */
        fun state(
                notes: List<NoteRecord>, options: ListDisplayOptions, searchText: String, date: (Instant) -> String,
        ): NotesListState {
            val query = StardewListSearch(searchText)
            var shown = notes.reversed().filter { query.matches(it.text) }
            if (options.sort == ListSort.ALPHABETICAL) {
                val collator = TodosListModel.titleCollator()
                shown = shown.sortedWith { a, b -> collator.compare(firstLine(a.text), firstLine(b.text)) }
            }
            val rows = shown.map { NoteRow(it.id, firstLine(it.text), NotesText.edited(date(it.edited))) }
            val hasNone = notes.isEmpty()
            return NotesListState(
                    isLoaded = true, rows = rows,
                    emptyState = if (rows.isEmpty() && !hasNone) ListEmptyState.NoMatches else null,
                    hasNone = hasNone, options = options, search = searchText,
            )
        }

        /** The first non-empty line (Swift's `split(whereSeparator: \.isNewline).first`); [text] when it has none. */
        fun firstLine(text: String): String = text.split(NEWLINES).firstOrNull { it.isNotEmpty() } ?: text

        /** "Nov 14, 2026" in en-US: the medium date of [instant] in [zone]. */
        fun edited(instant: Instant, zone: ZoneId, locale: Locale): String =
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(instant.atZone(zone))

        /** Swift's `Character.isNewline`: LF, VT, FF, CR, NEL, LS, PS (CR LF splits into an empty piece, skipped). */
        private val NEWLINES = Regex("[\\n\\u000B\\u000C\\r\\u0085\\u2028\\u2029]")
    }
}
