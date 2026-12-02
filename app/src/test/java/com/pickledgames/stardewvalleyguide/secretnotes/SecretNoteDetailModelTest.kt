package com.pickledgames.stardewvalleyguide.secretnotes

import android.app.Application
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesTestBed.Companion.awaitState
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-254 page criteria over the committed `SecretNotes.json`, and every case of iOS
 * `SecretNoteDetailViewModelTests.swift` (`034ccf35`), named after its iOS test. The solution, rewards and villagers are
 * held back until "Reveal solution" (this model only), "Show solutions" or the note being solved; the boxes are the only
 * writes. iOS counts check-offs through a hook; here the stored tracker rows are read.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SecretNoteDetailModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val bed = SecretNotesTestBed(room)

    private val solution3 = "Solution 3: dig by the fence."
    private val solution15 = "Solution 15: dig by the fence."

    // Ticket criteria

    @Test
    fun note1sSolutionIsHiddenUntilRevealAndHiddenAgainOnANewModel() {
        val source = bed.source(bed.bundledNotes)
        val note1 = bed.bundledNotes.single { it.id == "note-1" }
        val model = bed.detail("note-1", source)
        assertEquals("Secret Note #1", model.title)
        assertEquals(note1.hint, model.hint)
        val hidden = model.awaitState()
        assertNull(hidden.visibleSolution)
        assertNull(hidden.villagersText)
        model.reveal()
        val shown = model.awaitState { it.visibleSolution != null }
        assertEquals(note1.solution, shown.visibleSolution)
        assertEquals("Abigail", shown.villagersText)
        assertNull("a new model shows the solution", bed.detail("note-1", source).awaitState().visibleSolution)
    }

    @Test
    fun solvingShowsTheSolutionAndUnfindingKeepsTheSolvedRowButReadsUnsolved() = runBlocking {
        val source = bed.source(bed.bundledNotes)
        val model = bed.detail("note-1", source)
        model.toggleFound()
        model.toggleSolved()
        val solved = model.awaitState { it.isSolved }
        assertEquals(bed.bundledNotes.single { it.id == "note-1" }.solution, solved.visibleSolution)
        assertEquals(bed.bundledNotes.single { it.id == "note-1" }.solution, bed.detail("note-1", source).awaitState { it.isSolved }.visibleSolution)
        model.toggleFound()
        val unfound = model.awaitState { !it.isFound }
        assertFalse("an unfound note reads solved", unfound.isSolved)
        assertFalse(unfound.canMarkSolved)
        assertNull(bed.detail("note-1", source).awaitState().visibleSolution)
        assertTrue("un-finding cleared the solved flag", bed.isCompleted(SecretNotesDomains.SECRET_NOTE_SOLVED, "note-1"))
        // The store drops a row with no slot left: only the solved flag stays.
        assertEquals(listOf("secretNoteSolved/note-1"), bed.storedRows())
        // Found again: solved again, from the kept flag.
        model.toggleFound()
        assertTrue(model.awaitState { it.isFound }.isSolved)
    }

    // iOS SecretNoteDetailViewModelTests

    @Test
    fun testTheSolutionIsHiddenUntilRevealAndHiddenAgainOnTheNextVisit() = runBlocking {
        val source = bed.source()
        val model = bed.detail("note-3", source)
        assertEquals("Secret Note #3", model.title)
        assertEquals("Hint for note 3.", model.hint)
        val first = model.awaitState()
        assertNull("the solution shows before reveal", first.visibleSolution)
        assertNull("the villagers (part of the answer) show before reveal", first.villagersText)
        val pearl = bed.detail("note-15", source)
        assertEquals("the rewards (part of the answer) show before reveal", emptyList<SecretNoteRewardRow>(), pearl.awaitState().rewards)
        pearl.reveal()
        assertEquals(listOf("Pearl"), pearl.awaitState { it.rewards.isNotEmpty() }.rewards.map { it.name })
        model.reload()
        assertNull("a reload revealed the solution", model.awaitState().visibleSolution)
        model.reveal()
        val revealed = model.awaitState { it.visibleSolution != null }
        assertEquals(solution3, revealed.visibleSolution)
        assertEquals("Haley and Emily", revealed.villagersText)
        model.reload()
        assertEquals("the reveal did not last the visit", solution3, model.awaitState().visibleSolution)
        assertNull("the next visit still shows the solution", bed.detail("note-3", source).awaitState().visibleSolution)
        assertNull("the next visit still shows the villagers", bed.detail("note-3", source).awaitState().villagersText)
        model.toggleFound()
        model.awaitState { it.isFound }
        assertNull("finding a note revealed its solution", bed.detail("note-3", source).awaitState { it.isFound }.visibleSolution)
    }

    @Test
    fun testShowSolutionsShowsItWithoutReveal() {
        val source = bed.source()
        bed.setShowAll(true)
        assertEquals(solution3, bed.detail("note-3", source).awaitState().visibleSolution)
        assertEquals("Show solutions hides the villagers", "Haley and Emily", bed.detail("note-3", source).awaitState().villagersText)
        assertEquals("Show solutions hides the rewards", listOf("Pearl"), bed.detail("note-15", source).awaitState().rewards.map { it.name })
        assertEquals(solution15, bed.detail("note-15", source).awaitState().visibleSolution)
        val model = bed.detail("note-16", source)
        model.awaitState { it.visibleSolution != null }
        bed.setShowAll(false)
        model.reload()
        val off = model.awaitState { it.visibleSolution == null }
        assertNull("switching Show solutions off left the solution shown", off.visibleSolution)
        assertEquals("switching Show solutions off left the rewards shown", emptyList<SecretNoteRewardRow>(), off.rewards)
    }

    @Test
    fun testASolvedNoteShowsItsSolutionAndSolvedWaitsForFound() = runBlocking {
        val source = bed.source()
        val model = bed.detail("note-15", source)
        assertFalse("Solved offered on an unfound note", model.awaitState().canMarkSolved)
        model.toggleSolved()
        assertFalse("an unfound note was solved", bed.isCompleted(SecretNotesDomains.SECRET_NOTE_SOLVED, "note-15"))
        model.toggleFound()
        val found = model.awaitState { it.isFound }
        assertTrue(found.canMarkSolved)
        assertNull(found.visibleSolution)
        model.toggleSolved()
        assertTrue(model.awaitState { it.isSolved }.isSolved)
        assertEquals("a solved note hides it", solution15, bed.detail("note-15", source).awaitState { it.isSolved }.visibleSolution)
        assertEquals("a solved note hides its rewards", listOf("Pearl"), bed.detail("note-15", source).awaitState { it.isSolved }.rewards.map { it.name })
        model.toggleFound()
        val unfound = model.awaitState { !it.isFound }
        assertFalse("an unfound note reads solved", unfound.isSolved)
        assertFalse(unfound.canMarkSolved)
        assertNull(bed.detail("note-15", source).awaitState().visibleSolution)
    }

    @Test
    fun testRevealAndTheSpoilerSwitchFireNoCheckOff() = runBlocking {
        val source = bed.source()
        val model = bed.detail("note-3", source)
        model.reveal()
        val list = bed.list(source)
        list.setShowsAllSolutions(true)
        model.reload()
        list.setShowsAllSolutions(false)
        bed.detail("note-16", source).reveal()
        list.search.value = "note"
        list.awaitState { it.search == "note" }
        assertEquals("a reveal or the switch wrote the tracker store", emptyList<String>(), bed.storedRows())
        assertFalse("reveal marked the note solved", bed.isCompleted(SecretNotesDomains.SECRET_NOTE_SOLVED, "note-3"))
        model.toggleFound()
        model.toggleSolved()
        assertEquals(listOf("secretNote/note-3", "secretNoteSolved/note-3"), bed.storedRows())
    }

    @Test
    fun testARewardOpensItsItemAndTheVillagersReadAsNames() {
        val source = bed.source()
        val pearl = bed.detail("note-15", source)
        pearl.reveal()
        val pearlState = pearl.awaitState { it.visibleSolution != null }
        assertEquals(listOf("Pearl"), pearlState.rewards.map { it.name })
        val opened = mutableListOf<String>()
        pearl.openItem = { opened += it }
        pearl.open(pearlState.rewards.first())
        assertEquals(listOf(SecretNotesFixtures.PEARL), opened)
        assertNull(pearlState.villagersText)
        val two = bed.detail("note-16", source)
        two.reveal()
        assertEquals(listOf("Treasure Chest", "Strange Doll (green)"), two.awaitState { it.visibleSolution != null }.rewards.map { it.name })
        val three = bed.detail("note-3", source)
        three.reveal()
        val threeState = three.awaitState { it.visibleSolution != null }
        assertEquals("Haley and Emily", threeState.villagersText)
        assertEquals(emptyList<SecretNoteRewardRow>(), threeState.rewards)
        assertNull(SecretNoteDetailModel.of("note-99", source, bed.displayOptions, bed.scope))
    }

    /** iOS `SecretNotesText.list`: the ticket's three shapes. */
    @Test
    fun villagerNamesJoinWithCommasAndAnd() {
        assertEquals("", SecretNoteDetailModel.villagerList(emptyList()))
        assertEquals("Abigail", SecretNoteDetailModel.villagerList(listOf("Abigail")))
        assertEquals("Haley and Emily", SecretNoteDetailModel.villagerList(listOf("Haley", "Emily")))
        assertEquals("Sam, Sebastian and Penny", SecretNoteDetailModel.villagerList(listOf("Sam", "Sebastian", "Penny")))
    }
}
