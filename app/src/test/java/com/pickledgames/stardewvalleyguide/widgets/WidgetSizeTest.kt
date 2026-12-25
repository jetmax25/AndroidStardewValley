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
        RuntimeEnvironment.setFontScale(1.3f)
        assertAllRowsWhole()
    }

    /** ASV-702: the two small widgets ask for two cells by two, and draw their words whole at that size. */
    @Test
    fun theBirthdaysWidget_isTwoByTwo_andDrawsItsNamesWholeAtThatSize() =
        assertSmallWidget(
            R.xml.widget_birthdays,
            WidgetKind.BIRTHDAYS,
            // One birthday, as the game's villagers share no day.
            listOf("Kent", "Loves Fiddlehead Risotto"),
            widgetSnapshot(birthdays = listOf(WidgetSnapshot.Birthday("Kent", "Fiddlehead Risotto"))),
        )

    @Test
    fun thePerfectionWidget_isTwoByTwo_andDrawsItsPercentWholeAtThatSize() =
        assertSmallWidget(R.xml.widget_perfection, WidgetKind.PERFECTION, listOf("Perfection", "42%"))

    private fun assertSmallWidget(
        provider: Int,
        kind: WidgetKind,
        words: List<String>,
        snapshot: WidgetSnapshot = widgetSnapshot(),
    ) {
        assertEquals("2", attribute(provider, "targetCellWidth"))
        assertEquals("2", attribute(provider, "targetCellHeight"))
        val content = WidgetTimelineLogic.entry(kind, snapshot)
        val host = host(content, kind, providerMinimum(provider))
        assertEquals("drawn whole", words, words.filter { isWhole(find(host, it), host) })
    }

    private fun attribute(provider: Int, name: String): String? {
        val xml: XmlResourceParser = context.resources.getXml(provider)
        while (xml.next() != XmlPullParser.START_TAG) Unit
        return xml.getAttributeValue("http://schemas.android.com/apk/res/android", name)
    }

    private fun assertAllRowsWhole() {
        val size = providerMinimum(R.xml.widget_locator)
        // The longest words the note can hold: a six-letter season, day 28, a three-digit year and a two-digit hour.
        val base = widgetSnapshot(
            villagers = names.map { WidgetSnapshot.VillagerLocation(it, "Pierre's General Store", it, "seed-shop") },
        )
        val snapshot = base.copy(season = "summer", day = 28, year = 999, locator = base.locator.copy(time = 2400))
        val content = WidgetTimelineLogic.entry(WidgetKind.LOCATOR, snapshot)
        val host = host(content, WidgetKind.LOCATOR, size)
        val whole = names.filter { name -> isWhole(find(host, name), host) }
        assertEquals("rows drawn whole at $size", names, whole)
    }

    /** [content] drawn as [kind]'s widget in a host of [size], measured and laid out. */
    private fun host(content: WidgetEntryContent, kind: WidgetKind, size: DpSize): FrameLayout {
        val views = runBlocking {
            GlanceRemoteViews().compose(context, size) { GlanceTheme { WidgetBody(content, kind) } }.remoteViews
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
        return host
    }

    private fun isWhole(view: TextView?, host: View): Boolean {
        if (view == null || view.height == 0 || view.height < view.layout.height) return false
        // Nor cut short sideways: every character is on a line, with no ellipsis and inside the view.
        val layout = view.layout
        if (layout.getLineEnd(layout.lineCount - 1) < view.text.length) return false
        if ((0 until layout.lineCount).any { layout.getEllipsisCount(it) > 0 || layout.getLineMax(it) > view.width }) return false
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

    /** `minWidth` × `minHeight` of a provider XML: what a launcher may shrink the widget to. */
    private fun providerMinimum(provider: Int): DpSize {
        fun dimension(name: String): Float {
            // Compiled as "110.0dip".
            return checkNotNull(attribute(provider, name)).removeSuffix("dip").removeSuffix("dp").toFloat()
        }
        return DpSize(dimension("minWidth").dp, dimension("minHeight").dp)
    }
}
