package com.pickledgames.stardewvalleyguide.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [MapGeometry] (ASV-521): iOS `MapGeometryTests` (`Packages/MapFeature/Tests/MapFeatureTests/MapFeatureTests.swift`
 * at `034ccf35`), case by case.
 */
class MapGeometryTest {

    @Test
    fun aPinMapsThroughTheImageRectAndScalesWithZoom() {
        val rect = Rect(left = 0f, top = 100f, right = 1000f, bottom = 900f)
        assertEquals(Offset(500f, 300f), MapGeometry.pinPoint(Offset(0.5f, 0.25f), rect))
        val zoomed = MapGeometry.zoomed(rect, 2f)
        assertEquals(Offset(1000f, 600f), MapGeometry.pinPoint(Offset(0.5f, 0.25f), zoomed))
    }

    @Test
    fun theAspectFitRectOfTheRotatedMapIsCentredAcross() {
        // 538 × 818 in 375 × 500: height-bound, 500/818 scale, centred horizontally.
        val rect = MapGeometry.aspectFitRect(Size(538f, 818f), Rect(0f, 0f, 375f, 500f))
        assertEquals(500f, rect.height, 0.001f)
        assertEquals(538f * 500f / 818f, rect.width, 0.001f)
        assertEquals(187.5f, rect.center.x, 0.001f)
        assertEquals(0f, rect.top, 0.001f)
        // Width-bound: centred vertically.
        val wide = MapGeometry.aspectFitRect(Size(538f, 818f), Rect(0f, 0f, 375f, 1000f))
        assertEquals(375f, wide.width, 0.001f)
        assertEquals(500f, wide.center.y, 0.001f)
        assertEquals(Rect.Zero, MapGeometry.aspectFitRect(Size.Zero, Rect(0f, 0f, 1f, 1f)))
    }

    @Test
    fun centringOffsetStaysInsideTheContent() {
        val viewport = Size(100f, 100f)
        val content = Size(400f, 400f)
        assertEquals(Offset(150f, 150f), MapGeometry.offset(Offset(200f, 200f), viewport, content))
        assertEquals(Offset(0f, 300f), MapGeometry.offset(Offset(10f, 395f), viewport, content))
    }

    /**
     * Android-only (ASV-521 review, mutation check): bounds off the origin and a non-square viewport and content; iOS's
     * cases use bounds at (0, 0) and squares, so an origin ignored or an x clamped to the y bound passes them.
     */
    @Test
    fun boundsOffTheOriginAndANonSquareContentKeepTheirOwnAxes() {
        val rect = MapGeometry.aspectFitRect(Size(100f, 100f), Rect(10f, 20f, 310f, 420f))
        assertEquals(Rect(10f, 70f, 310f, 370f), rect)
        assertEquals(
            Offset(300f, 150f),
            MapGeometry.offset(Offset(390f, 190f), viewport = Size(100f, 50f), contentSize = Size(400f, 200f)),
        )
    }
}
