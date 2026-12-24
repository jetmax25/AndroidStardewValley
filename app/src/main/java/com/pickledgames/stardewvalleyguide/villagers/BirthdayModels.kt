package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * One villager's birthday: iOS `BirthdayEntry` (`Packages/BirthdaysFeature/Sources/BirthdaysFeature/BirthdaysModels.swift`
 * at `034ccf35`).
 */
data class BirthdayEntry(
    /** The villager's name: what Birthdays hands to the villager detail (iOS `VillagerID(gd.name)`). */
    val id: String,
    val name: String,
    val season: Season,
    val day: Int,
) {
    /** "Spring 4". */
    val dateDisplay: String get() = "${season.displayName} $day"

    companion object {
        /** Null for a villager with no birthday (or a season the app does not know): there is no date to list. */
        fun of(row: VillagerRow): BirthdayEntry? {
            val date = StardewDate.of(row.birthday) ?: return null
            return BirthdayEntry(id = row.name, name = row.name, season = date.season, day = date.day)
        }
    }
}

/** One day of the calendar: its number, and whose birthday it is, if anyone's. iOS `BirthdayDay`. */
data class BirthdayDay(val day: Int, val entries: List<BirthdayEntry>) {
    /** What TalkBack reads: "Spring 4, Kent's birthday", "Spring 4, Kent and Jodi's birthday", or "Spring 5". */
    fun accessibilityLabel(season: Season): String {
        val date = "${season.displayName} $day"
        if (entries.isEmpty()) return date
        val names = entries.drop(1).fold(entries[0].name) { joined, entry -> trc("BirthdaysFeature", "%@ and %@", joined, entry.name) }
        return tr("%@, %@'s birthday", date, names)
    }
}

/** The season before, wrapping: Winter comes before Spring. iOS `GDSeason.previous`. */
val Season.previousSeason: Season get() = Season.entries[(ordinal + Season.entries.size - 1) % Season.entries.size]

/** The season after, wrapping: Spring comes after Winter. iOS `GDSeason.next`. */
val Season.nextSeason: Season get() = Season.entries[(ordinal + 1) % Season.entries.size]

/**
 * Birthdays: one season at a time, the calendar and the list under it. iOS `BirthdaysViewModel`
 * (`BirthdaysViewModel.swift`), with the season and sort passed in rather than held.
 */
class BirthdaysModel(rows: List<VillagerRow>) {

    /** Every villager with a birthday, in `Villagers.json` order. */
    private val entries: List<BirthdayEntry> = rows.mapNotNull(BirthdayEntry::of)

    /** [season]'s birthdays by day; two on one day keep `Villagers.json` order. */
    fun birthdays(season: Season): List<BirthdayEntry> =
        entries.filter { it.season == season }.sortedByCalendar { StardewDate(it.season, it.day) }

    /** The list under the calendar: in-game by day, or A–Z by name. */
    fun rows(season: Season, sort: ListSort): List<BirthdayEntry> {
        val shown = birthdays(season)
        return when (sort) {
            ListSort.IN_GAME -> shown
            ListSort.ALPHABETICAL -> shown.sortedBy { it.name }
        }
    }

    /** Days 1 to [DAYS_IN_SEASON] of [season], each with its birthdays. */
    fun days(season: Season): List<BirthdayDay> {
        val shown = birthdays(season)
        return (1..DAYS_IN_SEASON).map { day -> BirthdayDay(day, shown.filter { it.day == day }) }
    }

    companion object {
        /** A season has 28 days, in 4 weeks of 7. */
        const val DAYS_IN_SEASON = 28

        /** The model over [guideData]'s villagers now: the merged ones while a farm's content pack is on. */
        suspend fun load(guideData: GuideData): BirthdaysModel = BirthdaysModel(guideData.villagers().rows)

        /**
         * ASV-409 (BACKLOG 8.2.5): [load] now and again on every [GuideData.packGeneration], so a pack villager's
         * birthday shows while its pack is on and leaves when it is turned off, without leaving Birthdays (iOS
         * `BirthdaysViewModel` reads the loader's villagers, `BirthdaysViewModel.swift:58`).
         */
        fun follow(guideData: GuideData): Flow<BirthdaysModel> = guideData.packGeneration.map { load(guideData) }
    }
}
