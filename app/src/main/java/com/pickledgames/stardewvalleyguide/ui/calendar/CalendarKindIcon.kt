package com.pickledgames.stardewvalleyguide.ui.calendar

import com.pickledgames.stardewvalleyguide.calendar.CalendarEntryKind

/**
 * The sprite each kind draws on the Calendar's grid, by its iOS imageset name (drawn through `StardewArt`), as iOS
 * `CalendarKindIcon` (`Packages/CalendarFeature/Sources/CalendarFeature/CalendarFeature.swift:86-101` at `034ccf35`,
 * GUIDELINES "Calendar kind icons"). Words always go with them: the day sheet, the filter sheet and every cell's
 * TalkBack label.
 */
object CalendarKindIcon {
    fun assetName(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.BIRTHDAY -> "CakeIcon"
        CalendarEntryKind.FESTIVAL -> "Gift_Icon"
        CalendarEntryKind.SHOP_CLOSURE -> "sign"
        CalendarEntryKind.QUEEN_OF_SAUCE -> "Fried_Egg"
        CalendarEntryKind.BOOKSELLER -> "Lost Book"
        CalendarEntryKind.TRAVELING_CART -> "Traveling_Cart"
        CalendarEntryKind.KROBUS_SPECIAL -> "Krobus"
        CalendarEntryKind.NIGHT_MARKET -> "Midnight_Squid"
        // iOS SVG-414: the Notes & To-dos hub row's sprite.
        CalendarEntryKind.TODO -> "Dwarf_Scroll_II"
    }
}
