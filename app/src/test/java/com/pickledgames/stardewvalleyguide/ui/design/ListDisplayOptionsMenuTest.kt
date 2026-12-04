package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Choice
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Companion.COMPLETED_SECTION_KEY
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Companion.SORT_SECTION_KEY
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.InGameSort
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-165: the "Sort & filter" choice model, iOS `ListDisplayOptionsMenu`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ListDisplayOptionsMenuTest {

    private lateinit var preferences: SharedPreferences
    private lateinit var store: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    /** Villagers-like: Sort, Completed, then Romance (default All) and Relevant now. */
    private fun villagersMenu(listId: String = "villagers") = ListDisplayOptionsMenu.saved(
        listId = listId,
        store = store,
        extraSections = { menu -> listOf(romanceSection(menu), TrackerListState.relevantNowSection(menu)) },
    )

    private fun romanceSection(menu: ListDisplayOptionsMenu): Section {
        val romanceable = menu.options.value.extras["romance"] == "romanceable"
        return Section(
            key = "Romance",
            title = "Romance",
            choices = listOf(
                Choice("All", isOn = !romanceable, isDefault = true) { menu.update { it.withExtra("romance", null) } },
                Choice("Romanceable", isOn = romanceable) { menu.update { it.withExtra("romance", "romanceable") } },
            ),
        )
    }

    private fun Section.choice(title: String): Choice = choices.first { it.title == title || it.shortTitle == title }

    @Test
    fun sections_inOrder_sortThenCompletedThenExtras() {
        assertEquals(
            listOf(SORT_SECTION_KEY, COMPLETED_SECTION_KEY, "Romance", TrackerListState.RELEVANT_NOW_SECTION_KEY),
            villagersMenu().sections.map { it.key },
        )
    }

    @Test
    fun pillRowsBeyondMaximum_goToSheet() {
        val layout = villagersMenu().layout(listOf("Romance", COMPLETED_SECTION_KEY, SORT_SECTION_KEY))
        assertEquals(ListDisplayOptionsMenu.MAXIMUM_PILL_ROWS, layout.pills.size)
        assertEquals(listOf("Romance", COMPLETED_SECTION_KEY), layout.pills.map { it.key })
        assertEquals(listOf(SORT_SECTION_KEY, TrackerListState.RELEVANT_NOW_SECTION_KEY), layout.sheet.map { it.key })
    }

    @Test
    fun unknownPillKey_isSkipped() {
        val layout = villagersMenu().layout(listOf("Nope", "Romance"))
        assertEquals(listOf("Romance"), layout.pills.map { it.key })
        assertEquals(3, layout.sheet.size)
    }

    @Test
    fun completedPills_areMissingThenAll() {
        val pills = villagersMenu().layout(listOf(COMPLETED_SECTION_KEY)).pillSections()
        assertEquals(
            listOf(StardewPillSection("Completed", listOf(StardewPillChoice("Missing", false), StardewPillChoice("All", true)))),
            pills,
        )
    }

    @Test
    fun changedCount_countsSheetSectionsOffDefault_notPillRows() {
        val menu = villagersMenu()
        val pillKeys = listOf("Romance", COMPLETED_SECTION_KEY)
        assertEquals(0, menu.layout(pillKeys).changedCount)

        // Off default in two pill rows: still 0.
        menu.layout(pillKeys).pills[0].choice("Romanceable").select()
        menu.layout(pillKeys).pills[1].choice("Missing").select()
        assertEquals(0, menu.layout(pillKeys).changedCount)

        // Off default in two sheet sections: 2.
        menu.layout(pillKeys).sheet.first { it.key == SORT_SECTION_KEY }.choice("A–Z").select()
        menu.layout(pillKeys).sheet.first { it.key == TrackerListState.RELEVANT_NOW_SECTION_KEY }
            .choice(TrackerListState.RELEVANT_NOW_OFF_TITLE).select()
        assertEquals(2, menu.layout(pillKeys).changedCount)

        // With no pill rows the same choices are four sheet sections off default.
        assertEquals(4, menu.layout().changedCount)
    }

    @Test
    fun sectionWithoutDefault_neverCounts() {
        val menu = ListDisplayOptionsMenu.sessionOnly(
            showsSortSection = false,
            showsCompletedSection = false,
            extraSections = { listOf(Section("Season", listOf(Choice("Spring", isOn = false) {}, Choice("Fall", isOn = true) {}))) },
        )
        assertEquals(0, menu.layout().changedCount)
    }

    @Test
    fun choice_savesAndReachesNewMenu() {
        var reported: ListDisplayOptions? = null
        val menu = ListDisplayOptionsMenu.saved("villagers", store, onChange = { reported = it })
        menu.sections.first { it.key == SORT_SECTION_KEY }.choice("A–Z").select()

        assertEquals(ListSort.ALPHABETICAL, reported?.sort)
        assertEquals(ListSort.ALPHABETICAL, menu.options.value.sort)
        assertEquals(ListSort.ALPHABETICAL, ListDisplayOptionsStore(preferences).options("villagers").sort)
        assertEquals(ListSort.ALPHABETICAL, villagersMenu().options.value.sort)
        assertEquals(ListSort.IN_GAME, villagersMenu("friendship").options.value.sort)
    }

    @Test
    fun pillSelect_writesTheSameEntryAsSheet() {
        val menu = villagersMenu()
        val layout = menu.layout(listOf("Romance"))
        val row = layout.pillSections().single()
        assertTrue(layout.select(row, row.choices[1]))
        assertEquals("romanceable", store.options("villagers").extras["romance"])
        assertFalse(layout.select(StardewPillSection("Other", emptyList()), StardewPillChoice("x", false)))
    }

    @Test
    fun sessionMode_writesNothing() {
        var changes = 0
        val menu = ListDisplayOptionsMenu.sessionOnly(
            extraSections = { listOf(TrackerListState.relevantNowSection(it)) },
            onChange = { changes++ },
        )
        assertTrue(menu.isSessionOnly)
        menu.sections.first { it.key == SORT_SECTION_KEY }.choice("A–Z").select()
        menu.sections.first { it.key == COMPLETED_SECTION_KEY }.choice("Hide completed").select()
        menu.sections.last().choice(TrackerListState.RELEVANT_NOW_OFF_TITLE).select()
        menu.reload()

        assertEquals(3, changes)
        assertEquals(
            ListDisplayOptions(ListSort.ALPHABETICAL, false, mapOf(TrackerListState.RELEVANT_NOW_EXTRA to TrackerListState.RELEVANT_NOW_OFF)),
            menu.options.value,
        )
        assertTrue(preferences.all.isEmpty())
        assertEquals(ListDisplayOptions(), ListDisplayOptionsMenu.sessionOnly().options.value)
    }

    @Test
    fun heartEvents_defaultsToAlphabetical_inGameTitledHearts() {
        val menu = ListDisplayOptionsMenu.saved(
            "events", store, inGameSort = InGameSort.HEARTS, fallback = ListDisplayOptions(sort = ListSort.ALPHABETICAL),
        )
        val sort = menu.sections.first { it.key == SORT_SECTION_KEY }
        assertEquals(listOf("A–Z", "Hearts"), sort.choices.map { it.shortTitle })
        assertEquals("A–Z", sort.fallback?.title)
        assertTrue(sort.choice("A–Z").isOn)
        assertFalse(sort.isOffDefault)

        sort.choice("Hearts").select()
        // Stored as inGame whatever it is called, and now off the A–Z default.
        assertEquals(ListSort.IN_GAME, store.options("events").sort)
        assertTrue(menu.sections.first { it.key == SORT_SECTION_KEY }.isOffDefault)
        assertEquals(1, menu.layout().changedCount)
    }

    @Test
    fun standardSort_isInGameFirst_withShortPill() {
        val sort = villagersMenu().layout(listOf(SORT_SECTION_KEY)).pillSections().single()
        assertEquals(listOf("In-game", "A–Z"), sort.choices.map { it.title })
        assertEquals(listOf(true, false), sort.choices.map { it.isOn })
    }

    @Test
    fun savedChoiceWinsOverFallback_nothingWrittenUntilChosen() {
        val fallback = ListDisplayOptions(sort = ListSort.ALPHABETICAL)
        assertEquals(ListSort.ALPHABETICAL, ListDisplayOptionsMenu.saved("events", store, fallback = fallback).options.value.sort)
        assertTrue(preferences.all.isEmpty())

        store.save(ListDisplayOptions(sort = ListSort.IN_GAME), "events")
        assertEquals(ListSort.IN_GAME, ListDisplayOptionsMenu.saved("events", store, fallback = fallback).options.value.sort)
    }

    @Test
    fun reload_takesAnotherCopysSave() {
        var changes = 0
        val first = ListDisplayOptionsMenu.saved("events", store, onChange = { changes++ })
        val second = ListDisplayOptionsMenu.saved("events", store)
        second.update { it.copy(showCompleted = false) }

        first.reload()
        assertFalse(first.options.value.showCompleted)
        assertEquals(1, changes)
        first.reload()
        assertEquals(1, changes)
    }

    private fun ListDisplayOptionsMenu.marked(): List<String> =
        layout().sheet.flatMap { section -> section.choices.filter { it.isOn }.map { it.title } }

    private fun ListDisplayOptionsMenu.choose(title: String) =
        layout().sheet.flatMap { it.choices }.first { it.title == title }.select()

    private val price = listOf(ListDisplayOptionsMenu.CustomSort(key = "price", title = "Price"))

    /** ASV-208, iOS `ListDisplayOptionsTests.swift:141` `testACustomSortOutranksAndIsClearedByTheStandardOnes`. */
    @Test
    fun customSort_outranksAndIsClearedByTheStandardOnes() {
        val menu = ListDisplayOptionsMenu.saved("a", store, customSorts = price)
        assertEquals(
            listOf("In-game order", "A–Z", "Price"),
            menu.sections.first { it.key == SORT_SECTION_KEY }.choices.map { it.title },
        )

        menu.choose("Price")
        assertEquals("price", menu.options.value.customSort)
        assertEquals(listOf("Price", "Show completed"), menu.marked())
        assertEquals(
            """{"sort":"inGame","showCompleted":true,"extras":{"listDisplayOptions.customSort":"price"}}""",
            preferences.getString("a", null),
        )
        assertEquals(1, menu.layout().changedCount)

        menu.choose("A–Z")
        assertEquals(null, menu.options.value.customSort)
        assertEquals(listOf("A–Z", "Show completed"), menu.marked())
        assertEquals(
            """{"sort":"alphabetical","showCompleted":true,"extras":{}}""",
            preferences.getString("a", null),
        )
    }

    /** ASV-208, iOS `ListDisplayOptionsTests.swift:156` `testAnUnknownStoredCustomSortMarksTheSortTheListFallsBackTo`. */
    @Test
    fun unknownStoredCustomSort_marksTheSortTheListFallsBackTo() {
        store.save(ListDisplayOptions(sort = ListSort.ALPHABETICAL).withCustomSort("retired"), "a")

        val menu = ListDisplayOptionsMenu.saved("a", store, customSorts = price)

        assertEquals(listOf("A–Z", "Show completed"), menu.marked())
        assertEquals("retired", menu.options.value.customSort)
    }

    /** ASV-208, iOS `ListDisplayOptionsTests.swift:338` `testTheOrderSectionDefaultsToLowToHighSoHighToLowCounts`. */
    @Test
    fun orderSection_defaultsToLowToHigh_soHighToLowCounts() {
        var highFirst = false
        val menu = ListDisplayOptionsMenu.saved(
            "a",
            store,
            extraSections = { listOf(Section.highLow(isHighFirst = highFirst) { highFirst = it }) },
        )
        val order = menu.layout().sheet.first { it.title == "Order" }
        assertEquals(Section.ORDER_SECTION_KEY, order.key)
        assertEquals("High / Low", order.toggleTitle)
        assertEquals(listOf("Low to high", "High to low"), order.choices.map { it.title })
        assertEquals(listOf("Low to high"), order.choices.filter { it.isDefault }.map { it.title })
        assertEquals(0, menu.layout().changedCount)

        menu.choose("High to low")
        assertTrue(highFirst)
        assertEquals(1, menu.layout().changedCount)

        menu.choose("Low to high")
        assertFalse(highFirst)
        assertEquals(0, menu.layout().changedCount)
    }

    /**
     * ASV-440 (BACKLOG 11.9.7): [ListDisplayOptionsMenu.refresh] is only the redraw signal for a session filter the
     * feature keeps outside the options: [ListDisplayOptionsMenu.revision] moves by one, and it writes nothing and calls
     * no `onChange`.
     */
    @Test
    fun refresh_movesRevision_writesNothing_callsNoOnChange() {
        var changes = 0
        val menu = ListDisplayOptionsMenu.saved("villagers", store, onChange = { changes++ })
        menu.sections.first { it.key == SORT_SECTION_KEY }.choice("A–Z").select()
        val savedBefore = preferences.all.toMap()
        val optionsBefore = menu.options.value
        val revisionBefore = menu.revision.value
        changes = 0

        menu.refresh()

        assertEquals(revisionBefore + 1, menu.revision.value)
        assertEquals(optionsBefore, menu.options.value)
        assertEquals(savedBefore, preferences.all.toMap())
        assertEquals(0, changes)
    }

    @Test
    fun hiddenSections_leaveSheetEmpty() {
        val layout = ListDisplayOptionsMenu.sessionOnly(showsSortSection = false, showsCompletedSection = false).layout()
        assertFalse(layout.showsSheetButton)
        assertEquals(0, layout.changedCount)
    }
}
