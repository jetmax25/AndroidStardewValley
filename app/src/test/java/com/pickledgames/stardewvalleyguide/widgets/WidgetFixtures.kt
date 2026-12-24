package com.pickledgames.stardewvalleyguide.widgets

/**
 * Spring 4, Year 2 at 1:00 PM, its stored labels deliberately wrong: a widget showing one drew the snapshot as written
 * instead of `WidgetTimelineLogic.entry`'s.
 */
internal fun widgetSnapshot(
    isPro: Boolean = true,
    percent: Int? = 42,
    birthdays: List<WidgetSnapshot.Birthday> = listOf(
        WidgetSnapshot.Birthday("Kent", "Fiddlehead Risotto"),
        WidgetSnapshot.Birthday("Leah", null),
    ),
    villagers: List<WidgetSnapshot.VillagerLocation> = listOf(
        WidgetSnapshot.VillagerLocation("Abigail", "Pierre's General Store", "abigail", "seed-shop"),
        WidgetSnapshot.VillagerLocation("Sam", "stored place", "sam", null),
    ),
) = WidgetSnapshot(
    schemaVersion = WidgetSnapshot.CURRENT_SCHEMA_VERSION,
    dateLabel = "stored date",
    birthdays = birthdays,
    locator = WidgetSnapshot.Locator(1300, "stored time", villagers),
    perfectionPercent = percent,
    isPro = isPro,
    season = "spring",
    day = 4,
    year = 2,
)
