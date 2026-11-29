package com.pickledgames.stardewvalleyguide.guidedata

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.FileNotFoundException

/**
 * Rows the iOS generator may emit even though the pinned data has none like them, and the
 * envelope guard. Uses in-memory files, not the committed assets.
 */
class GuideDataContractTest {

    private fun dataOf(vararg files: Pair<String, String>): GuideData {
        val byPath = files.toMap()
        return GuideData({ path ->
            (byPath[path] ?: throw FileNotFoundException(path)).byteInputStream()
        })
    }

    private fun envelope(table: String, rows: String, schemaVersion: Int = 1) =
        """{"contentVersion":8,"gameVersion":"1.6.15","generatedBy":"test","schemaVersion":$schemaVersion,"table":"$table","rows":[$rows]}"""

    @Test
    fun bundleSlotWithoutAStandardBundleDecodes() = runBlocking {
        val data = dataOf(
            "BundleSlots.json" to envelope(
                "BundleSlots",
                """{"id":"pantry-7","room":"pantry","inGameOrder":7,"standardBundleId":null,"remixOptionIds":["a","b"]}""",
            ),
        )
        assertNull(data.bundleSlots().rows.single().standardBundleId)
    }

    @Test
    fun festivalBringItemWithoutRuleOrNoteDecodes() = runBlocking {
        val festival = """{"id":"egg-festival","name":"Egg Festival","season":"spring","days":[13],
            "startTime":"9:00 AM","endTime":"2:00 PM","location":"Town","summary":"s","shopsClosed":true,
            "inGameOrder":1,"minigameTips":[],"shopStock":[],
            "bringList":[{"purpose":"gift","itemIds":["(O)24"],"categoryRule":null,"note":null}]}"""
        val data = dataOf("Festivals.json" to envelope("Festivals", festival))
        val item = data.festivals().rows.single().bringList.single()
        assertNull(item.categoryRule)
        assertNull(item.note)
        assertEquals(listOf("(O)24"), item.itemIds)
    }

    @Test
    fun aFileHoldingAnotherTableIsRefused() = runBlocking {
        val data = dataOf("Fish.json" to envelope("Crops", ""))
        try {
            data.fish()
            fail("expected the table-name guard to refuse Fish.json")
        } catch (e: IllegalStateException) {
            assertTrue(e.message, e.message!!.contains("expected 'Fish'"))
        }
    }

    @Test
    fun anUnknownSchemaVersionIsRefused() = runBlocking {
        val data = dataOf("Walnuts.json" to envelope("Walnuts", "", schemaVersion = 2))
        try {
            data.untypedTable("Walnuts.json")
            fail("expected the schemaVersion guard to refuse Walnuts.json")
        } catch (e: IllegalStateException) {
            assertTrue(e.message, e.message!!.contains("schemaVersion 2"))
        }
    }
}
