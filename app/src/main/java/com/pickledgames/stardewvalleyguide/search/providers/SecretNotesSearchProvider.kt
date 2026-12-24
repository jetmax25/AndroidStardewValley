package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.DrawnText
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Secret Notes in global search. Port of iOS `SecretNotesSearchProvider`
 * (`Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesSearchProvider.swift` at `034ccf35`): one
 * `secretNote` entity per note, id `secretNote:<note id>`, title "Secret Note #3", subtitle the note's spoiler-free
 * hint, keyword "Secret note", no item. The solution is in **no** field ([SecretNoteSearchRow] does not even read it):
 * a search must not answer the puzzle the page hides behind "Reveal solution".
 *
 * The table is read only when search reads the entities.
 */
class SecretNotesSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.secretNoteSearchRows())

    companion object {
        const val ID_PREFIX = "secretNote:"
        const val KEYWORD = "Secret note"

        internal fun entities(notes: List<SecretNoteSearchRow>): List<SearchEntity> = notes.map { note ->
            SearchEntity(
                ID_PREFIX + note.id, SearchKind.SECRET_NOTE, note.title, note.hint, listOf(KEYWORD), null,
                drawnTitle = DrawnText.Key(L("Secret Note #%@"), listOf(note.number)),
            )
        }

        /** The note id a result's entity id names (the prefix dropped once), or null for another kind's. */
        fun noteId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
