package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.content.Context
import android.content.res.XmlResourceParser
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.R
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.xmlpull.v1.XmlPullParser
import kotlin.math.roundToInt

/** ASV-625: the Locator's four rows are whole at the smallest size its provider allows. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class WidgetSizeTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val names = listOf("Abigail", "Sebastian", "Elliott", "Caroline")

    @Test
    fun theLocatorsFourRows_fitItsSmallestSize() = assertAllRowsWhole()

    @Test
    fun theLocatorsFourRows_fitItsSmallestSize_atALargeFont() {
        RuntimeEnvironment.setFontScale(1.15f)
        assertAllRowsWhole()
    }

    private fun assertAllRowsWhole() {
        val size = providerMinimum()
        // The longest words the note can hold: a six-letter season, day 28, a three-digit year and a two-digit hour.
        val base = widgetSnapshot(
            villagers = names.map { WidgetSnapshot.VillagerLocation(it, "Pierre's General Store", it, "seed-shop") },
        )
        val snapshot = base.copy(season = "summer", day = 28, year = 999, locator = base.locator.copy(time = 2400))
        val content = WidgetTimelineLogic.entry(WidgetKind.LOCATOR, snapshot)
        val views = runBlocking {
            GlanceRemoteViews().compose(context, size) { GlanceTheme { WidgetBody(content, WidgetKind.LOCATOR) } }
                .remoteViews
        }
        val density = context.resources.displayMetrics.density
        val width = (size.width.value * density).roundToInt()
        val height = (size.height.value * density).roundToInt()
        val host = FrameLayout(context)
        host.addView(views.apply(context, host), FrameLayout.LayoutParams(width, height))
        host.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        host.layout(0, 0, width, height)
        val whole = names.filter { name -> isWhole(find(host, name), host) }
        assertEquals("rows drawn whole at $size", names, whole)
    }

    private fun isWhole(view: TextView?, host: View): Boolean {
        if (view == null || view.height == 0 || view.height < view.layout.height) return false
        var bottom = view.bottom
        var parent = view.parent as View
        while (parent !== host) {
            if (bottom > parent.height) return false
            bottom += parent.top
            parent = parent.parent as View
        }
        return bottom <= host.height
    }

    private fun find(view: View, text: String): TextView? = when (view) {
        is TextView -> view.takeIf { it.text.toString() == text }
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it), text) }
        else -> null
    }

    /** `minWidth` × `minHeight` of the Locator's provider XML: what a launcher may shrink it to. */
    private fun providerMinimum(): DpSize {
        val xml: XmlResourceParser = context.resources.getXml(R.xml.widget_locator)
        while (xml.next() != XmlPullParser.START_TAG) Unit
        fun dimension(name: String): Float {
            val raw = xml.getAttributeValue("http://schemas.android.com/apk/res/android", name)
            // Compiled as "110.0dip".
            return raw.removeSuffix("dip").removeSuffix("dp").toFloat()
        }
        return DpSize(dimension("minWidth").dp, dimension("minHeight").dp)
    }
}
