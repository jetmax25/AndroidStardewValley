package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * The heart meter's words and art (iOS `FriendshipText.heartsFigure` / `heartsSpoken`,
 * `FriendshipRows.swift:55-62`, and `FriendshipArt.heart`, `FriendshipViews.swift:21`). English
 * until the languages ticket (S9, D9) moves them to string resources.
 */
object StardewHeartMeter {
    /** A villager's meter. iOS: `FriendshipProgress.maxHearts`. */
    const val CAP: Int = 10

    /** The spouse's or roommate's meter. iOS: `FriendshipProgress.cap(for:)` for the partner. */
    const val PARTNER_CAP: Int = 14

    /** The heart: the Gifts screens' reaction heart. iOS: `FriendshipArt.heart`. */
    const val HEART_ICON: String = "Friendship_Icon"

    /** iOS: `FriendshipText.notSet`. */
    val NOT_SET: String get() = tr("Not set")

    /** iOS: "Hearts not set". */
    val SPOKEN_NOT_SET: String get() = tr("Hearts not set")

    /** [hearts] kept to 0…[cap]; null stays null ("not set", which is not 0). */
    fun clamp(hearts: Int?, cap: Int): Int? = hearts?.coerceIn(0, cap)

    /** The figure: "6/10", or "Not set". */
    fun figure(hearts: Int?, cap: Int): String = clamp(hearts, cap)?.let { "$it/$cap" } ?: NOT_SET

    /** What TalkBack reads: "6 of 10 hearts", or "Hearts not set". */
    fun spoken(hearts: Int?, cap: Int): String = clamp(hearts, cap)?.let { tr("%@ of %@ hearts", it, cap) } ?: SPOKEN_NOT_SET

    /** The meter as a row tag (the Friendship row's first tag, iOS `FriendshipRowView.tags`). */
    fun stat(hearts: Int?, cap: Int): StardewRowStat = StardewRowStat(HEART_ICON, figure(hearts, cap), spoken(hearts, cap))
}

/**
 * The heart meter (iOS: the Friendship row's heart tag): the heart, then [hearts] of [cap] as
 * "6/10", or "Not set" when nothing is stored. [cap] is [StardewHeartMeter.CAP] (10) or
 * [StardewHeartMeter.PARTNER_CAP] (14). One TalkBack stop that reads "6 of 10 hearts" or
 * "Hearts not set". The heart (`Friendship_Icon`) is not one of the template images, so it draws in its own colours; it grows with `body` to 40 dp,
 * as a row tag's icon does.
 */
@Composable
fun StardewHeartMeter(hearts: Int?, cap: Int, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewRowMetric.lineSpacing),
        modifier = modifier.clearAndSetSemantics { contentDescription = StardewHeartMeter.spoken(hearts, cap) },
    ) {
        StardewArtImage(StardewHeartMeter.HEART_ICON, Modifier.size(rowIconSide()))
        Text(StardewHeartMeter.figure(hearts, cap), style = StardewTheme.textStyle(StardewTextRole.Body))
    }
}
