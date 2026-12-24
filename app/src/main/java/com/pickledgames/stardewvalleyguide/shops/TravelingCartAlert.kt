package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn

// ASV-512: the Traveling Cart's alert in the shops header. iOS `TravelingCartAlert.swift:5-58` (`Packages/ShopsFeature/
// Sources/ShopsFeature/` at `034ccf35`). English word for word (the iOS catalog's English values equal its keys, with
// the "1 open bundle item" plural variation).

/** One bundle item as the alert reads it: iOS `BundleItemRecord`'s name, check-off, cart flag and availability. */
data class CartBundleItem(
    val name: String,
    val isCompleted: Boolean,
    val travelingMerchant: Boolean,
    /**
     * The seasons the item can be had in; null when its availability is not known (never counted). Android reads a row
     * listing no season as unknown (see [CartBundle.from]).
     */
    val seasons: Set<Season>?,
)

/** One bundle as the alert reads it: iOS `BundleRecord`'s name, completion and items. */
data class CartBundle(val name: String, val isCompleted: Boolean, val items: List<CartBundleItem>) {
    companion object {
        /**
         * The Center's standard rooms ([ShopsCenter.standardRooms]) as the alert's input, in the rooms' order. Each
         * item's availability is its bundle row's seasons. A row listing no season is read as unknown (null), so
         * ASV-511's "Mystery" fixture can stand for iOS's nil availability (left only on legacy Realm items). iOS
         * seeds all four season flags for every bundle row, so it would read such a row as never in season and count
         * it; no bundled standard row lists no season (0 of 135), so the two never differ on bundled data.
         */
        fun from(rooms: List<CcRoom>): List<CartBundle> = rooms.flatMap { it.bundles }.map { bundle ->
            CartBundle(
                name = bundle.name,
                isCompleted = bundle.isCompleted,
                items = bundle.items.map { item ->
                    CartBundleItem(
                        name = item.name,
                        isCompleted = item.isCompleted,
                        travelingMerchant = item.travelingMerchant,
                        seasons = item.seasons
                            .mapNotNull { raw -> Season.entries.firstOrNull { it.raw == raw } }
                            .toSet()
                            .takeIf { item.seasons.isNotEmpty() },
                    )
                },
            )
        }
    }
}

/**
 * On the cart's days, how many open Community Center bundle items the Traveling Cart can sell that the farm cannot get
 * from its season now (iOS `TravelingCartAlert`, gate G2).
 *
 * An item counts when it is not done, its bundle is not done, it is flagged `travelingMerchant`, and its availability
 * is known and leaves out the farm's season. An item with no known availability is not counted. The bundles are the
 * Center's standard ones; on a Remixed Bundles farm the alert carries [REMIX_NOTE] (remixed picks are not counted).
 */
data class TravelingCartAlert(val items: List<Item>, val isRemixed: Boolean) {

    /** One item the cart can sell, as the bundle names it. */
    data class Item(val name: String, val bundleName: String) {
        /** "Summer Crops Bundle/Melon". */
        val id: String get() = "$bundleName/$name"
    }

    val count: Int get() = items.size

    /** "Traveling Cart is here — 2 open bundle items can appear in its stock". */
    val text: String
        get() = when (count) {
            0 -> tr("Traveling Cart is here — no open bundle items out of season can appear in its stock")
            else -> trn(
                count,
                "Traveling Cart is here — 1 open bundle item can appear in its stock",
                "Traveling Cart is here — %lld open bundle items can appear in its stock",
            )
        }

    companion object {
        val REMIX_NOTE: String get() = tr("Counts the standard bundles only: remixed bundle picks are not included.")

        /** The alert on one of [cartDays] (the cart's open weekdays), null on any other day. */
        fun make(
            weekday: FarmWeekday,
            cartDays: List<FarmWeekday>,
            season: Season,
            bundles: List<CartBundle>,
            remixed: Boolean,
        ): TravelingCartAlert? {
            if (weekday !in cartDays) return null
            return TravelingCartAlert(openItems(season, bundles), remixed)
        }

        /**
         * The items the alert counts, whatever the day: open, in an open bundle, flagged for the cart, and with a known
         * availability that leaves out [season].
         */
        fun openItems(season: Season, bundles: List<CartBundle>): List<Item> =
            bundles.filter { !it.isCompleted }.flatMap { bundle ->
                bundle.items
                    .filter { item ->
                        val seasons = item.seasons
                        !item.isCompleted && item.travelingMerchant && seasons != null && season !in seasons
                    }
                    .map { Item(it.name, bundle.name) }
            }
    }
}
