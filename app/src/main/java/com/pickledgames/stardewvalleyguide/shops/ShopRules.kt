package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season

// ASV-510: iOS `ShopRules` (`Packages/ShopsFeature/Sources/ShopsFeature/ShopRules.swift:14-53` at `034ccf35`).

/**
 * The hours rules the tables state only in words. Each is keyed by the shop's id (= its [ShopClosure.id]) and restates
 * one sentence of a bundled note; `ShopHoursTest.everyRuleIsPinnedToTheNoteItRestates` pins every rule to that
 * sentence, so a data change that rewords or drops it turns a test red rather than leaving a stale rule.
 *
 * - Community Center rules compute: Pierre opens on Wednesdays once the Center is restored, the Blacksmith's Friday
 *   closure starts then, and JojaMart shuts for good.
 * - Season and date rules compute: the Ice Cream Stand opens in summer only; the Oasis closes at 1:00 PM on Fall 15;
 *   the Carpenter's Shop closes at 4:00 PM on Fridays.
 * - Weather rules never compute Closed: the Fish Shop's Saturday closure (dry days only) shows its note, and the Ice
 *   Cream Stand's rain closure is a caveat on Open.
 */
internal data class ShopRules(
    val closedForGoodWhenCCRestored: Boolean = false,
    val onlySeason: Season? = null,
    val dayOffOnlyWhenCCRestored: FarmWeekday? = null,
    val dayOffLiftedWhenCCRestored: FarmWeekday? = null,
    val dayOffOnlyOnDryDays: FarmWeekday? = null,
    val rainCaveat: Boolean = false,
    val closesEarly: List<EarlyClose> = emptyList(),
    val weekdayClose: Map<FarmWeekday, Int> = emptyMap(),
) {
    /** On [day] of [season] the shop closes at [time] (HHMM) instead of its dated closure shutting it all day. */
    data class EarlyClose(val season: Season, val day: Int, val time: Int)

    companion object {
        val NONE = ShopRules()

        /** The rule for a shop id; [NONE] for a shop the notes give no rule. */
        fun rule(shopId: String): ShopRules = TABLE[shopId] ?: NONE

        /** Each rule and the note sentence it restates (pinned by `ShopHoursTest`). */
        val TABLE: Map<String, ShopRules> = mapOf(
            // ShopClosures note: "Opens on Wednesdays too once the Community Center bundles are finished."
            "pierres-general-store" to ShopRules(dayOffLiftedWhenCCRestored = FarmWeekday.WEDNESDAY),
            // ShopClosures note: "The Friday closure starts only after the Community Center is restored."
            "blacksmith" to ShopRules(dayOffOnlyWhenCCRestored = FarmWeekday.FRIDAY),
            // ShopClosures note: "Shuts for good once the Community Center bundles are finished."
            "jojamart" to ShopRules(closedForGoodWhenCCRestored = true),
            // ShopClosures note: "The Saturday closure applies only on dry days."
            "fish-shop" to ShopRules(dayOffOnlyOnDryDays = FarmWeekday.SATURDAY),
            // ShopClosures note: "Opens in summer only, and also stays shut when it rains."
            "ice-cream-stand" to ShopRules(onlySeason = Season.SUMMER, rainCaveat = true),
            // ShopClosures extra closure, Fall 15: "Closed after 1pm".
            "oasis" to ShopRules(closesEarly = listOf(EarlyClose(Season.FALL, 15, 1300))),
            // Shops note: "Closes at 4:00 PM on Fridays, …".
            "carpenters-shop" to ShopRules(weekdayClose = mapOf(FarmWeekday.FRIDAY to 1600)),
        )
    }
}
