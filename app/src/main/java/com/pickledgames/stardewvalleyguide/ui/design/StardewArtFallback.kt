package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * What a place draws instead of a portrait whose iOS asset name has no exported sprite (ASV-410): the feature's
 * stand-in for [iosName], or null to keep [StardewArtImage]'s blank. iOS hands CoreUI an image (a feature's `sprite`
 * closure returns `StardewInitialsAvatar.image(for:)` for a content pack's villager); Android's components take the
 * art by name, so the feature provides this through [LocalStardewArtFallback] around the part it draws.
 *
 * The design system knows no villager: the feature decides which names get a stand-in and checks for a sprite itself.
 */
fun interface StardewArtFallback {
    /** The stand-in for [iosName], drawn into the art's own frame (the modifier it is handed), or null. */
    fun standIn(iosName: String): (@Composable (Modifier) -> Unit)?
}

/**
 * The [StardewArtFallback] of the part being drawn; null (the default) everywhere a feature has not provided one, so
 * every place draws [StardewArtImage]'s blank for a missing sprite as before.
 */
val LocalStardewArtFallback = staticCompositionLocalOf<StardewArtFallback?> { null }

/**
 * A portrait or row sprite: [LocalStardewArtFallback]'s stand-in for [iosName] when it has one, else
 * [StardewArtImage]. Used where iOS draws a feature's `sprite` image as a portrait: the tile's villager portrait and
 * composite art ([StardewTileForm.Villager], [StardewTileForm.VillagerComposite]), the detail header's art and a
 * row's sprite.
 */
@Composable
internal fun StardewPortraitArt(iosName: String?, modifier: Modifier) {
    val standIn = iosName?.let { name -> LocalStardewArtFallback.current?.standIn(name) }
    if (standIn != null) standIn(modifier) else StardewArtImage(iosName, modifier)
}
