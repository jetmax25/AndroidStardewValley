package com.pickledgames.stardewvalleyguide.secretnotes

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.search.providers.SecretNoteSearchRow

/**
 * A full row of `SecretNotes.json` (iOS `GDSecretNote` at `034ccf35`), solution included (ASV-254). Search keeps its
 * own [SecretNoteSearchRow], which never reads the solution (ASV-141); this row is for the notes screens only, whose
 * page hides the solution behind the spoiler guard ([SecretNoteDetailModel]).
 */
data class SecretNoteRow(
    /** `note-<n>`: the entity id both notes domains store under ([SecretNotesDomains]). */
    val id: String,
    val number: Int,
    /** App-written and spoiler-free: the list's subtitle. */
    val hint: String,
    val solution: String,
    val requiresGingerIsland: Boolean,
    /** Item graph ids (`(O)797`). */
    val rewardItemIds: List<String>,
    /** `Villagers.json` ids. */
    val villagerIds: List<String>,
) {
    /**
     * "Secret Note #3" in English, the same as [SecretNoteSearchRow.title]: the save import keeps this value in its
     * process-wide farms (`saveimport/SaveImportMapping.kt:255`), so it never follows the app's language.
     */
    val title: String get() = SecretNoteSearchRow(id, number, hint).title

    /** [title] in the app's language, for a screen to draw (iOS `GDSecretNote.title`). */
    val drawnTitle: String get() = tr("Secret Note #%@", number)
}

/** Every note, by number: the same rows and order as `secretNoteSearchRows()` (iOS `cachedSecretNotes`). */
suspend fun GuideData.secretNoteRows(): List<SecretNoteRow> =
    typedTable("SecretNotes", SecretNoteRow::class.java).rows.sortedBy { it.number }
