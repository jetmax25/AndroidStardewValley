package com.pickledgames.stardewvalleyguide.widgets

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules

/**
 * Builds the snapshot from plain values (iOS `WidgetSnapshotWriter.swift` at `034ccf35`). Pure: the day is the farm's
 * and nothing here reads a store.
 *
 * - Birthdays: villagers whose birthday is the day and who are around ([FriendshipRules.isAvailable]), in name order.
 * - Locator: the [LOCATOR_COUNT] available villagers with a "where is everyone" row and the most hearts (null = 0), ties
 *   by name.
 */
object WidgetSnapshotWriter {
    const val LOCATOR_COUNT = 4

    data class Villager(
        val id: String,
        val name: String,
        val birthday: Birthday?,
        /** The first loved gift for the day's season (in season first), and its item id. */
        val lovedGift: String?,
        val lovedGiftId: String?,
        /** Stored hearts on the farm; null when none are stored. */
        val hearts: Int?,
        /** Today's "where is everyone" text at the slider time; null when Today lists no row for them. */
        val location: String?,
        /** The schedule entry's `locationId`; null when not out yet. */
        val locationId: String?,
    )

    data class Input(
        val absoluteDay: Int,
        val dateLabel: String,
        val gingerIslandUnlocked: Boolean,
        /** Today's slider time, already snapped to its steps. */
        val sliderTime: Int,
        val sliderTimeLabel: String,
        val villagers: List<Villager>,
        val perfectionPercent: Int?,
        val isPro: Boolean,
    )

    fun make(input: Input): WidgetSnapshot {
        val around = input.villagers.filter {
            FriendshipRules.isAvailable(it.id, input.absoluteDay, input.gingerIslandUnlocked)
        }
        val birthdays = around
            .filter { FriendshipRules.isBirthday(it.birthday, input.absoluteDay) }
            .sortedBy { it.name }
            .map { WidgetSnapshot.Birthday(it.name, it.lovedGift, villagerId = it.id, lovedGiftId = it.lovedGiftId) }
        val located = around
            .filter { it.location != null }
            .sortedWith(compareByDescending<Villager> { it.hearts ?: 0 }.thenBy { it.name })
            .take(LOCATOR_COUNT)
            .map { WidgetSnapshot.VillagerLocation(it.name, it.location!!, villagerId = it.id, locationId = it.locationId) }
        val date = FarmDate(input.absoluteDay)
        return WidgetSnapshot(
            schemaVersion = WidgetSnapshot.CURRENT_SCHEMA_VERSION,
            dateLabel = input.dateLabel,
            birthdays = birthdays,
            locator = WidgetSnapshot.Locator(input.sliderTime, input.sliderTimeLabel, located),
            perfectionPercent = input.perfectionPercent,
            isPro = input.isPro,
            absoluteDay = input.absoluteDay,
            season = date.season.raw,
            day = date.day,
            year = date.year,
        )
    }
}
