package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday

/**
 * A villager's relationship on the farm, derived, never stored: iOS `FriendshipStatus` at `034ccf35`
 * (`Packages/FarmStorage/Sources/FarmStorage/FriendshipRules.swift`). Married or roommate = the farm's spouse slot plus
 * the marriage table's kind; dating = the `friendshipDating` slot; otherwise friend.
 */
enum class FriendshipStatus { FRIEND, DATING, MARRIED, ROOMMATE }

/**
 * The friendship rules every reader shares: a 1:1 port of iOS `FriendshipRules` at `034ccf35`
 * (`Packages/FarmStorage/Sources/FarmStorage/FriendshipRules.swift`). Pure: in-game days are
 * [com.pickledgames.stardewvalleyguide.farm.FarmDate.absoluteDay] passed as `Int`s. Day 0 is Spring 1, Year 1.
 */
object FriendshipRules {
    /** Gifts a villager accepts per week, outside their birthday. */
    const val GIFTS_PER_WEEK = 2

    /** A birthday gift's friendship multiplier (the tracker's ×8 badge). */
    const val BIRTHDAY_GIFT_MULTIPLIER = 8

    /** Friendship points per heart. The app stores whole hearts; save import divides by this. */
    const val POINTS_PER_HEART = 250

    internal const val DAYS_PER_SEASON = 28
    internal const val DAYS_PER_YEAR = 112

    /** Kent comes home on Spring 1, Year 2. */
    internal const val KENT_RETURNS_ON_DAY = 112

    // Status and the full meter

    /** The partner slot wins over dating: [FriendshipStatus.ROOMMATE] when the marriage table says so, else married. */
    fun status(isPartner: Boolean, partnerKind: MarriageKind?, isDating: Boolean): FriendshipStatus {
        if (isPartner) return if (partnerKind == MarriageKind.ROOMMATE) FriendshipStatus.ROOMMATE else FriendshipStatus.MARRIED
        return if (isDating) FriendshipStatus.DATING else FriendshipStatus.FRIEND
    }

    /**
     * Hearts at which the meter is full: 14 for the spouse or roommate; 10 when dating or not dateable; 8 for a
     * dateable villager who is not dating. It drives decay and hide-completed only, never a clamp: the stored hearts
     * keep [FriendshipProgress]'s caps.
     */
    fun meterFull(isDateable: Boolean, status: FriendshipStatus): Int = when (status) {
        FriendshipStatus.MARRIED, FriendshipStatus.ROOMMATE -> 14
        FriendshipStatus.DATING -> 10
        FriendshipStatus.FRIEND -> if (isDateable) 8 else 10
    }

    // The gift week

    /** Days 7, 14, 21 and 28 of every season. A season has 28 days, so the weekday never drifts across seasons. */
    fun isSunday(day: Int): Boolean = day % 7 == 6

    /** The week a day falls in; it changes exactly on a Sunday. Spring 28 and Summer 1–6 share a week. */
    fun giftWeek(day: Int): Int = (day + 1) / 7

    /** The `friendshipGifts` text, comma-separated absolute-day stamps; unreadable parts are skipped. */
    fun stamps(text: String?): List<Int> {
        if (text == null) return emptyList()
        return text.split(",").filter { it.isNotEmpty() }.mapNotNull { it.trim().toIntOrNull() }
    }

    /** The text for [stamps], sorted; null when there are none (clears the slot). */
    fun text(stamps: List<Int>): String? =
            if (stamps.isEmpty()) null else stamps.sorted().joinToString(",")

    fun giftedToday(stamps: List<Int>, today: Int): Boolean = today in stamps

    /** Gifts in today's week up to today. A stamp after today (the date was stepped back) does not count. */
    fun giftsThisWeek(stamps: List<Int>, today: Int): Int =
            stamps.count { it <= today && giftWeek(it) == giftWeek(today) }

    /**
     * One gift a day; two a week, except on the villager's birthday and for the farm's spouse or roommate, who take
     * one a day all week (1.6 `NPC.cs`: `GiftsThisWeek < 2 || who.spouse == base.Name || … isBirthday()`).
     */
    fun canGiftToday(stamps: List<Int>, today: Int, isBirthday: Boolean, isPartner: Boolean): Boolean {
        if (giftedToday(stamps, today)) return false
        return isBirthday || isPartner || giftsThisWeek(stamps, today) < GIFTS_PER_WEEK
    }

    // Birthdays

    /** Whether absolute day [today] is [birthday] in any year. A birthday with no season never matches. */
    fun isBirthday(birthday: Birthday?, today: Int): Boolean {
        if (birthday == null || today < 0) return false
        val dayOfYear = today % DAYS_PER_YEAR
        val season = Season.entries[dayOfYear / DAYS_PER_SEASON]
        return birthday.season == season.raw && birthday.day == dayOfYear % DAYS_PER_SEASON + 1
    }

    /** 8 on the villager's birthday, else 1. */
    fun giftMultiplier(birthday: Birthday?, today: Int): Int =
            if (isBirthday(birthday, today)) BIRTHDAY_GIFT_MULTIPLIER else 1

    // Decay

    /**
     * "Loses points tonight": stored hearts above 0, not talked to today, and either the spouse (whose friendship
     * decays even when full) or a meter that is not full. The app warns; it simulates no point loss.
     */
    fun decayWarning(hearts: Int?, talkedToday: Boolean, status: FriendshipStatus, meterFull: Int): Boolean {
        if (hearts == null || hearts <= 0 || talkedToday) return false
        return status == FriendshipStatus.MARRIED || status == FriendshipStatus.ROOMMATE || hearts < meterFull
    }

    // Availability

    /**
     * Whether the villager can be talked to and gifted today: Kent from Spring 1, Year 2; Leo once Ginger Island is
     * unlocked; everyone else always. [villagerId] is the Villagers id.
     */
    fun isAvailable(villagerId: String, today: Int, gingerIslandUnlocked: Boolean): Boolean = when (villagerId) {
        "Kent" -> today >= KENT_RETURNS_ON_DAY
        "Leo" -> gingerIslandUnlocked
        else -> true
    }
}
