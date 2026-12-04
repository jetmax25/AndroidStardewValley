package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * ASV-494: iOS `FarmStorageTests/SaveImportRecordTests.swift` at `034ccf35`, ported by name. iOS's in-memory store
 * switching farm key 1 → 2 is two farms in one Room database here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportRecordTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val preferences = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("save-import-record-test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }

    /** The persisted raw values: the domain and both ids; the domain is shared. */
    @Test
    fun testTheDomainAndIdsKeepTheirRawValues() {
        assertEquals("saveImport", SaveImportRecord.DOMAIN)
        assertEquals("uniqueMultiplayerId", SaveImportRecord.UNIQUE_MULTIPLAYER_ID)
        assertEquals("lastImportedAt", SaveImportRecord.LAST_IMPORTED_AT)
        assertEquals(ProgressScope.SHARED, ProgressScope.of("saveImport"))
        assertTrue("saveImport is in the scope table, not shared by default", ProgressScope.isClassified("saveImport"))
    }

    /** Nothing until written; the time reads back from its ISO-8601 text, per farm. Pins the stored bytes. */
    @Test
    fun testTheRecordReadsBackPerFarm() = runBlocking {
        val db = room.db
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
        val record = SaveImportRecord(store)
        val farm1 = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
        val farm2 = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
        assertNull(record.uniqueMultiplayerId(farm1))
        assertNull(record.lastImportedAt(farm1))

        val whenImported = Instant.ofEpochSecond(1_700_000_000)
        store.setText(farm1, SaveImportRecord.DOMAIN, SaveImportRecord.UNIQUE_MULTIPLAYER_ID, "-571")
        store.setText(farm1, SaveImportRecord.DOMAIN, SaveImportRecord.LAST_IMPORTED_AT,
                SaveImportRecord.timestamp(whenImported))
        assertEquals("2023-11-14T22:13:20Z", store.slots(farm1, "saveImport", "lastImportedAt").textValue)
        assertEquals("-571", store.slots(farm1, "saveImport", "uniqueMultiplayerId").textValue)
        assertEquals("-571", record.uniqueMultiplayerId(farm1))
        assertEquals(whenImported, record.lastImportedAt(farm1))

        assertNull(record.uniqueMultiplayerId(farm2))
        assertNull(record.lastImportedAt(farm2))
    }

    /** Android-only: `ISO8601DateFormatter`'s second precision and its refusals, which the port must match. */
    @Test
    fun testTheTimestampMatchesIso8601DateFormatter() {
        assertEquals("2023-11-14T22:13:20Z", SaveImportRecord.timestamp(Instant.ofEpochMilli(1_700_000_000_999)))
        assertEquals(Instant.ofEpochSecond(1_700_000_000), SaveImportRecord.parseTimestamp("2023-11-14T23:13:20+01:00"))
        assertNull(SaveImportRecord.parseTimestamp("2023-11-14T22:13:20.5Z"))
        assertNull(SaveImportRecord.parseTimestamp("2023-11-14"))
        assertNull(SaveImportRecord.parseTimestamp("not a date"))
    }
}
