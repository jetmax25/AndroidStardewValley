package com.pickledgames.stardewvalleyguide.secretnotes

import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumSnapshot
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * The Museum's Lost Books on a farm, as the notes list shows them (iOS `SecretNotesLostBooks`,
 * `SecretNotesFeature.swift:15-23`, counted by the host from the Museum's own records, `AppShellCoordinator.swift:863-866`
 * at `034ccf35`).
 *
 * Read only, and never a second domain: the count comes from the Museum's donations ([MuseumModel] over the `museum`
 * domain, ASV-008/ASV-205), where Lost Books are the `Museum.json` rows of kind `lostBook` (ids `lostbook:<n>`). Found =
 * the donated ones, total = all of them. The Museum screen is where they are ticked.
 */
data class LostBooks(val found: Int, val total: Int) {

    companion object {
        /** The Museum's Lost Books category ([MuseumCategory.LOST_BOOK], `kind == "lostBook"`). */
        val CATEGORY: MuseumCategory = MuseumCategory.LOST_BOOK

        /** [snapshot]'s Lost Books: its whole category's summary. */
        fun of(snapshot: MuseumSnapshot): LostBooks =
            snapshot.summary(CATEGORY).let { LostBooks(found = it.donated, total = it.total) }

        /** [farm]'s Lost Books, re-read on every write to its Museum donations. */
        fun observe(museum: MuseumModel, farm: StoredFarm): Flow<LostBooks> =
            museum.snapshot(farm).map(::of).distinctUntilChanged()

        /**
         * The current farm's Lost Books: a farm switch re-reads them. With no farm none is found, out of the table's
         * Lost Books.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        fun forCurrentFarm(store: FarmStore, guideData: GuideData): Flow<LostBooks> {
            val museum = MuseumModel(store, guideData)
            return store.currentFarm().distinctUntilChangedBy { it?.id }.flatMapLatest { farm ->
                if (farm != null) {
                    observe(museum, farm)
                } else {
                    flow { emit(LostBooks(0, guideData.museum().rows.count { it.kind == CATEGORY.raw })) }
                }
            }
        }
    }
}
