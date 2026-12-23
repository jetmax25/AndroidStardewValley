package com.pickledgames.stardewvalleyguide.widgets

/** The three widgets (iOS `WidgetKind`). */
enum class WidgetKind(
    /** Pro widgets show a placeholder that links to the paywall until the snapshot says Pro. */
    val isPro: Boolean,
) {
    /** Free: today's birthdays on the farm. */
    BIRTHDAYS(isPro = false),

    /** Four villagers and where they are at Today's slider time. */
    LOCATOR(isPro = true),

    /** The weighted Perfection percent. */
    PERFECTION(isPro = true),
}

/** What one widget shows, decided from the snapshot (iOS `WidgetEntryContent`). */
sealed interface WidgetEntryContent {
    /** No snapshot yet (the app has not run since install, or the file is unreadable). */
    data object NeedsApp : WidgetEntryContent

    /** A Pro widget for a user without Pro. */
    data object ProPlaceholder : WidgetEntryContent

    data class Birthdays(val dateLabel: String, val birthdays: List<WidgetSnapshot.Birthday>) : WidgetEntryContent

    data class Locator(val dateLabel: String, val locator: WidgetSnapshot.Locator) : WidgetEntryContent

    data class Perfection(val percent: Int?) : WidgetEntryContent

    /** Where a tap goes: the placeholder to the paywall, the Perfection widget to its screen, the rest to Today. */
    fun url(kind: WidgetKind): String = WidgetDeepLink.url(
        when {
            this == ProPlaceholder -> WidgetDeepLink.Host.PAYWALL
            kind == WidgetKind.PERFECTION -> WidgetDeepLink.Host.PERFECTION
            else -> WidgetDeepLink.Host.TODAY
        },
    )
}

/** iOS `WidgetTimelineLogic`. Pure; the words come from [WidgetText.render]. */
object WidgetTimelineLogic {
    fun entry(kind: WidgetKind, snapshot: WidgetSnapshot?): WidgetEntryContent {
        if (snapshot == null) return WidgetEntryContent.NeedsApp
        // Birthdays is free and never reads Pro.
        if (kind.isPro && !snapshot.isPro) return WidgetEntryContent.ProPlaceholder
        val shown = WidgetText.render(snapshot)
        return when (kind) {
            WidgetKind.BIRTHDAYS -> WidgetEntryContent.Birthdays(shown.dateLabel, shown.birthdays)
            WidgetKind.LOCATOR -> WidgetEntryContent.Locator(shown.dateLabel, shown.locator)
            WidgetKind.PERFECTION -> WidgetEntryContent.Perfection(shown.perfectionPercent)
        }
    }
}
