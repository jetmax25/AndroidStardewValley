package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

/** Glance composes and its testing library runs with this project's Kotlin and Compose (ASV-620). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PlaceholderWidgetTest {

    @Test
    // The default timeout (2 s) ran out on a loaded machine.
    fun thePlaceholderAsksForTheApp() = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(ApplicationProvider.getApplicationContext<Context>())

        provideComposable { PlaceholderContent() }

        onNode(hasText("Open SV Guide to set up this widget.")).assertExists()
    }
}
