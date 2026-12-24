package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.runComposition
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.isLinearProgressIndicator
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.test.core.app.ApplicationProvider
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.runBlocking
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-625: what each widget draws and where its tap goes. The content rows are composed from snapshot values with a
 * flow of this test's own that holds nothing (the store's `lastWritten` is static and never reset); the two tests of
 * the real widgets write their own snapshot through the store first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WidgetContentTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun widget(
        kind: WidgetKind,
        seed: WidgetSnapshot?,
        isPro: Boolean = true,
        check: GlanceAppWidgetUnitTest.() -> Unit,
    ) = runGlanceAppWidgetUnitTest(timeout = 60.seconds) {
        setContext(context)
        provideComposable { LiveWidget(kind, seed, MutableStateFlow(null), MutableStateFlow(isPro)) }
        check()
    }

    private fun GlanceAppWidgetUnitTest.shows(vararg texts: String) =
        texts.forEach { onNode(hasTextEqualTo(it)).assertExists() }

    private fun GlanceAppWidgetUnitTest.hides(vararg texts: String) =
        texts.forEach { onNode(hasTextEqualTo(it)).assertDoesNotExist() }

    private fun GlanceAppWidgetUnitTest.opens(url: String) {
        onNode(hasStartActivityClickAction(viewIntent(url))).assertExists()
    }

    private fun viewIntent(url: String) =
        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).setPackage(context.packageName)

    @Test
    fun withNoSnapshot_asksForTheApp() = widget(WidgetKind.BIRTHDAYS, seed = null) {
        shows("SV Guide", "Open SV Guide to set up this widget.")
        opens("stardewguide://today")
    }

    @Test
    fun aFreeUsersLocator_showsOnlyThePlaceholder() = widget(WidgetKind.LOCATOR, widgetSnapshot(isPro = false)) {
        shows("Pro", "Unlock Pro to see this widget.")
        hides("Where is everyone", "Abigail", "Pierre's General Store")
        opens("stardewguide://paywall")
    }

    @Test
    fun aFreeUsersPerfection_showsOnlyThePlaceholder() = widget(WidgetKind.PERFECTION, widgetSnapshot(isPro = false)) {
        shows("Pro", "Unlock Pro to see this widget.")
        hides("Perfection", "42%")
        onNode(isLinearProgressIndicator(0.42f)).assertDoesNotExist()
        opens("stardewguide://paywall")
    }

    /** A safeguard (Pro is only ever granted, ASV-601): the live entitlement decides over the file. */
    @Test
    fun withNoLiveEntitlement_theFileSayingProShowsThePlaceholder() =
        widget(WidgetKind.LOCATOR, widgetSnapshot(isPro = true), isPro = false) {
            shows("Pro", "Unlock Pro to see this widget.")
            hides("Where is everyone", "Abigail")
        }

    @Test
    fun birthdays_showTheDayNamesAndGifts_toAFreeUserToo() =
        widget(WidgetKind.BIRTHDAYS, widgetSnapshot(isPro = false), isPro = false) {
        shows("Birthdays", "Spring 4, Year 2", "Kent", "Loves Fiddlehead Risotto", "Leah")
        hides("No birthdays today.", "Loves null", "stored date")
        opens("stardewguide://today")
    }

    @Test
    fun birthdays_onADayWithNone_saySo() = widget(WidgetKind.BIRTHDAYS, widgetSnapshot(birthdays = emptyList())) {
        shows("Birthdays", "Spring 4, Year 2", "No birthdays today.")
    }

    @Test
    fun locator_showsItsDayTimeAndRows() = widget(WidgetKind.LOCATOR, widgetSnapshot()) {
        shows(
            "Where is everyone",
            "Spring 4, Year 2 · at 1:00 PM (set in Today) · Sunny-day schedule",
            "Abigail",
            "Pierre's General Store",
            "Sam",
            "Not out yet",
        )
        hides("No villagers to show yet.", "stored place")
        opens("stardewguide://today")
    }

    @Test
    fun locator_withNoVillagers_saysSo() = widget(WidgetKind.LOCATOR, widgetSnapshot(villagers = emptyList())) {
        shows("Where is everyone", "No villagers to show yet.")
    }

    @Test
    fun perfection_showsThePercentAndItsBar() = widget(WidgetKind.PERFECTION, widgetSnapshot()) {
        shows("Perfection", "42%")
        hides("Not tracked yet")
        onNode(isLinearProgressIndicator(0.42f)).assertExists()
        opens("stardewguide://perfection")
    }

    @Test
    fun perfection_withNothingTracked_saysSo() = widget(WidgetKind.PERFECTION, widgetSnapshot(percent = null)) {
        shows("Perfection", "Not tracked yet")
        onNode(isLinearProgressIndicator(0f)).assertDoesNotExist()
    }

    /** iOS's URL for each content and kind, limited to this package, naming no activity. */
    @Test
    fun tapsDeepLinkIntoTheMatchingScreen() {
        val today = "stardewguide://today"
        val birthdays = WidgetEntryContent.Birthdays("d", emptyList())
        val locator = WidgetEntryContent.Locator("d", widgetSnapshot().locator)
        val cases = listOf(
            Triple(WidgetEntryContent.NeedsApp, WidgetKind.BIRTHDAYS, today),
            Triple(WidgetEntryContent.NeedsApp, WidgetKind.LOCATOR, today),
            Triple(WidgetEntryContent.NeedsApp, WidgetKind.PERFECTION, "stardewguide://perfection"),
            Triple(WidgetEntryContent.ProPlaceholder, WidgetKind.LOCATOR, "stardewguide://paywall"),
            Triple(WidgetEntryContent.ProPlaceholder, WidgetKind.PERFECTION, "stardewguide://paywall"),
            Triple(birthdays, WidgetKind.BIRTHDAYS, today),
            Triple(locator, WidgetKind.LOCATOR, today),
            Triple(WidgetEntryContent.Perfection(1), WidgetKind.PERFECTION, "stardewguide://perfection"),
        )
        for ((content, kind, url) in cases) {
            val intent = widgetTapIntent(context, content, kind)
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals("$content $kind", url, intent.dataString)
            assertEquals(context.packageName, intent.`package`)
            assertNull(intent.component)
            assertEquals(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                intent.flags,
            )
        }
    }

    /** In a process that has written nothing, the file alone fills the first frame. */
    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun aWidgetInAProcessThatWroteNothing_drawsTheFile() {
        buyPro()
        WidgetSnapshotStore.create(context).write(widgetSnapshot())
        SnapshotWidget.written = { MutableStateFlow(null) }
        val views = runBlocking { PerfectionWidget().compose(context, size = DpSize(250.dp, 200.dp)) }
        assertEquals(listOf("Perfection", "42%"), texts(views.apply(context, FrameLayout(context))))
    }

    /** The real widget reads the stored purchase flag, not only the file's (a safeguard: Pro is only ever granted). */
    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun aWidgetWithNoStoredPurchase_drawsNoData_thoughTheFileSaysPro() {
        WidgetSnapshotStore.create(context).write(widgetSnapshot(isPro = true))
        val views = runBlocking { PerfectionWidget().compose(context, size = DpSize(250.dp, 200.dp)) }
        assertEquals(listOf("Pro", "Unlock Pro to see this widget."), texts(views.apply(context, FrameLayout(context))))
    }

    private fun buyPro() {
        context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(ProEntitlement.KEY, true).commit()
    }

    @After
    fun restore() {
        SnapshotWidget.written = { WidgetSnapshotStore.lastWritten }
        context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** The real widgets through their own `provideGlance`: each draws its kind of the written snapshot. */
    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun eachPlacedWidget_drawsItsOwnKind() {
        buyPro()
        WidgetSnapshotStore.create(context).write(widgetSnapshot())
        val expected = listOf(
            BirthdaysWidget() to "Birthdays",
            LocatorWidget() to "Where is everyone",
            PerfectionWidget() to "Perfection",
        )
        for ((widget, title) in expected) {
            val views = runBlocking { widget.compose(context, size = DpSize(250.dp, 200.dp)) }
            val texts = texts(views.apply(context, FrameLayout(context)))
            assertEquals("$title in $texts", title, texts.first())
        }
    }

    /** A placed widget's live session: the store's new write reaches the widget already drawn. */
    @OptIn(ExperimentalGlanceApi::class)
    @Test
    fun aNewWrite_redrawsARunningWidget() = runBlocking {
        buyPro()
        val store = WidgetSnapshotStore.create(context)
        store.write(widgetSnapshot())
        val drawn = Channel<List<String>>(Channel.UNLIMITED)
        val session = launch(Dispatchers.Default) {
            PerfectionWidget()
                .runComposition(context, sizes = listOf(DpSize(250.dp, 200.dp)))
                .collect { drawn.send(texts(it.apply(context, FrameLayout(context)))) }
        }
        try {
            withTimeout(60.seconds) {
                assertEquals(listOf("Perfection", "42%"), drawn.firstFrame())
                store.write(widgetSnapshot(percent = 57))
                var texts = drawn.receive()
                while (texts == listOf("Perfection", "42%")) texts = drawn.receive()
                assertEquals(listOf("Perfection", "57%"), texts)
            }
        } finally {
            session.cancel()
        }
    }

    /** A purchase made while a placed widget's session runs redraws it, with no new write. */
    @OptIn(ExperimentalGlanceApi::class)
    @Test
    fun aPurchase_redrawsARunningWidget() = runBlocking {
        WidgetSnapshotStore.create(context).write(widgetSnapshot())
        val locked = listOf("Pro", "Unlock Pro to see this widget.")
        val drawn = Channel<List<String>>(Channel.UNLIMITED)
        val session = launch(Dispatchers.Default) {
            PerfectionWidget()
                .runComposition(context, sizes = listOf(DpSize(250.dp, 200.dp)))
                .collect { drawn.send(texts(it.apply(context, FrameLayout(context)))) }
        }
        try {
            withTimeout(60.seconds) {
                assertEquals(locked, drawn.firstFrame())
                buyPro()
                var texts = drawn.receive()
                while (texts == locked) texts = drawn.receive()
                assertEquals(listOf("Perfection", "42%"), texts)
            }
        } finally {
            session.cancel()
        }
    }

    /**
     * The first frame that shows anything. Glance's `runSession` starts composing and watching the recomposer in two
     * coroutines; a collector on a multi-threaded dispatcher, as here, can see the recomposer idle before the content is
     * set and get the empty root first. A placed widget's session runs on the main thread, in order, so never there.
     */
    private suspend fun Channel<List<String>>.firstFrame(): List<String> {
        var texts = receive()
        while (texts.isEmpty()) texts = receive()
        return texts
    }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString()).filter { it.isNotEmpty() }
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }
}
