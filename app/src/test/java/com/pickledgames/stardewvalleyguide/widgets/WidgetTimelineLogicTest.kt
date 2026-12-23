package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A port of iOS `WidgetTimelineLogicTests` and `testStardewguideURLsMapToRoutes` at `034ccf35`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WidgetTimelineLogicTest {

    private val locator = WidgetSnapshot.Locator(900, "9:00 AM", listOf(WidgetSnapshot.VillagerLocation("Abigail", "Home")))
    private val kent = listOf(WidgetSnapshot.Birthday("Kent", null))

    private fun snapshot(isPro: Boolean) = WidgetSnapshot(1, "Spring 4, Year 2", kent, locator, 12, isPro)

    @Test
    fun proWidgetsShowThePlaceholderWithoutPro() {
        val free = snapshot(isPro = false)
        assertEquals(WidgetEntryContent.ProPlaceholder, WidgetTimelineLogic.entry(WidgetKind.LOCATOR, free))
        assertEquals(WidgetEntryContent.ProPlaceholder, WidgetTimelineLogic.entry(WidgetKind.PERFECTION, free))
    }

    @Test
    fun proWidgetsShowRealEntriesWithPro() {
        val pro = snapshot(isPro = true)
        assertEquals(
            WidgetEntryContent.Locator("Spring 4, Year 2", locator),
            WidgetTimelineLogic.entry(WidgetKind.LOCATOR, pro),
        )
        assertEquals(WidgetEntryContent.Perfection(12), WidgetTimelineLogic.entry(WidgetKind.PERFECTION, pro))
    }

    @Test
    fun birthdaysAreAlwaysReal() {
        for (isPro in listOf(false, true)) {
            assertEquals(
                WidgetEntryContent.Birthdays("Spring 4, Year 2", kent),
                WidgetTimelineLogic.entry(WidgetKind.BIRTHDAYS, snapshot(isPro)),
            )
        }
    }

    @Test
    fun noSnapshotAsksToOpenTheApp() {
        for (kind in WidgetKind.entries) {
            assertEquals(WidgetEntryContent.NeedsApp, WidgetTimelineLogic.entry(kind, null))
        }
    }

    @Test
    fun tapsDeepLinkIntoTheMatchingScreen() {
        val placeholder = WidgetEntryContent.ProPlaceholder
        assertEquals("stardewguide://paywall", placeholder.url(WidgetKind.LOCATOR))
        assertEquals("stardewguide://paywall", placeholder.url(WidgetKind.PERFECTION))
        assertEquals("stardewguide://perfection", WidgetEntryContent.Perfection(1).url(WidgetKind.PERFECTION))
        assertEquals("stardewguide://perfection", WidgetEntryContent.NeedsApp.url(WidgetKind.PERFECTION))
        assertEquals("stardewguide://today", WidgetEntryContent.NeedsApp.url(WidgetKind.BIRTHDAYS))
        assertEquals("stardewguide://today", WidgetEntryContent.Birthdays("", emptyList()).url(WidgetKind.BIRTHDAYS))
        assertEquals("stardewguide://today", WidgetEntryContent.Locator("", locator).url(WidgetKind.LOCATOR))
    }

    @Test
    fun onlyBirthdaysIsFree() {
        assertEquals(listOf(WidgetKind.BIRTHDAYS), WidgetKind.entries.filter { !it.isPro })
    }

    @Test
    fun stardewguideUrlsMapToRoutes() {
        fun route(url: String) = WidgetDeepLink.parse(Uri.parse(url))
        assertEquals(WidgetDeepLink.Host.PAYWALL, route("stardewguide://paywall"))
        assertEquals(WidgetDeepLink.Host.TODAY, route("stardewguide://today"))
        assertEquals(WidgetDeepLink.Host.PERFECTION, route("stardewguide://perfection"))
        assertEquals(WidgetDeepLink.Host.PAYWALL, route("STARDEWGUIDE://Paywall"))
        assertEquals("a stale link never dead-ends", WidgetDeepLink.Host.TODAY, route("stardewguide://nowhere"))
        assertEquals(WidgetDeepLink.Host.TODAY, route("stardewguide:today"))
        assertNull(route("file:///tmp/Farm_1"))
        assertNull(route("https://example.com/paywall"))
        for (host in WidgetDeepLink.Host.entries) assertEquals(host, route(WidgetDeepLink.url(host)))
    }

    /** The words are made from the stored facts, so a translation reaches a snapshot already written. */
    @Test
    fun theWordsAreRenderedFromTheFacts() {
        val facts = snapshot(isPro = true).copy(
            dateLabel = "stale date",
            season = "fall",
            day = 13,
            year = 3,
            locator = WidgetSnapshot.Locator(
                1830, "stale time",
                listOf(
                    WidgetSnapshot.VillagerLocation("Abigail", "stale words", "Abigail", null),
                    WidgetSnapshot.VillagerLocation("Sam", "Saloon", "Sam", "saloon"),
                ),
            ),
        )
        val shown = WidgetText.render(facts)
        assertEquals("Fall 13, Year 3", shown.dateLabel)
        assertEquals("6:30 PM", shown.locator.timeLabel)
        assertEquals(listOf("Not out yet", "Saloon"), shown.locator.villagers.map { it.location })
        assertEquals(
            WidgetEntryContent.Birthdays("Fall 13, Year 3", kent),
            WidgetTimelineLogic.entry(WidgetKind.BIRTHDAYS, facts),
        )
        assertEquals("kept when the facts are unreadable", "stale date", WidgetText.render(facts.copy(season = "monsoon")).dateLabel)
    }
}
