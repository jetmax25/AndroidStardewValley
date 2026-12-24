package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign

/**
 * What sits in a detail header's frame, by iOS asset name. A sprite is drawn small inside the
 * frame; a portrait fills it. A name with no sprite is a blank frame.
 *
 * iOS source: `StardewDetailHeader.swift` (`StardewDetailArt`).
 */
@Immutable
sealed interface StardewDetailArt {
    val image: String?

    /** The share of the frame's side left around the art. */
    val inset: Float

    data class Sprite(override val image: String?) : StardewDetailArt {
        override val inset: Float get() = 0.14f
    }

    data class Portrait(override val image: String?) : StardewDetailArt {
        override val inset: Float get() = 0.07f
    }
}

/**
 * An image after a detail header's name that says something: TalkBack reads [label] (the heart of a
 * villager who can be married). [image] is an iOS asset name.
 *
 * iOS source: `StardewDetailHeader.swift` (`StardewDetailHeader.Badge`, SVG-170).
 */
@Immutable
data class StardewDetailBadge(val image: String, val label: String)

/**
 * The `Item-Frame` art over a [StardewColors.surfaceCard] fill inset by the frame's opaque edge
 * ([StardewNamedSize.Tile.FRAME_INSET]): the frame of tiles and the detail header. Art only, hidden
 * from accessibility. iOS: `StardewTileFrameShape`.
 */
@Composable
fun StardewTileFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val frame = rememberStardewBitmap(StardewArtTokens.FRAME)
    val fill = StardewTheme.colors.surfaceCard
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clearAndSetSemantics {}
            .drawBehind {
                val insetX = size.width * StardewNamedSize.Tile.FRAME_INSET
                val insetY = size.height * StardewNamedSize.Tile.FRAME_INSET
                drawRect(
                    color = fill,
                    topLeft = androidx.compose.ui.geometry.Offset(insetX, insetY),
                    size = androidx.compose.ui.geometry.Size(size.width - 2 * insetX, size.height - 2 * insetY),
                )
                frame?.let { drawStretched(it) }
            },
    ) {
        content()
    }
}

/**
 * The top of a detail screen (iOS GUIDELINES "Detail" 2): a framed sprite or portrait on the art,
 * then the name in [nameRole] (`screenTitle` by default; rule 10 says when the display face is used)
 * and an optional line with an optional icon, both on one [StardewColors.surfaceCard] plate that
 * takes the width the frame leaves. The name is the screen's heading; the frame and art are hidden.
 * The frame grows with `title2` as the row sprite does. An optional [badge] sits after the name, at
 * the line icon's size and [StardewSpace.xs] from it, and is read after the name and before the line
 * (iOS `accessibilityElements`); a long name wraps and leaves the badge whole. A word of the name that is wider than
 * its plate is never broken: the name is drawn smaller ([StardewWholeWordsText]).
 *
 * With [nameAbove] (iOS `nameAbove: true`, the crop and fruit-tree pages) the name sits on a plate of its own over the
 * frame, centred across the whole header, so it has the header's width; the line keeps its plate beside the frame, and
 * a header with no line centres the frame.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewDetailHeader.swift`
 * (`StardewDetailHeaderView`, `DetailMetric`).
 */
@Composable
fun StardewDetailHeader(
    name: String,
    art: StardewDetailArt,
    modifier: Modifier = Modifier,
    line: String? = null,
    lineIcon: String? = null,
    nameRole: StardewTextRole = StardewTextRole.ScreenTitle,
    badge: StardewDetailBadge? = null,
    nameAbove: Boolean = false,
) {
    val frameSide = scaledSize(StardewNamedSize.Detail.frame)
    val lineIconSide = scaledSize(StardewNamedSize.Detail.lineIcon)
    val plate = Modifier
        .background(StardewTheme.colors.surfaceCard, RoundedCornerShape(StardewRadius.plate))
        .padding(horizontal = StardewSpace.s, vertical = StardewSpace.xxs)
    val nameStyle = StardewTheme.textStyle(nameRole)
    val frame: @Composable () -> Unit = {
        StardewTileFrame(Modifier.size(frameSide)) {
            StardewPortraitArt(art.image, Modifier.fillMaxSize().padding(frameSide * art.inset))
        }
    }
    val named: @Composable (Modifier, TextStyle) -> Unit = { nameModifier, style ->
        if (badge == null) {
            StardewWholeWordsText(name, style, nameModifier.semantics { heading() })
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
            ) {
                StardewWholeWordsText(name, style, Modifier.weight(1f, fill = false).semantics { heading() })
                StardewArtImage(
                    badge.image,
                    Modifier
                        .size(lineIconSide)
                        .semantics {
                            contentDescription = badge.label
                            role = Role.Image
                        },
                )
            }
        }
    }
    val hasLine = line != null || lineIcon != null
    val lines: @Composable () -> Unit = {
        if (hasLine) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
            ) {
                if (lineIcon != null) StardewArtImage(lineIcon, Modifier.size(lineIconSide))
                if (line != null) Text(line, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            }
        }
    }
    val outer = modifier
        .fillMaxWidth()
        .padding(StardewSpace.s)
    if (nameAbove) {
        Column(outer, verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs)) {
            Box(Modifier.fillMaxWidth().then(plate), contentAlignment = Alignment.Center) {
                named(Modifier, nameStyle.copy(textAlign = TextAlign.Center))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.m, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) {
                frame()
                if (hasLine) Column(Modifier.weight(1f).then(plate)) { lines() }
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.m),
            modifier = outer,
        ) {
            frame()
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                modifier = Modifier.weight(1f).then(plate),
            ) {
                named(Modifier, nameStyle)
                lines()
            }
        }
    }
}
