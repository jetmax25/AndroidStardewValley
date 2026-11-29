package com.pickledgames.stardewvalleyguide.ui.design

/**
 * The platform tokens (iOS GUIDELINES "Platform tokens"). iOS keeps an iOS 26 glass treatment and
 * an iOS 18–25 fallback per token; Android has no system glass, so each token here is the iOS
 * fallback column. Glass is for chrome only: rows, cards and tiles stay [StardewColors.surfaceRow].
 *
 * - `chrome.bubble`: the Ask bubble, an opaque [StardewColors.assistant] capsule with [bubbleElevation].
 * - `chrome.control`: the "Sort & filter" button, a [StardewColors.fillButton] capsule, title [StardewColors.textOnFill].
 * - `chrome.sheet`: the filter sheet, content on [StardewColors.surfaceCard], opening at half height.
 * - `chrome.bar`: [bar], a bare bar over the art.
 * - `chrome.barTitle`: the two-line bar title (screen name over the farm), built in ASV-009.
 * - `chrome.strip`: [strip], the wood tab strip.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewChrome.swift`.
 */
object StardewChrome {
    /** What a bar or the strip draws behind itself. iOS: `StardewChrome.Backing`. */
    enum class Backing {
        /** Nothing: the art shows through. */
        Bare,

        /** [StardewColors.wood]. */
        Wood,
    }

    /** `chrome.bubble`'s shadow. iOS: `StardewChrome.bubble`. */
    val bubbleElevation: StardewElevation.Soft = StardewElevation.floating

    /** `chrome.bar`. iOS: `StardewChrome.bar` (`.bare`). */
    val bar: Backing = Backing.Bare

    /** `chrome.strip`. iOS: `StardewChrome.strip` (`.wood`). */
    val strip: Backing = Backing.Wood
}
