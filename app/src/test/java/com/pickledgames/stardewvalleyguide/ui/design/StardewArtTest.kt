package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-546 (BACKLOG 13.7.2): [prescaledDrawFilter] picks the colour filter of a [drawFitted] draw. A pre-scaled sprite
 * draws through the identity colour matrix (the goldens are recorded with it), an unscaled one with none, and a
 * caller's own filter always wins.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewArtTest {

    @Test
    fun aPrescaledDraw_usesTheIdentityFilter() {
        assertEquals(ColorFilter.colorMatrix(ColorMatrix()), prescaledDrawFilter(caller = null, prescaled = true))
    }

    @Test
    fun anUnscaledDraw_usesNoFilter() {
        assertNull(prescaledDrawFilter(caller = null, prescaled = false))
    }

    @Test
    fun aCallersFilter_winsOverTheIdentity() {
        val tint = ColorFilter.tint(Color.Red, BlendMode.SrcIn)
        assertSame(tint, prescaledDrawFilter(caller = tint, prescaled = true))
        assertSame(tint, prescaledDrawFilter(caller = tint, prescaled = false))
    }
}
