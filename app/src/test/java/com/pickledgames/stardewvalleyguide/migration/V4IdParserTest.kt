package com.pickledgames.stardewvalleyguide.migration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class V4IdParserTest {

    private val ids = V4IdTestFiles.allIds
    private val parsers = ids.mapValues { V4IdParser(it.value) }
    private val commaIds = ids.mapValues { (_, list) -> list.filter { ',' in it } }

    @Test
    fun theCommaIdsAreTheKnownSeventeen() {
        // 13 gold items (4 Vault, 4 "Remix: g…" Vault, 5 Joja) and 4 lost books (2 names + their pre-3->4 spellings).
        assertEquals(13, commaIds.getValue("communityCenterItems").size)
        assertEquals(
            listOf(
                "The Fisherman, Act I:Lost Books", "The Fisherman, Act II:Lost Books",
                "The Fisherman, Act IILost Books", "The Fisherman, Act ILost Books",
            ),
            commaIds.getValue("museumItems"),
        )
        assertEquals(emptyList<String>(), commaIds.getValue("fishes"))
    }

    @Test
    fun roundTripsEveryIdOfEachColumnJoined() {
        for ((column, list) in ids) {
            val result = parsers.getValue(column).parse(list.joinToString(","))
            assertEquals(column, list.toSet(), result.ids)
            assertEquals(column, emptyList<String>(), result.unmapped)
        }
    }

    @Test
    fun roundTripsEachCommaIdAlone() {
        for ((column, list) in commaIds) {
            for (id in list) {
                assertEquals(id, V4IdParser.Result(setOf(id), emptyList()), parsers.getValue(column).parse(id))
            }
        }
    }

    @Test
    fun recoversEveryCommaIdFromFragmentedShuffledStrings() {
        for ((column, list) in ids) {
            val parser = parsers.getValue(column)
            for (seed in 1..50) {
                val random = Random(seed)
                // A v4 reload: pieces split apart, shared pieces kept once; then shuffled as any set order may be.
                val pieces = list.joinToString(",").split(",").toMutableSet().shuffled(random)
                val result = parser.parse(pieces.joinToString(","))
                assertEquals("$column seed $seed", list.toSet(), result.ids)
                assertEquals("$column seed $seed", emptyList<String>(), result.unmapped)
            }
        }
    }

    @Test
    fun recoversOnlyTheCommaIdsWhosePiecesArePresent() {
        val parser = parsers.getValue("communityCenterItems")
        // Real v4 shape: a new farm's "" stays first; two Vault ids share "10" and "000 Bundle".
        var stored = ""
        for (id in listOf("10,000g10,000 Bundle", "ParsnipSpring Crops Bundle", "25,000g25,000 Bundle")) {
            stored = V4IdTestFiles.reload("$stored,$id")
        }
        // The second "000 Bundle" is gone: 25,000g25,000 Bundle is now stored as "25,000g25".
        assertEquals(",10,000g10,000 Bundle,ParsnipSpring Crops Bundle,25,000g25", stored)
        val shuffled = stored.split(",").reversed().joinToString(",")
        assertEquals(
            V4IdParser.Result(setOf("10,000g10,000 Bundle", "ParsnipSpring Crops Bundle", "25,000g25,000 Bundle"), emptyList()),
            parser.parse(shuffled),
        )
        // Only the shared pieces of the fisherman books: neither book is recoverable, so both pieces come back.
        val museum = parsers.getValue("museumItems").parse("The Fisherman,QuartzMinerals")
        assertEquals(setOf("QuartzMinerals"), museum.ids)
        assertEquals(listOf("The Fisherman"), museum.unmapped)
    }

    @Test
    fun returnsUnknownPiecesAsUnmapped() {
        for ((column, list) in ids) {
            val pieces = list.joinToString(",").split(",").toMutableSet().shuffled(Random(7)).toMutableList()
            pieces.add(3, "Not An Id")
            pieces.add("Also Unknown")
            pieces.add("Not An Id")
            val result = parsers.getValue(column).parse(pieces.joinToString(","))
            assertEquals(column, list.toSet(), result.ids)
            assertEquals(column, listOf("Not An Id", "Also Unknown"), result.unmapped)
        }
    }

    @Test
    fun emptyOrBlankColumnHoldsNothing() {
        val parser = parsers.getValue("fishes")
        for (stored in listOf("", " ", ",", ",,")) {
            assertEquals("'$stored'", V4IdParser.Result(emptySet(), emptyList()), parser.parse(stored))
        }
        assertEquals(V4IdParser.Result(setOf("Pufferfish"), emptyList()), parser.parse(",Pufferfish"))
    }

    @Test
    fun keepsIdsWithSpacesAndNewlinesExact() {
        val museum = parsers.getValue("museumItems")
        val old = listOf(" ???Lost Books", "Goblins\n        by M. JasperLost Books", "On Foraging Lost Books")
        for (id in old) assertTrue(id, id in ids.getValue("museumItems"))
        assertEquals(old.toSet(), museum.parse(old.joinToString(",")).ids)
    }
}
