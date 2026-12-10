package com.pickledgames.stardewvalleyguide.ui.villagers

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.pickledgames.stardewvalleyguide.ui.design.LocalStardewArtFallback
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtFallback
import com.pickledgames.stardewvalleyguide.ui.design.StardewInitialsAvatar
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.util.concurrent.ConcurrentHashMap

/**
 * The villager-aware art lookup (ASV-410): a villager's exported sprite when there is one, else, for a name the guide
 * lists as a villager ([villagers]: `GuideData.villagers()`, merged with the farm's content packs, ASV-408), the
 * initials avatar ([StardewInitialsAvatar], ASV-407) in the art's own frame. Anything else (an item, a name no
 * villager has) keeps the blank. A content pack carries no images, so a pack villager is the one that gets initials.
 *
 * iOS source (`034ccf35`): `AppShellContentPacks.swift` `villagerAwareSprite` (:47-55: the sprite, else the initials
 * only for a lookup with no item id), `villagerPortrait` (:57-61, item detail's "Loved by") and `initialsPortrait`
 * (:64-70: a `Villager_<name>` asset name drops the prefix, then the name must be a listed villager). Only the new
 * Compose screens provide it ([ProvideVillagerArt]); the old screens never call it (D11).
 */
class VillagerArt(private val villagers: Set<String>, private val hasSprite: (String) -> Boolean) {
    /** Whether a sprite exists, per asset name: the lookup runs on every draw of a tile. */
    private val sprites = ConcurrentHashMap<String, Boolean>()

    /**
     * The villager whose initials stand in for [assetName] (a villager's name, or the grid's `Villager_<name>`), or
     * null: the name has an exported sprite, the lookup has an item id ([itemId], never initials), or no listed
     * villager has that name.
     */
    fun initialsFor(assetName: String?, itemId: String? = null): String? {
        if (itemId != null || assetName.isNullOrEmpty()) return null
        if (sprites.getOrPut(assetName) { hasSprite(assetName) }) return null
        return assetName.removePrefix(VILLAGER_ART_PREFIX).takeIf { it in villagers }
    }

    /** The design system's hook ([LocalStardewArtFallback]): the initials avatar for [initialsFor]'s villager. */
    val fallback: StardewArtFallback = StardewArtFallback { name ->
        initialsFor(name)?.let { villager -> { modifier -> VillagerInitialsArt(villager, modifier) } }
    }

    companion object {
        /** The grid's quick-info art prefix (iOS `"Villager_"`, [VillagersGridMetric.quickInfoArt]). */
        const val VILLAGER_ART_PREFIX: String = "Villager_"

        /** Whether [SpriteResolver] has an exported sprite for an asset name, in [context]. */
        fun spriteExists(context: Context): (String) -> Boolean = { name -> SpriteResolver.find(context, name) != null }
    }
}

/**
 * [villager]'s initials avatar filling the art's frame: square, as iOS's image is, at the frame's shorter side and
 * centred (iOS draws the square image aspect-fit in the frame), with the frame's own square corners.
 *
 * ASV-544: a plain [Layout], not `BoxWithConstraints` (a `SubcomposeLayout`, which throws when a parent asks its
 * intrinsic size, e.g. a `Row(Modifier.height(IntrinsicSize.Min))`). The measure takes the side from the constraints
 * (`min(maxWidth, maxHeight)`) into a state, and the avatar is composed at that side (on the next frame when the side
 * changes, as the probe and the drawing are otherwise unchanged); its intrinsic size is a square on the given side.
 */
@Composable
internal fun VillagerInitialsArt(villager: String, modifier: Modifier) {
    val probe = LocalVillagerInitialsProbe.current
    if (probe != null) SideEffect { probe(villager) }
    var side by remember { mutableStateOf<Dp?>(null) }
    val policy = remember { InitialsArtMeasurePolicy { side = it } }
    Layout(
        content = { side?.let { StardewInitialsAvatar(villager, side = it, shape = RectangleShape) } },
        modifier = modifier,
        measurePolicy = policy,
    )
}

/**
 * [VillagerInitialsArt]'s measure, as `BoxWithConstraints(contentAlignment = Center)` measured it: the side is the
 * constraints' shorter bounded side ([onSide], when it changes), the avatar is centred in a frame of at least the
 * constraints' minimum. Intrinsics answer a square: the side asked about, or nothing for an unbounded one.
 */
private class InitialsArtMeasurePolicy(private val onSide: (Dp) -> Unit) : MeasurePolicy {
    private var lastSide: Dp? = null

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val bounded = listOfNotNull(
            constraints.maxWidth.takeIf { constraints.hasBoundedWidth },
            constraints.maxHeight.takeIf { constraints.hasBoundedHeight },
        )
        val side = (bounded.minOrNull() ?: 0).toDp()
        if (side != lastSide) {
            lastSide = side
            onSide(side)
        }
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = (placeables.maxOfOrNull { it.width } ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            placeables.forEach {
                it.place(Alignment.Center.align(IntSize(it.width, it.height), IntSize(width, height), layoutDirection))
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        square(height)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        square(height)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        square(width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        square(width)

    private fun square(other: Int): Int = if (other == Constraints.Infinity) 0 else other
}

/**
 * Tests only: told each villager whose initials avatar is drawn. The avatar is not a TalkBack node and the tiles and
 * rows clear their children's semantics, so a test cannot find it in the semantics tree.
 */
@VisibleForTesting
internal val LocalVillagerInitialsProbe = staticCompositionLocalOf<((villager: String) -> Unit)?> { null }

/**
 * A [VillagerArt] over [villagers]: names the screen already read from `GuideData.villagers()` or from a table built
 * on it, so they follow the farm's packs as the screen does (the grid's rows, the villager page's row, item detail's
 * "Loved by" names from the merged gift tastes, a search's villager results from the index ASV-409 rebuilds).
 */
@Composable
fun rememberVillagerArt(villagers: Collection<String>): VillagerArt {
    val context = LocalContext.current.applicationContext
    val names = remember(villagers) { villagers.toSet() }
    return remember(names, context) { VillagerArt(names, VillagerArt.spriteExists(context)) }
}

/** [content] with [art]'s initials avatar standing in for a missing villager portrait; null provides none. */
@Composable
fun ProvideVillagerArt(art: VillagerArt?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStardewArtFallback provides art?.fallback, content = content)
}
