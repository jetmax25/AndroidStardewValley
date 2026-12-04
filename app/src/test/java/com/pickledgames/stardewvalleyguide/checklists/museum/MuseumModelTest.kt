package com.pickledgames.stardewvalleyguide.checklists.museum

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.MuseumRow
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-205 over the real `Museum.json` and item graph and an in-memory Room. Ports of iOS `MuseumFeatureTests` and
 * `MuseumDisplayOptionsTests` (`034ccf35`) name their iOS case; the stub-service cases run on a [MuseumSnapshot] built
 * from the iOS fixture rows, since the snapshot is what iOS's view model reads its service into.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MuseumModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("museum-model-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val museum = MuseumModel(store, guideData)

    @After
    fun close() = db.close()

    private suspend fun farm(): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        return store.farms().first().single { it.id == id }
    }

    private suspend fun snapshot(farm: StoredFarm): MuseumSnapshot = museum.snapshot(farm).first()

    private fun freshStore(): ListDisplayOptionsStore =
        ListDisplayOptionsStore(context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE))

    /** `Museum.json`'s rows by kind, read straight from the asset. */
    private val tableKinds: Map<String, Int> by lazy {
        val rows = JSONObject(File(GuideDataTestFiles.assetsDir, "Museum.json").readText()).getJSONArray("rows")
        (0 until rows.length()).map { rows.getJSONObject(it).getString("kind") }.groupingBy { it }.eachCount()
    }

    private val all = ListDisplayOptions()
    private val hideCompleted = ListDisplayOptions(showCompleted = false)

    // Ticket criteria

    @Test
    fun theCategoriesCountTheTablesRows53Minerals21LostBooks42Artifacts() = runBlocking {
        assertEquals(mapOf("mineral" to 53, "lostBook" to 21, "artifact" to 42), tableKinds)
        val snapshot = snapshot(farm())
        for (category in MuseumCategory.entries) {
            assertEquals(tableKinds.getValue(category.raw), snapshot.allRows(category).size)
            assertEquals(MuseumSummary(0, tableKinds.getValue(category.raw)), snapshot.summary(category))
        }
        assertEquals(tableKinds.values.sum(), snapshot.entries.size)
    }

    @Test
    fun donatingTheAmphibianFossilWritesItsRowIdSharedAndTheArtifactsPlankReadsOneOf42() = runBlocking {
        val farm = farm()
        museum.toggle(farm, "artifact:amphibian-fossil")

        val rows = db.getTrackerProgressDao().allRows(farm.id)
        assertEquals(1, rows.size)
        val row = rows.single()
        assertEquals(TrackerDomains.MUSEUM, row.domain)
        assertEquals("museum", row.domain)
        assertEquals("artifact:amphibian-fossil", row.entityId)
        assertEquals("", row.playerId)
        assertTrue(row.completed)

        val snapshot = snapshot(farm)
        assertEquals(StardewPlankForm.Progress("Artifacts", "Artifact", 1, 42), snapshot.plank(MuseumCategory.ARTIFACT))
        assertTrue(snapshot.current("artifact:amphibian-fossil")!!.isCompleted)

        museum.toggle(farm, "artifact:amphibian-fossil")
        assertFalse(snapshot(farm).current("artifact:amphibian-fossil")!!.isCompleted)
    }

    @Test
    fun hideCompletedDoesNotChangeThePlank() = runBlocking {
        val farm = farm()
        museum.toggle(farm, "artifact:amphibian-fossil")
        val shown = museum.sections(farm, hideCompleted).first()
        val artifacts = shown.single { it.category == MuseumCategory.ARTIFACT }
        assertEquals(41, artifacts.rows.size)
        assertEquals(StardewPlankForm.Progress("Artifacts", "Artifact", 1, 42), artifacts.plank)
        assertEquals(artifacts.plank, museum.sections(farm, all).first().single { it.category == MuseumCategory.ARTIFACT }.plank)
    }

    @Test
    fun kindLostBooksShowsOneSection() = runBlocking {
        val shown = museum.sections(farm(), all, kind = MuseumCategory.LOST_BOOK).first()
        assertEquals(listOf(MuseumCategory.LOST_BOOK), shown.map { it.category })
        assertEquals(21, shown.single().rows.size)
        assertEquals(StardewPlankForm.Progress("Lost Books", "Lost Book", 0, 21), shown.single().plank)
    }

    @Test
    fun anArtifactsItemIdResolvesItsRowAndARowIdResolvesItself() = runBlocking {
        val snapshot = snapshot(farm())
        val fossil = snapshot.current("artifact:amphibian-fossil")!!
        val itemId = fossil.itemId!!
        assertTrue(itemId.startsWith("(O)"))
        assertEquals("artifact:amphibian-fossil", snapshot.detail(itemId)!!.entry.id)
        assertEquals("artifact:amphibian-fossil", snapshot.detail("artifact:amphibian-fossil")!!.entry.id)
        assertEquals("Artifact · 150g", snapshot.detail(itemId)!!.headerLine)
        assertNull(snapshot.detail("(O)999999"))
        assertNull(snapshot.detail("nothing"))
    }

    @Test
    fun aLostBooksLineHasNoPriceAndItsLocationsAreADash() = runBlocking {
        val snapshot = snapshot(farm())
        val book = snapshot.allRows(MuseumCategory.LOST_BOOK).first()
        assertNull(book.itemId)
        val detail = snapshot.detail(book.id)!!
        assertEquals("Lost Book", detail.headerLine)
        assertEquals(listOf("—"), detail.locations)
    }

    @Test
    fun everyMineralAndArtifactHasAnItemIdThroughTheGraphAndNoLostBookDoes() = runBlocking {
        val snapshot = snapshot(farm())
        val numbered = snapshot.entries.filter { it.category != MuseumCategory.LOST_BOOK }
        assertEquals(95, numbered.size)
        assertTrue(numbered.filter { it.itemId == null }.map { it.name }.toString(), numbered.all { it.itemId != null })
        assertTrue(snapshot.allRows(MuseumCategory.LOST_BOOK).all { it.itemId == null })
    }

    @Test
    fun aRowOfAKindIosDoesNotKnowIsDropped() {
        assertNull(MuseumCategory.fromRaw("fossil"))
        assertEquals(MuseumCategory.LOST_BOOK, MuseumCategory.fromRaw("lostBook"))
    }

    /**
     * ASV-441 (BACKLOG 11.6.5): the one rule Perfection counts museum donations by, one case per [MuseumCategory]
     * (a new kind fails here until it is decided), and a kind iOS does not know.
     */
    @Test
    fun theDonationFilter_coversEveryCategory() {
        val expected = mapOf(
            MuseumCategory.MINERAL to true,
            MuseumCategory.LOST_BOOK to false,
            MuseumCategory.ARTIFACT to true,
        )
        assertEquals(MuseumCategory.entries.toSet(), expected.keys)
        fun row(kind: String) = MuseumRow(
            id = "row", name = "Row", kind = kind, itemId = null, description = "", locations = emptyList(),
            price = null, mines = null,
        )
        for ((category, counts) in expected) {
            assertEquals(category.name, counts, MuseumModel.countsAsDonation(row(category.raw)))
        }
        assertFalse("a kind iOS does not know", MuseumModel.countsAsDonation(row("fossil")))
    }

    @Test
    fun inGameOrderOnTheRealTableIsByGameNumberThenLostBooksAToZ() = runBlocking {
        val snapshot = snapshot(farm())
        val minerals = snapshot.rows(MuseumCategory.MINERAL, all)
        val numbers = minerals.map { it.itemId!!.removePrefix("(O)").toInt() }
        assertEquals(numbers.sorted(), numbers)
        val books = snapshot.rows(MuseumCategory.LOST_BOOK, all).map { it.name }
        assertEquals(books.sorted(), books)
        val az = snapshot.rows(MuseumCategory.MINERAL, ListDisplayOptions(sort = ListSort.ALPHABETICAL)).map { it.name }
        assertEquals(az.sorted(), az)
    }

    @Test
    fun aSearchKeepsOnlyMatchingCategoriesAndNothingWhenNothingMatches() = runBlocking {
        val farm = farm()
        val amethyst = museum.sections(farm, all, search = StardewListSearch("amethyst")).first()
        assertEquals(listOf(MuseumCategory.MINERAL), amethyst.map { it.category })
        assertEquals(listOf("Amethyst"), amethyst.single().rows.map { it.name })
        assertEquals(StardewPlankForm.Progress("Minerals", "Diamond", 0, 53), amethyst.single().plank)

        assertEquals(emptyList<MuseumSection>(), museum.sections(farm, all, search = StardewListSearch("zzzz")).first())
    }

    @Test
    fun theMenuIsSavedAsMuseumWithCompletedThenKindPillsAndSortInTheSheet() {
        val store = freshStore()
        val kind = MutableStateFlow<MuseumCategory?>(null)
        val menu = MuseumModel.menu(store, kind)
        val layout = menu.layout(MuseumModel.PILL_SECTIONS)
        assertEquals(listOf("Completed", "Kind"), layout.pills.map { it.key })
        assertEquals(
            listOf(listOf("Missing", "All"), listOf("All", "Minerals", "Lost Books", "Artifacts")),
            layout.pills.map { section -> section.choices.map { it.shortTitle } },
        )
        assertEquals(listOf("Sort"), layout.sheet.map { it.title })
        assertEquals(listOf("In-game order", "A–Z"), layout.sheet.flatMap { it.choices }.map { it.title })
        assertEquals("Search donations", MuseumModel.SEARCH_PLACEHOLDER)

        layout.sheet.single().choices.single { it.title == "A–Z" }.select()
        assertEquals(ListSort.ALPHABETICAL, store.options("museum").sort)
    }

    // iOS MuseumFeatureTests (model cases)

    /** iOS `testTranslator`. */
    @Test
    fun translator() {
        assertEquals(MuseumCategory.MINERAL, MuseumCategory.fromRaw("mineral"))
        assertEquals(MuseumCategory.ARTIFACT, MuseumCategory.fromRaw("artifact"))
    }

    /** iOS `testFilteringAndToggle`: the minerals are the mineral rows; the toggle writes that row's key. */
    @Test
    fun filteringAndToggle() = runBlocking {
        val stub = MuseumSnapshot(
            listOf(
                entry("Dwarf Gadget", MuseumCategory.ARTIFACT, price = 200),
                entry("Emerald", MuseumCategory.MINERAL, price = 250, done = true),
            ),
        )
        val minerals = stub.rows(MuseumCategory.MINERAL, all)
        assertEquals(listOf("Emerald"), minerals.map { it.name })

        val farm = farm()
        val emerald = snapshot(farm).allRows(MuseumCategory.MINERAL).single { it.name == "Emerald" }
        museum.toggle(farm, emerald.id)
        assertEquals(setOf(emerald.id), store.completedIds(farm.id, TrackerDomains.MUSEUM).first())
    }

    /** iOS `testSectionsKeepAFixedOrder` (GitHub #66). */
    @Test
    fun sectionsKeepAFixedOrder() = runBlocking {
        assertEquals(
            listOf(MuseumCategory.MINERAL, MuseumCategory.LOST_BOOK, MuseumCategory.ARTIFACT),
            MuseumCategory.entries,
        )
        assertEquals(MuseumCategory.entries, museum.sections(farm(), all).first().map { it.category })
    }

    /** iOS `MuseumDetailLayoutTests.testTheHeaderFramesTheSpriteAndSaysTheKindAndPrice` (the header line). */
    @Test
    fun theHeaderSaysTheKindAndPrice() {
        val amethyst = entry(
            "Amethyst", MuseumCategory.MINERAL, price = 100,
            description = "A purple variant of quartz.", locations = listOf("Amethyst Node", "Gem Node", "Slimes"),
        )
        val detail = MuseumSnapshot(listOf(amethyst)).detail(amethyst.id)!!
        assertEquals("Mineral · 100g", detail.headerLine)
        assertEquals(listOf("Amethyst Node", "Gem Node", "Slimes"), detail.locations)
        assertTrue(detail.showsDescription)
    }

    /** iOS `testALostBookKeepsItsOwnDetail`: no price, no description plank when blank, "—" with no place. */
    @Test
    fun aLostBookKeepsItsOwnDetail() {
        val book = entry("Tips on Farming", MuseumCategory.LOST_BOOK, price = 0)
        val detail = MuseumSnapshot(listOf(book)).detail(book.id)!!
        assertEquals("Lost Book", detail.headerLine)
        assertFalse(detail.showsDescription)
        assertEquals(listOf("—"), detail.locations)
        assertEquals("Lost Book", MuseumSnapshot(listOf(book.copy(price = null))).detail(book.id)!!.headerLine)
    }

    // iOS MuseumDisplayOptionsTests (model cases), over its fixture rows

    /** Aquamarine has no id here: A–Z puts it first and in-game order last. */
    private fun fixture(done: Set<String> = emptySet()): MuseumSnapshot {
        val ids = mapOf("Emerald" to "(O)60", "Ruby" to "(O)64", "Dwarf Gadget" to "(O)96")
        return MuseumSnapshot(
            listOf(
                "Ruby" to MuseumCategory.MINERAL, "Emerald" to MuseumCategory.MINERAL,
                "Aquamarine" to MuseumCategory.MINERAL, "Tips on Farming" to MuseumCategory.LOST_BOOK,
                "A Book" to MuseumCategory.LOST_BOOK, "Dwarf Gadget" to MuseumCategory.ARTIFACT,
            ).map { (name, category) -> entry(name, category, itemId = ids[name], price = 10, done = name in done) },
        )
    }

    private fun names(rows: List<MuseumEntry>) = rows.map { it.name }

    /** iOS `testInGameOrderWithinACategoryPutsAnUnresolvedNameLast`. */
    @Test
    fun inGameOrderWithinACategoryPutsAnUnresolvedNameLast() {
        assertEquals(listOf("Emerald", "Ruby", "Aquamarine"), names(fixture().rows(MuseumCategory.MINERAL, all)))
    }

    /** iOS `testLostBooksHaveNoIDAndSortAToZ`. */
    @Test
    fun lostBooksHaveNoIdAndSortAToZ() {
        assertEquals(listOf("A Book", "Tips on Farming"), names(fixture().rows(MuseumCategory.LOST_BOOK, all)))
    }

    /** iOS `testAToZDiffersFromInGameOrder`. */
    @Test
    fun aToZDiffersFromInGameOrder() {
        val az = ListDisplayOptions(sort = ListSort.ALPHABETICAL)
        assertEquals(listOf("Aquamarine", "Emerald", "Ruby"), names(fixture().rows(MuseumCategory.MINERAL, az)))
    }

    /** iOS `testHideCompletedDropsAnItemAndShowingBringsItBack`. */
    @Test
    fun hideCompletedDropsAnItemAndShowingBringsItBack() {
        val snapshot = fixture(done = setOf("Ruby"))
        assertEquals(listOf("Emerald", "Aquamarine"), names(snapshot.rows(MuseumCategory.MINERAL, hideCompleted)))
        assertEquals(3, snapshot.rows(MuseumCategory.MINERAL, all).size)
    }

    /** iOS `testTheCountsDoNotMoveWhenCompletedRowsAreHidden`. */
    @Test
    fun theCountsDoNotMoveWhenCompletedRowsAreHidden() {
        val snapshot = fixture(done = setOf("Ruby"))
        snapshot.sections(hideCompleted)
        assertEquals(MuseumSummary(1, 3), snapshot.summary(MuseumCategory.MINERAL))
    }

    /** iOS `testHeadersReadAsWordsNotAsTheRawCategory`. */
    @Test
    fun headersReadAsWordsNotAsTheRawCategory() {
        assertEquals(
            listOf("Minerals, 0 of 3", "Lost Books, 0 of 2", "Artifacts, 0 of 1"),
            fixture().sections(all).map { it.plank.accessibilityLabel },
        )
    }

    /** iOS `testAnEmptiedSectionKeepsItsMessageAndItsCountWhileTheOthersKeepTheirRows`. */
    @Test
    fun anEmptiedSectionKeepsItsMessageAndItsCountWhileTheOthersKeepTheirRows() {
        val sections = fixture(done = setOf("Ruby", "Emerald", "Aquamarine")).sections(hideCompleted)
        assertEquals(ListEmptyState.AllDone, sections[0].emptyState)
        assertEquals(emptyList<MuseumEntry>(), sections[0].rows)
        assertEquals(StardewPlankForm.Progress("Minerals", "Diamond", 3, 3), sections[0].plank)
        assertNull(sections[1].emptyState)
        assertEquals(listOf("A Book", "Tips on Farming"), names(sections[1].rows))
    }

    /** iOS `testThePillsAreMissingThenL17sKind`. */
    @Test
    fun thePillsAreMissingThenKind() {
        assertEquals(listOf(ListDisplayOptionsMenu.COMPLETED_SECTION_KEY, "Kind"), MuseumModel.PILL_SECTIONS)
        val layout = MuseumModel.menu(freshStore(), MutableStateFlow(null)).layout(MuseumModel.PILL_SECTIONS)
        assertEquals(listOf("Completed", "Kind"), layout.pills.map { it.title })
    }

    /** iOS `testAKindPillShowsThatKindAloneAndStoresNothing`. */
    @Test
    fun aKindPillShowsThatKindAloneAndStoresNothing() {
        val store = freshStore()
        val kind = MutableStateFlow<MuseumCategory?>(null)
        val menu = MuseumModel.menu(store, kind)
        assertEquals(3, fixture().sections(all, kind.value).size)

        menu.layout(MuseumModel.PILL_SECTIONS).pills[1].choices.single { it.title == "Lost Books" }.select()
        val shown = fixture().sections(menu.options.value, kind.value)
        assertEquals(1, shown.size)
        assertEquals("Lost Books, 0 of 2", shown.single().plank.accessibilityLabel)
        assertEquals(listOf("A Book", "Tips on Farming"), names(shown.single().rows))
        assertNull("no entry, no new extra", preferencesEntry(store))
        assertEquals(ListDisplayOptions(), store.options("museum"))

        menu.layout(MuseumModel.PILL_SECTIONS).pills[1].choices.single { it.title == "All" }.select()
        assertEquals(3, fixture().sections(all, kind.value).size)
    }

    /** iOS `testTheMissingPillWritesWhatTheMenuWrote`. */
    @Test
    fun theMissingPillWritesWhatTheMenuWrote() {
        val store = freshStore()
        MuseumModel.menu(store, MutableStateFlow(null)).layout(MuseumModel.PILL_SECTIONS)
            .pills[0].choices.single { it.shortTitle == "Missing" }.select()
        assertEquals(ListDisplayOptions(sort = ListSort.IN_GAME, showCompleted = false), store.options("museum"))

        val saved = freshStore()
        saved.save(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false), "museum")
        val missing = MuseumModel.menu(saved, MutableStateFlow(null)).layout(MuseumModel.PILL_SECTIONS).pills[0]
        assertEquals("Missing", missing.choices.single { it.isOn }.shortTitle)
    }

    /** iOS `testPlankFractionsAreTheWholeCategorysCount`. */
    @Test
    fun plankFractionsAreTheWholeCategorysCount() {
        val sections = fixture(done = setOf("Ruby", "Tips on Farming")).sections(hideCompleted)
        assertEquals(
            listOf("Minerals, 1 of 3", "Lost Books, 1 of 2", "Artifacts, 0 of 1"),
            sections.map { it.plank.accessibilityLabel },
        )
    }

    /** iOS `testEachPlankAsksTheHostForLegacysIcon`. */
    @Test
    fun eachPlankHasLegacysIcon() {
        assertEquals(listOf("Diamond", "Lost Book", "Artifact"), fixture().sections(all).map { it.plank.icon })
    }

    /** iOS `testEachSectionMarksItsFallbackAndOneChangeCountsOne`. */
    @Test
    fun eachSectionMarksItsFallbackAndOneChangeCountsOne() {
        val menu = MuseumModel.menu(freshStore(), MutableStateFlow(null))
        val defaults = menu.sections.associate { s -> s.title to s.choices.filter { it.isDefault }.map { it.title } }
        assertEquals(listOf("In-game order"), defaults["Sort"])
        assertEquals(listOf("All"), defaults["Kind"])
        assertEquals(0, menu.layout(MuseumModel.PILL_SECTIONS).changedCount)

        menu.layout(MuseumModel.PILL_SECTIONS).sheet.single().choices.single { it.title == "A–Z" }.select()
        assertEquals(1, menu.layout(MuseumModel.PILL_SECTIONS).changedCount)
    }

    /** iOS `testASearchThatMatchesNothingShowsNoMatchesAndItsTapClearsTheQuery` (the model part). */
    @Test
    fun aSearchThatMatchesNothingLeavesNoSectionAndClearingItBringsAllBack() {
        assertEquals(emptyList<MuseumSection>(), fixture().sections(all, search = StardewListSearch("zzzz")))
        assertEquals(3, fixture().sections(all, search = StardewListSearch("")).size)
    }

    /** iOS `testAListComingBackKeepsWhatItsTwinSaved`. */
    @Test
    fun aListComingBackKeepsWhatItsTwinSaved() {
        val store = freshStore()
        val underneath = MuseumModel.menu(store, MutableStateFlow(null))
        MuseumModel.menu(store, MutableStateFlow(null)).layout(MuseumModel.PILL_SECTIONS)
            .pills[0].choices.single { it.shortTitle == "Missing" }.select()

        underneath.reload()
        underneath.layout(MuseumModel.PILL_SECTIONS).sheet.single().choices.single { it.title == "A–Z" }.select()

        assertEquals(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false), store.options("museum"))
    }

    /** A detail read after another screen's toggle sees it: iOS `current(_:)`. */
    @Test
    fun currentReadsTheDonationAsOfNow() = runBlocking {
        val farm = farm()
        val before = snapshot(farm)
        assertFalse(before.current("lostbook:1")!!.isCompleted)
        museum.toggle(farm, "lostbook:1")
        assertTrue(snapshot(farm).current("lostbook:1")!!.isCompleted)
        assertNotNull(snapshot(farm).detail("lostbook:1"))
    }

    private fun preferencesEntry(store: ListDisplayOptionsStore): ListDisplayOptions? =
        store.options("museum", fallback = ListDisplayOptions(extras = mapOf("unsaved" to "yes")))
            .takeUnless { it.extras["unsaved"] == "yes" }

    private fun entry(
        name: String,
        category: MuseumCategory,
        itemId: String? = null,
        price: Int? = null,
        done: Boolean = false,
        description: String = "",
        locations: List<String> = emptyList(),
    ) = MuseumEntry(
        id = "${category.raw}:${name.lowercase().replace(' ', '-')}",
        name = name,
        category = category,
        itemId = itemId,
        description = description,
        locations = locations,
        price = price,
        isCompleted = done,
    )
}
