package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-625: each widget state as the RemoteViews a launcher would inflate, light. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class WidgetScreenshotTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun capture(name: String, kind: WidgetKind, snapshot: WidgetSnapshot?, size: DpSize = DpSize(180.dp, 180.dp)) {
        widgetHost(context, kind, snapshot, size).captureRoboImage("src/test/screenshots/widget_$name.png")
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
