package com.pickledgames.stardewvalleyguide.widgets

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A port of iOS `WidgetSnapshotTests` at `034ccf35`; iOS's app-group id assertion does not apply. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WidgetSnapshotStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val sample = WidgetSnapshot(
        schemaVersion = 1,
        dateLabel = "Spring 4, Year 2",
        birthdays = listOf(WidgetSnapshot.Birthday("Kent", "Roasted Hazelnuts", "Kent", "(O)607")),
        locator = WidgetSnapshot.Locator(
            1830, "6:30 PM",
            listOf(WidgetSnapshot.VillagerLocation("Abigail", "Pierre's General Store", "Abigail", "pierres-general-store")),
        ),
        perfectionPercent = 42,
        isPro = true,
        season = "spring",
        day = 4,
        year = 2,
    )

    private fun store() = WidgetSnapshotStore(File(folder.root, "nested/${WidgetSnapshotStore.FILE_NAME}"))

    @Test
    fun theSnapshotRoundTripsThroughJson() {
        val store = store()
        store.write(sample)
        assertEquals(sample, store.read())
        val text = store.file.readText()
        for (key in listOf(
            "schemaVersion", "dateLabel", "birthdays", "name", "lovedGift", "locator", "time", "timeLabel", "villagers",
            "location", "perfectionPercent", "isPro", "season", "day", "year", "villagerId", "lovedGiftId", "locationId",
        )) {
            assertTrue("$key in $text", text.contains("\"$key\":"))
        }
    }

    @Test
    fun theStoreWritesAndReadsTheDeclaredFile() {
        val store = store()
        assertNull("no file yet reads as no snapshot", store.read())
        store.write(sample)
        assertEquals(sample, store.read())
        assertEquals(sample, WidgetSnapshotStore.lastWritten.value)
        assertEquals("widget-snapshot.json", WidgetSnapshotStore.FILE_NAME)
        assertEquals("widget-snapshot.json", store.file.name)
    }

    @Test
    fun anotherSchemaVersionReadsAsNoSnapshot() {
        val store = store()
        store.write(sample.copy(schemaVersion = 99))
        assertNull(store.read())
    }

    @Test
    fun aFileWithoutTheAbsoluteDayStillReads() {
        val store = store()
        store.write(sample)
        assertFalse("nil is not written", store.file.readText().contains("absoluteDay"))
        assertNull(store.read()!!.absoluteDay)
        store.write(sample.copy(absoluteDay = 115))
        assertEquals(115, store.read()!!.absoluteDay)
    }

    @Test
    fun anUnreadableFileReadsAsNoSnapshot() {
        val store = store()
        store.file.parentFile!!.mkdirs()
        for (text in listOf(
            "", "not json", "null", "[]", "{}", """{"schemaVersion":1}""",
            """{"schemaVersion":1,"dateLabel":"x","birthdays":[null],"locator":{"time":600,"timeLabel":"","villagers":[]},"isPro":false}""",
        )) {
            store.file.writeText(text)
            assertNull(text, store.read())
        }
        store.file.delete()
        store.file.mkdirs()
        assertNull("a folder in the file's place", store.read())
    }
}
