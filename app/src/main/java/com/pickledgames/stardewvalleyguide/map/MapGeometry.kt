package com.pickledgames.stardewvalleyguide.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/**
 * Where a pin sits on screen (ASV-521; iOS `MapGeometry`, `Packages/MapFeature/Sources/MapFeature/MapGeometry.swift`
 * at `034ccf35`, gate G1). Pure: the pins are normalized 0…1 against the image ([MapPin.x], [MapPin.y]), and the image
 * is drawn aspect-fit inside the map's frame, so a pin is mapped through that aspect-fit rect, never through the frame.
 * iOS's `CGFloat` formulas, in Compose's `Float` pixels.
 */
object MapGeometry {
    /**
     * The rect an image of [imageSize] is drawn in aspect-fit inside [bounds]: as large as fits, centred.
     * [Rect.Zero] for an empty image or bounds.
     */
    fun aspectFitRect(imageSize: Size, bounds: Rect): Rect {
        val empty = !(imageSize.width > 0f && imageSize.height > 0f && bounds.width > 0f && bounds.height > 0f)
        if (empty) return Rect.Zero
        val scale = minOf(bounds.width / imageSize.width, bounds.height / imageSize.height)
        val width = imageSize.width * scale
        val height = imageSize.height * scale
        return Rect(
            offset = Offset(bounds.left + (bounds.width - width) / 2, bounds.top + (bounds.height - height) / 2),
            size = Size(width, height),
        )
    }

    /**
     * The point of a [normalized] pin in [imageRect] (the image's aspect-fit rect, in the coordinates the pin is drawn
     * in). Zooming scales the rect ([zoomed]), and the point with it.
     */
    fun pinPoint(normalized: Offset, imageRect: Rect): Offset = Offset(
        imageRect.left + normalized.x * imageRect.width,
        imageRect.top + normalized.y * imageRect.height,
    )

    /** [rect] at [zoomScale]: what a zoom does to a rect in the zoomed content's coordinates. */
    fun zoomed(rect: Rect, zoomScale: Float): Rect = Rect(
        offset = Offset(rect.left * zoomScale, rect.top * zoomScale),
        size = Size(rect.width * zoomScale, rect.height * zoomScale),
    )

    /**
     * The content offset that puts [centering] (in content coordinates) at the centre of a [viewport]-sized window onto
     * [contentSize], kept inside the content.
     */
    fun offset(centering: Offset, viewport: Size, contentSize: Size): Offset {
        val maxX = maxOf(0f, contentSize.width - viewport.width)
        val maxY = maxOf(0f, contentSize.height - viewport.height)
        return Offset(
            minOf(maxOf(0f, centering.x - viewport.width / 2), maxX),
            minOf(maxOf(0f, centering.y - viewport.height / 2), maxY),
        )
    }
}
