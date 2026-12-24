package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

/** ASV-625: each widget state as the RemoteViews a launcher would inflate, light. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class WidgetScreenshotTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun capture(name: String, kind: WidgetKind, snapshot: WidgetSnapshot?, size: DpSize = DpSize(180.dp, 180.dp)) {
        val content = WidgetTimelineLogic.entry(kind, snapshot)
        val views = runBlocking {
            GlanceRemoteViews().compose(context, size) { GlanceTheme { WidgetBody(content, kind) } }.remoteViews
        }
        val density = context.resources.displayMetrics.density
        val width = (size.width.value * density).roundToInt()
        val height = (size.height.value * density).roundToInt()
        // Roborazzi captures a view of an activity only.
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val host = FrameLayout(activity)
        host.addView(views.apply(activity, host), FrameLayout.LayoutParams(width, height))
        activity.setContentView(host, FrameLayout.LayoutParams(width, height))
        host.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        host.layout(0, 0, width, height)
        host.captureRoboImage("src/test/screenshots/widget_$name.png")
    }

    @Test
    fun birthdays() = capture(
        "birthdays_light", WidgetKind.BIRTHDAYS,
        widgetSnapshot(birthdays = listOf(WidgetSnapshot.Birthday("Kent", "Fiddlehead Risotto"))),
    )

    @Test
    fun locator() = capture("locator_light", WidgetKind.LOCATOR, widgetSnapshot(), DpSize(320.dp, 180.dp))

    @Test
    fun perfection() = capture("perfection_light", WidgetKind.PERFECTION, widgetSnapshot())

    @Test
    fun placeholder() = capture("placeholder_light", WidgetKind.LOCATOR, widgetSnapshot(isPro = false))

    @Test
    fun needsApp() = capture("needs_app_light", WidgetKind.BIRTHDAYS, null)
}
