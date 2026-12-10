package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.calendar.CalendarEngineTest.Fixtures
import com.pickledgames.stardewvalleyguide.farm.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-501: ports iOS `CalendarFiltersTests.swift` at `034ccf35`, case by case: a device-wide value with an `extras`
 * encoding, no tracker domain.
 */
class CalendarFiltersTest {

    @Test
    fun everyKindIsOnByDefault() {
        val filters = CalendarFilters()
        for (kind in CalendarEntryKind.entries) {
            assertTrue("$kind", filters.isEnabled(kind))
        }
        assertEquals(emptyMap<String, String>(), filters.extras)
        assertEquals(filters, CalendarFilters.fromExtras(emptyMap()))
        // iOS SVG-414: `todo` is the ninth kind.
        assertEquals(9, CalendarEntryKind.entries.size)
    }

    @Test
    fun aDisabledFilterRemovesThatKindFromMonth() {
        val engine = Fixtures.engine()
        var filters = CalendarFilters().withEnabled(CalendarEntryKind.TRAVELING_CART, false)
        val filtered = engine.month(Season.SPRING, 1, filters)
        val unfiltered = engine.month(Season.SPRING, 1)
        assertFalse(unfiltered.flatMap { it.entries }.none { it.kind == CalendarEntryKind.TRAVELING_CART })
        assertTrue(filtered.flatMap { it.entries }.all { it.kind != CalendarEntryKind.TRAVELING_CART })
        // Every other entry is untouched.
        assertEquals(
            unfiltered.map { day -> day.entries.filter { it.kind != CalendarEntryKind.TRAVELING_CART } },
            filtered.map { it.entries },
        )
        filters = filters.withEnabled(CalendarEntryKind.TRAVELING_CART, true)
        assertEquals(unfiltered, engine.month(Season.SPRING, 1, filters))
    }

    /** Every kind the engine makes from the tables (iOS SVG-414: `todo` entries come from the farm's to-dos). */
    @Test
    fun eachKindCanBeFilteredAlone() {
        val engine = Fixtures.engine()
        val all = engine.month(Season.SPRING, 2) + engine.month(Season.WINTER, 1)
        assertEquals(CalendarEntryKind.entries.filter { it != CalendarEntryKind.TODO }, CalendarEntryKind.ENGINE_KINDS)
        for (kind in CalendarEntryKind.ENGINE_KINDS) {
            val filters = CalendarFilters().withEnabled(kind, false)
            val filtered = engine.month(Season.SPRING, 2, filters) + engine.month(Season.WINTER, 1, filters)
            assertTrue("fixture lacks $kind", all.flatMap { it.entries }.any { it.kind == kind })
            assertEquals("$kind", all.flatMap { it.entries }.filter { it.kind != kind }, filtered.flatMap { it.entries })
        }
    }

    @Test
    fun theFilterSetRoundTripsThroughItsExtrasEncoding() {
        val filters = CalendarFilters()
            .withEnabled(CalendarEntryKind.SHOP_CLOSURE, false)
            .withEnabled(CalendarEntryKind.BOOKSELLER, false)
        assertEquals(mapOf("filter.shopClosure" to "off", "filter.bookseller" to "off"), filters.extras)
        assertEquals(filters, CalendarFilters.fromExtras(filters.extras))

        // Writing into an existing `ListDisplayOptions.extras` keeps other keys and clears re-enabled kinds.
        val stored = filters.encodedInto(mapOf("customSort" to "x", "filter.festival" to "off"))
        assertEquals(
            mapOf("customSort" to "x", "filter.shopClosure" to "off", "filter.bookseller" to "off"),
            stored,
        )
        assertEquals(filters, CalendarFilters.fromExtras(stored))

        for (kind in CalendarEntryKind.entries) {
            assertEquals("filter.${kind.raw}", CalendarFilters.key(kind))
            val single = CalendarFilters().withEnabled(kind, false)
            assertEquals("$kind", single, CalendarFilters.fromExtras(single.extras))
            assertFalse(CalendarFilters.fromExtras(single.extras).isEnabled(kind))
        }
        assertTrue(
            CalendarFilters.fromExtras(mapOf("filter.festival" to "on", "filter.unknownKind" to "off")).hidden.isEmpty(),
        )
        // Only the exact bytes `off` hide a kind.
        assertTrue(CalendarFilters.fromExtras(mapOf("filter.festival" to "OFF")).hidden.isEmpty())
    }

    /** The `<kind>` part of each key is persisted: pin the raw values, in iOS order. */
    @Test
    fun kindRawValuesArePinned() {
        assertEquals(
            listOf(
                "birthday", "festival", "shopClosure", "queenOfSauce", "bookseller", "travelingCart",
                "krobusSpecial", "nightMarket", "todo",
            ),
            CalendarEntryKind.entries.map { it.raw },
        )
    }

    /**
     * iOS SVG-414: `todo` persists its toggle under the new key `filter.todo`; the eight shipped keys are unchanged, and
     * a saved set that predates `todo` reads with to-dos shown.
     */
    @Test
    fun theTodoToggleIsTheNewKeyFilterTodoAndTheShippedKeysAreUnchanged() {
        assertEquals("filter.todo", CalendarFilters.key(CalendarEntryKind.TODO))
        assertEquals(
            listOf(
                "filter.birthday", "filter.festival", "filter.shopClosure", "filter.queenOfSauce",
                "filter.bookseller", "filter.travelingCart", "filter.krobusSpecial", "filter.nightMarket",
            ),
            CalendarEntryKind.entries.filter { it != CalendarEntryKind.TODO }.map(CalendarFilters::key),
        )
        var filters = CalendarFilters().withEnabled(CalendarEntryKind.TODO, false)
        assertEquals(mapOf("filter.todo" to "off"), filters.extras)
        assertFalse(CalendarFilters.fromExtras(mapOf("filter.todo" to "off")).isEnabled(CalendarEntryKind.TODO))
        val shipped = mapOf("filter.birthday" to "off", "filter.nightMarket" to "off")
        assertTrue("an older saved set hides to-dos", CalendarFilters.fromExtras(shipped).isEnabled(CalendarEntryKind.TODO))
        filters = filters.withEnabled(CalendarEntryKind.TODO, true)
        assertEquals(mapOf("customSort" to "x"), filters.encodedInto(mapOf("filter.todo" to "off", "customSort" to "x")))
    }
}
