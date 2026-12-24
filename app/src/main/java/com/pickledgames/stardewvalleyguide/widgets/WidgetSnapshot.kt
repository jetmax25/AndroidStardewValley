package com.pickledgames.stardewvalleyguide.widgets

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayVillagerLocation

/**
 * What the widgets show, written by the app (iOS `WidgetSnapshot.swift` at `034ccf35`), under iOS's JSON keys. Every
 * value is the farm's in-game day, never the device's date.
 *
 * Unlike iOS it also stores the facts its text is made from ([season], [day], [year], [Locator.time] and the stable ids
 * beside each name), so the words are made at display time ([WidgetText.render]).
 */
data class WidgetSnapshot(
    /** A file with another version reads as no snapshot ([WidgetSnapshotStore.read]). */
    val schemaVersion: Int,
    /** "Spring 4, Year 2" in English, as written; a widget shows [WidgetText.render]'s. */
    val dateLabel: String,
    val birthdays: List<Birthday>,
    val locator: Locator,
    /** Perfection's weighted whole percent; null when nothing is tracked. */
    val perfectionPercent: Int?,
    /** Pro when the app wrote this; only the Locator and Perfection widgets read it. */
    val isPro: Boolean,
    /** `FarmDate.absoluteDay` (0 = Spring 1, Year 1); optional, as on iOS. */
    val absoluteDay: Int? = null,
    /** The day [dateLabel] is made from: [Season.raw], the day of the season and the year. */
    val season: String? = null,
    val day: Int? = null,
    val year: Int? = null,
) {
    data class Birthday(
        val name: String,
        /** The first loved gift (in season first); null when the villager has none listed. */
        val lovedGift: String?,
        val villagerId: String? = null,
        val lovedGiftId: String? = null,
    )

    data class VillagerLocation(
        val name: String,
        /** The place at [Locator.time], or "Not out yet" in English ([WidgetText.STORED_NOT_OUT_YET]). */
        val location: String,
        val villagerId: String? = null,
        /** The schedule entry's `locationId`; null when the villager is not out yet. */
        val locationId: String? = null,
    )

    data class Locator(
        /** Game time, 600…2600: the last time set on Today's slider. */
        val time: Int,
        /** [time] as the game shows it, as written; a widget shows [WidgetText.render]'s. */
        val timeLabel: String,
        val villagers: List<VillagerLocation>,
    )

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/**
 * The snapshot's words, made from its facts when a widget is drawn. Pure. Game content names (villagers, gifts, places)
 * stay as stored (DECISIONS D9).
 */
object WidgetText {
    /**
     * [snapshot] with its date label, time label and "Not out yet" made from the facts. A label whose facts are absent
     * or unreadable is kept as stored.
     */
    fun render(snapshot: WidgetSnapshot): WidgetSnapshot = snapshot.copy(
        dateLabel = dateLabel(snapshot.season, snapshot.day, snapshot.year) ?: snapshot.dateLabel,
        locator = snapshot.locator.copy(
            timeLabel = TodayStrings.timeText(snapshot.locator.time),
            villagers = snapshot.locator.villagers.map {
                if (it.villagerId != null && it.locationId == null) {
                    it.copy(location = TodayVillagerLocation.NOT_OUT_YET)
                } else {
                    it
                }
            },
        ),
    )

    /**
     * "Spring 4, Year 2" as drawn now; null when a fact is missing or the season unknown. The season stays English, as
     * on Today.
     */
    fun dateLabel(season: String?, day: Int?, year: Int?): String? {
        val known = Season.entries.firstOrNull { it.raw == season } ?: return null
        if (day == null || year == null) return null
        return tr("%@ %@, Year %@", TodayStrings.season(known), day, year)
    }

    /** The English label the snapshot stores (iOS `AppShellWidgets.swift:144`), whatever the language. */
    fun storedDateLabel(season: Season, day: Int, year: Int): String = "${TodayStrings.season(season)} $day, Year $year"

    /** The English place the snapshot stores for a villager not out yet; [render] draws it from the facts. */
    val STORED_NOT_OUT_YET: String = L("Not out yet")
}
