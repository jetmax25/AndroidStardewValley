package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Reading what the pickers hand over, over in-memory items: iOS `SaveImportReaderTests` at `034ccf35`
 * (`Packages/SaveImportFeature/Tests/SaveImportFeatureTests/SaveImportReaderTests.swift`), by name. iOS copies each
 * picked URL inside its security scope; Android streams the documents, so there is no copy and no scope:
 * `testAFolderIsReadFromACopyAndEveryScopeIsClosed` and `testAThrowStillStopsEveryStartedScope` become
 * [everyOpenedStreamIsClosed] and [aThrowStillClosesEveryOpenedStream]. Each case reads the items rule's
 * [SaveSnapshot] (ASV-488), as iOS's `read` returns it; [theItemsRuleReturnsTheSnapshot] pins it on `pc16`.
 */
class SaveImportReaderTest {
    private fun farmFile(version: String): String =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <SaveGame>
          <player>
            <name>Mira</name><farmName>Willow</farmName><money>1</money><totalMoneyEarned>2</totalMoneyEarned>
            <UniqueMultiplayerID>-571</UniqueMultiplayerID>
          </player>
          <gameVersion>$version</gameVersion>
          <dayOfMonth>17</dayOfMonth><currentSeason>summer</currentSeason><year>3</year><whichFarm>4</whichFarm>
        </SaveGame>
        """.trimIndent()

    private val info =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <Farmer><name>Ann</name><farmName>Willow</farmName><money>1</money><dayOfMonthForSaveGame>17</dayOfMonthForSaveGame>
        <seasonForSaveGame>1</seasonForSaveGame><yearForSaveGame>3</yearForSaveGame></Farmer>
        """.trimIndent()

    /** A stream that records whether it was closed. */
    private class Tracked(val name: String, text: String) : ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)) {
        var closed = false
            private set

        override fun close() {
            closed = true
            super.close()
        }
    }

    /** Hands out [Tracked] streams and remembers every one it opened, in order. */
    private class Streams {
        val opened = mutableListOf<Tracked>()

        fun opener(name: String, text: String): () -> InputStream = { Tracked(name, text).also { opened += it } }

        fun entry(name: String, text: String) = SaveFolderEntry(name, open = opener(name, text))

        fun file(name: String, text: String) = SaveImportItem.File(name, opener(name, text))

        val openedNames get() = opened.map { it.name }

        fun assertAllClosed() =
            opened.forEach { assertTrue("${it.name} was left open", it.closed) }
    }

    /** A picked save folder `Mira_1` holding the farm file named like it, and optionally `SaveGameInfo`. */
    private fun folder(
        streams: Streams,
        version: String = "1.6.15",
        name: String = "Mira_1",
        withInfo: Boolean = false,
    ) = SaveImportItem.Folder(
        name,
        listOfNotNull(
            streams.entry(name, farmFile(version)),
            if (withInfo) streams.entry("SaveGameInfo", info) else null,
        ),
    )

    private fun parseError(body: () -> Unit): SaveParseError? =
        try {
            body()
            null
        } catch (e: SaveParseError) {
            e
        }

    @Test
    fun testTheFarmFileAndSaveGameInfoPickedAsFiles() {
        val streams = Streams()
        val header = SaveImportReader.read(
            listOf(streams.file("SaveGameInfo", info), streams.file("Mira_1", farmFile("1.6.15"))),
        ).header
        assertEquals("Mira", header.farmerName)
        assertEquals(
            "the SaveGameInfo picked beside the farm file was not read",
            listOf(SaveParseWarning.SaveGameInfoMismatch(saveGameInfoName = "Ann", farmFileName = "Mira")),
            header.warnings,
        )
        streams.assertAllClosed()
    }

    @Test
    fun testA14SaveIsUnsupportedNotACrash() {
        val streams = Streams()
        val error = parseError { SaveImportReader.read(listOf(folder(streams, version = "1.4.5"))) }
        assertEquals(SaveParseError.UnsupportedVersion("1.4.5"), error)
    }

    @Test
    fun testAnythingButOneFolderOrAFarmFileIsNotASave() {
        val streams = Streams()
        val cases = mapOf(
            "two folders" to listOf(folder(streams), folder(streams, name = "Bob_2")),
            "a folder and a file" to listOf(folder(streams, name = "Bob_2"), streams.file("Mira_1", farmFile("1.6.15"))),
            "two farm files" to listOf(
                streams.file("Mira_1", farmFile("1.6.15")),
                streams.file("Bob_2", farmFile("1.6.15")),
            ),
            "two SaveGameInfos" to listOf(
                streams.file("Mira_1", farmFile("1.6.15")),
                streams.file("SaveGameInfo", info),
                streams.file("SaveGameInfo", info),
            ),
            "only a SaveGameInfo" to listOf(streams.file("SaveGameInfo", info)),
            "nothing" to emptyList(),
        )
        for ((case, items) in cases) {
            assertSame(case, SaveParseError.NotASaveFolder, parseError { SaveImportReader.read(items) })
        }
        assertEquals("a refused pick opened a stream", emptyList<String>(), streams.openedNames)
    }

    /** iOS `testAFolderIsReadFromACopyAndEveryScopeIsClosed`: Android has no copy and no scope, only streams. */
    @Test
    fun everyOpenedStreamIsClosed() {
        val folderStreams = Streams()
        val picked = folder(folderStreams, withInfo = true).let {
            it.copy(children = it.children + folderStreams.entry("Mira_1_old", farmFile("1.6.15")))
        }
        val header = SaveImportReader.read(listOf(picked)).header
        assertEquals("Mira", header.farmerName)
        assertEquals("Willow", header.farmName)
        assertEquals(17, header.day)
        assertEquals("a backup was opened", listOf("Mira_1", "SaveGameInfo"), folderStreams.openedNames)
        folderStreams.assertAllClosed()

        val fileStreams = Streams()
        SaveImportReader.read(
            listOf(fileStreams.file("Mira_1", farmFile("1.6.15")), fileStreams.file("SaveGameInfo", info)),
        )
        assertEquals(listOf("Mira_1", "SaveGameInfo"), fileStreams.openedNames)
        fileStreams.assertAllClosed()
    }

    /**
     * iOS `testAThrowStillStopsEveryStartedScope`: a read that throws (a 1.4 save, an unreadable `SaveGameInfo`, the
     * caller's own failure) still closes every stream it opened; an opener that gave no stream leaves nothing to close.
     */
    @Test
    fun aThrowStillClosesEveryOpenedStream() {
        val unsupported = Streams()
        val error = parseError { SaveImportReader.read(listOf(folder(unsupported, version = "1.4.5", withInfo = true))) }
        assertEquals(SaveParseError.UnsupportedVersion("1.4.5"), error)
        assertEquals(
            "SaveGameInfo was opened after the farm file failed (iOS reads it after the farm file)",
            listOf("Mira_1"),
            unsupported.openedNames,
        )
        unsupported.assertAllClosed()

        for (failure in listOf<() -> InputStream?>({ throw IOException("gone") }, { null }, { throw SecurityException() })) {
            val streams = Streams()
            val items = listOf(streams.file("Mira_1", farmFile("1.6.15")), SaveImportItem.File("SaveGameInfo", failure))
            assertSame(SaveParseError.NotASaveFolder, parseError { SaveImportReader.read(items) })
            assertEquals(listOf("Mira_1"), streams.openedNames)
            streams.assertAllClosed()
        }

        val refused = Streams()
        val gone = SaveImportItem.File("Mira_1") { null }
        assertSame(
            SaveParseError.NotASaveFolder,
            parseError { SaveImportReader.read(listOf(gone, refused.file("SaveGameInfo", info))) },
        )
        assertEquals("the SaveGameInfo was opened after the farm file failed", emptyList<String>(), refused.openedNames)

        val caller = Streams()
        try {
            SaveImportReader.read(listOf(folder(caller, withInfo = true))) { _, _ -> throw IllegalStateException("boom") }
            fail("the caller's throw was swallowed")
        } catch (e: IllegalStateException) {
            assertEquals("boom", e.message)
        }
        assertEquals(listOf("Mira_1", "SaveGameInfo"), caller.openedNames)
        caller.assertAllClosed()
    }

    /** The files form over `pc16` returns the same snapshot as [SaveFolderReader.snapshot] over the same streams. */
    @Test
    fun theItemsRuleReturnsTheSnapshot() {
        val farm = SaveFixtures.text("pc16.farm")
        val saveGameInfo = SaveFixtures.text("pc16.SaveGameInfo")
        val streams = Streams()
        val snapshot = SaveImportReader.read(
            listOf(streams.file("Mira_413298771", farm), streams.file("SaveGameInfo", saveGameInfo)),
        )
        val expected = SaveFolderReader.snapshot(
            ByteArrayInputStream(farm.toByteArray(Charsets.UTF_8)),
            ByteArrayInputStream(saveGameInfo.toByteArray(Charsets.UTF_8)),
        )
        assertEquals(expected, snapshot)
        assertEquals(SaveFixtures.pcHeader, snapshot.header)
        assertTrue("pc16's progress was not read", snapshot.fishCaught.isNotEmpty() && snapshot.bundles.isNotEmpty())
        assertEquals(listOf("Mira_413298771", "SaveGameInfo"), streams.openedNames)
        streams.assertAllClosed()

        val folder = Streams()
        val fromFolder = SaveImportReader.read(
            listOf(
                SaveImportItem.Folder(
                    "Mira_413298771",
                    listOf(folder.entry("Mira_413298771", farm), folder.entry("SaveGameInfo", saveGameInfo)),
                ),
            ),
        )
        assertEquals("the folder form reads another snapshot", expected, fromFolder)
        folder.assertAllClosed()
        val direct = Streams()
        val entries = listOf(direct.entry("Mira_413298771", farm), direct.entry("SaveGameInfo", saveGameInfo))
        assertEquals(expected, SaveFolderReader.snapshot("Mira_413298771", entries))
        direct.assertAllClosed()
    }
}
