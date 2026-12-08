package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ASV-465: [AnimalsBook] over the bundled tables: iOS `AnimalsBook` (`AnimalsText.swift:68-129` at `034ccf35`), the
 * grouping and sorts `AnimalRosterTests.testRowsGroupByBuildingWithPetsLastAndSortInGameOrAZ` relies on, and the gone
 * type of `testAnEntryWhoseTypeIsGoneIsNotDrawnAndItsRecordStays`.
 */
class AnimalsBookTest {

    private val book = runBlocking { withTimeout(10_000) { AnimalsBook.load(GuideDataTestFiles.guideData()) } }
    private var added = 0

    private fun entry(typeId: String, name: String? = null, count: Int = 1, kind: RosterEntry.Kind = RosterEntry.Kind.ANIMAL) =
        RosterEntry("E${added++}", kind, typeId, name, count)

    @Test
    fun sectionsFollowTheBuildingsWithPetsLastAndSortInGameOrAZ() {
        val entries = listOf(
            entry("pig"), entry("cat", kind = RosterEntry.Kind.PET), entry("white-cow", name = "Zelda"),
            entry("white-cow", name = "Annie"), entry("duck"), entry("white-chicken", name = "Moe"),
        )
        val inGame = book.resolved(entries, alphabetical = false)
        assertEquals(
            listOf("Coop", "Big Coop", "Barn", "Barn", "Deluxe Barn", "Pets"),
            inGame.map { it.sectionTitle },
        )
        assertEquals("in-game: order added", listOf("Moe", "Duck", "Zelda", "Annie", "Pig", "Cat"), inGame.map { it.displayName })
        val az = book.resolved(entries, alphabetical = true)
        assertEquals(listOf("Moe", "Duck", "Annie", "Zelda", "Pig", "Cat"), az.map { it.displayName })
        assertEquals(AnimalsBook.PETS_SECTION_ID, az.last().sectionId)
        assertEquals("deluxeBarn", az.first { it.displayName == "Pig" }.sectionId)
    }

    @Test
    fun theDisplayNameIsTheNameOrTheTypeWithTheCount() {
        val (named, group, one, pets) = book.resolved(
            listOf(
                entry("white-chicken", name = "Clucky"), entry("white-chicken", count = 3), entry("white-chicken"),
                entry("dog", count = 2, kind = RosterEntry.Kind.PET),
            ),
            alphabetical = false,
        )
        assertEquals("Clucky", named.displayName)
        assertEquals("White Chicken", named.typeName)
        assertEquals("White Chicken ×3", group.displayName)
        assertEquals("White Chicken", one.displayName)
        assertEquals("Dog ×2", pets.displayName)
        assertEquals("Dog", pets.typeName)
        assertNull(pets.animal)
    }

    @Test
    fun anEntryWhoseTypeIsGoneIsNotDrawn() {
        val resolved = book.resolved(
            listOf(entry("no-such-animal"), entry("goat"), entry("no-such-pet", kind = RosterEntry.Kind.PET)),
            alphabetical = false,
        )
        assertEquals(listOf("Goat"), resolved.map { it.displayName })
        assertEquals("the order added counts every entry", 1, resolved.single().addedOrder)
        assertNull(book.typeName(entry("no-such-animal")))
    }

    @Test
    fun namesFallBackToTheRawId() {
        assertEquals("Egg", book.itemName("(O)176"))
        assertEquals("(O)nope", book.itemName("(O)nope"))
        assertEquals("Coop", book.buildingName("coop"))
        assertEquals("nowhere", book.buildingName("nowhere"))
    }
}
