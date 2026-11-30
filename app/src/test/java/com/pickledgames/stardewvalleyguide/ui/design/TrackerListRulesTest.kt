package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-241: the tracker list's rules, iOS `TrackerListStateTests.swift` (`Packages/CoreUI/Tests/CoreUITests` at
 * `034ccf35`). Each test names the iOS test it ports.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TrackerListRulesTest {

    private data class Row(
        override val id: String,
        override val title: String,
        override val subtitle: String? = null,
        override val isCompleted: Boolean = false,
        override val inGameOrder: Int,
        override val sectionTitle: String? = null,
        override val relevantNow: Boolean? = null,
    ) : TrackerRow

    /** A row giving only the required members, so the interface's defaults show. */
    private data class Bare(
        override val id: String,
        override val title: String,
        override val isCompleted: Boolean,
        override val inGameOrder: Int,
    ) : TrackerRow

    private lateinit var preferences: SharedPreferences
    private lateinit var store: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        store = ListDisplayOptionsStore(preferences)
    }

    /**
     * In-game: cherry, banana, Apple, Date. A–Z: Apple, banana, cherry, Date, so the two differ, and a case-sensitive
     * order (capitals first: Apple, Date, banana, cherry) differs from both.
     */
    private val fruit = listOf(
        Row(id = "c", title = "cherry", inGameOrder = 1),
        Row(id = "b", title = "banana", isCompleted = true, inGameOrder = 2),
        Row(id = "a", title = "Apple", inGameOrder = 3),
        Row(id = "d", title = "Date", isCompleted = true, inGameOrder = 4),
    )

    private fun rules(
        sort: ListSort = ListSort.IN_GAME,
        showCompleted: Boolean = true,
        relevantNow: Boolean = true,
    ) = TrackerListRules(
        ListDisplayOptions(sort, showCompleted).withExtra(
            TrackerListState.RELEVANT_NOW_EXTRA,
            if (relevantNow) null else TrackerListState.RELEVANT_NOW_OFF,
        ),
    )

    private fun menu(rows: List<TrackerRow>, showsCompletedSection: Boolean = true, onChange: () -> Unit = {}) =
        trackerMenu(LIST_ID, store, { rows }, showsCompletedSection = showsCompletedSection, onChange = { onChange() })

    private fun ListDisplayOptionsMenu.sectionTitles() = sections.map { it.title }

    private fun ListDisplayOptionsMenu.choice(section: String, title: String) =
        sections.first { it.key == section }.choices.first { it.title == title }

    // MARK: Row defaults (iOS `TrackerRow` extension)

    @Test
    fun trackerRow_defaults_changeNothing() {
        val row = Bare("1", "Coop", isCompleted = false, inGameOrder = 1)
        assertNull(row.subtitle)
        assertNull(row.sectionTitle)
        assertNull(row.relevantNow)
        assertNull(row.linkedItemId)
        assertNull(row.trailingText)
        assertNull(row.badge)
        assertTrue(row.isToggleable)
    }

    // MARK: Persistence

    /** iOS `testTheThreeTogglesAreWrittenToTheListsEntryAndReadBackFromAFreshStore`. */
    @Test
    fun theThreeToggles_areWrittenToTheListsEntry_andReadBackFromAFreshStore() {
        val seasonal = listOf(Row(id = "1", title = "Coop", inGameOrder = 1, relevantNow = false))
        val menu = menu(seasonal)
        val start = TrackerListRules(menu.options.value)
        assertTrue(start.options.showCompleted)
        assertEquals(ListSort.IN_GAME, start.options.sort)
        assertTrue("on with nothing saved", start.relevantNow)

        menu.choice(ListDisplayOptionsMenu.SORT_SECTION_KEY, ListDisplayOptionsMenu.ALPHABETICAL_TITLE).select()
        menu.choice(ListDisplayOptionsMenu.COMPLETED_SECTION_KEY, ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).select()
        menu.choice(TrackerListState.RELEVANT_NOW_SECTION_KEY, TrackerListState.RELEVANT_NOW_OFF_TITLE).select()

        val reread = TrackerListRules(ListDisplayOptionsStore(preferences).options(LIST_ID))
        assertFalse(reread.options.showCompleted)
        assertEquals(ListSort.ALPHABETICAL, reread.options.sort)
        assertFalse(reread.relevantNow)
        assertEquals("off is the extra \"off\"", "off", reread.options.extras["relevantNow"])

        menu.choice(TrackerListState.RELEVANT_NOW_SECTION_KEY, TrackerListState.RELEVANT_NOW_ON_TITLE).select()
        val back = ListDisplayOptionsStore(preferences).options(LIST_ID)
        assertNull("on is the extra absent", back.extras["relevantNow"])
        assertTrue(TrackerListRules(back).relevantNow)
    }

    /** iOS `testReloadTakesWhatTheMenuSaved`: the list reads the entry another copy saved. */
    @Test
    fun reload_takesWhatTheMenuSaved() {
        val menu = menu(fruit)
        store.save(
            ListDisplayOptions(ListSort.ALPHABETICAL, showCompleted = false, extras = mapOf("relevantNow" to "off")),
            LIST_ID,
        )
        assertTrue(TrackerListRules(menu.options.value).options.showCompleted)
        menu.reload()
        val rules = TrackerListRules(menu.options.value)
        assertFalse(rules.options.showCompleted)
        assertEquals(ListSort.ALPHABETICAL, rules.options.sort)
        assertFalse(rules.relevantNow)
    }

    // MARK: visibleRows

    /** iOS `testHideCompletedDropsEveryCompletedRowAndShowingReturnsThemAll`. */
    @Test
    fun hideCompleted_dropsEveryCompletedRow_andShowingReturnsThemAll() {
        assertEquals(listOf("c", "b", "a", "d"), rules().visibleRows(fruit).map { it.id })
        val shown = rules(showCompleted = false).visibleRows(fruit)
        assertEquals(listOf("c", "a"), shown.map { it.id })
        assertFalse(shown.any { it.isCompleted })
    }

    /** iOS `testInGameSortsByInGameOrderAndAToZByTitleLocalizedCaseInsensitive`. */
    @Test
    fun inGame_sortsByInGameOrder_andAToZ_byTitleCaseInsensitive() {
        assertEquals(listOf("cherry", "banana", "Apple", "Date"), rules().visibleRows(fruit.reversed()).map { it.title })
        assertEquals(
            listOf("Apple", "banana", "cherry", "Date"),
            rules(sort = ListSort.ALPHABETICAL).visibleRows(fruit).map { it.title },
        )
    }

    /** iOS `visibleRows` doc ("`inGameOrder` breaking ties"; `TrackerListState.swift:82-87`): same title, game order. */
    @Test
    fun aToZ_tieOnTitle_isBrokenByInGameOrder() {
        val rows = listOf(
            Row(id = "late", title = "Coop", inGameOrder = 9),
            Row(id = "other", title = "Barn", inGameOrder = 5),
            Row(id = "early", title = "coop", inGameOrder = 2),
        )
        assertEquals(
            listOf("other", "early", "late"),
            rules(sort = ListSort.ALPHABETICAL).visibleRows(rows).map { it.id },
        )
    }

    /** iOS `testRelevantNowDropsOnlyRowsWhoseRelevantNowIsFalse`. */
    @Test
    fun relevantNow_dropsOnlyRowsWhoseRelevantNowIsFalse_neverNull() {
        val rows = listOf(
            Row(id = "yes", title = "Yes", inGameOrder = 1, relevantNow = true),
            Row(id = "no", title = "No", inGameOrder = 2, relevantNow = false),
            Row(id = "any", title = "Any", inGameOrder = 3, relevantNow = null),
        )
        assertEquals(listOf("yes", "any"), rules().visibleRows(rows).map { it.id })
        assertEquals(listOf("yes", "no", "any"), rules(relevantNow = false).visibleRows(rows).map { it.id })
    }

    /** iOS `testSearchMatchesTitleAndSubtitleCaseInsensitivelyBeforeTheFilters`. */
    @Test
    fun search_matchesTitleAndSubtitleCaseInsensitively_beforeTheFilters() {
        val rows = listOf(
            Row(id = "1", title = "Big Coop", subtitle = "10,000g", inGameOrder = 1),
            Row(id = "2", title = "Barn", subtitle = "Holds COWS", isCompleted = true, inGameOrder = 2),
            Row(id = "3", title = "Silo", inGameOrder = 3),
        )
        assertEquals(listOf("1"), rules().visibleRows(rows, search = "coop").map { it.id })
        assertEquals("the subtitle is searched", listOf("2"), rules().visibleRows(rows, search = "cows").map { it.id })
        assertEquals("a blank search is none", listOf("1", "2", "3"), rules().visibleRows(rows, search = "  ").map { it.id })
        assertEquals(
            "hide-completed still applies to a match",
            emptyList<String>(),
            rules(showCompleted = false).visibleRows(rows, search = "cows").map { it.id },
        )
    }

    // MARK: Sections, empty state, progress

    /** iOS `testSectionsKeepTheirInGameOrderWhateverTheSort`. */
    @Test
    fun sections_keepTheirInGameOrder_whateverTheSort() {
        val rows = listOf(
            Row(id = "t2", title = "Axe", inGameOrder = 5, sectionTitle = "Tools"),
            Row(id = "b1", title = "Coop", inGameOrder = 1, sectionTitle = "Buildings"),
            Row(id = "t1", title = "Hoe", inGameOrder = 4, sectionTitle = "Tools"),
            Row(id = "b2", title = "Barn", inGameOrder = 2, sectionTitle = "Buildings"),
        )
        assertEquals(listOf("Buildings", "Tools"), rules().sections(rows).map { it.title })
        assertEquals(listOf(listOf("b1", "b2"), listOf("t1", "t2")), rules().sections(rows).map { s -> s.rows.map { it.id } })
        val aToZ = rules(sort = ListSort.ALPHABETICAL)
        assertEquals("sections do not move with the sort", listOf("Buildings", "Tools"), aToZ.sections(rows).map { it.title })
        assertEquals(listOf(listOf("b2", "b1"), listOf("t2", "t1")), aToZ.sections(rows).map { s -> s.rows.map { it.id } })
        assertEquals(
            "a section with no visible row is left out",
            listOf("Tools"),
            rules().sections(rows, search = "axe").map { it.title },
        )
    }

    /** iOS `sections` doc: a section's place is its lowest `inGameOrder` among all its rows, hidden ones too. */
    @Test
    fun sections_orderByTheLowestInGameOrderOfAllRows_evenHiddenOnes() {
        val rows = listOf(
            Row(id = "t1", title = "Hoe", isCompleted = true, inGameOrder = 1, sectionTitle = "Tools"),
            Row(id = "b1", title = "Coop", inGameOrder = 2, sectionTitle = "Buildings"),
            Row(id = "t2", title = "Axe", inGameOrder = 3, sectionTitle = "Tools"),
        )
        val sections = rules(showCompleted = false).sections(rows)
        assertEquals(listOf("Tools", "Buildings"), sections.map { it.title })
        assertEquals(listOf(listOf("t2"), listOf("b1")), sections.map { s -> s.rows.map { it.id } })
        assertEquals("", TrackerSection<Row>(null, emptyList()).id)
    }

    /** iOS `testTheEmptyStateIsAllDoneNoMatchesOrNothing`. */
    @Test
    fun theEmptyState_isAllDone_noMatches_orNothing() {
        val done = listOf(Row(id = "1", title = "Coop", isCompleted = true, inGameOrder = 1))
        assertNull("rows shown: no empty state", rules().emptyState(done))
        assertNull("no rows and no filter: nothing to say", rules().emptyState(emptyList<Row>()))
        assertEquals(ListEmptyState.NoMatches, rules().emptyState(done, search = "zzz"))
        assertEquals(ListEmptyState.AllDone, rules(showCompleted = false).emptyState(done))
        val offSeason = listOf(Row(id = "1", title = "Coop", inGameOrder = 1, relevantNow = false))
        assertEquals("Relevant now hid it", ListEmptyState.NoMatches, rules().emptyState(offSeason))
    }

    /** iOS `testTheProgressPlankForThreeOfTwelveIsNumeratorThreeDenominatorTwelve`: all rows count, shown or not. */
    @Test
    fun theProgressPlank_forThreeOfTwelve_isNumeratorThree_denominatorTwelve() {
        val rows = (1..12).map { Row(id = "$it", title = "Row $it", isCompleted = it <= 3, inGameOrder = it) }
        val form = TrackerListRules.progress(rows, title = "Buildings")
        assertEquals(StardewPlankForm.Progress("Buildings", icon = null, numerator = 3, denominator = 12), form)
        assertEquals("Buildings, 3 of 12", form.accessibilityLabel)
        assertEquals("Buildings", TrackerListRules.progress(rows, "Buildings", icon = "Coop").title)
        assertEquals("Coop", TrackerListRules.progress(rows, "Buildings", icon = "Coop").icon)
    }

    // MARK: Menu

    /** iOS `testTheSheetOffersRelevantNowOnlyWhenSomeRowHasAValue`. */
    @Test
    fun theSheet_offersRelevantNow_onlyWhenSomeRowHasAValue() {
        val plain = listOf(Row(id = "1", title = "Coop", inGameOrder = 1))
        assertFalse(TrackerListRules.offersRelevantNow(plain))
        assertEquals(listOf("Sort", "Completed"), menu(plain).sectionTitles())

        val seasonal = plain + Row(id = "2", title = "Barn", inGameOrder = 2, relevantNow = false)
        assertTrue(TrackerListRules.offersRelevantNow(seasonal))
        val menu = menu(seasonal)
        assertEquals(listOf("Sort", "Completed", "Relevant now"), menu.sectionTitles())
        val relevant = menu.sections.last()
        assertEquals(listOf("Relevant now", "Show all"), relevant.choices.map { it.title })
        assertEquals(listOf(true, false), relevant.choices.map { it.isOn })
        assertEquals(listOf(true, false), relevant.choices.map { it.isDefault })
    }

    /** "Relevant now" comes first among the extras, before the feature's own sections. */
    @Test
    fun relevantNow_isFirstAmongTheExtras() {
        val seasonal = listOf(Row(id = "1", title = "Coop", inGameOrder = 1, relevantNow = true))
        val menu = trackerMenu(LIST_ID, store, { seasonal }, extraSections = { _ ->
            listOf(ListDisplayOptionsMenu.Section("Season", listOf(ListDisplayOptionsMenu.Choice("All", isOn = true) {})))
        })
        assertEquals(listOf("Sort", "Completed", "Relevant now", "Season"), menu.sectionTitles())
    }

    /** iOS `testAListWithNoCompletionShowsNoCompletedSection` (SVG-311). */
    @Test
    fun aListWithNoCompletion_showsNoCompletedSection() {
        val rows = listOf(Row(id = "1", title = "Parsnip Seeds", inGameOrder = 1, relevantNow = true))
        val stock = menu(rows, showsCompletedSection = false)
        assertEquals(listOf("Sort", "Relevant now"), stock.sectionTitles())
        assertNull(stock.sections.firstOrNull { it.title == "Completed" })
        assertEquals(listOf("Sort", "Completed", "Relevant now"), menu(rows).sectionTitles())
    }

    /** iOS `testChoosingShowAllSavesOffAndTheStateReloadsIt`; plus the saved JSON is iOS's persisted form. */
    @Test
    fun choosingShowAll_savesOff_andTheRulesReadIt() {
        val rows = listOf(Row(id = "1", title = "Coop", inGameOrder = 1, relevantNow = false))
        var changes = 0
        val menu = menu(rows) { changes += 1 }
        menu.choice(TrackerListState.RELEVANT_NOW_SECTION_KEY, "Show all").select()
        assertEquals(1, changes)
        assertEquals("off", store.options(LIST_ID).extras["relevantNow"])
        assertEquals(
            """{"sort":"inGame","showCompleted":true,"extras":{"relevantNow":"off"}}""",
            preferences.getString(LIST_ID, null),
        )
        val rules = TrackerListRules(menu.options.value)
        assertFalse(rules.relevantNow)
        assertEquals(listOf("1"), rules.visibleRows(rows).map { it.id })
        assertEquals("off its default counts on Sort & filter", 1, menu.layout(emptyList()).changedCount)

        menu.choice(TrackerListState.RELEVANT_NOW_SECTION_KEY, "Relevant now").select()
        assertNull(store.options(LIST_ID).extras["relevantNow"])
    }

    // MARK: The empty state's way out (iOS `TrackerListView.resolve`)

    @Test
    fun trackerResolve_allDone_showsCompleted() {
        val done = listOf(Row(id = "1", title = "Coop", isCompleted = true, inGameOrder = 1))
        val menu = menu(done)
        menu.choice(ListDisplayOptionsMenu.COMPLETED_SECTION_KEY, ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).select()
        val empty = TrackerListRules(menu.options.value).emptyState(done)!!
        val wayOut = trackerResolve(empty, search = "")
        assertEquals(TrackerWayOut.SHOW_COMPLETED, wayOut)
        wayOut.apply(menu) { error("the search is not touched") }
        assertTrue(menu.options.value.showCompleted)
        assertEquals(listOf("1"), TrackerListRules(menu.options.value).visibleRows(done).map { it.id })
        assertTrue("never a completion write", done.single().isCompleted)
    }

    @Test
    fun trackerResolve_noMatchesWithASearch_clearsTheSearch_andSavesNothing() {
        val rows = listOf(Row(id = "1", title = "Coop", inGameOrder = 1, relevantNow = false))
        val menu = menu(rows)
        var search = "zzz"
        val wayOut = trackerResolve(ListEmptyState.NoMatches, search)
        assertEquals(TrackerWayOut.CLEAR_SEARCH, wayOut)
        wayOut.apply(menu) { search = "" }
        assertEquals("", search)
        assertNull("no choice saved", preferences.getString(LIST_ID, null))
    }

    @Test
    fun trackerResolve_noMatchesWithNoSearch_turnsRelevantNowOff() {
        val rows = listOf(Row(id = "1", title = "Coop", inGameOrder = 1, relevantNow = false))
        val menu = menu(rows)
        val empty = TrackerListRules(menu.options.value).emptyState(rows, search = "  ")!!
        val wayOut = trackerResolve(empty, search = "  ")
        assertEquals(TrackerWayOut.SHOW_ALL, wayOut)
        wayOut.apply(menu) { error("a blank search is none") }
        assertEquals("off", store.options(LIST_ID).extras["relevantNow"])
        assertEquals(listOf("1"), TrackerListRules(menu.options.value).visibleRows(rows).map { it.id })
    }

    private companion object {
        const val LIST_ID = "trackerFixture"
    }
}
