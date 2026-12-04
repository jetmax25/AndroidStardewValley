package com.pickledgames.stardewvalleyguide.views

import android.app.Application
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-451 (BACKLOG 11.1.5): `SignTextView` inflated its sign with `attachToRoot = false` and never added it, so the
 * header on the eight old layouts that use it (`fragment_fish`, `information_crop`, …) was an empty box. The view
 * must hold the sign as its one child, with the `text` attribute shown and laid out at a real size. The test inflates
 * one of those layouts (`information_fish`) rather than building attributes by hand: Robolectric's attribute-set
 * builder needs the compile-time SDK jar, which the offline test setup (ASV-109) does not ship.
 */
@RunWith(RobolectricTestRunner::class)
// A plain Application: the real one starts the Mobile Ads SDK, which this view does not need.
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SignTextViewTest {

    @Test
    fun theSignShowsItsText() {
        val context = ContextThemeWrapper(ApplicationProvider.getApplicationContext<Application>(), R.style.AppTheme)
        // One of the eight old layouts with a sign: its header is `app:text="@string/information"`.
        val page = LayoutInflater.from(context).inflate(R.layout.information_fish, null)
        val width = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        val height = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        page.measure(width, height)
        page.layout(0, 0, page.measuredWidth, page.measuredHeight)
        val sign = page.findViewById<SignTextView>(R.id.information_header_text_view)

        assertEquals("the sign view holds the inflated sign as its one child", 1, sign.childCount)
        val text = sign.findViewById<TextView>(R.id.text_view)
        assertEquals(context.getString(R.string.information), text.text.toString())
        assertTrue("the sign text is laid out with a width (was ${text.width})", text.width > 0)
        assertTrue("the sign text is laid out with a height (was ${text.height})", text.height > 0)
        assertTrue("the sign view itself has a height (was ${sign.height})", sign.height > 0)
    }
}
