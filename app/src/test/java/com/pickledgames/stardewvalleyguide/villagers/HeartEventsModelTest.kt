package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.EventChoice
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.HeartEvent
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [HeartEventsModel] (ASV-162): the model halves of iOS `HeartEventGatingTests`, `EventsFeatureTests` and
 * `EventsDisplayOptionsTests` at `034ccf35` (`Packages/EventsFeature/Tests/EventsFeatureTests/`), case by case. Each
 * test names the iOS case it ports. The bundled cases read `Villagers.json` through `FileGuideDataSource`.
 *
 * Ported here (model half):
 * - `HeartEventGatingTests`: `testTheBundledEventsAreTheOnesTheseTestsName`,
 *   `testAbigailsFourteenHeartEventIsHiddenWithNoSpouseAndShownWhenSheIsSpouse`,
 *   `testATickedFourteenHeartEventStaysWithNoSpouse`, `testShowAllDoesNotOpenTheSpouseGate`,
 *   `testKrobusAsRoommateShowsHisFourteenHeartEvent`, `testAFourteenHeartEventIsTickableOnlyForThePartnerUnlessTicked`,
 *   `testWithHeartsFourRelevantNowKeepsTwoAndFourAndDropsSix`, `testAFreshFarmKeepsEveryNonSpouseEvent`,
 *   `testATickedEventAboveTheHeartsStays`, `testLeoIsHiddenWhileTheIslandIsLocked`,
 *   `testLeoIsTickableOnlyWithTheIslandUnlessTicked`; and the model halves of
 *   `testTheDetailForAFourteenHeartEventSaysItNeedsTheSpouse` (the lock reason), `testALockedLeoRowHasNoBoxAndItsDetailSaysWhy`
 *   (the lock reason) and `testTheOneVillagerListSaysItsHearts` (the hearts line).
 * - `EventsFeatureTests`: `testTranslatorCarriesCompletion`, `testToggleShowsInTheList`,
 *   `testReloadPicksUpAChangeMadeElsewhere`; model halves of `testAVillagerNameKeepsTheListToThatVillager` and
 *   `testAVillagerWithNoEventsGetsAnEmptyListThatSaysSo`.
 * - `EventsDisplayOptionsTests`: `testHeartsOrderRunsAcrossVillagers`, `testAToZIsByVillagerThenHearts`,
 *   `testMissingDropsASeenEventAndAllBringsItBack`; model half of `testAnEmptiedListSaysAllDoneAndItsRowShowsCompleted`
 *   (the empty-state choice).
 *
 * Not ported here: they drive a screen or the saved list choices, and ASV-173 ports them:
 * - `HeartEventGatingTests`: `testTheDetailForAFourteenHeartEventSaysItNeedsTheSpouse` (the button),
 *   `testALegacyKeyedEventToggledThroughTheListIsReportedDone`, `testRelevantNowIsTheEventsExtraOffWhenOffAbsentWhenOn`,
 *   `testALockedLeoRowHasNoBoxAndItsDetailSaysWhy` (the row and button), `testTheOneVillagerListSaysItsHearts` (the
 *   header).
 * - `EventsFeatureTests`: `testAVillagerNameKeepsTheListToThatVillager` (title, sections),
 *   `testAVillagerWithNoEventsGetsAnEmptyListThatSaysSo` (the label), `testTheDetailToggleReadsTheStoreEachTimeTheScreenAppears`,
 *   `testListShowsAChangedStoreOnItsNextAppearance`, `testTheDetailOpensOnThePortraitAndTheBirthday`,
 *   `testTheDetailIsTriggerDescriptionAndTheChoicesTable`, `testAnEventWithNoChoicesHasNoChoicesTable`.
 * - `EventsDisplayOptionsTests`: `testTheInlinePillsAreMissingAllAndTheSortIsInTheSheet`,
 *   `testAPillChoicePersistsAsTheSameOptions`, `testAnUnsavedListIsAToZAndASavedHeartsChoiceStays`,
 *   `testAChoiceSavedBeforeThePillsShowsAsThem`, `testTheWholeListAndAVillagersListShareAChoiceWithoutLosingOne`,
 *   `testNoPlankHeadsTheList`, `testARowIsTheHeartsRowWithTheVillagersFace`, `testTheBoxMarksTheEventSeenAndDoesNotOpenIt`,
 *   `testTheRowOpensTheEvent`, `testASearchMatchesTheVillagersName`, `testTheHeaderSaysSearchByVillagerOnBothLists`,
 *   `testTheSortMarksAToZAndHeartsCountsOne`, `testNoMatchesTapClearsTheQuery`, `testATapOnSortAndFilterOpensTheSheet`,
 *   `testAnEmptiedListSaysAllDoneAndItsRowShowsCompleted` (the row), `testTappingTheFirstRowTwiceActsOnTwoDifferentEvents`,
 *   `testAtTheLargestSizeEveryVillagerNameWrapsWholeInBothFonts`.
 *
 * Not applicable on Android: `EventsFeatureTests.testReadingTheListDoesNotHitTheStore` and
 * `EventsDisplayOptionsTests.testSettingTheSameSortDoesNotRereadTheStore` guard iOS's per-read store hits (SVG-101); here
 * the store is observed once as a Flow and every [HeartEventsState] is a snapshot, so no read reaches the store.
 */
class HeartEventsModelTest {

    private val bundled: List<VillagerRow> = runBlocking { GuideDataTestFiles.guideData().villagers().rows }

    private val seen = MutableStateFlow<Set<Int>>(emptySet())
    private val spouse = MutableStateFlow<String?>(null)
    private val hearts = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val island = MutableStateFlow(false)

    private fun model(rows: List<VillagerRow> = bundled, villager: String? = null) = HeartEventsModel(
            flowOf(rows), seen, spouse, hearts, island,
            { id, isSeen -> seen.value = if (isSeen) seen.value + id else seen.value - id },
            villager
    )

    private fun state(model: HeartEventsModel) = runBlocking { model.state.first() }

    private fun ids(model: HeartEventsModel, villager: String): List<Int> =
            state(model).events.filter { it.villagerName == villager }.map { it.id }.sorted()

    private fun event(model: HeartEventsModel, id: Int): HeartEventRow =
            state(model).villagers.flatMap { it.events }.first { it.id == id }

    // Event facts (ticket AC: counts from the bundled Villagers.json)

    @Test
    fun eventAndSpouseOnlyCountsPerVillagerMatchVillagersJson() {
        val byName = bundled.associateBy { it.name }
        // Values read from app/src/main/assets/guidedata/Villagers.json (iOS 034ccf35).
        val expected = mapOf("Abigail" to (7 to 1), "Krobus" to (1 to 1), "Leo" to (4 to 0), "Shane" to (10 to 1))
        for ((name, counts) in expected) {
            val events = byName.getValue(name).events
            assertEquals("$name events", counts.first, events.size)
            assertEquals("$name spouseOnly events", counts.second, events.count { it.spouseOnly })
        }
    }

    // HeartEventGatingTests

    /** iOS `testTheBundledEventsAreTheOnesTheseTestsName`. */
    @Test
    fun theBundledEventsAreTheOnesTheseTestsName() {
        val byName = bundled.associateBy { it.name }
        assertEquals(listOf(154), byName.getValue("Abigail").events.filter { it.spouseOnly }.map { it.id })
        assertEquals(listOf(160), byName.getValue("Krobus").events.map { it.id })
        assertEquals(listOf(167, 168, 169, 170), byName.getValue("Leo").events.map { it.id })
        assertEquals(listOf(2, 4, 6, 9), byName.getValue("Leo").events.map { it.hearts })
    }

    /** iOS `testAbigailsFourteenHeartEventIsHiddenWithNoSpouseAndShownWhenSheIsSpouse`. */
    @Test
    fun abigailsFourteenHeartEventIsHiddenWithNoSpouseAndShownWhenSheIsSpouse() {
        val model = model()
        assertFalse("shown with no spouse", ids(model, "Abigail").contains(154))
        spouse.value = "Haley"
        assertFalse("shown for another villager's spouse", ids(model, "Abigail").contains(154))
        spouse.value = "Abigail"
        assertEquals(listOf(133, 134, 135, 136, 137, 138, 154), ids(model, "Abigail"))
    }

    /** iOS `testATickedFourteenHeartEventStaysWithNoSpouse`. */
    @Test
    fun aTickedFourteenHeartEventStaysWithNoSpouse() {
        seen.value = setOf(154)
        assertTrue(ids(model(), "Abigail").contains(154))
    }

    /** iOS `testShowAllDoesNotOpenTheSpouseGate`. */
    @Test
    fun showAllDoesNotOpenTheSpouseGate() {
        val model = model()
        model.relevantNow.value = false
        assertFalse(ids(model, "Abigail").contains(154))
        assertFalse(ids(model, "Krobus").contains(160))
    }

    /** iOS `testKrobusAsRoommateShowsHisFourteenHeartEvent`. */
    @Test
    fun krobusAsRoommateShowsHisFourteenHeartEvent() {
        val model = model()
        assertEquals(emptyList<Int>(), ids(model, "Krobus"))
        spouse.value = "Krobus"
        assertEquals(listOf(160), ids(model, "Krobus"))
    }

    /**
     * iOS `testAFourteenHeartEventIsTickableOnlyForThePartnerUnlessTicked`, with the model half of
     * `testTheDetailForAFourteenHeartEventSaysItNeedsTheSpouse` (the lock reason the page shows). A seen event can
     * always be unticked.
     */
    @Test
    fun aFourteenHeartEventIsTickableOnlyForThePartnerUnlessTicked() = runBlocking {
        val model = model()
        val abigail154 = event(model, 154)
        assertEquals(HeartEventsModel.PARTNER_LOCK, state(model).lockReason(abigail154))
        assertEquals("Needs spouse or roommate", HeartEventsModel.PARTNER_LOCK)
        assertFalse(model.toggle(abigail154))
        assertEquals("an event this farm cannot see was ticked", emptySet<Int>(), seen.value)

        spouse.value = "Haley"
        assertEquals("another's spouse", HeartEventsModel.PARTNER_LOCK, state(model).let { it.lockReason(it.current(abigail154)) })

        spouse.value = "Abigail"
        assertNull(state(model).let { it.lockReason(it.current(abigail154)) })
        assertTrue(model.toggle(abigail154))
        assertEquals(setOf(154), seen.value)

        spouse.value = null
        assertNull("a tick could not be undone", state(model).let { it.lockReason(it.current(abigail154)) })
        assertTrue(model.toggle(abigail154))
        assertEquals(emptySet<Int>(), seen.value)
    }

    /** iOS `testWithHeartsFourRelevantNowKeepsTwoAndFourAndDropsSix`: hearts 4 hides 6-heart events under Relevant now. */
    @Test
    fun withHeartsFourRelevantNowKeepsTwoAndFourAndDropsSix() {
        hearts.value = mapOf("Abigail" to 4)
        val model = model()
        assertEquals("not done, at or under 4 hearts", listOf(133, 134), ids(model, "Abigail"))
        assertFalse("6 hearts", state(model).isRelevantNow(event(model, 135)))
        model.relevantNow.value = false
        assertEquals("Show all brings them back", listOf(133, 134, 135, 136, 137, 138), ids(model, "Abigail"))
    }

    /** iOS `testAFreshFarmKeepsEveryNonSpouseEvent`. */
    @Test
    fun aFreshFarmKeepsEveryNonSpouseEvent() {
        island.value = true
        val everyNonSpouse = bundled.flatMap { it.events }.filter { !it.spouseOnly }.map { it.id }.sorted()
        assertEquals(everyNonSpouse, state(model()).events.map { it.id }.sorted())
        assertEquals(159, everyNonSpouse.size)
    }

    /** iOS `testATickedEventAboveTheHeartsStays`: a seen event always stays. */
    @Test
    fun aTickedEventAboveTheHeartsStays() {
        hearts.value = mapOf("Abigail" to 2)
        seen.value = setOf(136)
        assertEquals(listOf(133, 136), ids(model(), "Abigail"))
    }

    /** iOS `testLeoIsHiddenWhileTheIslandIsLocked`. */
    @Test
    fun leoIsHiddenWhileTheIslandIsLocked() {
        val model = model()
        assertEquals(emptyList<Int>(), ids(model, "Leo"))
        island.value = true
        assertEquals(listOf(167, 168, 169, 170), ids(model, "Leo"))
    }

    /**
     * iOS `testLeoIsTickableOnlyWithTheIslandUnlessTicked`, with the model half of
     * `testALockedLeoRowHasNoBoxAndItsDetailSaysWhy` (the lock reason).
     */
    @Test
    fun leoIsTickableOnlyWithTheIslandUnlessTicked() = runBlocking {
        seen.value = setOf(168)
        val model = model()
        assertEquals("Relevant now keeps the tick only", listOf(168), ids(model, "Leo"))
        model.relevantNow.value = false
        val leo = state(model).events.filter { it.villagerName == "Leo" }
        assertEquals(listOf(false, true, false, false), leo.map { state(model).canTick(it) })
        assertEquals(HeartEventsModel.ISLAND_LOCK, state(model).lockReason(leo.first { it.id == 167 }))
        assertEquals("Needs Ginger Island", HeartEventsModel.ISLAND_LOCK)
        assertFalse(model.toggle(leo.first { it.id == 167 }))
        assertEquals("a locked row was ticked", setOf(168), seen.value)
        assertTrue(model.toggle(leo.first { it.id == 168 }))
        assertEquals("a tick could not be undone", emptySet<Int>(), seen.value)
    }

    /** Model half of iOS `testTheOneVillagerListSaysItsHearts`. */
    @Test
    fun theOneVillagerListSaysItsHearts() {
        assertEquals("Hearts: not set", state(model(villager = "Abigail")).heartsLine)
        spouse.value = "Abigail"
        hearts.value = mapOf("Abigail" to 12)
        assertEquals("Hearts: 12 of 14", state(model(villager = "Abigail")).heartsLine)
        spouse.value = null
        hearts.value = mapOf("Abigail" to 4)
        assertEquals("Hearts: 4 of 10", state(model(villager = "Abigail")).heartsLine)
        assertNull(state(model()).heartsLine)
    }

    // EventsFeatureTests (StubLoader: Alex, events 1 at 2 hearts and 2 at 5; 1 seen)

    private val alex = VillagerRow(
            "Alex", "Alex", Birthday("summer", 13), true, true,
            listOf(heartEvent(1, 2, "Near beach"), heartEvent(2, 5, "Square"))
    )

    /** iOS `testTranslatorCarriesCompletion`. */
    @Test
    fun translatorCarriesCompletion() {
        seen.value = setOf(1)
        val v = state(model(listOf(alex))).villagers[0]
        assertEquals(2, v.events.size)
        assertTrue(v.events[0].isSeen)
        assertFalse(v.events[1].isSeen)
        assertEquals(1, v.completedCount)
        assertEquals(2, v.totalCount)
        assertEquals(Birthday("summer", 13), v.events[0].villagerBirthday)
    }

    /** iOS `testToggleShowsInTheList`. */
    @Test
    fun toggleShowsInTheList() = runBlocking {
        seen.value = setOf(1)
        val model = model(listOf(alex))
        assertTrue(model.toggle(state(model).villagers[0].events[1]))
        assertEquals(2, state(model).villagers[0].completedCount)
    }

    /** iOS `testReloadPicksUpAChangeMadeElsewhere`: a change in the store reaches the next state without a reload. */
    @Test
    fun aChangeMadeElsewhereReachesTheNextState() {
        seen.value = setOf(1)
        val model = model(listOf(alex))
        assertEquals(1, state(model).villagers[0].completedCount)
        seen.value = setOf(1, 2)
        assertEquals(2, state(model).villagers[0].completedCount)
    }

    /** Model half of iOS `testAVillagerNameKeepsTheListToThatVillager`. */
    @Test
    fun aVillagerNameKeepsTheListToThatVillager() {
        val state = state(model(listOf(alex, sam), villager = "Alex"))
        assertEquals(listOf("Alex"), state.villagers.map { it.name })
        assertEquals(2, state.visible.size)
    }

    /** Model half of iOS `testAVillagerWithNoEventsGetsAnEmptyListThatSaysSo`: no villager, no rows, not everyone's. */
    @Test
    fun aVillagerWithNoEventsGetsAnEmptyList() {
        val state = state(model(listOf(alex), villager = "Leo"))
        assertEquals(emptyList<EventVillager>(), state.villagers)
        assertEquals(emptyList<HeartEventRow>(), state.visible)
    }

    // EventsDisplayOptionsTests (SortLoader: Sam 10@10, 30@2, 20@2; Abigail 40@4)

    private val sam = VillagerRow(
            "Sam", "Sam", Birthday("summer", 17), true, true,
            listOf(heartEvent(10, 10, "Enter the Saloon"), heartEvent(30, 2, "Visit the Beach"), heartEvent(20, 2, "Cross the Town"))
    )
    private val abigail = VillagerRow(
            "Abigail", "Abigail", Birthday("fall", 13), true, true,
            listOf(heartEvent(40, 4, "Visit the Mountain", listOf(
                    EventChoice("Yes, and it's exciting!", 10), EventChoice("Yes, but it's dangerous.", -100)
            )))
    )
    private val sortRows = listOf(sam, abigail)

    /** iOS `testHeartsOrderRunsAcrossVillagers`. */
    @Test
    fun heartsOrderRunsAcrossVillagers() {
        val model = model(sortRows)
        model.sort.value = ListSort.IN_GAME
        val events = state(model).events
        assertEquals(listOf(20, 30, 40, 10), events.map { it.id })
        assertEquals(listOf("Sam", "Sam", "Abigail", "Sam"), events.map { it.villagerName })
    }

    /** iOS `testAToZIsByVillagerThenHearts`; A–Z is also the default. */
    @Test
    fun aToZIsByVillagerThenHearts() {
        val model = model(sortRows)
        assertEquals("A–Z by default, as iOS events", ListSort.ALPHABETICAL, state(model).sort)
        assertEquals(listOf(40, 20, 30, 10), state(model).events.map { it.id })
        model.sort.value = ListSort.IN_GAME
        model.sort.value = ListSort.ALPHABETICAL
        assertEquals(listOf(40, 20, 30, 10), state(model).events.map { it.id })
    }

    /** iOS `testMissingDropsASeenEventAndAllBringsItBack`. */
    @Test
    fun missingDropsASeenEventAndAllBringsItBack() {
        seen.value = setOf(20)
        val model = model(sortRows)
        model.showOnlyIncomplete.value = true
        assertEquals(listOf(40, 30, 10), state(model).visible.map { it.id })
        model.showOnlyIncomplete.value = false
        assertEquals(listOf(40, 20, 30, 10), state(model).visible.map { it.id })
    }

    /** Model half of iOS `testAnEmptiedListSaysAllDoneAndItsRowShowsCompleted`: every event seen under Missing. */
    @Test
    fun anEmptiedListSaysAllDone() {
        seen.value = setOf(10, 20, 30, 40)
        val model = model(sortRows)
        model.showOnlyIncomplete.value = true
        val state = state(model)
        assertEquals(emptyList<HeartEventRow>(), state.visible)
        assertEquals(ListEmptyState.AllDone, state.emptyState(matching = state.events))
    }

    /** iOS `emptyState(matching:)`: Relevant now hiding rows is a filter; nothing hidden leaves it to the search. */
    @Test
    fun emptyStateIsNoMatchesOnlyWhenRelevantNowHidesSomething() {
        val model = model(sortRows)
        assertNull("nothing hidden: the search's to say", state(model).emptyState(matching = emptyList()))
        hearts.value = mapOf("Sam" to 2)
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState(matching = emptyList()))
        model.relevantNow.value = false
        assertNull(state(model).emptyState(matching = emptyList()))
    }

    private fun heartEvent(id: Int, hearts: Int, trigger: String, choices: List<EventChoice> = emptyList()) =
            HeartEvent(id, hearts, trigger, "Details of $id", choices, spouseOnly = false)
}
