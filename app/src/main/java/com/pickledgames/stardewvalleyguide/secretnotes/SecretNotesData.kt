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
     * "Secret Note #3" in the app's language, as iOS `GDSecretNote.title`. In English it is the same as
     * [SecretNoteSearchRow.title], which the search index keeps.
     */
    val title: String get() = tr("Secret Note #%@", number)
}

/** Every note, by number: the same rows and order as `secretNoteSearchRows()` (iOS `cachedSecretNotes`). */
suspend fun GuideData.secretNoteRows(): List<SecretNoteRow> =
    typedTable("SecretNotes", SecretNoteRow::class.java).rows.sortedBy { it.number }
