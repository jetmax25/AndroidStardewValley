package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

/**
 * One villager on the Villagers grid and detail: iOS VillagersFeature's own `Villager`
 * (`Packages/VillagersFeature/Sources/VillagersFeature/VillagersModels.swift` at `034ccf35`).
 */
data class Villager(
    /** The villager's name, as iOS `GDVillager.id`; for vanilla rows it equals the `Villagers.json` id. */
    val id: String,
    val name: String,
    val birthday: StardewDate?,
    /** `Villagers.json` `marriageable`. */
    val canMarry: Boolean,
    val heartEventCount: Int,
    /** Of those, the 14-heart events only the farm's spouse or roommate sees. */
    val spouseOnlyEventCount: Int = 0,
) {
    /** "Fall 13", or "—" with no birthday. */
    val birthdayDisplay: String get() = birthday?.display ?: NO_BIRTHDAY

    companion object {
        const val NO_BIRTHDAY = "—"

        /** iOS `Villager(gd:)` over `VillagerRow.dto`. */
        fun of(row: VillagerRow): Villager = Villager(
            id = row.name,
            name = row.name,
            birthday = StardewDate.of(row.birthday),
            canMarry = row.marriageable,
            heartEventCount = row.events.size,
            spouseOnlyEventCount = row.events.count { it.spouseOnly },
        )
    }
}

/**
 * The Villagers "Romance" section: iOS `VillagerRomanceFilter` (`VillagersViewModel.swift`). [raw] is what the list
 * keeps under extra [EXTRA_KEY] of list `villagers`: never change it.
 */
enum class VillagerRomanceFilter(val raw: String) {
    ALL("all"),
    ROMANCEABLE("romanceable");

    val title: String
        get() = when (this) {
            ALL -> trc("VillagersFeature", "All")
            ROMANCEABLE -> tr("Romanceable")
        }

    fun matches(villager: Villager): Boolean = this == ALL || villager.canMarry

    companion object {
        /** The `extras` key the choice is saved under. */
        const val EXTRA_KEY = "romance"

        /** A missing or unknown saved value is All (iOS `testAnUnknownStoredRomanceFallsBackToAll`). */
        fun fromRaw(raw: String?): VillagerRomanceFilter = entries.firstOrNull { it.raw == raw } ?: ALL
    }
}

/**
 * The Villagers grid's rows: iOS `VillagersViewModel`. Pure over the rows, so a screen recomputes it when the sort or
 * filter changes.
 */
object VillagerListModel {

    /**
     * In-game order is the calendar of birthdays (the game has no villager id to sort by), a villager with none last;
     * A–Z is by name. [rows] in `Villagers.json` order.
     */
    fun villagers(rows: List<VillagerRow>, sort: ListSort, romance: VillagerRomanceFilter): List<Villager> {
        val shown = rows.map(Villager::of).filter(romance::matches)
        return when (sort) {
            ListSort.IN_GAME -> shown.sortedByCalendar { it.birthday }
            ListSort.ALPHABETICAL -> shown.sortedBy { it.name }
        }
    }

    suspend fun villagers(guideData: GuideData, sort: ListSort, romance: VillagerRomanceFilter): List<Villager> =
        villagers(guideData.villagers().rows, sort, romance)
}
